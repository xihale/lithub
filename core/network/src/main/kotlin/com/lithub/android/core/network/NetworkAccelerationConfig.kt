package com.lithub.android.core.network

import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import okhttp3.ConnectionPool
import java.util.Locale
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
    data class DisguisedSni(val sniHost: String) : SniStrategy
}

/**
 * Domain routing policy ensuring DoH and SNI acceleration only apply to public GitHub hosts
 * and never interfere with private/LAN GitHub Enterprise Server (GHES) instances.
 */
object GitHubAccelerationPolicy {

    private val EXACT_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "uploads.github.com",
        "codeload.github.com",
        "gist.github.com",
        "collector.github.com",
        "github.githubassets.com",
    )

    private val EMPTY_SNI_EXACT_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "uploads.github.com",
        "codeload.github.com",
        "gist.github.com",
    )

    private const val GITHUB_USER_CONTENT_SUFFIX = ".githubusercontent.com"

    fun normalizeHost(host: String): String =
        host.trim().trimEnd('.').lowercase(Locale.ROOT)

    fun isIpLiteral(host: String): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        if (h.contains(':')) return true // IPv6 literal
        val parts = h.split('.')
        return parts.size == 4 && parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all { it.isDigit() } &&
                (part.toIntOrNull() in 0..255)
        }
    }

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
) {
    @Volatile
    private var lastSniDisguiseEnabled: Boolean = configProvider.isSniDisguiseEnabled

    fun onSettingsChanged() {
        val currentSniDisguiseEnabled = configProvider.isSniDisguiseEnabled
        val sniSettingsChanged = currentSniDisguiseEnabled != lastSniDisguiseEnabled
        lastSniDisguiseEnabled = currentSniDisguiseEnabled
        runCatching { dnsProvider().clearCache() }
        if (sniSettingsChanged) {
            runCatching { clearSniFallbacks() }
            runCatching { connectionPoolProvider().evictAll() }
        }
    }
}
