package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelRefreshConcurrencyTest {

    private fun sampleTrackedItem(number: Int) = TrackedItemSummary(
        owner = "xihale",
        repo = "lithub",
        number = number,
        title = "Tracked #$number",
        isPullRequest = true,
        state = "open",
        author = "alice",
        updatedAt = "2026-12-20T00:00:00Z",
    )

    private fun sampleEvent(id: String) = GitHubEventItem(
        id = id,
        type = "PushEvent",
        actorLogin = "octocat",
        actorAvatarUrl = "https://example.com/octocat.png",
        repoFullName = "xihale/lithub",
        summary = "Pushed commits",
        createdAt = "2026-12-20T00:00:00Z",
    )

    @Test
    fun refresh_overlapsRefreshAllTrackedItemsAndReceivedEvents_inVirtualTime() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
        val refreshedTracked = listOf(sampleTrackedItem(77))
        val refreshedEvents = listOf(sampleEvent("evt-1"))
        val repo = DelayedTodayRepository(
            refreshAllHandler = { force ->
                assertTrue(force)
                delay(300L)
                Result.success(Unit)
            },
            trackedFetchHandler = { forceRefresh ->
                if (forceRefresh) {
                    delay(250L)
                    Result.success(refreshedTracked)
                } else {
                    Result.success(emptyList())
                }
            },
            receivedEventsHandler = {
                delay(200L)
                Result.success(refreshedEvents)
            },
        )
        val vm = TodayViewModel(
            repository = repo,
            customScope = vmScope,
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
            initialTrackedDelayMs = 0L,
            initialFollowingDelayMs = 0L,
        )
        val collector = vmScope.launch { vm.uiState.collect {} }
        try {
            advanceUntilIdle()
            val startTime = currentTime

            vm.refresh()
            runCurrent()
            assertTrue("Expected isRefreshing to be true during refresh", vm.uiState.value.isRefreshing)

            // After 200ms, received events should already be visible while refreshAll (300ms) is still in flight.
            advanceTimeBy(200L)
            runCurrent()
            assertEquals(1, vm.uiState.value.followingEvents.size)
            assertTrue("Expected isRefreshing to stay true until refreshAll finishes", vm.uiState.value.isRefreshing)

            // After 250ms total, tracked items should already be updated while refreshAll (300ms) is still in flight.
            advanceTimeBy(50L)
            runCurrent()
            assertEquals(refreshedTracked, vm.uiState.value.trackedItems)
            assertTrue(vm.uiState.value.isRefreshing)

            advanceUntilIdle()
            val elapsed = currentTime - startTime
            assertFalse(vm.uiState.value.isRefreshing)
            assertFalse(vm.uiState.value.isLoading)
            assertNull(vm.uiState.value.error)
            assertEquals(refreshedTracked, vm.uiState.value.trackedItems)
            assertEquals(1, vm.uiState.value.followingEvents.size)
            assertTrue(
                "Expected parallel refresh elapsed ($elapsed ms) to be strictly less than sequential sum (750 ms)",
                elapsed < 750L,
            )
            assertEquals(300L, elapsed)
        } finally {
            collector.cancel()
            vmScope.cancel()
        }
    }

    @Test
    fun refresh_whenRefreshAllFails_preservesErrorAndCompletesSiblingFetches() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
        val refreshedTracked = listOf(sampleTrackedItem(88))
        val refreshedEvents = listOf(sampleEvent("evt-2"))
        val repo = DelayedTodayRepository(
            refreshAllHandler = {
                delay(150L)
                Result.failure(SocketTimeoutException("timeout"))
            },
            trackedFetchHandler = { forceRefresh ->
                if (forceRefresh) {
                    delay(100L)
                    Result.success(refreshedTracked)
                } else {
                    Result.success(emptyList())
                }
            },
            receivedEventsHandler = {
                delay(200L)
                Result.success(refreshedEvents)
            },
        )
        val vm = TodayViewModel(
            repository = repo,
            customScope = vmScope,
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
            initialTrackedDelayMs = 0L,
            initialFollowingDelayMs = 0L,
        )
        val collector = vmScope.launch { vm.uiState.collect {} }
        try {
            advanceUntilIdle()
            val startTime = currentTime

            vm.refresh()
            advanceUntilIdle()

            val elapsed = currentTime - startTime
            val state = vm.uiState.value
            assertFalse(state.isRefreshing)
            assertFalse(state.isLoading)
            assertEquals(GitHubError.Timeout, state.error)
            assertEquals(refreshedTracked, state.trackedItems)
            assertEquals(1, state.followingEvents.size)
            assertEquals(200L, elapsed)
        } finally {
            collector.cancel()
            vmScope.cancel()
        }
    }

    private class DelayedTodayRepository(
        private val refreshAllHandler: suspend (Boolean) -> Result<Unit>,
        private val trackedFetchHandler: suspend (Boolean) -> Result<List<TrackedItemSummary>>,
        private val receivedEventsHandler: suspend () -> Result<List<GitHubEventItem>>,
    ) : LitHubRepository by unimplementedRepo {
        private var initialFollowingReturned = false

        override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = MutableStateFlow(emptyList())
        override fun observePinnedRepos(): Flow<List<RepoSummary>> = MutableStateFlow(emptyList())
        override fun observePinnedRepoIds(): Flow<List<String>> = flowOf(emptyList())
        override fun observeAllRepos(): Flow<List<RepoSummary>> = MutableStateFlow(emptyList())
        override fun observeActivityEvents(): Flow<List<ActivityEvent>> = MutableStateFlow(emptyList())
        override fun observeFollowingEvents(): Flow<List<GitHubEventItem>> = MutableStateFlow(emptyList())
        override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> =
            MutableStateFlow(FollowingFeedPreferences())
        override fun observeTrackedFilter(): Flow<TrackedFilter> = MutableStateFlow(TrackedFilter.ASSIGNED)
        override fun observeTrackedKind(): Flow<TrackedItemKind> = MutableStateFlow(TrackedItemKind.ALL)
        override fun observeTrackedWatchedRepos(): Flow<List<String>> = MutableStateFlow(emptyList())

        override fun observeCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ): Flow<TrackedItemsCacheSnapshot?> = MutableStateFlow(null)

        override suspend fun getCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ): TrackedItemsCacheSnapshot? = null

        override suspend fun fetchTrackedItems(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            perPage: Int,
            persistCache: Boolean,
            watchedReposOverride: List<String>?,
            forceRefresh: Boolean,
        ): Result<List<TrackedItemSummary>> = trackedFetchHandler(forceRefresh)

        override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> {
            if (!initialFollowingReturned) {
                initialFollowingReturned = true
                return Result.success(emptyList())
            }
            return receivedEventsHandler()
        }

        override suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAllHandler(force)

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()
    }

    companion object {
        private val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            error("Unexpected call to LitHubRepository.${method.name}")
        } as LitHubRepository
    }
}
