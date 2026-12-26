package com.lithub.android.core.network

import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.X509TrustManager

/**
 * Multi-source GitHub DNS candidate resolver and active TCP + TLS/HTTP probe optimizer.
 *
 * Design grounded in real-device measurements on China mainland Wi-Fi:
 * 1. Queries all configured domestic DoH endpoints in parallel and merges unique IPv4s so a
 *    single dead GeoDNS answer never poisons a host.
 * 2. Augments candidates from GitHub520 (`raw.hellogithub.com/hosts.json`) and GitHub's
 *    official `api.github.com/meta` `/32` edge IPs when probing is enabled.
 * 3. Uses 2-round TCP median probes to filter SYN jitter, then verifies top candidates with
 *    a real HTTPS HEAD probe (through [SniDisguiseSocketFactory] with strict cert validation)
 *    to detect L7 blackhole nodes that accept TCP/TLS but time out on HTTP.
 */
@Singleton
class GitHubIpOptimizer internal constructor(
    private val dohGitHubDns: DohGitHubDns,
    private val configProvider: NetworkAccelerationConfigProvider,
    private val sniSocketFactory: SniDisguiseSocketFactory,
    private val trustManager: X509TrustManager,
    private val json: Json,
    private val probePipeline: (suspend (Boolean) -> DnsOptimizationSnapshot)?,
) {
    @Inject
    constructor(
        dohGitHubDns: DohGitHubDns,
        configProvider: NetworkAccelerationConfigProvider,
        sniSocketFactory: SniDisguiseSocketFactory,
        trustManager: X509TrustManager,
        json: Json,
    ) : this(
        dohGitHubDns = dohGitHubDns,
        configProvider = configProvider,
        sniSocketFactory = sniSocketFactory,
        trustManager = trustManager,
        json = json,
        probePipeline = null,
    )

    private data class InFlightRefresh(
        val id: Long,
        val dnsOnlyMode: Boolean,
        val deferred: Deferred<DnsOptimizationSnapshot>,
    )

    private val stateMutex = Mutex()
    private val optimizerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nextRunId = AtomicLong(0L)
    private var inFlightRefresh: InFlightRefresh? = null
    private val probeSemaphore = Semaphore(MAX_CONCURRENT_PROBES)

    private val auxHttpClient: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .dns(dohGitHubDns)
            .sslSocketFactory(sniSocketFactory, trustManager)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(AUX_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(AUX_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(AUX_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private val probeBaseClient: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .connectionPool(ConnectionPool(0, 1, TimeUnit.MILLISECONDS))
            .sslSocketFactory(sniSocketFactory, trustManager)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(TCP_PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(HTTP_PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(HTTP_PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
    }

    internal data class HostSpec(
        val host: String,
        val group: DnsNodeGroup,
        val probePath: String,
    )

    internal data class IpProbeResult(
        val ip: String,
        val tcpMedianMs: Long?,
        val httpTotalMs: Long?,
        val httpVerified: Boolean,
        val failed: Boolean,
    ) {
        val displayRttMs: Long?
            get() =
                when {
                    httpVerified && httpTotalMs != null -> httpTotalMs
                    !failed && tcpMedianMs != null -> tcpMedianMs
                    else -> null
                }
    }

    /**
     * Resolves all managed GitHub hosts via DoH and optionally probes candidates for lowest
     * stable latency. Coalesces concurrent same-mode calls via [InFlightRefresh] and cancels
     * superseded runs on mode changes.
     */
    suspend fun refreshAndOptimize(dnsOnlyMode: Boolean = configProvider.isDnsOnlyMode): DnsOptimizationSnapshot {
        val deferred =
            stateMutex.withLock {
                val existing = inFlightRefresh
                if (existing != null && existing.deferred.isActive && existing.dnsOnlyMode == dnsOnlyMode) {
                    existing.deferred
                } else {
                    existing?.deferred?.cancel()
                    val runId = nextRunId.incrementAndGet()
                    dohGitHubDns.setRefreshing(true)
                    val newDeferred =
                        optimizerScope.async {
                            runManagedRefresh(runId = runId, dnsOnlyMode = dnsOnlyMode)
                        }
                    inFlightRefresh =
                        InFlightRefresh(
                            id = runId,
                            dnsOnlyMode = dnsOnlyMode,
                            deferred = newDeferred,
                        )
                    newDeferred
                }
            }
        return deferred.await()
    }

    private suspend fun runManagedRefresh(
        runId: Long,
        dnsOnlyMode: Boolean,
    ): DnsOptimizationSnapshot =
        try {
            val snapshot = probePipeline?.invoke(dnsOnlyMode) ?: executeRefreshPipeline(dnsOnlyMode)
            stateMutex.withLock {
                if (inFlightRefresh?.id == runId) {
                    dohGitHubDns.applyOptimizationSnapshot(snapshot)
                }
            }
            snapshot
        } finally {
            withContext(NonCancellable) {
                stateMutex.withLock {
                    if (inFlightRefresh?.id == runId) {
                        inFlightRefresh = null
                        dohGitHubDns.setRefreshing(false)
                    }
                }
            }
        }

    private suspend fun executeRefreshPipeline(dnsOnlyMode: Boolean): DnsOptimizationSnapshot {
        val nowMs = System.currentTimeMillis()
        val currentMeta = dohGitHubDns.snapshotFlow.value

        // 1. Query domestic DoH endpoints for managed hosts with bounded concurrency,
        // resolving GITHUB_CORE hosts before FASTLY_CDN hosts while preserving
        // MANAGED_HOSTS snapshot ordering.
        val dohByHost =
            coroutineScope {
                val hostSemaphore = Semaphore(MAX_CONCURRENT_DOH_HOSTS)
                val results = LinkedHashMap<String, List<String>>(MANAGED_HOSTS.size)
                val batches =
                    MANAGED_HOSTS
                        .filter { it.group == DnsNodeGroup.GITHUB_CORE }
                        .chunked(MAX_CONCURRENT_DOH_HOSTS) +
                        MANAGED_HOSTS
                            .filter { it.group != DnsNodeGroup.GITHUB_CORE }
                            .chunked(MAX_CONCURRENT_DOH_HOSTS)
                for (batch in batches) {
                    val batchResults =
                        batch
                            .map { spec ->
                                async {
                                    hostSemaphore.withPermit {
                                        spec.host to
                                            dohGitHubDns
                                                .resolveAllEndpoints(spec.host)
                                                .filter(GitHubAccelerationPolicy::isPublicIpv4Literal)
                                    }
                                }
                            }.awaitAll()
                    for ((host, ips) in batchResults) {
                        results[host] = ips
                    }
                }
                results
            }

        return if (dnsOnlyMode) {
            buildDnsOnlySnapshot(nowMs = nowMs, currentMeta = currentMeta, dohByHost = dohByHost)
        } else {
            buildProbedSnapshot(nowMs = nowMs, currentMeta = currentMeta, dohByHost = dohByHost)
        }
    }

    private fun buildDnsOnlySnapshot(
        nowMs: Long,
        currentMeta: DnsOptimizationSnapshot,
        dohByHost: Map<String, List<String>>,
    ): DnsOptimizationSnapshot {
        val hostSnapshots =
            MANAGED_HOSTS.map { spec ->
                val ips = dohByHost[spec.host].orEmpty().distinct()
                DnsHostSnapshot(
                    host = spec.host,
                    group = spec.group,
                    ips = ips,
                    bestIp = ips.firstOrNull(),
                    bestRttMs = null,
                )
            }
        val fastlyFirst =
            hostSnapshots.firstOrNull {
                it.group == DnsNodeGroup.FASTLY_CDN && it.bestIp != null
            }
        val coreFirst =
            hostSnapshots.firstOrNull {
                it.group == DnsNodeGroup.GITHUB_CORE && it.bestIp != null
            }
        return DnsOptimizationSnapshot(
            lastRefreshedAtMs = nowMs,
            isRefreshing = false,
            dnsOnlyMode = true,
            autoRefreshEnabled = currentMeta.autoRefreshEnabled,
            autoRefreshIntervalMinutes = currentMeta.autoRefreshIntervalMinutes,
            fastlyBestIp = fastlyFirst?.bestIp,
            fastlyBestRttMs = null,
            coreBestIp = coreFirst?.bestIp,
            coreBestRttMs = null,
            hosts = hostSnapshots,
        )
    }

    private suspend fun buildProbedSnapshot(
        nowMs: Long,
        currentMeta: DnsOptimizationSnapshot,
        dohByHost: Map<String, List<String>>,
    ): DnsOptimizationSnapshot {
        // 2. Fetch supplementary candidate lists in parallel (best-effort, non-fatal).
        val (hosts520, metaCandidates) =
            coroutineScope {
                val g520 =
                    async {
                        runCatching { fetchGitHub520Map() }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrDefault(emptyMap())
                    }
                val meta =
                    async {
                        runCatching { fetchGitHubMetaMap() }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrDefault(emptyMap())
                    }
                g520.await() to meta.await()
            }

        // 3. Build deduplicated candidate lists per host (DoH first, then GitHub520, then Meta /32s).
        val fastlyPool = buildFastlyPool(dohByHost = dohByHost, hosts520 = hosts520)

        // Probe shared Fastly pool once using avatars.githubusercontent.com for L7 verification.
        val fastlyResults =
            probeCandidateSet(
                host = FASTLY_PROBE_HOST,
                probePath = FASTLY_PROBE_PATH,
                candidates = fastlyPool,
                httpVerifyTopN = 4,
            )
        val fastlySnapshotBase =
            buildHostSnapshotFromResults(
                spec = MANAGED_HOSTS.first { it.host == FASTLY_PROBE_HOST },
                results = fastlyResults,
            )

        // 4. Probe GitHub Core hosts in parallel.
        val coreSnapshots =
            probeCoreHosts(
                dohByHost = dohByHost,
                hosts520 = hosts520,
                metaCandidates = metaCandidates,
            )
        val fastlySnapshots =
            buildFastlySnapshots(
                dohByHost = dohByHost,
                fastlySnapshotBase = fastlySnapshotBase,
            )

        val bestCore =
            coreSnapshots
                .filter { it.bestIp != null && it.bestRttMs != null }
                .minByOrNull { it.bestRttMs ?: Long.MAX_VALUE }
                ?: coreSnapshots.firstOrNull { it.bestIp != null }

        return DnsOptimizationSnapshot(
            lastRefreshedAtMs = nowMs,
            isRefreshing = false,
            dnsOnlyMode = false,
            autoRefreshEnabled = currentMeta.autoRefreshEnabled,
            autoRefreshIntervalMinutes = currentMeta.autoRefreshIntervalMinutes,
            fastlyBestIp = fastlySnapshotBase.bestIp,
            fastlyBestRttMs = fastlySnapshotBase.bestRttMs,
            coreBestIp = bestCore?.bestIp,
            coreBestRttMs = bestCore?.bestRttMs,
            hosts = fastlySnapshots + coreSnapshots,
        )
    }

    private fun buildFastlyPool(
        dohByHost: Map<String, List<String>>,
        hosts520: Map<String, String>,
    ): List<String> =
        LinkedHashSet<String>()
            .apply {
                MANAGED_HOSTS.filter { it.group == DnsNodeGroup.FASTLY_CDN }.forEach { spec ->
                    dohByHost[spec.host]
                        .orEmpty()
                        .filterTo(this, GitHubAccelerationPolicy::isPublicIpv4Literal)
                    hosts520[spec.host]
                        ?.takeIf(GitHubAccelerationPolicy::isPublicIpv4Literal)
                        ?.let { add(it) }
                }
                if (isEmpty()) {
                    addAll(FALLBACK_FASTLY_IPS)
                }
            }.filter(GitHubAccelerationPolicy::isPublicIpv4Literal)
            .take(MAX_FASTLY_CANDIDATES)

    private suspend fun probeCoreHosts(
        dohByHost: Map<String, List<String>>,
        hosts520: Map<String, String>,
        metaCandidates: Map<String, List<String>>,
    ): List<DnsHostSnapshot> =
        coroutineScope {
            MANAGED_HOSTS
                .filter { it.group == DnsNodeGroup.GITHUB_CORE }
                .map { spec ->
                    async {
                        val candidates =
                            buildCoreCandidates(
                                host = spec.host,
                                dohIps = dohByHost[spec.host].orEmpty(),
                                hosts520 = hosts520,
                                metaMap = metaCandidates,
                            )
                        if (candidates.isEmpty()) {
                            DnsHostSnapshot(host = spec.host, group = spec.group)
                        } else {
                            val results =
                                probeCandidateSet(
                                    host = spec.host,
                                    probePath = spec.probePath,
                                    candidates = candidates,
                                    httpVerifyTopN = if (spec.host in L7_PRIORITY_HOSTS) 5 else 3,
                                )
                            buildHostSnapshotFromResults(spec, results)
                        }
                    }
                }.awaitAll()
        }

    private fun buildFastlySnapshots(
        dohByHost: Map<String, List<String>>,
        fastlySnapshotBase: DnsHostSnapshot,
    ): List<DnsHostSnapshot> =
        MANAGED_HOSTS
            .filter { it.group == DnsNodeGroup.FASTLY_CDN }
            .map { spec ->
                val hostSpecificDoh = dohByHost[spec.host].orEmpty()
                val orderedIps =
                    if (fastlySnapshotBase.ips.isNotEmpty()) {
                        fastlySnapshotBase.ips
                    } else {
                        hostSpecificDoh
                    }
                DnsHostSnapshot(
                    host = spec.host,
                    group = spec.group,
                    ips = orderedIps,
                    bestIp = fastlySnapshotBase.bestIp ?: orderedIps.firstOrNull(),
                    bestRttMs = fastlySnapshotBase.bestRttMs,
                    failedIps = fastlySnapshotBase.failedIps,
                    ipRttMs = fastlySnapshotBase.ipRttMs,
                )
            }

    private fun buildCoreCandidates(
        host: String,
        dohIps: List<String>,
        hosts520: Map<String, String>,
        metaMap: Map<String, List<String>>,
    ): List<String> {
        val merged = LinkedHashSet<String>()
        merged.addAll(dohIps)
        hosts520[host]?.let { merged.add(it) }
        val metaKey =
            when (host) {
                "api.github.com" -> "api"
                "github.com", "gist.github.com" -> "web"
                else -> null
            }
        if (metaKey != null) {
            // Prioritized regional PoPs first (verified low latency on OnePlus 9R China Wi-Fi),
            // then remaining /32 entries from api.github.com/meta up to MAX_CORE_CANDIDATES.
            val metaList = metaMap[metaKey].orEmpty()
            val prioritized =
                when (host) {
                    "api.github.com" -> listOf("20.205.243.168", "20.27.177.116", "20.200.245.245", "20.29.134.17")
                    "github.com" -> listOf("20.6.7.17", "20.200.245.247", "20.205.243.166", "20.27.177.113")
                    "gist.github.com" -> listOf("20.6.7.17", "20.27.177.113", "20.205.243.166")
                    else -> emptyList()
                }
            merged.addAll(prioritized)
            merged.addAll(metaList)
        }
        return merged
            .filter(GitHubAccelerationPolicy::isPublicIpv4Literal)
            .take(MAX_CORE_CANDIDATES)
    }

    private suspend fun probeCandidateSet(
        host: String,
        probePath: String,
        candidates: List<String>,
        httpVerifyTopN: Int,
    ): List<IpProbeResult> =
        coroutineScope {
            // Stage 1: 2-round TCP connect median to smooth SYN jitter.
            val tcpResults =
                candidates
                    .map { ip ->
                        async {
                            probeSemaphore.withPermit {
                                val medianTcp = tcpMedianProbeMs(ip)
                                ip to medianTcp
                            }
                        }
                    }.awaitAll()

            val passingSorted =
                tcpResults
                    .filter { it.second != null }
                    .sortedBy { it.second!! }

            val toHttpVerify = passingSorted.take(httpVerifyTopN).map { it.first }.toSet()

            // Stage 2: Real HTTPS HEAD probe through LitHub's SNI socket factory & strict cert check
            // to catch L7 blackholes (e.g., nodes that accept TCP/TLS but time out on HTTP).
            val httpResults =
                toHttpVerify
                    .map { ip ->
                        async {
                            probeSemaphore.withPermit {
                                ip to httpHeadProbeMs(host, ip, probePath)
                            }
                        }
                    }.awaitAll()
                    .toMap()

            val tcpMap = tcpResults.toMap()
            val combined =
                candidates.map { ip ->
                    val tcpMs = tcpMap[ip]
                    val httpMs = httpResults[ip]
                    when {
                        tcpMs == null ->
                            IpProbeResult(
                                ip = ip,
                                tcpMedianMs = null,
                                httpTotalMs = null,
                                httpVerified = false,
                                failed = true,
                            )
                        ip in toHttpVerify ->
                            IpProbeResult(
                                ip = ip,
                                tcpMedianMs = tcpMs,
                                httpTotalMs = httpMs,
                                httpVerified = httpMs != null,
                                failed = httpMs == null,
                            )
                        else ->
                            IpProbeResult(
                                ip = ip,
                                tcpMedianMs = tcpMs,
                                httpTotalMs = null,
                                httpVerified = false,
                                failed = false,
                            )
                    }
                }

            // Rank: L7-verified fastest first, then TCP-only ascending, then failed/timeout last.
            combined.sortedWith(
                compareBy<IpProbeResult>(
                    { it.failed },
                    { !it.httpVerified },
                    { it.displayRttMs ?: Long.MAX_VALUE },
                ),
            )
        }

    private fun buildHostSnapshotFromResults(
        spec: HostSpec,
        results: List<IpProbeResult>,
    ): DnsHostSnapshot {
        val orderedIps = results.map { it.ip }
        val failedIps = results.filter { it.failed }.map { it.ip }
        val rttMap =
            buildMap {
                results.forEach { result ->
                    result.displayRttMs?.let { put(result.ip, it) }
                }
            }
        val best = results.firstOrNull { !it.failed }
        return DnsHostSnapshot(
            host = spec.host,
            group = spec.group,
            ips = orderedIps,
            bestIp = best?.ip,
            bestRttMs = best?.displayRttMs,
            failedIps = failedIps,
            ipRttMs = rttMap,
        )
    }

    internal fun tcpMedianProbeMs(ip: String): Long? {
        if (!GitHubAccelerationPolicy.isPublicIpv4Literal(ip)) return null
        val samples = ArrayList<Long>(TCP_PROBE_ROUNDS)
        val addr = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return null
        repeat(TCP_PROBE_ROUNDS) {
            val startNanos = System.nanoTime()
            val ok =
                runCatching {
                    Socket().use { socket ->
                        socket.tcpNoDelay = true
                        socket.connect(InetSocketAddress(addr, 443), TCP_PROBE_TIMEOUT_MS.toInt())
                    }
                }.isSuccess
            if (ok) {
                samples.add(((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L))
            }
        }
        if (samples.isEmpty()) return null
        samples.sort()
        return samples[samples.size / 2]
    }

    internal fun httpHeadProbeMs(
        host: String,
        ip: String,
        path: String,
    ): Long? {
        if (!GitHubAccelerationPolicy.isPublicIpv4Literal(ip)) return null
        val inet = runCatching { InetAddress.getByName(ip) }.getOrNull() ?: return null
        val client =
            probeBaseClient
                .newBuilder()
                .dns(Dns { listOf(inet) })
                .build()
        val request =
            Request
                .Builder()
                .url("https://$host$path")
                .head()
                .header("User-Agent", "LitHub-Android/1.0")
                .build()
        val startNanos = System.nanoTime()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code in 100..499 && response.code != 400) {
                    ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(1L)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun fetchGitHub520Map(): Map<String, String> {
        val request =
            Request
                .Builder()
                .url(GITHUB520_HOSTS_JSON_URL)
                .header("Accept", "application/json")
                .build()
        val body =
            auxHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyMap()
                response.body.string()
            }
        return parseGitHub520Json(body)
    }

    internal fun parseGitHub520Json(raw: String): Map<String, String> {
        val root =
            runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
                ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (item in root) {
            val pair = item as? JsonArray ?: continue
            if (pair.size < 2) continue
            val ip = runCatching { pair[0].jsonPrimitive.content.trim() }.getOrNull() ?: continue
            val host =
                runCatching {
                    GitHubAccelerationPolicy.normalizeHost(pair[1].jsonPrimitive.content)
                }.getOrNull() ?: continue
            if (GitHubAccelerationPolicy.isPublicIpv4Literal(ip)) {
                result[host] = ip
            }
        }
        return result
    }

    private fun fetchGitHubMetaMap(): Map<String, List<String>> {
        val request =
            Request
                .Builder()
                .url(GITHUB_META_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
        val body =
            auxHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyMap()
                response.body.string()
            }
        return parseGitHubMetaJson(body)
    }

    internal fun parseGitHubMetaJson(raw: String): Map<String, List<String>> {
        val root =
            runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
                ?: return emptyMap()

        fun extractSingleIpv4s(field: String): List<String> {
            val array = root[field] as? JsonArray ?: return emptyList()
            return array
                .mapNotNull { elem ->
                    val cidr = runCatching { elem.jsonPrimitive.content.trim() }.getOrNull() ?: return@mapNotNull null
                    if (!cidr.endsWith("/32") || cidr.contains(':')) return@mapNotNull null
                    val ip = cidr.removeSuffix("/32")
                    if (GitHubAccelerationPolicy.isPublicIpv4Literal(ip)) ip else null
                }.distinct()
        }
        return mapOf(
            "api" to extractSingleIpv4s("api"),
            "web" to extractSingleIpv4s("web"),
        )
    }

    companion object {
        private const val GITHUB520_HOSTS_JSON_URL = "https://raw.hellogithub.com/hosts.json"
        private const val GITHUB_META_URL = "https://api.github.com/meta"
        private const val FASTLY_PROBE_HOST = "avatars.githubusercontent.com"
        private const val FASTLY_PROBE_PATH = "/u/9919?s=160"

        internal const val MAX_CONCURRENT_DOH_HOSTS = 2
        private const val MAX_CONCURRENT_PROBES = 8
        private const val MAX_FASTLY_CANDIDATES = 8
        private const val MAX_CORE_CANDIDATES = 10
        private const val TCP_PROBE_ROUNDS = 2
        private const val TCP_PROBE_TIMEOUT_MS = 1_200L
        private const val HTTP_PROBE_TIMEOUT_MS = 2_800L
        private const val AUX_CONNECT_TIMEOUT_MS = 2_000L
        private const val AUX_READ_TIMEOUT_MS = 3_000L
        private const val AUX_CALL_TIMEOUT_MS = 4_000L

        private val FALLBACK_FASTLY_IPS =
            listOf(
                "185.199.108.133",
                "185.199.109.133",
                "185.199.110.133",
                "185.199.111.133",
            )

        private val L7_PRIORITY_HOSTS = setOf("api.github.com", "github.com", "codeload.github.com")

        internal val MANAGED_HOSTS: List<HostSpec> =
            listOf(
                HostSpec("avatars.githubusercontent.com", DnsNodeGroup.FASTLY_CDN, FASTLY_PROBE_PATH),
                HostSpec("raw.githubusercontent.com", DnsNodeGroup.FASTLY_CDN, "/github/gitignore/main/README.md"),
                HostSpec("github.githubassets.com", DnsNodeGroup.FASTLY_CDN, "/"),
                HostSpec("camo.githubusercontent.com", DnsNodeGroup.FASTLY_CDN, "/"),
                HostSpec("objects.githubusercontent.com", DnsNodeGroup.FASTLY_CDN, "/"),
                HostSpec("api.github.com", DnsNodeGroup.GITHUB_CORE, "/zen"),
                HostSpec("github.com", DnsNodeGroup.GITHUB_CORE, "/robots.txt"),
                HostSpec("codeload.github.com", DnsNodeGroup.GITHUB_CORE, "/"),
                HostSpec("uploads.github.com", DnsNodeGroup.GITHUB_CORE, "/"),
                HostSpec("gist.github.com", DnsNodeGroup.GITHUB_CORE, "/"),
            )

        fun createForTest(
            dohGitHubDns: DohGitHubDns,
            configProvider: NetworkAccelerationConfigProvider = NetworkAccelerationConfigProvider.Default,
            json: Json = Json { ignoreUnknownKeys = true },
            probePipeline: suspend (Boolean) -> DnsOptimizationSnapshot,
        ): GitHubIpOptimizer {
            val trustManager = SniDisguiseSocketFactory.createPlatformTrustManager()
            val sniSocketFactory =
                SniDisguiseSocketFactory(
                    delegate = SniDisguiseSocketFactory.createPlatformSslSocketFactory(trustManager),
                    configProvider = configProvider,
                )
            return GitHubIpOptimizer(
                dohGitHubDns = dohGitHubDns,
                configProvider = configProvider,
                sniSocketFactory = sniSocketFactory,
                trustManager = trustManager,
                json = json,
                probePipeline = probePipeline,
            )
        }
    }
}
