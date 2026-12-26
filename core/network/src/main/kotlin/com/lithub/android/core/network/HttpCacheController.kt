package com.lithub.android.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates OkHttp disk cache lifecycle, explicit force-refresh scopes,
 * and targeted URL eviction after write mutations.
 */
class HttpCacheController(
    private val cacheProvider: () -> Cache?,
) {
    constructor(httpCache: Cache? = null) : this(cacheProvider = { httpCache })

    private val forceRefreshDepth = AtomicInteger(0)

    val isForceRefreshActive: Boolean
        get() = forceRefreshDepth.get() > 0

    suspend fun currentSizeBytes(): Long {
        return withContext(Dispatchers.IO) {
            val cache = cacheProvider() ?: return@withContext 0L
            runCatching { cache.size() }.getOrDefault(0L)
        }
    }

    suspend fun <T> withForceRefresh(block: suspend () -> T): T {
        forceRefreshDepth.incrementAndGet()
        return try {
            block()
        } finally {
            forceRefreshDepth.decrementAndGet()
        }
    }

    /**
     * Evicts all cached HTTP responses from disk. Safe to call on sign-out,
     * account switch, or explicit user cache clear.
     */
    suspend fun evictAll() {
        withContext(Dispatchers.IO) {
            val cache = cacheProvider() ?: return@withContext
            runCatching { cache.evictAll() }
        }
    }

    /**
     * Evicts cached GET entries whose URL matches [predicate] (e.g., after a write
     * mutation to a repo, PR, or issue so subsequent reads never serve stale HTTP cache).
     */
    suspend fun evictUrlsMatching(predicate: (String) -> Boolean) {
        withContext(Dispatchers.IO) {
            val cache = cacheProvider() ?: return@withContext
            runCatching {
                val iterator = cache.urls()
                while (iterator.hasNext()) {
                    val url = iterator.next()
                    if (predicate(url)) {
                        iterator.remove()
                    }
                }
            }
        }
    }
}

/**
 * Application interceptor that:
 * 1. Sends `Cache-Control: no-cache` on GET requests during explicit refresh scopes
 *    so OkHttp revalidates with GitHub via conditional `ETag`/`If-None-Match` (304 is free).
 * 2. Falls back to stale HTTP disk cache (up to 7 days) when offline or a network IOException occurs.
 */
class HttpCachePolicyInterceptor(
    private val controller: HttpCacheController,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (!original.method.equals("GET", ignoreCase = true)) {
            return chain.proceed(original)
        }

        val request =
            if (controller.isForceRefreshActive && original.header("Cache-Control") == null) {
                original
                    .newBuilder()
                    .cacheControl(REVALIDATE_CACHE_CONTROL)
                    .build()
            } else {
                original
            }

        val response =
            try {
                chain.proceed(request)
            } catch (ioe: IOException) {
                if (request.cacheControl.onlyIfCached) {
                    throw ioe
                }
                val offlineRequest =
                    original
                        .newBuilder()
                        .cacheControl(OFFLINE_STALE_CACHE_CONTROL)
                        .build()
                val cachedResponse =
                    try {
                        chain.proceed(offlineRequest)
                    } catch (_: IOException) {
                        throw ioe
                    }
                if (cachedResponse.code == HTTP_GATEWAY_TIMEOUT) {
                    cachedResponse.close()
                    throw ioe
                }
                cachedResponse
            }
        return rewriteImmutableAssetCacheControl(original, response)
    }

    private fun rewriteImmutableAssetCacheControl(
        request: okhttp3.Request,
        response: Response,
    ): Response {
        if (!request.method.equals("GET", ignoreCase = true)) return response
        if (response.code != HTTP_OK) return response
        if (response.header("Cache-Control") == IMMUTABLE_CACHE_CONTROL) return response
        if (request.header("Authorization") != null) return response

        val responseDirectives =
            response
                .headers("Cache-Control")
                .flatMap { it.split(',') }
                .map { it.trim().substringBefore('=').lowercase(Locale.ROOT) }
        if ("private" in responseDirectives || "no-store" in responseDirectives) return response

        if (!isClearlyImmutableAssetUrl(request.url)) return response

        return response
            .newBuilder()
            .header("Cache-Control", IMMUTABLE_CACHE_CONTROL)
            .removeHeader("Pragma")
            .build()
    }

    private fun isClearlyImmutableAssetUrl(url: HttpUrl): Boolean {
        val host = url.host.lowercase(Locale.ROOT)
        val hasSensitiveQuery =
            url.queryParameterNames.any { name ->
                name.lowercase(Locale.ROOT) in SENSITIVE_QUERY_PARAMS
            }
        if (hasSensitiveQuery) return false

        return when (host) {
            "raw.githubusercontent.com" -> {
                val segments = url.pathSegments
                segments.size >= 4 && isFullCommitSha(segments[2])
            }
            "codeload.github.com" -> url.pathSegments.any { isFullCommitSha(it) }
            "avatars.githubusercontent.com" -> {
                val segments = url.pathSegments
                segments.size >= 2 &&
                    segments[0] == "u" &&
                    segments[1].isNotEmpty() &&
                    segments[1].all { it.isDigit() }
            }
            else -> false
        }
    }

    private fun isFullCommitSha(segment: String): Boolean =
        (segment.length == 40 || segment.length == 64) &&
            segment.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    private companion object {
        private const val HTTP_OK = 200
        private const val HTTP_GATEWAY_TIMEOUT = 504
        private const val IMMUTABLE_CACHE_CONTROL = "public, max-age=31536000, immutable"
        private val SENSITIVE_QUERY_PARAMS =
            setOf(
                "token",
                "access_token",
                "sig",
                "signature",
                "x-amz-signature",
                "x-amz-credential",
            )
        private val REVALIDATE_CACHE_CONTROL =
            CacheControl
                .Builder()
                .noCache()
                .build()
        private val OFFLINE_STALE_CACHE_CONTROL =
            CacheControl
                .Builder()
                .onlyIfCached()
                .maxStale(7, TimeUnit.DAYS)
                .build()
    }
}
