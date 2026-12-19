package com.lithub.android.core.network

import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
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
    private class HostLock {
        var refs: Int = 0
    }

    private val hostLocks = ConcurrentHashMap<String, HostLock>()
    private val dohFailureCooldownUntilMs = AtomicLong(0L)

    override fun lookup(hostname: String): List<InetAddress> {
        val normalized = GitHubAccelerationPolicy.normalizeHost(hostname)
        if (!configProvider.isDohEnabled || !GitHubAccelerationPolicy.isAcceleratedGitHubHost(normalized)) {
            return fallbackDns.lookup(hostname)
        }

        val now = clockMs()
        val cached = cache[normalized]
        if (cached != null && now < cached.expiresAtMs && cached.addresses.isNotEmpty()) {
            return orderByHealth(cached.addresses, now)
        }

        if (now < dohFailureCooldownUntilMs.get()) {
            if (cached != null && cached.addresses.isNotEmpty()) {
                return orderByHealth(cached.addresses, now)
            }
            return fallbackDns.lookup(hostname)
        }

        val hostLock = hostLocks.compute(normalized) { _, existing ->
            val entry = existing ?: HostLock()
            entry.refs += 1
            entry
        }!!
        val resolved = try {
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

        if (resolved != null && resolved.addresses.isNotEmpty()) {
            return orderByHealth(resolved.addresses, clockMs())
        }

        val stale = cache[normalized]
        if (stale != null && stale.addresses.isNotEmpty()) {
            return orderByHealth(stale.addresses, clockMs())
        }

        return fallbackDns.lookup(hostname)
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

    fun clearCache() {
        cache.clear()
        failedIpTimestamps.clear()
        dohFailureCooldownUntilMs.set(0L)
    }

    private fun queryDoh(hostname: String, nowMs: Long, deadlineMs: Long): CacheEntry? {
        for (endpoint in dohEndpoints) {
            if (clockMs() >= deadlineMs) break
            val url = "$endpoint?name=$hostname&type=A"
            val body = runCatching { dohFetcher(url) }.getOrNull() ?: continue
            val parsed = parseDohJson(body, nowMs)
            if (parsed != null && parsed.addresses.isNotEmpty()) {
                return parsed
            }
        }
        return null
    }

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

    private fun orderByHealth(addresses: List<InetAddress>, nowMs: Long): List<InetAddress> {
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
        val orderedHealthy = healthy.sortedByDescending { it is Inet4Address }
        val orderedPenalized = penalized.sortedByDescending { it is Inet4Address }
        return orderedHealthy + orderedPenalized
    }

    companion object {
        private const val DNS_TYPE_A = 1
        private const val MIN_TTL_SECONDS = 30L
        private const val MAX_TTL_SECONDS = 600L
        private const val FAILED_IP_COOLDOWN_MS = 120_000L
        private const val DOH_OVERALL_DEADLINE_MS = 4_000L
        private const val DOH_PER_ENDPOINT_CONNECT_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_READ_TIMEOUT_MS = 1_500L
        private const val DOH_PER_ENDPOINT_CALL_TIMEOUT_MS = 2_000L
        internal const val DOH_FAILURE_BACKOFF_MS = 60_000L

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

    override fun create(call: Call): EventListener = object : EventListener() {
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
            if (proxy.type() == Proxy.Type.DIRECT) {
                inetSocketAddress.address?.let { dohGitHubDns.recordConnectSuccess(it) }
            }
        }
    }
}
