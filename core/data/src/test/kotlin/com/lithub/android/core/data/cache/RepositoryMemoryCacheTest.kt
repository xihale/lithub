package com.lithub.android.core.data.cache

import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
import com.lithub.android.core.model.WorkflowSummary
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

    @Test
    fun `template caches respect TTL, invalidateRepo, trimMemory, and clearAll`() {
        var now = 1_000L
        val memoryCache = RepositoryMemoryCache(clock = { now })
        val emptyIssue = IssueTemplateDiscoveryResult()
        val prList = listOf(PullRequestTemplate(name = "Default", path = "PULL_REQUEST_TEMPLATE.md", body = "Body"))

        memoryCache.repoIssueTemplates.put("xihale/lithub:", emptyIssue)
        memoryCache.repoIssueTemplates.put("xihale/lithub:dev", emptyIssue)
        memoryCache.repoIssueTemplates.put("other/repo:", emptyIssue)
        memoryCache.repoPullRequestTemplates.put("xihale/lithub:main", prList)
        memoryCache.repoPullRequestTemplates.put("other/repo:main", prList)

        // Fresh before 5-minute TTL, expired after 5 minutes
        now += 4 * 60_000L
        assertEquals(emptyIssue, memoryCache.repoIssueTemplates.getFresh("xihale/lithub:"))
        assertEquals(prList, memoryCache.repoPullRequestTemplates.getFresh("xihale/lithub:main"))

        now += 2 * 60_000L
        assertNull(memoryCache.repoIssueTemplates.getFresh("xihale/lithub:"))
        assertNull(memoryCache.repoPullRequestTemplates.getFresh("xihale/lithub:main"))

        // Re-populate and verify case-insensitive invalidateRepo removes only target repo entries
        memoryCache.repoIssueTemplates.put("xihale/lithub:", emptyIssue)
        memoryCache.repoIssueTemplates.put("xihale/lithub:dev", emptyIssue)
        memoryCache.repoIssueTemplates.put("other/repo:", emptyIssue)
        memoryCache.repoPullRequestTemplates.put("xihale/lithub:main", prList)
        memoryCache.repoPullRequestTemplates.put("other/repo:main", prList)

        memoryCache.invalidateRepo("Xihale", "LitHub")
        assertNull(memoryCache.repoIssueTemplates.getStale("xihale/lithub:"))
        assertNull(memoryCache.repoIssueTemplates.getStale("xihale/lithub:dev"))
        assertEquals(emptyIssue, memoryCache.repoIssueTemplates.getFresh("other/repo:"))
        assertNull(memoryCache.repoPullRequestTemplates.getStale("xihale/lithub:main"))
        assertEquals(prList, memoryCache.repoPullRequestTemplates.getFresh("other/repo:main"))

        // trimMemory trims template caches and clearAll empties them completely
        for (i in 1..8) {
            memoryCache.repoIssueTemplates.put("org/repo$i:", emptyIssue)
            memoryCache.repoPullRequestTemplates.put("org/repo$i:main", prList)
        }
        memoryCache.trimMemory(RepositoryMemoryCache.TRIM_MEMORY_MODERATE)
        assertTrue(memoryCache.repoIssueTemplates.size() <= 2)
        assertTrue(memoryCache.repoPullRequestTemplates.size() <= 2)

        memoryCache.clearAll()
        assertEquals(0, memoryCache.repoIssueTemplates.size())
        assertEquals(0, memoryCache.repoPullRequestTemplates.size())
    }

    @Test
    fun `getOrFetchConditional skips non-cacheable results, caches confirmed results, and respects forceRefresh`() =
        runBlocking {
            val memoryCache = RepositoryMemoryCache(clock = { 1_000L })
            val calls = AtomicInteger(0)

            val transient =
                memoryCache.getOrFetchConditional(
                    namespace = "repo_issue_templates",
                    cache = memoryCache.repoIssueTemplates,
                    key = "xihale/lithub:",
                ) {
                    calls.incrementAndGet()
                    ConditionalFetchResult(IssueTemplateDiscoveryResult(), cacheable = false)
                }
            assertEquals(IssueTemplateDiscoveryResult(), transient)
            assertNull(memoryCache.repoIssueTemplates.getStale("xihale/lithub:"))

            val confirmed =
                memoryCache.getOrFetchConditional(
                    namespace = "repo_issue_templates",
                    cache = memoryCache.repoIssueTemplates,
                    key = "xihale/lithub:",
                ) {
                    calls.incrementAndGet()
                    ConditionalFetchResult(IssueTemplateDiscoveryResult(), cacheable = true)
                }
            assertEquals(IssueTemplateDiscoveryResult(), confirmed)
            assertEquals(2, calls.get())

            // Subsequent call reuses cached confirmed result
            memoryCache.getOrFetchConditional(
                namespace = "repo_issue_templates",
                cache = memoryCache.repoIssueTemplates,
                key = "xihale/lithub:",
            ) {
                calls.incrementAndGet()
                ConditionalFetchResult(IssueTemplateDiscoveryResult(), cacheable = true)
            }
            assertEquals(2, calls.get())

            // forceRefresh bypasses fresh cache
            memoryCache.getOrFetchConditional(
                namespace = "repo_issue_templates",
                cache = memoryCache.repoIssueTemplates,
                key = "xihale/lithub:",
                forceRefresh = true,
            ) {
                calls.incrementAndGet()
                ConditionalFetchResult(IssueTemplateDiscoveryResult(), cacheable = true)
            }
            assertEquals(3, calls.get())
        }

    @Test
    fun `getOrFetchConditional deduplicates concurrent calls via SingleFlight`() =
        runBlocking {
            val memoryCache = RepositoryMemoryCache(clock = { 1_000L })
            val sharedCalls = AtomicInteger(0)
            val results =
                (1..4)
                    .map {
                        async {
                            memoryCache.getOrFetchConditional(
                                namespace = "repo_pr_templates",
                                cache = memoryCache.repoPullRequestTemplates,
                                key = "xihale/lithub:main",
                            ) {
                                sharedCalls.incrementAndGet()
                                delay(30)
                                ConditionalFetchResult(emptyList(), cacheable = true)
                            }
                        }
                    }.awaitAll()
            assertEquals(1, sharedCalls.get())
            assertTrue(results.all { it.isEmpty() })
        }

    @Test
    fun `invalidateGist clears userGists and removes target gist from gistDetails`() {
        val memoryCache = RepositoryMemoryCache(clock = { 1_000L })
        val gistOne =
            GistSummary(
                id = "gist-1",
                ownerLogin = "octocat",
                description = "First gist",
            )
        val gistTwo =
            GistSummary(
                id = "gist-2",
                ownerLogin = "octocat",
                description = "Second gist",
            )

        memoryCache.userGists.put(
            "octocat",
            PagedResult(items = listOf(gistOne, gistTwo), page = 1, hasNextPage = false),
        )
        memoryCache.gistDetails.put("gist-1", gistOne)
        memoryCache.gistDetails.put("gist-2", gistTwo)

        memoryCache.invalidateGist("gist-1")

        assertNull(memoryCache.userGists.getStale("octocat"))
        assertNull(memoryCache.gistDetails.getStale("gist-1"))
        assertEquals(gistTwo, memoryCache.gistDetails.getFresh("gist-2"))
    }

    @Test
    fun `workflow and environment caches respect TTL, invalidateRepo, trimMemory, and clearAll`() {
        var now = 1_000L
        val memoryCache = RepositoryMemoryCache(clock = { now })
        val workflows = listOf(WorkflowSummary(id = 1L, name = "Deploy", path = ".github/workflows/deploy.yml"))
        val environments = listOf("staging", "production")

        memoryCache.repoWorkflows.put("xihale/lithub", workflows)
        memoryCache.repoWorkflows.put("other/repo", workflows)
        memoryCache.repoEnvironments.put("xihale/lithub", environments)
        memoryCache.repoEnvironments.put("other/repo", environments)

        now += 4 * 60_000L
        assertEquals(workflows, memoryCache.repoWorkflows.getFresh("xihale/lithub"))
        assertEquals(environments, memoryCache.repoEnvironments.getFresh("xihale/lithub"))

        now += 2 * 60_000L
        assertNull(memoryCache.repoWorkflows.getFresh("xihale/lithub"))
        assertNull(memoryCache.repoEnvironments.getFresh("xihale/lithub"))

        memoryCache.repoWorkflows.put("xihale/lithub", workflows)
        memoryCache.repoWorkflows.put("other/repo", workflows)
        memoryCache.repoEnvironments.put("xihale/lithub", environments)
        memoryCache.repoEnvironments.put("other/repo", environments)

        memoryCache.invalidateRepo("Xihale", "LitHub")
        assertNull(memoryCache.repoWorkflows.getStale("xihale/lithub"))
        assertEquals(workflows, memoryCache.repoWorkflows.getFresh("other/repo"))
        assertNull(memoryCache.repoEnvironments.getStale("xihale/lithub"))
        assertEquals(environments, memoryCache.repoEnvironments.getFresh("other/repo"))

        for (i in 1..8) {
            memoryCache.repoWorkflows.put("org/repo$i", workflows)
            memoryCache.repoEnvironments.put("org/repo$i", environments)
        }
        memoryCache.trimMemory(RepositoryMemoryCache.TRIM_MEMORY_MODERATE)
        assertTrue(memoryCache.repoWorkflows.size() <= 2)
        assertTrue(memoryCache.repoEnvironments.size() <= 2)

        memoryCache.clearAll()
        assertEquals(0, memoryCache.repoWorkflows.size())
        assertEquals(0, memoryCache.repoEnvironments.size())
    }

    @Test
    fun `PR metadata caches respect TTL, invalidateWhere, trimMemory, and clearAll`() {
        var now = 1_000L
        val memoryCache = RepositoryMemoryCache(clock = { now })
        val sub = ThreadSubscriptionStatus(state = ThreadSubscriptionState.SUBSCRIBED, viewerCanSubscribe = true)
        val pending = CachedPendingPullRequestReview(PendingPullRequestReview(reviewId = "PRR_1", commentCount = 2))
        val emptyPending = CachedPendingPullRequestReview(null)
        val threadOne = PullRequestReviewThread(threadId = "PRRT_1", isResolved = false, path = "a.kt", line = 1)
        val threadTwo = PullRequestReviewThread(threadId = "PRRT_2", isResolved = false, path = "b.kt", line = 2)

        memoryCache.prThreadSubscriptions.put("octocat/hello#1", sub)
        memoryCache.prPendingReviews.put("octocat/hello#1", pending)
        memoryCache.prPendingReviews.put("octocat/hello#2", emptyPending)
        memoryCache.prReviewThreads.put("octocat/hello#1", listOf(threadOne))
        memoryCache.prReviewThreads.put("octocat/hello#2", listOf(threadTwo))

        assertEquals(sub, memoryCache.prThreadSubscriptions.getFresh("octocat/hello#1"))
        assertEquals(pending, memoryCache.prPendingReviews.getFresh("octocat/hello#1"))
        assertEquals(emptyPending, memoryCache.prPendingReviews.getFresh("octocat/hello#2"))
        assertEquals(listOf(threadOne), memoryCache.prReviewThreads.getFresh("octocat/hello#1"))
        assertEquals(5, memoryCache.totalEntryCount())

        // invalidateWhere evicts only the PR containing the matching threadId
        val removed =
            memoryCache.prReviewThreads.invalidateWhere { _, threads ->
                threads.any { it.threadId == "PRRT_1" }
            }
        assertEquals(listOf("octocat/hello#1"), removed)
        assertNull(memoryCache.prReviewThreads.getStale("octocat/hello#1"))
        assertEquals(listOf(threadTwo), memoryCache.prReviewThreads.getFresh("octocat/hello#2"))

        // Advance past 1-minute TTL for pending reviews & review threads; 2-minute subscription stays fresh
        now += 65_000L
        assertNull(memoryCache.prPendingReviews.getFresh("octocat/hello#1"))
        assertNull(memoryCache.prReviewThreads.getFresh("octocat/hello#2"))
        assertEquals(sub, memoryCache.prThreadSubscriptions.getFresh("octocat/hello#1"))

        // trimMemory(TRIM_MEMORY_COMPLETE) and clearAll clear all three PR partitions
        memoryCache.prPendingReviews.put("octocat/hello#1", pending)
        memoryCache.prReviewThreads.put("octocat/hello#1", listOf(threadOne))
        memoryCache.trimMemory(RepositoryMemoryCache.TRIM_MEMORY_COMPLETE)
        assertEquals(0, memoryCache.totalEntryCount())
        assertNull(memoryCache.prThreadSubscriptions.getStale("octocat/hello#1"))
        assertNull(memoryCache.prPendingReviews.getStale("octocat/hello#1"))
        assertNull(memoryCache.prReviewThreads.getStale("octocat/hello#1"))
    }
}
