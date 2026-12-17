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
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = if (tokenProvider.isTokenCacheReady()) {
            tokenProvider.getCachedAccessToken()
        } else {
            tokenProvider.getCachedAccessToken()
                ?: runBlocking { tokenProvider.getAccessToken() }
        }
        val requestBuilder = chain.request().newBuilder()
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "LitHub-Android/1.0")
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(requestBuilder.build())
    }
}
