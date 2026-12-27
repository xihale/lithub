package com.lithub.android.core.network

import android.util.Log
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Singleton

/**
 * Controls how TLS ClientHello SNI is sent for a target host.
 */
sealed interface SniStrategy {
    /** Standard TLS SNI matching the target host. */
    data object Normal : SniStrategy

    /**
     * Omit the SNI extension in TLS ClientHello.
     * Verified against GitHub (`*.github.com`, `github.com`) and Fastly (`*.githubusercontent.com`),
     * all of which present valid CA-signed certificates matching the requested host under strict
     * hostname verification even without SNI.
     */
    data object EmptySni : SniStrategy

    /** Send a different SNI hostname that shares the same edge certificate SAN. */
    data class DisguisedSni(
        val sniHost: String,
    ) : SniStrategy
}

/**
 * Domain routing policy ensuring DoH and SNI acceleration only apply to public GitHub hosts
 * and never interfere with private/LAN GitHub Enterprise Server (GHES) instances.
 */
object GitHubAccelerationPolicy {
    private val EXACT_GITHUB_HOSTS =
        setOf(
            "github.com",
            "api.github.com",
            "uploads.github.com",
            "codeload.github.com",
            "gist.github.com",
            "collector.github.com",
            "github.githubassets.com",
        )

    private val EMPTY_SNI_EXACT_HOSTS =
        setOf(
            "github.com",
            "api.github.com",
            "codeload.github.com",
        )

    // gist.github.com is SNI-reset on China networks, while EmptySNI returns a cert covering only
    // github.com/www.github.com; sending api.github.com as SNI yields the *.github.com wildcard
    // cert that strictly validates against gist.github.com.
    private const val GIST_DISGUISED_SNI_HOST = "api.github.com"

    private const val GITHUB_USER_CONTENT_SUFFIX = ".githubusercontent.com"

    fun normalizeHost(host: String): String = host.trim().trimEnd('.').lowercase(Locale.ROOT)

    fun isIpLiteral(host: String): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        if (h.contains(':')) return true // IPv6 literal
        val parts = h.split('.')
        return parts.size == 4 &&
            parts.all { part ->
                part.isNotEmpty() &&
                    part.length <= 3 &&
                    part.all { it.isDigit() } &&
                    (part.toIntOrNull() in 0..255)
            }
    }

    /**
     * Returns true for non-routable/reserved IPv4 literals (e.g. GFW-poisoned Class E addresses
     * like `243.185.187.39` returned by domestic DoH for `gist.github.com`).
     */
    fun isBogonIpv4(ip: String): Boolean {
        val h = normalizeHost(ip)
        if (h.isEmpty() || h.contains(':')) return false
        val parts = h.split('.').map { it.toIntOrNull() ?: return false }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        val (a, b) = parts
        return a == 0 ||
            a == 10 ||
            (a == 100 && b in 64..127) ||
            a == 127 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            a >= 224
    }

    /**
     * Returns true only when [ip] is a routable public IPv4 literal (non-IPv6, non-bogon).
     */
    fun isPublicIpv4Literal(ip: String): Boolean = isIpLiteral(ip) && !ip.contains(':') && !isBogonIpv4(ip)

    /**
     * Returns true if [host] is a public GitHub domain eligible for DoH acceleration.
     */
    fun isAcceleratedGitHubHost(host: String): Boolean {
        val normalized = normalizeHost(host)
        if (normalized.isEmpty() || isIpLiteral(normalized)) return false
        return normalized in EXACT_GITHUB_HOSTS || normalized.endsWith(GITHUB_USER_CONTENT_SUFFIX)
    }

    /**
     * Returns the TLS SNI strategy for [host] when SNI acceleration is enabled.
     * Only hosts whose edge nodes serve valid matching certificates without SNI use [SniStrategy.EmptySni].
     */
    fun sniStrategyFor(host: String): SniStrategy {
        val normalized = normalizeHost(host)
        if (normalized.isEmpty() || isIpLiteral(normalized)) return SniStrategy.Normal
        return when {
            normalized == "gist.github.com" -> SniStrategy.DisguisedSni(GIST_DISGUISED_SNI_HOST)
            normalized in EMPTY_SNI_EXACT_HOSTS -> SniStrategy.EmptySni
            normalized.endsWith(GITHUB_USER_CONTENT_SUFFIX) -> SniStrategy.EmptySni
            else -> SniStrategy.Normal
        }
    }
}

/**
 * Coordinates live cache/pool invalidation when the user toggles DoH or SNI settings.
 */
@Singleton
class NetworkAccelerationController(
    private val dnsProvider: () -> DohGitHubDns,
    private val connectionPoolProvider: () -> ConnectionPool,
    private val clearSniFallbacks: () -> Unit = {},
    private val configProvider: NetworkAccelerationConfigProvider = NetworkAccelerationConfigProvider.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lastSniDisguiseEnabled = AtomicBoolean(configProvider.isSniDisguiseEnabled)

    suspend fun onSettingsChanged() {
        val currentSniDisguiseEnabled = configProvider.isSniDisguiseEnabled
        val sniSettingsChanged =
            lastSniDisguiseEnabled.getAndSet(currentSniDisguiseEnabled) != currentSniDisguiseEnabled
        withContext(ioDispatcher) {
            runSafely("clear DNS cache") { dnsProvider().clearCache() }
            if (sniSettingsChanged) {
                runSafely("clear SNI fallbacks") { clearSniFallbacks() }
                runSafely("evict connection pool") { connectionPoolProvider().evictAll() }
            }
        }
    }

    private inline fun runSafely(
        operation: String,
        block: () -> Unit,
    ) {
        runCatching(block).onFailure { error ->
            if (error is CancellationException) throw error
            logWarning("Failed to $operation after network acceleration settings change", error)
        }
    }

    private fun logWarning(
        message: String,
        error: Throwable,
    ) {
        runCatching {
            Log.w(TAG, message, error)
        }.onFailure {
            // android.util.Log is stubbed in JVM unit tests; never fail settings invalidation on logging.
        }
    }

    private companion object {
        private const val TAG = "LitHubNetAccel"
    }
}
