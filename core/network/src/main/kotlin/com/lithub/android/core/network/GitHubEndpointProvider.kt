package com.lithub.android.core.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale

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

            val parsed = "https://$withoutApiSuffix".toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps || parsed.host.isBlank()) return null
            if (parsed.encodedPath != "/" || parsed.query != null || parsed.fragment != null) return null

            val lowerHost = parsed.host.lowercase(Locale.ROOT)
            val authority = if (parsed.port != 443) "$lowerHost:${parsed.port}" else lowerHost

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
            val parsed = apiBaseUrl?.trim()?.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps || parsed.host.isBlank()) return null
            return parsed.host.lowercase(Locale.ROOT)
        }
    }
}
