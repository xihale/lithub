package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.SimpleUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class ThreadTimelineCoordinatorTest {
    private class FakeTimelineRepo : LitHubRepository by unimplementedRepo {
        val requestedPages = mutableListOf<Pair<Int, Boolean>>()
        var forceRefreshActive = false
        var pageHandler: suspend (Int) -> Result<PagedResult<PrTimelineEvent>> = { page ->
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = page))
        }

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
            val prev = forceRefreshActive
            forceRefreshActive = true
            return try {
                block()
            } finally {
                forceRefreshActive = prev
            }
        }

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> {
            requestedPages += page to forceRefreshActive
            return pageHandler(page)
        }
    }

    @Test
    fun loadPaginateAndRefreshTail_mergesEventsAndSeedsParticipants() {
        val repo = FakeTimelineRepo().apply { pageHandler = buildThreePageHandler() }
        val seeded = mutableListOf<SimpleUser>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator =
            ThreadTimelineCoordinator(
                repository = repo,
                scope = scope,
                onSeedParticipants = { seeded += it },
            )
        try {
            coordinator.loadTimeline("acme", "lithub", 42, isRefresh = false, isActiveThread = { true })
            assertEquals(
                listOf("1", "2"),
                coordinator.state.value.timelineEvents
                    .map { it.id },
            )
            assertEquals(1, coordinator.state.value.timelineCurrentPage)
            assertEquals(3, coordinator.state.value.timelineLastPage)
            assertTrue(coordinator.state.value.timelineHasMore)
            assertEquals(listOf("alice"), seeded.map { it.login })

            coordinator.loadNextTimelinePage("acme", "lithub", 42, isActiveThread = { true })
            assertEquals(
                listOf("1", "2", "3"),
                coordinator.state.value.timelineEvents
                    .map { it.id },
            )
            assertEquals(2, coordinator.state.value.timelineCurrentPage)
            assertEquals(listOf("alice", "bob"), seeded.map { it.login })

            coordinator.refreshTimelineTail("acme", "lithub", 42, isActiveThread = { true })
            assertEquals(
                listOf("1", "2", "3", "4"),
                coordinator.state.value.timelineEvents
                    .map { it.id },
            )
            assertEquals(listOf(1 to false, 2 to false, 3 to true), repo.requestedPages)
            assertEquals(listOf("alice", "bob", "carol"), seeded.map { it.login })
        } finally {
            scope.cancel()
        }
    }

    private fun buildThreePageHandler(): suspend (Int) -> Result<PagedResult<PrTimelineEvent>> =
        { page ->
            when (page) {
                1 ->
                    Result.success(
                        PagedResult(
                            items = listOf(event("1", "commented", "alice"), event("2", "labeled", "bot")),
                            page = 1,
                            hasNextPage = true,
                            lastPage = 3,
                        ),
                    )

                2 ->
                    Result.success(
                        PagedResult(
                            items = listOf(event("3", "commented", "bob")),
                            page = 2,
                            hasNextPage = true,
                            lastPage = 3,
                        ),
                    )

                else ->
                    Result.success(
                        PagedResult(
                            items = listOf(event("4", "commented", "carol")),
                            page = 3,
                            hasNextPage = false,
                            lastPage = 3,
                        ),
                    )
            }
        }

    @Test
    fun retryAndStaleThreadGuard_handlesFailureAndIgnoresStaleResponses() {
        val repo = FakeTimelineRepo()
        val gate = CompletableDeferred<Result<PagedResult<PrTimelineEvent>>>()
        var failFirst = true
        repo.pageHandler = { page ->
            if (failFirst) {
                failFirst = false
                Result.failure(IOException("network down"))
            } else {
                gate.await()
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadTimelineCoordinator(repo, scope)
        var activeThread = 1
        try {
            coordinator.loadTimeline("acme", "lithub", 1, isRefresh = false, isActiveThread = { activeThread == 1 })
            assertNotNull(coordinator.state.value.timelineError)
            assertFalse(coordinator.state.value.isLoadingTimeline)

            coordinator.retryTimeline("acme", "lithub", 1, isActiveThread = { activeThread == 1 })
            assertTrue(coordinator.state.value.isLoadingTimeline)
            assertNull(coordinator.state.value.timelineError)

            // Switch thread before response arrives
            activeThread = 2
            coordinator.reset()
            gate.complete(
                Result.success(
                    PagedResult(
                        items = listOf(event("stale", "commented", "ghost")),
                        page = 1,
                        hasNextPage = false,
                        lastPage = 1,
                    ),
                ),
            )
            assertTrue(
                coordinator.state.value.timelineEvents
                    .isEmpty(),
            )
            assertFalse(coordinator.state.value.isLoadingTimeline)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        private fun event(
            id: String,
            type: String,
            actor: String,
        ): PrTimelineEvent =
            PrTimelineEvent(
                id = id,
                eventType = type,
                actorLogin = actor,
                createdAt = "just now",
            )

        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository
    }
}
