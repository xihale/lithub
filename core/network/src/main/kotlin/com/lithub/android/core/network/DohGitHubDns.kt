package com.lithub.android.core.network

import android.util.Log
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
import java.net.UnknownHostException
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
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

    internal data class CacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val failedIpTimestamps = ConcurrentHashMap<String, Long>()
    private val connectRttEmaMs = ConcurrentHashMap<String, Double>()
    private val rttLock = Any()
    private class HostLock {
        var refs: Int = 0
    }

    private val hostLocks = ConcurrentHashMap<String, HostLock>()
    private val refreshingHosts = ConcurrentHashMap.newKeySet<String>()
    private val dohFailureCooldownUntilMs = AtomicLong(0L)

    override fun lookup(hostname: String): List<InetAddress> {
        val normalized = GitHubAccelerationPolicy.normalizeHost(hostname)
        if (!configProvider.isDohEnabled || !GitHubAccelerationPolicy.isAcceleratedGitHubHost(normalized)) {
            return fallbackDns.lookup(hostname)
        }

        val now = clockMs()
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
        val hostLock = hostLocks.compute(normalized) { _, existing ->
            val entry = existing ?: HostLock()
            entry.refs += 1
            entry
        }!!
        return try {
            synchronized(hostLock) {
                val lockedNow = clockMs()
                val refreshedCache = cache[normalized]
                if (refreshedCache != null && lockedNow < refreshedCache.expiresAtMs && refreshedCache.addresses.isNotEmpty()) {
                    return@synchronized refreshedCache
                }
                if (lockedNow < dohFailureCooldownUntilMs.get()) {
                    return@synchronized null
                }
                val fetched = queryDoh(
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
        val submitted = runCatching {
            dohExecutor.execute {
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
     * Clears any recorded failure penalty when a connection to [address] succeeds.
     */
    fun recordConnectSuccess(address: InetAddress) {
        val hostAddress = address.hostAddress ?: return
        failedIpTimestamps.remove(hostAddress)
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
            connectRttEmaMs[key] = if (previous == null) {
                sample
            } else {
                previous + RTT_EMA_ALPHA * (sample - previous)
            }
        }
    }

    fun clearCache() {
        cache.clear()
        failedIpTimestamps.clear()
        synchronized(rttLock) { connectRttEmaMs.clear() }
        dohFailureCooldownUntilMs.set(0L)
    }

    private fun queryDoh(hostname: String, nowMs: Long, deadlineMs: Long): CacheEntry? {
        val endpoints = dohEndpoints.take(DOH_RACED_ENDPOINT_COUNT)
        if (endpoints.isEmpty()) return null

        val startNanos = System.nanoTime()
        val hedgeNanos = TimeUnit.MILLISECONDS.toNanos(DOH_HEDGE_DELAY_MS)
        val hardDeadlineNanos = startNanos + TimeUnit.MILLISECONDS.toNanos(DOH_OVERALL_DEADLINE_MS)
        val first = submitDohEndpoint(endpoints[0], hostname, nowMs)
        var second: Future<CacheEntry?>? = null
        var firstConsumed = false
        var secondConsumed = false
        var firstFailed = false
        var secondFailed = false

        try {
            while (true) {
                if (clockMs() >= deadlineMs || System.nanoTime() >= hardDeadlineNanos) return null

                if (!firstConsumed && first.isDone) {
                    firstConsumed = true
                    val result = runCatching { first.get() }.getOrNull()
                    if (result != null && result.addresses.isNotEmpty()) return result
                    firstFailed = true
                    if (endpoints.size > 1 && second == null) {
                        second = submitDohEndpoint(endpoints[1], hostname, nowMs)
                    } else if (second == null) {
                        return null
                    }
                }

                if (second == null && endpoints.size > 1 && System.nanoTime() - startNanos >= hedgeNanos) {
                    second = submitDohEndpoint(endpoints[1], hostname, nowMs)
                }

                if (second != null && !secondConsumed && second.isDone) {
                    secondConsumed = true
                    val result = runCatching { second.get() }.getOrNull()
                    if (result != null && result.addresses.isNotEmpty()) return result
                    secondFailed = true
                }

                if (firstFailed && (second == null || secondFailed)) return null

                try {
                    Thread.sleep(DOH_RACE_POLL_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return null
                }
            }
        } finally {
            first.cancel(true)
            second?.cancel(true)
        }
    }

    private fun submitDohEndpoint(endpoint: String, hostname: String, nowMs: Long): Future<CacheEntry?> =
        dohExecutor.submit(Callable {
            val url = "$endpoint?name=$hostname&type=A"
            val body = runCatching { dohFetcher(url) }.getOrNull() ?: return@Callable null
            parseDohJson(body, nowMs)
        })

    internal fun parseDohJson(rawJson: String, nowMs: Long): CacheEntry? {
        val response = runCatching { json.decodeFromString<DohJsonResponse>(rawJson) }.getOrNull()
            ?: return null
        if (response.status != 0 || response.answer.isEmpty()) return null

        val ipv4Answers = response.answer.filter { it.type == DNS_TYPE_A && it.data.isNotBlank() }
        if (ipv4Answers.isEmpty()) return null

        val addresses = ipv4Answers.mapNotNull { answer ->
            val candidate = answer.data.trim()
            if (!GitHubAccelerationPolicy.isIpLiteral(candidate)) return@mapNotNull null
            runCatching { InetAddress.getByName(candidate) }.getOrNull()
        }.distinctBy { it.hostAddress }

        if (addresses.isEmpty()) return null

        val minTtlSec = ipv4Answers.minOf { it.ttl }.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
        return CacheEntry(
            addresses = addresses,
            expiresAtMs = nowMs + minTtlSec * 1000L,
        )
    }

    private fun orderByHealth(host: String, addresses: List<InetAddress>, nowMs: Long): List<InetAddress> {
        if (addresses.size <= 1) return addresses
        val healthy = ArrayList<InetAddress>(addresses.size)
        val penalized = ArrayList<InetAddress>()
        for (addr in addresses) {
            val ip = addr.hostAddress
            val failedAt = if (ip != null) failedIpTimestamps[ip] else null
            if (failedAt != null && nowMs - failedAt < FAILED_IP_COOLDOWN_MS) {
                penalized.add(addr)
            } else {
                if (failedAt != null && ip != null) {
                    failedIpTimestamps.remove(ip)
                }
                healthy.add(addr)
            }
        }
        val dotHost = host.lowercase().trimEnd('.')
        val rttLookup = synchronized(rttLock) {
            healthy.associateWith { addr ->
                addr.hostAddress?.let { connectRttEmaMs[rttKey(dotHost, it)] }
            }
        }
        val orderedHealthy = healthy.sortedWith(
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
        private const val MIN_TTL_SECONDS = 30L
        private const val MAX_TTL_SECONDS = 600L
        private const val FAILED_IP_COOLDOWN_MS = 120_000L
        private const val DOH_OVERALL_DEADLINE_MS = 4_000L
        private const val DOH_HEDGE_DELAY_MS = 150L
        private const val DOH_RACE_POLL_MS = 5L
        private const val DOH_RACED_ENDPOINT_COUNT = 2
        private const val DOH_PER_ENDPOINT_CONNECT_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_READ_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_CALL_TIMEOUT_MS = 2_000L
        internal const val DOH_FAILURE_BACKOFF_MS = 60_000L

        private val dohExecutor: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
            Thread(runnable, "lithub-doh").apply { isDaemon = true }
        }

        val DEFAULT_DOH_ENDPOINTS = listOf(
            "https://223.5.5.5/resolve",
            "https://1.12.12.12/resolve",
            "https://223.6.6.6/resolve",
            "https://120.53.53.53/resolve",
        )

        private fun defaultDohFetcher(): (String) -> String? {
            val bootstrapClient by lazy {
                OkHttpClient.Builder()
                    .dns(Dns.SYSTEM)
                    .connectionPool(ConnectionPool(2, 5, TimeUnit.MINUTES))
                    .pingInterval(30, TimeUnit.SECONDS)
                    .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                    .connectTimeout(DOH_PER_ENDPOINT_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .readTimeout(DOH_PER_ENDPOINT_READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .callTimeout(DOH_PER_ENDPOINT_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    .retryOnConnectionFailure(false)
                    .build()
            }

            return { url ->
                val request = Request.Builder()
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
class NetworkAccelerationEventListenerFactory(
    private val dohGitHubDns: DohGitHubDns,
) : EventListener.Factory {

    override fun create(call: Call): EventListener = TimingEventListener(dohGitHubDns)
}

private class TimingEventListener(
    private val dohGitHubDns: DohGitHubDns,
) : EventListener() {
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
        synchronized(lock) { connectionAcquired = true }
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
            inetSocketAddress.address?.let { dohGitHubDns.recordConnectFailure(it) }
        }
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: okhttp3.Protocol?,
    ) {
        val endNanos = System.nanoTime()
        val startNanos = synchronized(lock) {
            connectEnd = endNanos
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
        val timing = synchronized(lock) {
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
        logTiming(timing)
    }

    override fun callFailed(call: Call, ioe: IOException) {
        val now = System.nanoTime()
        val timing = synchronized(lock) {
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
        logTiming(timing)
    }

    private fun span(start: Long, end: Long): Long =
        if (start != 0L && end != 0L && end >= start) (end - start) / 1_000_000 else -1L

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
