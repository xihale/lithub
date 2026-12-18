package com.lithub.android.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface TokenProvider {
    suspend fun getAccessToken(): String?

    fun getCachedAccessToken(): String? = null

    fun isTokenCacheReady(): Boolean = false
}

@Singleton
class GitHubAuthInterceptor @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val unauthorizedEventBus: UnauthorizedEventBus,
    private val endpointProvider: GitHubEndpointProvider,
) : Interceptor {

    constructor(
        tokenProvider: TokenProvider,
        unauthorizedEventBus: UnauthorizedEventBus,
    ) : this(
        tokenProvider = tokenProvider,
        unauthorizedEventBus = unauthorizedEventBus,
        endpointProvider = GitHubEndpointProvider.Default,
    )

    private class CachedAuthHeader(val rawToken: String, val headerValue: String?)

    @Volatile
    private var cachedHeader: CachedAuthHeader? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val isCredentialProbe = originalRequest.header(HEADER_CREDENTIAL_PROBE) == "true"
        if (isCredentialProbe) {
            val probeBuilder = originalRequest.newBuilder()
                .removeHeader(HEADER_CREDENTIAL_PROBE)
                .header("User-Agent", "LitHub-Android/1.0")
                .header("X-GitHub-Api-Version", "2022-11-28")
            if (originalRequest.header("Accept") == null) {
                probeBuilder.header("Accept", "application/vnd.github+json")
            }
            if (!originalRequest.url.isHttps) {
                probeBuilder.removeHeader("Authorization")
            }
            return chain.proceed(probeBuilder.build())
        }

        val isAllowedAuthTarget = isAllowedAuthTarget(
            scheme = originalRequest.url.scheme,
            host = originalRequest.url.host,
        )

        val requestBuilder = originalRequest.newBuilder()
            .header("User-Agent", "LitHub-Android/1.0")

        val authHeader = if (isAllowedAuthTarget) {
            requestBuilder.header("X-GitHub-Api-Version", "2022-11-28")
            if (originalRequest.header("Accept") == null) {
                requestBuilder.header("Accept", "application/vnd.github+json")
            }
            val token = if (tokenProvider.isTokenCacheReady()) {
                tokenProvider.getCachedAccessToken()
            } else {
                tokenProvider.getCachedAccessToken()
                    ?: runBlocking { tokenProvider.getAccessToken() }
            }
            resolveAuthHeader(token)
        } else {
            requestBuilder.removeHeader("Authorization")
            null
        }
        if (authHeader != null) {
            requestBuilder.header("Authorization", authHeader)
        }
        val request = requestBuilder.build()
        val hadAuthorization = isAllowedAuthTarget &&
            (authHeader != null || !originalRequest.header("Authorization").isNullOrBlank())
        val response = chain.proceed(request)
        val finalUrl = response.request.url
        val isFinalResponseFromAuthTarget = isAllowedAuthTarget(
            scheme = finalUrl.scheme,
            host = finalUrl.host,
        )
        if (hadAuthorization && response.code == 401 && isFinalResponseFromAuthTarget) {
            unauthorizedEventBus.notifyUnauthorized()
        }
        return response
    }

    private fun isAllowedAuthTarget(scheme: String, host: String): Boolean {
        if (!scheme.equals("https", ignoreCase = true)) return false
        val normalizedHost = host.lowercase(Locale.ROOT)
        val configuredHttpsHost = GitHubEndpointProvider.extractAllowedHttpsHost(endpointProvider.apiBaseUrl)
            ?.takeIf { it == endpointProvider.allowedApiHost.trim().lowercase(Locale.ROOT) }
        return normalizedHost in ALLOWED_AUTH_HOSTS ||
            (configuredHttpsHost != null && normalizedHost == configuredHttpsHost)
    }

    private fun resolveAuthHeader(rawToken: String?): String? {
        if (rawToken == null) return null
        val cached = cachedHeader
        if (cached != null && cached.rawToken == rawToken) {
            return cached.headerValue
        }
        val sanitized = rawToken.trim().takeIf { candidate ->
            candidate.isNotEmpty() && candidate.all { it in '\u0021'..'\u007e' }
        }
        val header = sanitized?.let { "Bearer $it" }
        cachedHeader = CachedAuthHeader(rawToken = rawToken, headerValue = header)
        return header
    }

    companion object {
        const val HEADER_CREDENTIAL_PROBE: String = "X-LitHub-Credential-Probe"
        internal val ALLOWED_AUTH_HOSTS: Set<String> = setOf("api.github.com")
    }
}
