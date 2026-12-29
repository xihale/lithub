package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PagedResult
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
    private fun sampleTrackedItem(number: Int) =
        TrackedItemSummary(
            owner = "xihale",
            repo = "lithub",
            number = number,
            title = "Tracked #$number",
            isPullRequest = true,
            state = "open",
            author = "alice",
            updatedAt = "2026-12-20T00:00:00Z",
        )

    private fun samplePr(number: Int) =
        PullRequestDetail(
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
            checks =
                PrCheckSummary(
                    passed = 1,
                    total = 1,
                    status = CheckStatus.PASSING,
                ),
        )

    private fun sampleEvent(id: String) =
        GitHubEventItem(
            id = id,
            type = "PushEvent",
            actorLogin = "octocat",
            actorAvatarUrl = "https://example.com/octocat.png",
            repoFullName = "xihale/lithub",
            summary = "Pushed commits",
            createdAt = "2026-12-20T00:00:00Z",
        )

    private fun sampleRepo(name: String = "lithub") =
        RepoSummary(
            id = "repo-$name",
            owner = "xihale",
            name = name,
            description = "LitHub repo",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 10,
            forksCount = 2,
            openIssuesCount = 1,
            openPrsCount = 1,
        )

    private fun createHarness(
        initialPrs: List<PullRequestDetail> = emptyList(),
        initialRepos: List<RepoSummary> = emptyList(),
        initialTrackedSnapshot: TrackedItemsCacheSnapshot? = null,
        trackedFetchResult: Result<List<TrackedItemSummary>> = Result.success(emptyList()),
        receivedEventsResult: Result<List<GitHubEventItem>> = Result.success(emptyList()),
        refreshAllResult: Result<Unit> = Result.success(Unit),
    ): TestHarness {
        val repo =
            FakeTodayRepository(
                initialPrs = initialPrs,
                initialRepos = initialRepos,
                initialTrackedSnapshot = initialTrackedSnapshot,
                trackedFetchResult = trackedFetchResult,
                receivedEventsResult = receivedEventsResult,
                refreshAllResult = refreshAllResult,
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            TodayViewModel(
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
        val harness =
            createHarness(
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
        val harness =
            createHarness(
                initialTrackedSnapshot =
                    TrackedItemsCacheSnapshot(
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
        val harness =
            createHarness(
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
        val harness =
            createHarness(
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
        val harness =
            createHarness(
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

    @Test
    fun deferredFollowingEventsFailure_setsFollowingEventsError_andRetryRecovers() {
        val harness =
            createHarness(
                receivedEventsResult = Result.failure(SocketTimeoutException("timeout")),
            )
        try {
            val failed = harness.viewModel.uiState.value
            assertEquals(GitHubError.Timeout, failed.followingEventsError)
            assertTrue(failed.followingEvents.isEmpty())
            assertEquals(0, failed.rawFollowingEventCount)

            val recoveredEvents = listOf(sampleEvent("evt-1"))
            harness.repo.receivedEventsResult = Result.success(recoveredEvents)
            harness.viewModel.retryFollowingEvents()

            val recovered = harness.viewModel.uiState.value
            assertNull(recovered.followingEventsError)
            assertEquals(1, recovered.rawFollowingEventCount)
            assertEquals(1, recovered.followingEvents.size)
            assertEquals(
                "evt-1",
                recovered.followingEvents
                    .first()
                    .event.id,
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun partialRefreshFailure_preservesCachedFollowingEvents_andSetsStaleError() {
        val initialEvents = listOf(sampleEvent("evt-cached"))
        val harness =
            createHarness(
                receivedEventsResult = Result.success(initialEvents),
                refreshAllResult = Result.success(Unit),
            )
        try {
            val loaded = harness.viewModel.uiState.value
            assertNull(loaded.followingEventsError)
            assertEquals(1, loaded.rawFollowingEventCount)

            harness.repo.receivedEventsResult = Result.failure(UnknownHostException("api.github.com"))
            harness.viewModel.refresh()

            val stale = harness.viewModel.uiState.value
            assertNull(stale.error)
            assertEquals(GitHubError.NoInternet, stale.followingEventsError)
            assertEquals(1, stale.rawFollowingEventCount)
            assertEquals(
                "evt-cached",
                stale.followingEvents
                    .first()
                    .event.id,
            )

            val refreshedEvents = listOf(sampleEvent("evt-fresh"))
            harness.repo.receivedEventsResult = Result.success(refreshedEvents)
            harness.viewModel.retryFollowingEvents()

            val recovered = harness.viewModel.uiState.value
            assertNull(recovered.followingEventsError)
            assertEquals(
                "evt-fresh",
                recovered.followingEvents
                    .first()
                    .event.id,
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun newIssueSheetError_setsInlineErrorWithoutDuplicateSnackbar_andClearsOnEditDismissAndRetry() {
        val harness =
            createHarness(
                initialRepos = listOf(sampleRepo("lithub"), sampleRepo("other")),
            )
        harness.repo.createIssueResult = Result.failure(SocketTimeoutException("timeout"))
        try {
            val vm = harness.viewModel
            vm.onNewIssueSelected()
            vm.updateIssueTitle("Fix snackbar layering")
            vm.updateIssueBody("Details")
            vm.submitNewIssue()

            val failedSheet = vm.sheetState.value
            assertTrue(failedSheet.isNewIssueSheetOpen)
            assertFalse(failedSheet.isSubmittingIssue)
            assertEquals(GitHubError.Timeout, failedSheet.issueSubmitError)
            assertNull(vm.uiState.value.quickFeedbackError)

            // Clearing on edit
            vm.updateIssueTitle("Fix snackbar layering v2")
            assertNull(vm.sheetState.value.issueSubmitError)

            // Trigger error again and verify clear on body edit
            vm.submitNewIssue()
            assertEquals(GitHubError.Timeout, vm.sheetState.value.issueSubmitError)
            vm.updateIssueBody("Updated details")
            assertNull(vm.sheetState.value.issueSubmitError)

            // Trigger error again and verify clear on repo selection
            vm.submitNewIssue()
            assertEquals(GitHubError.Timeout, vm.sheetState.value.issueSubmitError)
            vm.selectIssueRepo("xihale/other")
            assertNull(vm.sheetState.value.issueSubmitError)

            // Trigger error again and verify clear on dismiss
            vm.submitNewIssue()
            assertEquals(GitHubError.Timeout, vm.sheetState.value.issueSubmitError)
            vm.dismissNewIssueSheet()
            assertFalse(vm.sheetState.value.isNewIssueSheetOpen)
            assertNull(vm.sheetState.value.issueSubmitError)
            assertEquals("", vm.sheetState.value.issueTitleDraft)
            assertEquals("", vm.sheetState.value.issueBodyDraft)

            // Reopen and retry succeeds
            vm.onNewIssueSelected()
            vm.updateIssueTitle("Fix snackbar layering v2")
            vm.updateIssueBody("Updated details")
            harness.repo.createIssueResult =
                Result.success(
                    CreatedIssue(number = 99, title = "Fix snackbar layering v2"),
                )
            vm.submitNewIssue()
            assertFalse(vm.sheetState.value.isNewIssueSheetOpen)
            assertNull(vm.sheetState.value.issueSubmitError)
            assertEquals("Created issue #99 in xihale/other", vm.uiState.value.quickFeedbackMessage)
        } finally {
            harness.close()
        }
    }

    @Test
    fun createRepoSheetError_setsInlineErrorWithoutDuplicateSnackbar_andClearsOnEditDismissAndRetry() {
        val harness = createHarness()
        harness.repo.createRepositoryResult = Result.failure(UnknownHostException("api.github.com"))
        try {
            val vm = harness.viewModel
            vm.onCreateRepoSelected()
            vm.updateRepoNameDraft("awesome-app")
            vm.submitCreateRepo()

            val failedSheet = vm.sheetState.value
            assertTrue(failedSheet.isCreateRepoSheetOpen)
            assertFalse(failedSheet.isCreatingRepo)
            assertEquals(GitHubError.NoInternet, failedSheet.createRepoError)
            assertNull(vm.uiState.value.quickFeedbackError)

            // Clearing on edits
            vm.updateRepoNameDraft("awesome-app-2")
            assertNull(vm.sheetState.value.createRepoError)

            vm.submitCreateRepo()
            assertEquals(GitHubError.NoInternet, vm.sheetState.value.createRepoError)
            vm.updateRepoDescriptionDraft("desc")
            assertNull(vm.sheetState.value.createRepoError)

            vm.submitCreateRepo()
            assertEquals(GitHubError.NoInternet, vm.sheetState.value.createRepoError)
            vm.updateRepoIsPrivate(true)
            assertNull(vm.sheetState.value.createRepoError)

            vm.submitCreateRepo()
            assertEquals(GitHubError.NoInternet, vm.sheetState.value.createRepoError)
            vm.updateRepoAutoInit(false)
            assertNull(vm.sheetState.value.createRepoError)

            // Clearing on dismiss
            vm.submitCreateRepo()
            assertEquals(GitHubError.NoInternet, vm.sheetState.value.createRepoError)
            vm.dismissCreateRepoSheet()
            assertFalse(vm.sheetState.value.isCreateRepoSheetOpen)
            assertNull(vm.sheetState.value.createRepoError)
            assertEquals("", vm.sheetState.value.repoNameDraft)
            assertEquals("", vm.sheetState.value.repoDescriptionDraft)
            assertFalse(vm.sheetState.value.repoIsPrivate)
            assertTrue(vm.sheetState.value.repoAutoInit)

            // Reopen and retry succeeds
            vm.onCreateRepoSelected()
            vm.updateRepoNameDraft("awesome-app-2")
            harness.repo.createRepositoryResult =
                Result.success(
                    CreatedRepo(name = "awesome-app-2", fullName = "xihale/awesome-app-2", owner = "xihale"),
                )
            var createdOwner: String? = null
            var createdName: String? = null
            vm.submitCreateRepo { owner, name ->
                createdOwner = owner
                createdName = name
            }
            assertFalse(vm.sheetState.value.isCreateRepoSheetOpen)
            assertNull(vm.sheetState.value.createRepoError)
            assertEquals("xihale", createdOwner)
            assertEquals("awesome-app-2", createdName)
            assertEquals("Created repository xihale/awesome-app-2", vm.uiState.value.quickFeedbackMessage)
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
        initialRepos: List<RepoSummary>,
        initialTrackedSnapshot: TrackedItemsCacheSnapshot?,
        var trackedFetchResult: Result<List<TrackedItemSummary>>,
        var receivedEventsResult: Result<List<GitHubEventItem>>,
        var refreshAllResult: Result<Unit>,
    ) : LitHubRepository by unimplementedRepo {
        var createIssueResult: Result<CreatedIssue> = Result.success(CreatedIssue(number = 1, title = "Issue"))
        var createRepositoryResult: Result<CreatedRepo> =
            Result.success(
                CreatedRepo(name = "new-repo", fullName = "xihale/new-repo", owner = "xihale"),
            )
        var pagedReceivedEventsHandler: (Int) -> Result<PagedResult<GitHubEventItem>> = { page ->
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }
        private val prsFlow = MutableStateFlow(initialPrs)
        private val allReposFlow = MutableStateFlow(initialRepos)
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

        override fun observeSavedSearches() = flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())

        override fun observePinnedSavedSearches() = flowOf(emptyList<com.lithub.android.core.model.SavedSearch>())

        override suspend fun refreshPinnedSavedSearchCounts(
            forceRefresh: Boolean,
            ttlMs: Long,
        ) = Result.success(emptyMap<Long, Int>())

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

        override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> = receivedEventsResult

        override suspend fun createIssue(
            owner: String,
            repo: String,
            title: String,
            body: String,
            labels: List<String>,
            assignees: List<String>,
            milestone: Int?,
        ): Result<CreatedIssue> = createIssueResult

        override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> = createRepositoryResult

        override suspend fun getReceivedEventsPaged(
            username: String?,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<GitHubEventItem>> = pagedReceivedEventsHandler(page)

        override suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAllResult

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository
    }
}
