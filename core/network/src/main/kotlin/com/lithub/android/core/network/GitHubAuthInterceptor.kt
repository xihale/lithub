package com.lithub.android.core.network

import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.TokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

internal object CredentialProbeTag

internal fun isAllowedGitHubAuthTarget(
    endpointProvider: GitHubEndpointProvider,
    scheme: String,
    host: String,
): Boolean {
    if (!scheme.equals("https", ignoreCase = true)) return false
    val normalizedHost = host.lowercase(Locale.ROOT)
    val configuredHttpsHost =
        GitHubEndpointProvider
            .extractAllowedHttpsHost(endpointProvider.apiBaseUrl)
            ?.takeIf { it == endpointProvider.allowedApiHost.trim().lowercase(Locale.ROOT) }
    return normalizedHost in GitHubAuthInterceptor.ALLOWED_AUTH_HOSTS ||
        (configuredHttpsHost != null && normalizedHost == configuredHttpsHost)
}

internal fun sanitizeBearerToken(rawToken: String?): String? {
    if (rawToken == null) return null
    return rawToken.trim().takeIf { candidate ->
        candidate.isNotEmpty() && candidate.all { it in '\u0021'..'\u007e' }
    }
}

internal fun formatBearerHeader(rawToken: String?): String? = sanitizeBearerToken(rawToken)?.let { "Bearer $it" }

@Singleton
class GitHubAuthInterceptor
    @Inject
    constructor(
        private val tokenProvider: TokenProvider,
        private val endpointProvider: GitHubEndpointProvider,
    ) : Interceptor {
        constructor(
            tokenProvider: TokenProvider,
        ) : this(
            tokenProvider = tokenProvider,
            endpointProvider = GitHubEndpointProvider.Default,
        )

        private class CachedAuthHeader(
            val rawToken: String,
            val headerValue: String?,
        )

        @Volatile
        private var cachedHeader: CachedAuthHeader? = null

        @Volatile
        private var cachedToken: String? = null

        @Volatile
        private var hasCachedToken: Boolean = false

        private val inFlightTokenLoad = AtomicReference<CompletableFuture<String?>?>(null)

        override fun intercept(chain: Interceptor.Chain): Response {
            val originalRequest = chain.request()
            val isCredentialProbe = originalRequest.header(HEADER_CREDENTIAL_PROBE) == "true"
            if (isCredentialProbe) {
                val probeBuilder =
                    originalRequest
                        .newBuilder()
                        .removeHeader(HEADER_CREDENTIAL_PROBE)
                        .tag(CredentialProbeTag::class.java, CredentialProbeTag)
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

            val isAllowedAuthTarget =
                isAllowedGitHubAuthTarget(
                    endpointProvider = endpointProvider,
                    scheme = originalRequest.url.scheme,
                    host = originalRequest.url.host,
                )

            val requestBuilder =
                originalRequest
                    .newBuilder()
                    .header("User-Agent", "LitHub-Android/1.0")

            val authHeader =
                if (isAllowedAuthTarget) {
                    requestBuilder.header("X-GitHub-Api-Version", "2022-11-28")
                    if (originalRequest.header("Accept") == null) {
                        requestBuilder.header("Accept", "application/vnd.github+json")
                    }
                    val token = resolveToken()
                    resolveAuthHeader(token)
                } else {
                    requestBuilder.removeHeader("Authorization")
                    null
                }
            if (authHeader != null) {
                requestBuilder.header("Authorization", authHeader)
            }
            return chain.proceed(requestBuilder.build())
        }

        private fun resolveToken(): String? {
            if (tokenProvider.isTokenCacheReady()) {
                return tokenProvider.getCachedAccessToken().also {
                    cachedToken = it
                    hasCachedToken = true
                }
            }
            if (hasCachedToken) {
                return cachedToken
            }
            tokenProvider.getCachedAccessToken()?.let { token ->
                cachedToken = token
                hasCachedToken = true
                return token
            }
            while (true) {
                val existing = inFlightTokenLoad.get()
                if (existing != null) {
                    return try {
                        existing.get()
                    } catch (e: ExecutionException) {
                        throw e.cause ?: e
                    }
                }
                val candidate = CompletableFuture<String?>()
                if (inFlightTokenLoad.compareAndSet(null, candidate)) {
                    return try {
                        val resolved =
                            if (tokenProvider.isTokenCacheReady()) {
                                tokenProvider.getCachedAccessToken()
                            } else {
                                runBlocking { tokenProvider.getAccessToken() }
                            }
                        if (resolved != null || tokenProvider.isTokenCacheReady()) {
                            cachedToken = resolved
                            hasCachedToken = true
                        }
                        candidate.complete(resolved)
                        resolved
                    } catch (t: Throwable) {
                        candidate.completeExceptionally(t)
                        throw t
                    } finally {
                        inFlightTokenLoad.compareAndSet(candidate, null)
                    }
                }
            }
        }

        private fun resolveAuthHeader(rawToken: String?): String? {
            if (rawToken == null) return null
            val cached = cachedHeader
            if (cached != null && cached.rawToken == rawToken) {
                return cached.headerValue
            }
            val header = formatBearerHeader(rawToken)
            cachedHeader = CachedAuthHeader(rawToken = rawToken, headerValue = header)
            return header
        }

        companion object {
            const val HEADER_CREDENTIAL_PROBE: String = "X-LitHub-Credential-Probe"
            internal val ALLOWED_AUTH_HOSTS: Set<String> = setOf("api.github.com")
        }
    }
