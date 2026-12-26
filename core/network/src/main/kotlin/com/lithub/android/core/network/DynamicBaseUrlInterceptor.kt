package com.lithub.android.core.network

import com.lithub.android.core.model.GitHubEndpointProvider
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites default `https://api.github.com/...` Retrofit requests to the active
 * GitHub Enterprise Server (GHES) instance when a GHES account is active.
 *
 * - `https://api.github.com/graphql` -> `https://{host}/api/graphql`
 * - `https://api.github.com/{rest}` -> `https://{host}/api/v3/{rest}`
 */
@Singleton
class DynamicBaseUrlInterceptor
    @Inject
    constructor(
        private val endpointProvider: GitHubEndpointProvider,
    ) : Interceptor {
        constructor() : this(GitHubEndpointProvider.Default)

        override fun intercept(chain: Interceptor.Chain): Response {
            val originalRequest = chain.request()
            if (originalRequest.header(GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE) == "true") {
                return chain.proceed(originalRequest)
            }
            val url = originalRequest.url

            if (!url.isHttps || !url.host.equals(GitHubEndpointProvider.DEFAULT_API_HOST, ignoreCase = true)) {
                return chain.proceed(originalRequest)
            }

            val activeHost = endpointProvider.host.trim().lowercase(Locale.ROOT)
            if (activeHost.isEmpty() ||
                activeHost == GitHubEndpointProvider.DEFAULT_HOST ||
                activeHost == GitHubEndpointProvider.DEFAULT_API_HOST
            ) {
                return chain.proceed(originalRequest)
            }

            val targetBase =
                endpointProvider.apiBaseUrl.trim().toHttpUrlOrNull()
                    ?: "https://$activeHost/api/v3/".toHttpUrlOrNull()
                    ?: return chain.proceed(originalRequest)

            if (!targetBase.isHttps || targetBase.host.isBlank()) {
                return chain.proceed(originalRequest)
            }

            val currentEncodedPath = url.encodedPath
            val rewrittenEncodedPath =
                when {
                    currentEncodedPath.equals("/graphql", ignoreCase = true) -> "/api/graphql"
                    currentEncodedPath.startsWith("/api/v3/") || currentEncodedPath == "/api/v3" -> currentEncodedPath
                    else -> "/api/v3$currentEncodedPath"
                }

            val rewrittenUrl =
                url
                    .newBuilder()
                    .scheme("https")
                    .host(targetBase.host)
                    .port(targetBase.port)
                    .encodedPath(rewrittenEncodedPath)
                    .build()

            val rewrittenRequest =
                originalRequest
                    .newBuilder()
                    .url(rewrittenUrl)
                    .build()

            return chain.proceed(rewrittenRequest)
        }
    }
