package com.lithub.android.core.data.cache

import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubRepoDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
        val cache =
            TtlLruCache<String, String>(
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

        // Advance past TTL: getFresh returns null without removing expired entry so stale fallback stays intact
        now += 6_000L
        assertNull(cache.getFresh("square/okhttp"))
        assertEquals("v1", cache.getStale("square/okhttp"))
        assertEquals(2, cache.size())

        cache.invalidateIf { it.startsWith("square/ok") }
        assertNull(cache.getStale("square/okhttp"))
        assertEquals("v3", cache.getStale("square/moshi"))
    }

    @Test
    fun `TtlLruCache preserves expired entries on getFresh and purges them during trim`() {
        var now = 0L
        val cache =
            TtlLruCache<String, String>(
                maxSize = 10,
                ttlMs = 100L,
                clock = { now },
                maxWeightBytes = 10L,
                weightOf = { it.length.toLong() },
            )
        cache.put("a", "12345")
        cache.put("b", "67890")
        assertEquals(2, cache.size())
        assertEquals(10L, cache.weightBytes())

        now = 101L
        assertNull(cache.getFresh("a"))
        assertEquals(2, cache.size())
        assertEquals(10L, cache.weightBytes())
        assertEquals("12345", cache.getStale("a"))

        now = 500L
        cache.trimToRatio(1.0)
        assertEquals(0, cache.size())
        assertEquals(0L, cache.weightBytes())
        assertNull(cache.getStale("b"))
    }

    @Test
    fun `SingleFlight coalesces concurrent calls for the same key`() =
        runBlocking {
            val singleFlight = SingleFlight<String>()
            val invocations = AtomicInteger(0)

            val results =
                (1..8)
                    .map {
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
    fun `getOrFetchResult serves fresh cache, falls back to stale on passive failure, surfaces forceRefresh error`() =
        runBlocking {
            var now = 10_000L
            val memoryCache = RepositoryMemoryCache(clock = { now })
            val fetchCount = AtomicInteger(0)

            val first =
                memoryCache.getOrFetchResult(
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
            val second =
                memoryCache.getOrFetchResult(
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
            val staleFallback =
                memoryCache.getOrFetchResult(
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
            val forceFailure =
                memoryCache.getOrFetchResult(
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

    @Test
    fun `SingleFlight leader cancellation does not cancel active follower`() =
        runBlocking {
            val singleFlight = SingleFlight<String>()
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val invocations = AtomicInteger(0)

            val leader =
                launch {
                    singleFlight.run<String>("shared-key") {
                        invocations.incrementAndGet()
                        started.complete(Unit)
                        release.await()
                        "payload-from-shared-flight"
                    }
                }
            started.await()

            val follower =
                async {
                    singleFlight.run("shared-key") {
                        invocations.incrementAndGet()
                        "should-not-run"
                    }
                }
            // Give follower a moment to attach to the in-flight entry
            delay(25)
            leader.cancelAndJoin()
            release.complete(Unit)

            assertEquals("payload-from-shared-flight", follower.await())
            assertEquals(1, invocations.get())
        }

    @Test
    fun `generation guard prevents stale in-flight fetch from poisoning cache after clearAll`() =
        runBlocking {
            val memoryCache = RepositoryMemoryCache(clock = { 1_000L })
            val fetchStarted = CompletableDeferred<Unit>()
            val allowFinish = CompletableDeferred<Unit>()

            val staleJob =
                launch {
                    runCatching {
                        memoryCache.getOrFetchResult(
                            namespace = "user",
                            cache = memoryCache.repoBranches,
                            key = "accountA/repo",
                        ) {
                            fetchStarted.complete(Unit)
                            allowFinish.await()
                            emptyList()
                        }
                    }.fold(onSuccess = {}, onFailure = {})
                }

            fetchStarted.await()
            // Simulate account switch clearing the cache while Account A's fetch is still in flight
            memoryCache.clearAll()
            allowFinish.complete(Unit)
            staleJob.join()

            assertNull(memoryCache.repoBranches.getStale("accountA/repo"))
        }

    @Test
    fun `byte weight budgeting bounds repoFiles and trimMemory evicts entries`() {
        val memoryCache = RepositoryMemoryCache(clock = { 1_000L })
        // Each file has ~2MB of UTF-16 lines (1_000_000 chars * 2 bytes = ~2MB)
        val bigLine = "a".repeat(1_000_000)
        for (i in 1..6) {
            memoryCache.repoFiles.put(
                "repo/file$i.kt",
                CodeFile(
                    repoFullName = "acme/app",
                    path = "file$i.kt",
                    branch = "main",
                    language = "kotlin",
                    lines = listOf(bigLine),
                ),
            )
        }
        // 8MB budget fits at most 3-4 ~2MB files even though maxSize is 80
        assertTrue(memoryCache.repoFiles.size() <= 4)
        assertTrue(memoryCache.repoFiles.weightBytes() <= RepositoryMemoryCache.MAX_CODE_FILES_BYTES)

        memoryCache.trimMemory(RepositoryMemoryCache.TRIM_MEMORY_MODERATE)
        assertEquals(0, memoryCache.repoFiles.size())
        assertEquals(0L, memoryCache.repoFiles.weightBytes())
    }

    @Test
    fun `repoMetadata respects TTL and is evicted by invalidateRepo`() {
        var now = 1_000L
        val memoryCache = RepositoryMemoryCache(clock = { now })
        val dto =
            GitHubRepoDto(
                id = 1L,
                name = "lithub",
                fullName = "xihale/lithub",
                owner = GitHubOwnerDto(login = "xihale"),
                allowMergeCommit = true,
                allowSquashMerge = true,
                allowRebaseMerge = false,
            )

        memoryCache.repoMetadata.put("xihale/lithub", dto)
        assertEquals(dto, memoryCache.repoMetadata.getFresh("xihale/lithub"))

        // Still fresh before 2 minutes
        now += 60_000L
        assertEquals(dto, memoryCache.repoMetadata.getFresh("xihale/lithub"))

        // Evicted on invalidateRepo (case-insensitive)
        memoryCache.invalidateRepo("Xihale", "LitHub")
        assertNull(memoryCache.repoMetadata.getStale("xihale/lithub"))
    }
}
