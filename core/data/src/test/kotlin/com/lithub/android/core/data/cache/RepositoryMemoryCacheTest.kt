package com.lithub.android.core.data.cache

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class RepositoryMemoryCacheTest {

    @Test
    fun `TtlLruCache respects TTL, stale fallback, LRU eviction, and predicate invalidation`() {
        var now = 1_000L
        val cache = TtlLruCache<String, String>(
            maxSize = 2,
            ttlMs = 5_000L,
            clock = { now },
        )

        cache.put("square/okhttp", "v1")
        cache.put("square/retrofit", "v2")
        // Touch okhttp so retrofit becomes least-recently-used
        assertEquals("v1", cache.getFresh("square/okhttp"))

        cache.put("square/moshi", "v3")
        assertNull(cache.getStale("square/retrofit"))
        assertEquals("v1", cache.getFresh("square/okhttp"))
        assertEquals("v3", cache.getFresh("square/moshi"))

        // Advance past TTL: getFresh expires, getStale still returns cached value
        now += 6_000L
        assertNull(cache.getFresh("square/okhttp"))
        assertEquals("v1", cache.getStale("square/okhttp"))

        cache.invalidateIf { it.startsWith("square/ok") }
        assertNull(cache.getStale("square/okhttp"))
        assertEquals("v3", cache.getStale("square/moshi"))
    }

    @Test
    fun `SingleFlight coalesces concurrent calls for the same key`() = runBlocking {
        val singleFlight = SingleFlight<String>()
        val invocations = AtomicInteger(0)

        val results = (1..8).map {
            async {
                singleFlight.run("same-key") {
                    invocations.incrementAndGet()
                    delay(40)
                    "shared-result"
                }
            }
        }.awaitAll()

        assertEquals(1, invocations.get())
        assertTrue(results.all { it == "shared-result" })
    }

    @Test
    fun `getOrFetchResult serves fresh cache, falls back to stale on passive failure, and surfaces forceRefresh failure`() =
        runBlocking {
            var now = 10_000L
            val memoryCache = RepositoryMemoryCache(clock = { now })
            val fetchCount = AtomicInteger(0)

            val first = memoryCache.getOrFetchResult(
                namespace = "test",
                cache = memoryCache.repoBranches,
                key = "square/okhttp",
                forceRefresh = false,
            ) {
                fetchCount.incrementAndGet()
                emptyList()
            }
            assertTrue(first.isSuccess)
            assertEquals(1, fetchCount.get())

            // Second call within TTL hits memory cache without calling fetcher
            val second = memoryCache.getOrFetchResult(
                namespace = "test",
                cache = memoryCache.repoBranches,
                key = "square/okhttp",
                forceRefresh = false,
            ) {
                fetchCount.incrementAndGet()
                emptyList()
            }
            assertTrue(second.isSuccess)
            assertEquals(1, fetchCount.get())

            // Expire TTL, simulate offline error on passive fetch -> falls back to stale cache
            now += 10 * 60_000L
            val staleFallback = memoryCache.getOrFetchResult(
                namespace = "test",
                cache = memoryCache.repoBranches,
                key = "square/okhttp",
                forceRefresh = false,
            ) {
                fetchCount.incrementAndGet()
                throw IOException("Offline")
            }
            assertTrue(staleFallback.isSuccess)
            assertEquals(2, fetchCount.get())

            // Explicit forceRefresh failure must surface error rather than silently returning stale data
            val forceFailure = memoryCache.getOrFetchResult(
                namespace = "test",
                cache = memoryCache.repoBranches,
                key = "square/okhttp",
                forceRefresh = true,
            ) {
                fetchCount.incrementAndGet()
                throw IOException("Rate limited")
            }
            assertTrue(forceFailure.isFailure)
            assertEquals(3, fetchCount.get())
        }
}
