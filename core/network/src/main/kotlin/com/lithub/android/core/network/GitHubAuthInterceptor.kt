package com.lithub.android.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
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
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = if (tokenProvider.isTokenCacheReady()) {
            tokenProvider.getCachedAccessToken()
        } else {
            tokenProvider.getCachedAccessToken()
                ?: runBlocking { tokenProvider.getAccessToken() }
        }
        val originalRequest = chain.request()
        val requestBuilder = originalRequest.newBuilder()
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "LitHub-Android/1.0")
        if (originalRequest.header("Accept") == null) {
            requestBuilder.header("Accept", "application/vnd.github+json")
        }
        val sanitizedToken = token?.trim()?.takeIf { candidate ->
            candidate.isNotEmpty() && candidate.all { it in '\u0021'..'\u007e' }
        }
        if (sanitizedToken != null) {
            requestBuilder.header("Authorization", "Bearer $sanitizedToken")
        }
        val request = requestBuilder.build()
        val hadAuthorization = !request.header("Authorization").isNullOrBlank()
        val response = chain.proceed(request)
        if (hadAuthorization && response.code == 401) {
            unauthorizedEventBus.notifyUnauthorized()
        }
        return response
    }
}
