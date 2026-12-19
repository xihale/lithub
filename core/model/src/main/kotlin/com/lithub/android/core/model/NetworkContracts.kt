package com.lithub.android.core.model

import java.net.URI
import java.util.Locale

interface TokenProvider {
    suspend fun getAccessToken(): String?

    fun getCachedAccessToken(): String? = null

    fun isTokenCacheReady(): Boolean = false
}

data class GitHubEndpoint(
    val host: String = GitHubEndpointProvider.DEFAULT_HOST,
    val apiBaseUrl: String = GitHubEndpointProvider.DEFAULT_API_BASE_URL,
    val webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    val allowedApiHost: String = GitHubEndpointProvider.DEFAULT_API_HOST,
)

interface GitHubEndpointProvider {
    val host: String
        get() = DEFAULT_HOST

    val apiBaseUrl: String
        get() = DEFAULT_API_BASE_URL

    val webBaseUrl: String
        get() = DEFAULT_WEB_BASE_URL

    val allowedApiHost: String
        get() = DEFAULT_API_HOST

    companion object {
        const val DEFAULT_HOST = "github.com"
        const val DEFAULT_API_HOST = "api.github.com"
        const val DEFAULT_API_BASE_URL = "https://api.github.com/"
        const val DEFAULT_WEB_BASE_URL = "https://github.com/"

        val Default: GitHubEndpointProvider = object : GitHubEndpointProvider {}

        fun normalizeHost(rawHost: String): GitHubEndpoint? {
            val trimmed = rawHost.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith("http://", ignoreCase = true)) return null

            val withoutScheme = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring("https://".length)
                trimmed.contains("://") -> return null
                else -> trimmed
            }

            val withoutApiSuffix = withoutScheme
                .trimEnd('/')
                .let { candidate ->
                    if (candidate.endsWith("/api/v3", ignoreCase = true)) {
                        candidate.dropLast("/api/v3".length)
                    } else {
                        candidate
                    }
                }
                .trimEnd('/')

            if (withoutApiSuffix.isEmpty()) return null
            if (withoutApiSuffix.any { it.isWhitespace() || it == '/' || it == '?' || it == '#' || it == '@' }) {
                return null
            }

            val parsed = runCatching { URI("https://$withoutApiSuffix") }.getOrNull() ?: return null
            if (!parsed.scheme.equals("https", ignoreCase = true)) return null
            val parsedHost = parsed.host?.takeIf { it.isNotBlank() } ?: return null
            if (parsed.rawUserInfo != null || parsed.rawQuery != null || parsed.rawFragment != null) return null
            if (!parsed.rawPath.isNullOrEmpty() && parsed.rawPath != "/") return null
            if (parsed.port != -1 && parsed.port !in 1..65535) return null

            val lowerHost = parsedHost.lowercase(Locale.ROOT)
            val authority = if (parsed.port != -1 && parsed.port != 443) {
                "$lowerHost:${parsed.port}"
            } else {
                lowerHost
            }

            if (authority == DEFAULT_HOST || authority == DEFAULT_API_HOST) {
                return GitHubEndpoint()
            }

            return GitHubEndpoint(
                host = authority,
                apiBaseUrl = "https://$authority/api/v3/",
                webBaseUrl = "https://$authority/",
                allowedApiHost = lowerHost,
            )
        }

        fun extractAllowedHttpsHost(apiBaseUrl: String?): String? {
            val trimmed = apiBaseUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
            if (!parsed.scheme.equals("https", ignoreCase = true)) return null
            val parsedHost = parsed.host?.takeIf { it.isNotBlank() } ?: return null
            return parsedHost.lowercase(Locale.ROOT)
        }
    }
}

/**
 * Provides runtime feature toggles for GitHub domestic network acceleration (DoH + SNI).
 */
interface NetworkAccelerationConfigProvider {
    val isDohEnabled: Boolean
        get() = DEFAULT_DOH_ENABLED

    val isSniDisguiseEnabled: Boolean
        get() = DEFAULT_SNI_DISGUISE_ENABLED

    companion object {
        const val DEFAULT_DOH_ENABLED = true
        const val DEFAULT_SNI_DISGUISE_ENABLED = true

        val Default: NetworkAccelerationConfigProvider = object : NetworkAccelerationConfigProvider {}
    }
}
