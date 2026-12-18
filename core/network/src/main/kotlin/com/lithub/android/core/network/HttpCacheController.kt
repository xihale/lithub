package com.lithub.android.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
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

        val request = if (controller.isForceRefreshActive && original.header("Cache-Control") == null) {
            original.newBuilder()
                .cacheControl(REVALIDATE_CACHE_CONTROL)
                .build()
        } else {
            original
        }

        return try {
            chain.proceed(request)
        } catch (ioe: IOException) {
            if (request.cacheControl.onlyIfCached) {
                throw ioe
            }
            val offlineRequest = original.newBuilder()
                .cacheControl(OFFLINE_STALE_CACHE_CONTROL)
                .build()
            val cachedResponse = try {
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
    }

    private companion object {
        private const val HTTP_GATEWAY_TIMEOUT = 504
        private val REVALIDATE_CACHE_CONTROL = CacheControl.Builder()
            .noCache()
            .build()
        private val OFFLINE_STALE_CACHE_CONTROL = CacheControl.Builder()
            .onlyIfCached()
            .maxStale(7, TimeUnit.DAYS)
            .build()
    }
}
