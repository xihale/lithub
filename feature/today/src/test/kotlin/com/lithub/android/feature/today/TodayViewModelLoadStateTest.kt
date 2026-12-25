package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class TodayViewModelLoadStateTest {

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

    private fun samplePr(number: Int) = PullRequestDetail(
        id = "pr-$number",
        repoFullName = "xihale/lithub",
        number = number,
        title = "PR #$number",
        body = "",
        authorLogin = "alice",
        state = PrState.OPEN,
        sourceBranch = "feat/load-state",
        targetBranch = "main",
        createdAtRelative = "1h ago",
        additions = 10,
        deletions = 2,
        changedFilesCount = 2,
        checks = PrCheckSummary(
            passed = 1,
            total = 1,
            status = CheckStatus.PASSING,
        ),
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

    private fun createHarness(
        initialPrs: List<PullRequestDetail> = emptyList(),
        initialTrackedSnapshot: TrackedItemsCacheSnapshot? = null,
        trackedFetchResult: Result<List<TrackedItemSummary>> = Result.success(emptyList()),
        refreshAllResult: Result<Unit> = Result.success(Unit),
        receivedEventsResult: Result<List<GitHubEventItem>> = Result.success(emptyList()),
    ): TestHarness {
        val repo = FakeTodayRepository(
            initialPrs = initialPrs,
            initialTrackedSnapshot = initialTrackedSnapshot,
            trackedFetchResult = trackedFetchResult,
            refreshAllResult = refreshAllResult,
            receivedEventsResult = receivedEventsResult,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = TodayViewModel(
            repository = repo,
            customScope = scope,
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
            initialTrackedDelayMs = 0L,
            initialFollowingDelayMs = 0L,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        return TestHarness(repo, vm, scope, collector)
    }

    @Test
    fun trackedFailure_withoutCache_setsErrorLoadState_andRetryRecovers() {
        val harness = createHarness(
            trackedFetchResult = Result.failure(SocketTimeoutException("timeout")),
        )
        try {
            val failed = harness.viewModel.uiState.value
            assertEquals(GitHubError.Timeout, failed.trackedError)
            assertEquals(LoadState.Error("Request timed out. Try again.", GitHubError.Timeout), failed.trackedLoadState)
            assertTrue(failed.trackedItems.isEmpty())

            val recoveredItems = listOf(sampleTrackedItem(42))
            harness.repo.trackedFetchResult = Result.success(recoveredItems)
            harness.viewModel.retryTrackedItems()

            val recovered = harness.viewModel.uiState.value
            assertNull(recovered.trackedError)
            assertTrue(recovered.trackedLoadState is LoadState.Content)
            assertEquals(recoveredItems, recovered.trackedItems)
        } finally {
            harness.close()
        }
    }

    @Test
    fun trackedFailure_withCachedItems_setsStaleContentAndPreservesItems() {
        val cached = listOf(sampleTrackedItem(10))
        val harness = createHarness(
            initialTrackedSnapshot = TrackedItemsCacheSnapshot(
                items = cached,
                updatedAtEpochMs = 1L,
                isFresh = false,
            ),
            trackedFetchResult = Result.failure(UnknownHostException("api.github.com")),
        )
        try {
            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.NoInternet, state.trackedError)
            assertTrue(state.trackedLoadState is LoadState.StaleContent)
            val stale = state.trackedLoadState as LoadState.StaleContent
            assertEquals(cached, stale.data)
            assertEquals("No internet connection.", stale.errorMessage)
            assertEquals(GitHubError.NoInternet, stale.error)
            assertEquals(cached, state.trackedItems)
        } finally {
            harness.close()
        }
    }

    @Test
    fun manualRefreshFailure_withCachedPrs_setsStaleFeedAndEmitsNoDuplicateSnackbar() {
        val harness = createHarness(
            initialPrs = listOf(samplePr(412)),
            refreshAllResult = Result.failure(UnknownHostException("api.github.com")),
        )
        try {
            harness.viewModel.refresh()

            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.NoInternet, state.error)
            assertEquals(
                LoadState.StaleContent(
                    data = Unit,
                    errorMessage = "No internet connection.",
                    isRefreshing = false,
                    error = GitHubError.NoInternet,
                ),
                state.feedLoadState,
            )
            assertNull(state.quickFeedbackMessage)
            assertNull(state.quickFeedbackError)
            assertEquals(1, state.activePullRequests.size)
        } finally {
            harness.close()
        }
    }

    @Test
    fun manualRefreshFailure_withoutCachedContent_setsErrorFeedAndEmitsNoDuplicateSnackbar() {
        val harness = createHarness(
            initialPrs = emptyList(),
            refreshAllResult = Result.failure(SocketTimeoutException("timeout")),
        )
        try {
            harness.viewModel.refresh()

            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.Timeout, state.error)
            assertEquals(LoadState.Error("Request timed out. Try again.", GitHubError.Timeout), state.feedLoadState)
            assertNull(state.quickFeedbackMessage)
            assertNull(state.quickFeedbackError)
        } finally {
            harness.close()
        }
    }

    @Test
    fun coldStartFollowingEventsFailure_withoutOtherContent_setsErrorLoadState() {
        val harness = createHarness(
            initialPrs = emptyList(),
            receivedEventsResult = Result.failure(UnknownHostException("api.github.com")),
        )
        try {
            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.NoInternet, state.error)
            assertEquals(
                LoadState.Error("No internet connection.", GitHubError.NoInternet),
                state.feedLoadState,
            )
            assertFalse(state.isLoading)
        } finally {
            harness.close()
        }
    }

    @Test
    fun followingFeedPage1Failure_withCachedEvents_setsErrorNotLoadMoreError_andRefreshRetriesWhenNoNextPage() {
        val cachedEvent = sampleEvent("evt-1")
        val refreshedEvent = sampleEvent("evt-2")
        val requestedPages = mutableListOf<Int>()
        var nextPagedResult: Result<PagedResult<GitHubEventItem>> =
            Result.success(PagedResult(items = listOf(cachedEvent), page = 1, hasNextPage = false))

        val harness = createHarness()
        harness.repo.pagedReceivedEventsHandler = { page ->
            requestedPages += page
            nextPagedResult
        }
        try {
            val vm = harness.viewModel

            // Initial open loads page 1 with hasNextPage = false
            vm.openFollowingFeed()
            val loaded = vm.followingFeedState.value
            assertEquals(listOf("evt-1"), loaded.events.map { it.event.id })
            assertFalse(loaded.hasNextPage)
            assertNull(loaded.error)
            assertNull(loaded.loadMoreError)
            assertEquals(listOf(1), requestedPages)

            // Refresh fails with cached events -> error is set, loadMoreError remains null
            nextPagedResult = Result.failure(UnknownHostException("api.github.com"))
            vm.refreshFollowingFeed()
            val failed = vm.followingFeedState.value
            assertEquals(listOf("evt-1"), failed.events.map { it.event.id })
            assertEquals(GitHubError.NoInternet, failed.error)
            assertNull(failed.loadMoreError)
            assertFalse(failed.hasNextPage)
            assertEquals(listOf(1, 1), requestedPages)

            // Pagination guard: loadMoreFollowingEvents is a no-op when hasNextPage is false
            vm.loadMoreFollowingEvents()
            assertEquals(listOf(1, 1), requestedPages)

            // Refresh (onRefresh) retries page 1 even when hasNextPage is false
            nextPagedResult = Result.success(PagedResult(items = listOf(refreshedEvent), page = 1, hasNextPage = false))
            vm.refreshFollowingFeed()
            val recovered = vm.followingFeedState.value
            assertEquals(listOf("evt-2"), recovered.events.map { it.event.id })
            assertNull(recovered.error)
            assertNull(recovered.loadMoreError)
            assertEquals(listOf(1, 1, 1), requestedPages)
        } finally {
            harness.close()
        }
    }

    private class TestHarness(
        val repo: FakeTodayRepository,
        val viewModel: TodayViewModel,
        val scope: CoroutineScope,
        val collector: Job,
    ) {
        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    private class FakeTodayRepository(
        initialPrs: List<PullRequestDetail>,
        initialTrackedSnapshot: TrackedItemsCacheSnapshot?,
        var trackedFetchResult: Result<List<TrackedItemSummary>>,
        var refreshAllResult: Result<Unit>,
        var receivedEventsResult: Result<List<GitHubEventItem>>,
    ) : LitHubRepository by unimplementedRepo {
        var pagedReceivedEventsHandler: (Int) -> Result<PagedResult<GitHubEventItem>> = { page ->
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }
        private val prsFlow = MutableStateFlow(initialPrs)
        private val allReposFlow = MutableStateFlow<List<RepoSummary>>(emptyList())
        private val activityFlow = MutableStateFlow<List<ActivityEvent>>(emptyList())
        private val followingFlow = MutableStateFlow<List<GitHubEventItem>>(emptyList())
        private val followingPrefsFlow = MutableStateFlow(FollowingFeedPreferences())
        private val trackedFilterFlow = MutableStateFlow(TrackedFilter.ASSIGNED)
        private val trackedKindFlow = MutableStateFlow(TrackedItemKind.ALL)
        private val watchedReposFlow = MutableStateFlow<List<String>>(emptyList())
        private val trackedSnapshotFlow = MutableStateFlow(initialTrackedSnapshot)

        override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = prsFlow
        override fun observePinnedRepoIds(): Flow<List<String>> = flowOf(emptyList())
        override fun observeAllRepos(): Flow<List<RepoSummary>> = allReposFlow
        override fun observeActivityEvents(): Flow<List<ActivityEvent>> = activityFlow
        override fun observeFollowingEvents(): Flow<List<GitHubEventItem>> = followingFlow
        override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> = followingPrefsFlow
        override fun observeTrackedFilter(): Flow<TrackedFilter> = trackedFilterFlow
        override fun observeTrackedKind(): Flow<TrackedItemKind> = trackedKindFlow
        override fun observeTrackedWatchedRepos(): Flow<List<String>> = watchedReposFlow

        override fun observeCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ): Flow<TrackedItemsCacheSnapshot?> = trackedSnapshotFlow

        override suspend fun getCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ): TrackedItemsCacheSnapshot? = trackedSnapshotFlow.value

        override suspend fun fetchTrackedItems(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            perPage: Int,
            persistCache: Boolean,
            watchedReposOverride: List<String>?,
            forceRefresh: Boolean,
        ): Result<List<TrackedItemSummary>> = trackedFetchResult

        override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> =
            receivedEventsResult

        override suspend fun getReceivedEventsPaged(
            username: String?,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<GitHubEventItem>> = pagedReceivedEventsHandler(page)

        override suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAllResult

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
