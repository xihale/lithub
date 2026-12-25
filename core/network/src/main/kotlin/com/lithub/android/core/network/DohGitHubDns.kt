package com.lithub.android.core.network

import android.util.Log
import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Connection
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@Serializable
internal data class DohJsonResponse(
    @SerialName("Status") val status: Int = 0,
    @SerialName("Answer") val answer: List<DohJsonAnswer> = emptyList(),
)

@Serializable
internal data class DohJsonAnswer(
    @SerialName("type") val type: Int = 0,
    @SerialName("TTL") val ttl: Long = 60L,
    @SerialName("data") val data: String = "",
)

@Serializable
internal data class PersistedDnsHost(
    val host: String,
    val group: String,
    val ips: List<String> = emptyList(),
    val bestIp: String? = null,
    val bestRttMs: Long? = null,
    val failedIps: List<String> = emptyList(),
    val ipRttMs: Map<String, Long> = emptyMap(),
)

@Serializable
internal data class PersistedDnsSnapshot(
    val lastRefreshedAtMs: Long = 0L,
    val dnsOnlyMode: Boolean = false,
    val fastlyBestIp: String? = null,
    val fastlyBestRttMs: Long? = null,
    val coreBestIp: String? = null,
    val coreBestRttMs: Long? = null,
    val hosts: List<PersistedDnsHost> = emptyList(),
)

/**
 * IP-bootstrapped DNS-over-HTTPS (DoH) resolver for public GitHub domains.
 *
 * Uses domestic DoH endpoints addressed by literal IP (AliDNS 223.5.5.5/223.6.6.6 and
 * DNSPod 1.12.12.12/120.53.53.53) so DNS resolution works even when the device's system DNS
 * is broken, polluted, or hijacked by a local VPN. Non-GitHub hosts (including private GHES
 * instances) are always delegated directly to [fallbackDns].
 */
class DohGitHubDns(
    private val configProvider: NetworkAccelerationConfigProvider,
    private val json: Json,
    private val fallbackDns: Dns = Dns.SYSTEM,
    private val dohEndpoints: List<String> = DEFAULT_DOH_ENDPOINTS,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val dohFetcher: (String) -> String? = defaultDohFetcher(),
) : Dns {
    internal data class CacheEntry(val addresses: List<InetAddress>, val expiresAtMs: Long)

    private data class EndpointHealthState(val consecutiveFailures: Int = 0, val cooldownUntilMs: Long = 0L)

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val preferredAddresses = ConcurrentHashMap<String, List<InetAddress>>()
    private val failedIpTimestamps = ConcurrentHashMap<String, Long>()
    private val failedHostIpTimestamps = ConcurrentHashMap<String, Pair<Long, Long>>()
    private val endpointHealth = ConcurrentHashMap<String, EndpointHealthState>()
    private val connectRttEmaMs = ConcurrentHashMap<String, Double>()
    private val rttLock = Any()

    private class HostLock {
        var refs: Int = 0
    }

    private val hostLocks = ConcurrentHashMap<String, HostLock>()
    private val refreshingHosts = ConcurrentHashMap.newKeySet<String>()
    private val dohFailureCooldownUntilMs = AtomicLong(0L)
    private val lastRefreshedAtMs = AtomicLong(0L)
    private val _snapshotFlow = MutableStateFlow(DnsOptimizationSnapshot())
    val snapshotFlow: StateFlow<DnsOptimizationSnapshot> = _snapshotFlow.asStateFlow()

    override fun lookup(hostname: String): List<InetAddress> {
        val normalized = GitHubAccelerationPolicy.normalizeHost(hostname)
        if (!configProvider.isDohEnabled || !GitHubAccelerationPolicy.isAcceleratedGitHubHost(normalized)) {
            return fallbackDns.lookup(hostname)
        }

        val now = clockMs()
        if (!configProvider.isDnsOnlyMode) {
            val preferred = preferredAddresses[normalized]
            if (!preferred.isNullOrEmpty()) {
                val cached = cache[normalized]
                if (cached != null && now >= cached.expiresAtMs && now >= dohFailureCooldownUntilMs.get()) {
                    scheduleBackgroundRefresh(normalized)
                }
                val merged =
                    if (cached != null && cached.addresses.isNotEmpty()) {
                        mergeAddresses(preferred, cached.addresses)
                    } else {
                        preferred
                    }
                return orderByHealth(normalized, merged, now)
            }
        }

        val cached = cache[normalized]
        if (cached != null && cached.addresses.isNotEmpty()) {
            if (now < cached.expiresAtMs) {
                return orderByHealth(normalized, cached.addresses, now)
            }
            // Stale-while-revalidate: expire immediately to caller while refreshing in background.
            if (now >= dohFailureCooldownUntilMs.get()) {
                scheduleBackgroundRefresh(normalized)
            }
            return orderByHealth(normalized, cached.addresses, now)
        }

        if (now < dohFailureCooldownUntilMs.get()) {
            return fallbackDns.lookup(hostname)
        }

        val resolved = resolveAndCache(normalized)
        if (resolved != null && resolved.addresses.isNotEmpty()) {
            return orderByHealth(normalized, resolved.addresses, clockMs())
        }

        return fallbackDns.lookup(hostname)
    }

    private fun resolveAndCache(normalized: String): CacheEntry? {
        val hostLock =
            hostLocks.compute(normalized) { _, existing ->
                val entry = existing ?: HostLock()
                entry.refs += 1
                entry
            }!!
        return try {
            synchronized(hostLock) {
                val lockedNow = clockMs()
                val refreshedCache = cache[normalized]
                if (refreshedCache != null &&
                    lockedNow < refreshedCache.expiresAtMs &&
                    refreshedCache.addresses.isNotEmpty()
                ) {
                    return@synchronized refreshedCache
                }
                if (lockedNow < dohFailureCooldownUntilMs.get()) {
                    return@synchronized null
                }
                val fetched =
                    queryDoh(
                        hostname = normalized,
                        nowMs = lockedNow,
                        deadlineMs = lockedNow + DOH_OVERALL_DEADLINE_MS,
                    )
                if (fetched != null && fetched.addresses.isNotEmpty()) {
                    dohFailureCooldownUntilMs.set(0L)
                    cache[normalized] = fetched
                    fetched
                } else {
                    dohFailureCooldownUntilMs.set(clockMs() + DOH_FAILURE_BACKOFF_MS)
                    null
                }
            }
        } finally {
            hostLocks.computeIfPresent(normalized) { _, existing ->
                if (existing === hostLock) {
                    existing.refs -= 1
                    if (existing.refs <= 0) null else existing
                } else {
                    existing
                }
            }
        }
    }

    private fun scheduleBackgroundRefresh(normalized: String) {
        if (!refreshingHosts.add(normalized)) return
        val submitted =
            runCatching {
                refreshExecutor.execute {
                    try {
                        resolveAndCache(normalized)
                    } catch (_: Throwable) {
                        // Background refresh must never crash shared threads.
                    } finally {
                        refreshingHosts.remove(normalized)
                    }
                }
            }.isSuccess
        if (!submitted) {
            refreshingHosts.remove(normalized)
        }
    }

    /**
     * Records a TCP/TLS connection failure for [address] so subsequent lookups deprioritize
     * blackholed or unreachable edge IPs during the cooldown window.
     */
    fun recordConnectFailure(address: InetAddress) {
        val hostAddress = address.hostAddress ?: return
        failedIpTimestamps[hostAddress] = clockMs()
    }

    /**
     * Records a host-scoped failure (TCP connect, TLS handshake, or L7 read/response timeout)
     * so IPs that pass TCP connect but blackhole HTTP traffic are deprioritized for [host].
     */
    fun recordHostIpFailure(host: String, address: InetAddress, cooldownMs: Long = FAILED_HOST_IP_COOLDOWN_MS) {
        val hostAddress = address.hostAddress ?: return
        val normalized = GitHubAccelerationPolicy.normalizeHost(host)
        if (normalized.isEmpty()) return
        failedHostIpTimestamps[rttKey(normalized, hostAddress)] = clockMs() to cooldownMs
    }

    /**
     * Clears any recorded failure penalty when a connection to [address] succeeds.
     */
    fun recordConnectSuccess(address: InetAddress) {
        val hostAddress = address.hostAddress ?: return
        failedIpTimestamps.remove(hostAddress)
    }

    /**
     * Clears host-scoped failure penalty when an L7 request to [address] under [host] succeeds.
     */
    fun recordHostIpSuccess(host: String, address: InetAddress) {
        val hostAddress = address.hostAddress ?: return
        val normalized = GitHubAccelerationPolicy.normalizeHost(host)
        if (normalized.isEmpty()) return
        failedHostIpTimestamps.remove(rttKey(normalized, hostAddress))
    }

    /**
     * Records a successful TCP connect RTT sample for [address] under [host] using a bounded EMA.
     */
    fun recordConnectRtt(host: String, address: InetAddress, rttMs: Long) {
        val hostAddress = address.hostAddress ?: return
        if (rttMs < 0L) return
        val key = rttKey(host, hostAddress)
        val sample = rttMs.toDouble()
        synchronized(rttLock) {
            val previous = connectRttEmaMs[key]
            if (previous == null && connectRttEmaMs.size >= MAX_RTT_ENTRIES) {
                connectRttEmaMs.keys.firstOrNull()?.let { connectRttEmaMs.remove(it) }
            }
            connectRttEmaMs[key] =
                if (previous == null) {
                    sample
                } else {
                    previous + RTT_EMA_ALPHA * (sample - previous)
                }
        }
    }

    fun clearCache() {
        cache.clear()
        failedIpTimestamps.clear()
        failedHostIpTimestamps.clear()
        endpointHealth.clear()
        synchronized(rttLock) { connectRttEmaMs.clear() }
        dohFailureCooldownUntilMs.set(0L)
        if (configProvider.isDnsOnlyMode) {
            preferredAddresses.clear()
        }
        publishSnapshot(_snapshotFlow.value.copy(dnsOnlyMode = configProvider.isDnsOnlyMode))
    }

    /**
     * Clears preferred IP rankings (used when switching to DNS-only mode or changing networks).
     */
    fun clearPreferredNodes() {
        preferredAddresses.clear()
        failedIpTimestamps.clear()
        failedHostIpTimestamps.clear()
        synchronized(rttLock) { connectRttEmaMs.clear() }
    }

    /**
     * Queries all configured DoH endpoints in parallel and merges unique IPv4 results.
     */
    fun resolveAllEndpoints(hostname: String): List<String> {
        val normalized = GitHubAccelerationPolicy.normalizeHost(hostname)
        if (normalized.isEmpty() || dohEndpoints.isEmpty()) return emptyList()
        val now = clockMs()
        val endpoints = selectActiveEndpoints(now)
        val futures =
            endpoints.map { endpoint ->
                bulkQueryExecutor.submit(Callable { fetchDohEndpoint(endpoint, normalized, now) })
            }
        val merged = LinkedHashSet<String>()
        val deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DOH_ALL_DEADLINE_MS)
        for (future in futures) {
            val remainingMs =
                TimeUnit.NANOSECONDS
                    .toMillis(deadlineNanos - System.nanoTime())
                    .coerceAtLeast(1L)
            val entry = runCatching { future.get(remainingMs, TimeUnit.MILLISECONDS) }.getOrNull()
            entry?.addresses?.forEach { addr ->
                addr.hostAddress
                    ?.takeIf(GitHubAccelerationPolicy::isPublicIpv4Literal)
                    ?.let { merged.add(it) }
            }
        }
        futures.forEach { it.cancel(true) }
        if (merged.isNotEmpty()) {
            val inetList = merged.mapNotNull { ip -> runCatching { InetAddress.getByName(ip) }.getOrNull() }
            if (inetList.isNotEmpty()) {
                cache[normalized] =
                    CacheEntry(
                        addresses = inetList,
                        expiresAtMs = now + MAX_TTL_SECONDS * 1000L,
                    )
            }
        }
        return merged.toList()
    }

    internal fun setRefreshing(refreshing: Boolean) {
        _snapshotFlow.value =
            _snapshotFlow.value.copy(
                isRefreshing = refreshing,
                lastError = if (refreshing) null else _snapshotFlow.value.lastError,
            )
    }

    /**
     * Applies a newly resolved/probed optimization snapshot atomically to DNS caches and UI state.
     */
    fun applyOptimizationSnapshot(snapshot: DnsOptimizationSnapshot) {
        val now = clockMs()
        val usePreferred = !snapshot.dnsOnlyMode
        if (!usePreferred) {
            preferredAddresses.clear()
        }
        val sanitizedHosts = ArrayList<DnsHostSnapshot>(snapshot.hosts.size)
        for (hostSnap in snapshot.hosts) {
            val normalized = GitHubAccelerationPolicy.normalizeHost(hostSnap.host)
            val validIps =
                hostSnap.ips
                    .map { it.trim() }
                    .filter(GitHubAccelerationPolicy::isPublicIpv4Literal)
                    .distinct()
            val validFailedIps =
                hostSnap.failedIps
                    .map { it.trim() }
                    .filter(GitHubAccelerationPolicy::isPublicIpv4Literal)
                    .distinct()
            val validIpRttMs =
                buildMap {
                    hostSnap.ipRttMs.forEach { (ip, rttMs) ->
                        val candidate = ip.trim()
                        if (GitHubAccelerationPolicy.isPublicIpv4Literal(candidate)) {
                            put(candidate, rttMs)
                        }
                    }
                }
            val orderedInet =
                validIps
                    .mapNotNull { ip ->
                        runCatching { InetAddress.getByName(ip) }.getOrNull()
                    }.distinctBy { it.hostAddress }
            if (orderedInet.isNotEmpty()) {
                val ttlMs =
                    (MAX_TTL_SECONDS * 1000L - snapshotTtlJitterMs(normalized))
                        .coerceIn(MIN_TTL_SECONDS * 1000L, MAX_TTL_SECONDS * 1000L)
                cache[normalized] =
                    CacheEntry(
                        addresses = orderedInet,
                        expiresAtMs = now + ttlMs,
                    )
                if (usePreferred) {
                    preferredAddresses[normalized] = orderedInet
                }
            }
            val failedSet = validFailedIps.toSet()
            synchronized(rttLock) {
                validIpRttMs.forEach { (ip, rttMs) ->
                    if (rttMs >= 0L && ip !in failedSet) {
                        connectRttEmaMs[rttKey(normalized, ip)] = rttMs.toDouble()
                    }
                }
            }
            for (failedIp in validFailedIps) {
                failedHostIpTimestamps[rttKey(normalized, failedIp)] = now to FAILED_HOST_IP_COOLDOWN_MS
            }
            for (okIp in validIps) {
                if (okIp !in failedSet) {
                    failedHostIpTimestamps.remove(rttKey(normalized, okIp))
                }
            }
            val validBestIp =
                hostSnap.bestIp?.trim()?.takeIf(GitHubAccelerationPolicy::isPublicIpv4Literal)
                    ?: validIps.firstOrNull { it !in failedSet }
            val validBestRttMs =
                when {
                    validBestIp == null -> null
                    validBestIp == hostSnap.bestIp?.trim() -> hostSnap.bestRttMs
                    else -> validIpRttMs[validBestIp]
                }
            sanitizedHosts.add(
                hostSnap.copy(
                    ips = validIps,
                    bestIp = validBestIp,
                    bestRttMs = validBestRttMs,
                    failedIps = validFailedIps,
                    ipRttMs = validIpRttMs,
                ),
            )
        }
        if (snapshot.lastRefreshedAtMs > 0L) {
            lastRefreshedAtMs.set(snapshot.lastRefreshedAtMs)
        }
        val validFastlyBestIp = snapshot.fastlyBestIp?.trim()?.takeIf(GitHubAccelerationPolicy::isPublicIpv4Literal)
        val validCoreBestIp = snapshot.coreBestIp?.trim()?.takeIf(GitHubAccelerationPolicy::isPublicIpv4Literal)
        publishSnapshot(
            snapshot.copy(
                isRefreshing = false,
                fastlyBestIp = validFastlyBestIp,
                fastlyBestRttMs = if (validFastlyBestIp != null) snapshot.fastlyBestRttMs else null,
                coreBestIp = validCoreBestIp,
                coreBestRttMs = if (validCoreBestIp != null) snapshot.coreBestRttMs else null,
                hosts = sanitizedHosts,
            ),
        )
    }

    /**
     * Seeds preferred IPs and UI snapshot from persisted JSON on cold start.
     */
    fun seedFromPersisted(rawJson: String?) {
        if (rawJson.isNullOrBlank()) return
        val persisted =
            runCatching { json.decodeFromString<PersistedDnsSnapshot>(rawJson) }.getOrNull()
                ?: return
        val hosts =
            persisted.hosts.map { host ->
                val group = runCatching { DnsNodeGroup.valueOf(host.group) }.getOrDefault(DnsNodeGroup.OTHER)
                DnsHostSnapshot(
                    host = host.host,
                    group = group,
                    ips = host.ips,
                    bestIp = host.bestIp,
                    bestRttMs = host.bestRttMs,
                    failedIps = host.failedIps,
                    ipRttMs = host.ipRttMs,
                )
            }
        applyOptimizationSnapshot(
            DnsOptimizationSnapshot(
                lastRefreshedAtMs = persisted.lastRefreshedAtMs,
                isRefreshing = false,
                dnsOnlyMode = persisted.dnsOnlyMode,
                autoRefreshEnabled = _snapshotFlow.value.autoRefreshEnabled,
                autoRefreshIntervalMinutes = _snapshotFlow.value.autoRefreshIntervalMinutes,
                fastlyBestIp = persisted.fastlyBestIp,
                fastlyBestRttMs = persisted.fastlyBestRttMs,
                coreBestIp = persisted.coreBestIp,
                coreBestRttMs = persisted.coreBestRttMs,
                hosts = hosts,
            ),
        )
    }

    /**
     * Serializes the latest snapshot for lightweight DataStore persistence.
     */
    fun exportSnapshotJson(snapshot: DnsOptimizationSnapshot = _snapshotFlow.value): String {
        val persisted =
            PersistedDnsSnapshot(
                lastRefreshedAtMs = snapshot.lastRefreshedAtMs,
                dnsOnlyMode = snapshot.dnsOnlyMode,
                fastlyBestIp = snapshot.fastlyBestIp,
                fastlyBestRttMs = snapshot.fastlyBestRttMs,
                coreBestIp = snapshot.coreBestIp,
                coreBestRttMs = snapshot.coreBestRttMs,
                hosts =
                snapshot.hosts.map { host ->
                    PersistedDnsHost(
                        host = host.host,
                        group = host.group.name,
                        ips = host.ips,
                        bestIp = host.bestIp,
                        bestRttMs = host.bestRttMs,
                        failedIps = host.failedIps,
                        ipRttMs = host.ipRttMs,
                    )
                },
            )
        return json.encodeToString(persisted)
    }

    /**
     * Updates auto-refresh metadata inside [snapshotFlow] when preferences change.
     */
    fun updateMetadata(
        dnsOnlyMode: Boolean? = null,
        autoRefreshEnabled: Boolean? = null,
        autoRefreshIntervalMinutes: Int? = null,
    ) {
        val current = _snapshotFlow.value
        _snapshotFlow.value =
            current.copy(
                dnsOnlyMode = dnsOnlyMode ?: current.dnsOnlyMode,
                autoRefreshEnabled = autoRefreshEnabled ?: current.autoRefreshEnabled,
                autoRefreshIntervalMinutes = autoRefreshIntervalMinutes ?: current.autoRefreshIntervalMinutes,
            )
    }

    private fun publishSnapshot(snapshot: DnsOptimizationSnapshot) {
        val current = _snapshotFlow.value
        _snapshotFlow.value =
            snapshot.copy(
                autoRefreshEnabled = current.autoRefreshEnabled,
                autoRefreshIntervalMinutes = current.autoRefreshIntervalMinutes,
            )
    }

    internal fun cachedExpiresAtMs(hostname: String): Long? =
        cache[GitHubAccelerationPolicy.normalizeHost(hostname)]?.expiresAtMs

    private fun queryDoh(hostname: String, nowMs: Long, deadlineMs: Long): CacheEntry? {
        val endpoints = selectActiveEndpoints(nowMs).take(DOH_RACED_ENDPOINT_COUNT)
        if (endpoints.isEmpty()) return null

        val completionService = ExecutorCompletionService<CacheEntry?>(foregroundQueryExecutor)
        val startNanos = System.nanoTime()
        val hedgeDeadlineNanos = startNanos + TimeUnit.MILLISECONDS.toNanos(DOH_HEDGE_DELAY_MS)
        val hardDeadlineNanos = startNanos + TimeUnit.MILLISECONDS.toNanos(DOH_OVERALL_DEADLINE_MS)
        val first = completionService.submit(Callable { fetchDohEndpoint(endpoints[0], hostname, nowMs) })
        var second: Future<CacheEntry?>? = null
        var inFlight = 1
        var winningEntry: CacheEntry? = null
        var mergeDeadlineNanos = 0L

        try {
            while (inFlight > 0) {
                val nowNanos = System.nanoTime()
                val remainingClockMs = deadlineMs - clockMs()
                if (remainingClockMs <= 0L || nowNanos >= hardDeadlineNanos) return winningEntry
                if (winningEntry != null && nowNanos >= mergeDeadlineNanos) return winningEntry

                val overallDeadlineNanos =
                    minOf(
                        hardDeadlineNanos,
                        nowNanos + TimeUnit.MILLISECONDS.toNanos(remainingClockMs),
                    )

                if (second == null && winningEntry == null && endpoints.size > 1 && nowNanos >= hedgeDeadlineNanos) {
                    second = completionService.submit(Callable { fetchDohEndpoint(endpoints[1], hostname, nowMs) })
                    inFlight += 1
                }

                val nextDeadlineNanos =
                    when {
                        winningEntry != null -> minOf(overallDeadlineNanos, mergeDeadlineNanos)
                        second == null && endpoints.size > 1 -> minOf(overallDeadlineNanos, hedgeDeadlineNanos)
                        else -> overallDeadlineNanos
                    }

                val waitNanos = nextDeadlineNanos - nowNanos
                if (waitNanos <= 0L) {
                    if (winningEntry != null || second != null || endpoints.size <= 1) {
                        return winningEntry
                    }
                    continue
                }

                val completed =
                    try {
                        completionService.poll(waitNanos, TimeUnit.NANOSECONDS)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        return winningEntry
                    } ?: continue

                inFlight -= 1
                val result = runCatching { completed.get() }.getOrNull()
                if (result != null && result.addresses.isNotEmpty()) {
                    winningEntry = mergeEntries(winningEntry, result)
                    if (inFlight == 0 || completed === second) {
                        return winningEntry
                    }
                    mergeDeadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DOH_MERGE_GRACE_MS)
                } else if (completed === first && second == null && endpoints.size > 1) {
                    second = completionService.submit(Callable { fetchDohEndpoint(endpoints[1], hostname, nowMs) })
                    inFlight += 1
                }
            }
            return winningEntry
        } finally {
            first.cancel(true)
            second?.cancel(true)
        }
    }

    private fun mergeEntries(first: CacheEntry?, second: CacheEntry): CacheEntry {
        if (first == null) return second
        return CacheEntry(
            addresses = mergeAddresses(first.addresses, second.addresses),
            expiresAtMs = minOf(first.expiresAtMs, second.expiresAtMs),
        )
    }

    private fun mergeAddresses(primary: List<InetAddress>, secondary: List<InetAddress>): List<InetAddress> {
        val seen = LinkedHashSet<String>(primary.size + secondary.size)
        val out = ArrayList<InetAddress>(primary.size + secondary.size)
        for (addr in primary) {
            val key = addr.hostAddress ?: continue
            if (seen.add(key)) out.add(addr)
        }
        for (addr in secondary) {
            val key = addr.hostAddress ?: continue
            if (seen.add(key)) out.add(addr)
        }
        return out
    }

    private fun selectActiveEndpoints(nowMs: Long): List<String> {
        if (dohEndpoints.isEmpty()) return emptyList()
        val active = dohEndpoints.filterNot { isEndpointInCooldown(it, nowMs) }
        return active.ifEmpty { dohEndpoints }
    }

    private fun isEndpointInCooldown(endpoint: String, nowMs: Long): Boolean {
        val state = endpointHealth[endpoint] ?: return false
        return state.cooldownUntilMs > 0L && nowMs < state.cooldownUntilMs
    }

    private fun recordEndpointSuccess(endpoint: String) {
        endpointHealth.remove(endpoint)
    }

    private fun recordEndpointFailure(endpoint: String) {
        val now = clockMs()
        endpointHealth.compute(endpoint) { _, existing ->
            val newFailures = (existing?.consecutiveFailures ?: 0) + 1
            if (newFailures >= ENDPOINT_FAILURE_THRESHOLD) {
                EndpointHealthState(
                    consecutiveFailures = newFailures,
                    cooldownUntilMs = now + ENDPOINT_COOLDOWN_MS,
                )
            } else {
                EndpointHealthState(
                    consecutiveFailures = newFailures,
                    cooldownUntilMs = existing?.cooldownUntilMs?.takeIf { it > now } ?: 0L,
                )
            }
        }
    }

    private fun fetchDohEndpoint(endpoint: String, hostname: String, nowMs: Long): CacheEntry? {
        val url = "$endpoint?name=$hostname&type=A"
        val bodyResult = runCatching { dohFetcher(url) }
        val exception = bodyResult.exceptionOrNull()
        val interrupted = exception is InterruptedException || Thread.currentThread().isInterrupted
        if (exception is InterruptedException) {
            Thread.currentThread().interrupt()
        }
        return if (interrupted) {
            null
        } else {
            val parsed = bodyResult.getOrNull()?.let { parseDohJson(it, nowMs) }
            if (parsed != null && parsed.addresses.isNotEmpty()) {
                recordEndpointSuccess(endpoint)
                parsed
            } else {
                recordEndpointFailure(endpoint)
                null
            }
        }
    }

    internal fun parseDohJson(rawJson: String, nowMs: Long): CacheEntry? {
        val response =
            runCatching { json.decodeFromString<DohJsonResponse>(rawJson) }.getOrNull()
                ?: return null
        if (response.status != 0 || response.answer.isEmpty()) return null

        val ipv4Answers = response.answer.filter { it.type == DNS_TYPE_A && it.data.isNotBlank() }
        if (ipv4Answers.isEmpty()) return null

        val validAnswers =
            ipv4Answers.mapNotNull { answer ->
                val candidate = answer.data.trim()
                if (!GitHubAccelerationPolicy.isPublicIpv4Literal(candidate)) return@mapNotNull null
                val addr = runCatching { InetAddress.getByName(candidate) }.getOrNull() ?: return@mapNotNull null
                answer to addr
            }
        val addresses = validAnswers.map { it.second }.distinctBy { it.hostAddress }

        if (addresses.isEmpty()) return null

        val minTtlSec = validAnswers.minOf { it.first.ttl }.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
        return CacheEntry(
            addresses = addresses,
            expiresAtMs = nowMs + minTtlSec * 1000L,
        )
    }

    private fun orderByHealth(host: String, addresses: List<InetAddress>, nowMs: Long): List<InetAddress> {
        if (addresses.size <= 1) return addresses
        val dotHost = host.lowercase().trimEnd('.')
        val healthy = ArrayList<InetAddress>(addresses.size)
        val penalized = ArrayList<InetAddress>()
        for (addr in addresses) {
            val ip = addr.hostAddress
            val failedAt = if (ip != null) failedIpTimestamps[ip] else null
            val hostKey = if (ip != null) rttKey(dotHost, ip) else null
            val hostPenalty = if (hostKey != null) failedHostIpTimestamps[hostKey] else null
            val globalPenalized = failedAt != null && nowMs - failedAt < FAILED_IP_COOLDOWN_MS
            val hostPenalized = hostPenalty != null && nowMs - hostPenalty.first < hostPenalty.second
            if (globalPenalized || hostPenalized) {
                penalized.add(addr)
            } else {
                if (failedAt != null && ip != null) {
                    failedIpTimestamps.remove(ip)
                }
                if (hostPenalty != null && hostKey != null) {
                    failedHostIpTimestamps.remove(hostKey)
                }
                healthy.add(addr)
            }
        }
        val rttLookup =
            synchronized(rttLock) {
                healthy.associateWith { addr ->
                    addr.hostAddress?.let { connectRttEmaMs[rttKey(dotHost, it)] }
                }
            }
        val orderedHealthy =
            healthy.sortedWith(
                compareBy<InetAddress>(
                    { rttLookup[it] == null },
                    { rttLookup[it] ?: Double.MAX_VALUE },
                    { it !is Inet4Address },
                ),
            )
        val orderedPenalized = penalized.sortedByDescending { it is Inet4Address }
        return orderedHealthy + orderedPenalized
    }

    companion object {
        private const val DNS_TYPE_A = 1
        private const val RTT_EMA_ALPHA = 0.3
        private const val MAX_RTT_ENTRIES = 256

        private fun rttKey(host: String, hostAddress: String): String =
            host.lowercase().trimEnd('.') + "|" + hostAddress

        internal const val MIN_TTL_SECONDS = 30L
        internal const val MAX_TTL_SECONDS = 600L
        private const val SNAPSHOT_TTL_JITTER_MS = 60_000L
        private const val FAILED_IP_COOLDOWN_MS = 120_000L
        internal const val FAILED_HOST_IP_COOLDOWN_MS = 180_000L
        private const val DOH_OVERALL_DEADLINE_MS = 4_000L
        private const val DOH_ALL_DEADLINE_MS = 3_500L
        internal const val DOH_HEDGE_DELAY_MS = 150L
        internal const val DOH_MERGE_GRACE_MS = 120L
        private const val DOH_RACED_ENDPOINT_COUNT = 2
        private const val DOH_PER_ENDPOINT_CONNECT_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_READ_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_CALL_TIMEOUT_MS = 2_000L
        internal const val DOH_FAILURE_BACKOFF_MS = 60_000L
        internal const val ENDPOINT_FAILURE_THRESHOLD = 2
        internal const val ENDPOINT_COOLDOWN_MS = 60_000L
        internal const val DOH_BOOTSTRAP_MAX_IDLE_CONNECTIONS = 4

        private const val REFRESH_EXECUTOR_THREADS = 4
        private const val FOREGROUND_QUERY_EXECUTOR_THREADS = 8
        internal const val BULK_QUERY_EXECUTOR_THREADS = 8

        private val refreshExecutor: ExecutorService =
            newDaemonPool(REFRESH_EXECUTOR_THREADS, "lithub-doh-refresh")
        private val foregroundQueryExecutor: ExecutorService =
            newDaemonPool(FOREGROUND_QUERY_EXECUTOR_THREADS, "lithub-doh-query")
        private val bulkQueryExecutor: ExecutorService =
            newDaemonPool(BULK_QUERY_EXECUTOR_THREADS, "lithub-doh-bulk")

        private fun newDaemonPool(threads: Int, namePrefix: String): ExecutorService {
            val counter = AtomicInteger(0)
            return Executors.newFixedThreadPool(threads) { runnable ->
                Thread(runnable, "$namePrefix-${counter.incrementAndGet()}").apply { isDaemon = true }
            }
        }

        internal fun snapshotTtlJitterMs(normalizedHost: String): Long {
            var hash = normalizedHost.hashCode()
            hash = hash xor (hash ushr 16)
            hash *= 0x7feb352d
            hash = hash xor (hash ushr 15)
            hash *= 0x846ca68b.toInt()
            hash = hash xor (hash ushr 16)
            return Math.floorMod(hash, SNAPSHOT_TTL_JITTER_MS.toInt() + 1).toLong()
        }

        val DEFAULT_DOH_ENDPOINTS =
            listOf(
                "https://223.5.5.5/resolve",
                "https://1.12.12.12/resolve",
                "https://223.6.6.6/resolve",
                "https://120.53.53.53/resolve",
            )

        private fun defaultDohFetcher(): (String) -> String? {
            val bootstrapClient by lazy {
                OkHttpClient
                    .Builder()
                    .dns(Dns.SYSTEM)
                    .connectionPool(ConnectionPool(DOH_BOOTSTRAP_MAX_IDLE_CONNECTIONS, 5, TimeUnit.MINUTES))
                    .pingInterval(30, TimeUnit.SECONDS)
                    .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                    .connectTimeout(DOH_PER_ENDPOINT_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .readTimeout(DOH_PER_ENDPOINT_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .callTimeout(DOH_PER_ENDPOINT_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .retryOnConnectionFailure(false)
                    .build()
            }

            return { url ->
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Accept", "application/dns-json")
                        .build()
                bootstrapClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body.string()
                }
            }
        }
    }
}

/**
 * Feeds TCP/TLS connect outcomes back to [DohGitHubDns] so blackholed edge IPs are
 * automatically deprioritized for subsequent requests.
 */
class NetworkAccelerationEventListenerFactory(private val dohGitHubDns: DohGitHubDns) : EventListener.Factory {
    override fun create(call: Call): EventListener = TimingEventListener(dohGitHubDns)
}

private class TimingEventListener(private val dohGitHubDns: DohGitHubDns) : EventListener() {
    private val lock = Any()
    private var callStart = 0L
    private var connectionAcquired = false
    private var dnsStart = 0L
    private var dnsEnd = 0L
    private var connectStart = 0L
    private var connectEnd = 0L
    private var secureStart = 0L
    private var secureEnd = 0L
    private var headersStart = 0L
    private var bytes = 0L
    private var responseCode = -1
    private var responseProtocol = "n/a"
    private var isCacheHit = false
    private var contentLength = -1L
    private var lastRemoteAddress: InetAddress? = null
    private var lastProxyType: Proxy.Type = Proxy.Type.DIRECT

    override fun callStart(call: Call) {
        synchronized(lock) { callStart = System.nanoTime() }
    }

    override fun dnsStart(call: Call, domainName: String) {
        synchronized(lock) { dnsStart = System.nanoTime() }
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        synchronized(lock) { dnsEnd = System.nanoTime() }
    }

    override fun connectionAcquired(call: Call, connection: Connection) {
        val route = connection.route()
        synchronized(lock) {
            connectionAcquired = true
            lastRemoteAddress = route.socketAddress.address
            lastProxyType = route.proxy.type()
        }
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        synchronized(lock) { connectStart = System.nanoTime() }
    }

    override fun secureConnectStart(call: Call) {
        synchronized(lock) { secureStart = System.nanoTime() }
    }

    override fun secureConnectEnd(call: Call, handshake: okhttp3.Handshake?) {
        synchronized(lock) { secureEnd = System.nanoTime() }
    }

    override fun responseHeadersStart(call: Call) {
        synchronized(lock) { headersStart = System.nanoTime() }
    }

    override fun responseHeadersEnd(call: Call, response: okhttp3.Response) {
        synchronized(lock) {
            responseCode = response.code
            responseProtocol = response.protocol.toString()
            if (response.networkResponse == null && response.cacheResponse != null) {
                isCacheHit = true
            }
            contentLength = response.body.contentLength()
        }
    }

    override fun cacheHit(call: Call, response: okhttp3.Response) {
        synchronized(lock) {
            responseCode = response.code
            responseProtocol = response.protocol.toString()
            isCacheHit = true
            contentLength = response.body.contentLength()
        }
    }

    override fun responseBodyEnd(call: Call, byteCount: Long) {
        synchronized(lock) { bytes += byteCount }
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: okhttp3.Protocol?,
        ioe: IOException,
    ) {
        if (proxy.type() == Proxy.Type.DIRECT) {
            inetSocketAddress.address?.let { addr ->
                dohGitHubDns.recordConnectFailure(addr)
                dohGitHubDns.recordHostIpFailure(call.request().url.host, addr)
            }
        }
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: okhttp3.Protocol?,
    ) {
        val endNanos = System.nanoTime()
        val startNanos =
            synchronized(lock) {
                connectEnd = endNanos
                lastRemoteAddress = inetSocketAddress.address
                lastProxyType = proxy.type()
                connectStart
            }
        if (proxy.type() == Proxy.Type.DIRECT) {
            inetSocketAddress.address?.let { address ->
                dohGitHubDns.recordConnectSuccess(address)
                if (startNanos != 0L && endNanos >= startNanos) {
                    val rttMs = (endNanos - startNanos) / 1_000_000
                    dohGitHubDns.recordConnectRtt(call.request().url.host, address, rttMs)
                }
            }
        }
    }

    override fun callEnd(call: Call) {
        val now = System.nanoTime()
        val remoteAddr: InetAddress?
        val proxyType: Proxy.Type
        val timing =
            synchronized(lock) {
                remoteAddr = lastRemoteAddress
                proxyType = lastProxyType
                TimingSnapshot(
                    host = call.request().url.host,
                    path = call.request().url.encodedPath,
                    code = responseCode,
                    protocol = responseProtocol,
                    reused = (connectionAcquired && connectStart == 0L) || isCacheHit,
                    dnsMs = span(dnsStart, dnsEnd),
                    connectMs = span(connectStart, connectEnd),
                    tlsMs = span(secureStart, secureEnd),
                    ttfbMs = if (headersStart != 0L && callStart != 0L) (headersStart - callStart) / 1_000_000 else -1L,
                    totalMs = if (callStart != 0L) (now - callStart) / 1_000_000 else -1L,
                    cacheHit = isCacheHit,
                    bytes = if (bytes > 0L) bytes else contentLength,
                )
            }
        if (proxyType == Proxy.Type.DIRECT && remoteAddr != null && !timing.cacheHit && timing.code in 100..499) {
            dohGitHubDns.recordHostIpSuccess(timing.host, remoteAddr)
        }
        logTiming(timing)
    }

    override fun callFailed(call: Call, ioe: IOException) {
        val now = System.nanoTime()
        val remoteAddr: InetAddress?
        val proxyType: Proxy.Type
        val timing =
            synchronized(lock) {
                remoteAddr = lastRemoteAddress
                proxyType = lastProxyType
                TimingSnapshot(
                    host = call.request().url.host,
                    path = call.request().url.encodedPath,
                    code = -1,
                    protocol = "n/a",
                    reused = connectionAcquired && connectStart == 0L,
                    dnsMs = span(dnsStart, dnsEnd),
                    connectMs = span(connectStart, connectEnd),
                    tlsMs = span(secureStart, secureEnd),
                    ttfbMs = if (headersStart != 0L && callStart != 0L) (headersStart - callStart) / 1_000_000 else -1L,
                    totalMs = if (callStart != 0L) (now - callStart) / 1_000_000 else -1L,
                    cacheHit = false,
                    bytes = bytes,
                )
            }
        if (!call.isCanceled() && proxyType == Proxy.Type.DIRECT && remoteAddr != null) {
            dohGitHubDns.recordHostIpFailure(
                host = timing.host,
                address = remoteAddr,
                cooldownMs = DohGitHubDns.FAILED_HOST_IP_COOLDOWN_MS,
            )
        }
        logTiming(timing)
    }

    private fun span(start: Long, end: Long): Long = if (start != 0L && end != 0L &&
        end >= start
    ) {
        (end - start) / 1_000_000
    } else {
        -1L
    }

    private fun logTiming(t: TimingSnapshot) {
        try {
            Log.i(
                "LitHubNetTiming",
                "host=${t.host} path=${t.path} code=${t.code} protocol=${t.protocol} " +
                    "reused=${t.reused} dnsMs=${t.dnsMs} connectMs=${t.connectMs} " +
                    "tlsMs=${t.tlsMs} ttfbMs=${t.ttfbMs} totalMs=${t.totalMs} " +
                    "cacheHit=${t.cacheHit} bytes=${t.bytes}",
            )
        } catch (_: Throwable) {
            // Log is a no-op/stubbed in some JVM unit tests; never fail a request for timing.
        }
    }

    private data class TimingSnapshot(
        val host: String,
        val path: String,
        val code: Int,
        val protocol: String,
        val reused: Boolean,
        val dnsMs: Long,
        val connectMs: Long,
        val tlsMs: Long,
        val ttfbMs: Long,
        val totalMs: Long,
        val cacheHit: Boolean,
        val bytes: Long,
    )
}
