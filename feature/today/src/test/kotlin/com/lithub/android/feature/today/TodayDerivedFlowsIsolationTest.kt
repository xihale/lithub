package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.FollowingFeedProcessor
import com.lithub.android.core.model.GitHubEventItem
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
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class TodayDerivedFlowsIsolationTest {
    private fun samplePr(
        number: Int,
        state: PrState = PrState.OPEN,
    ) = PullRequestDetail(
        id = "pr-$number",
        repoFullName = "xihale/lithub",
        number = number,
        title = "PR #$number",
        body = "",
        authorLogin = "alice",
        state = state,
        sourceBranch = "feat/pr-$number",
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

    private fun sampleRepo(
        id: String,
        name: String,
    ) = RepoSummary(
        id = id,
        owner = "xihale",
        name = name,
        description = "desc",
        primaryLanguage = "Kotlin",
        languageColorHex = 0xFFA97BFFL,
        starsCount = 100,
        forksCount = 10,
        openIssuesCount = 1,
        openPrsCount = 1,
        isPinned = false,
        readmePreview = "",
    )

    private fun sampleActivity(id: String) =
        ActivityEvent(
            id = id,
            actorLogin = "alice",
            actionSummary = "pushed to main",
            targetRef = "main",
            repoFullName = "xihale/lithub",
            timestampRelative = "5m ago",
        )

    private fun sampleFollowingEvent(index: Int) =
        GitHubEventItem(
            id = (10_000L + index).toString(),
            type = "IssueCommentEvent",
            actorLogin = "actor$index",
            repoFullName = "xihale/lithub",
            summary = "commented on #$index in xihale/lithub",
            createdAt = "2026-12-20T12:%02d:%02dZ".format(index / 60, index % 60),
        )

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

    @Test
    fun unrelatedTodayActions_preserveImmutableListReferences_andSkipFollowingFeedProcessing() {
        val processCalls = AtomicInteger(0)
        val initialEvents = (1..100).map(::sampleFollowingEvent)
        val initialPrs = (1..6).map { samplePr(it) } + samplePr(99, PrState.MERGED)
        val initialRepos = (1..6).map { sampleRepo("$it", "repo-$it") }
        val initialActivity = listOf(sampleActivity("act-1"), sampleActivity("act-2"))
        val initialTracked = listOf(sampleTrackedItem(1), sampleTrackedItem(2))

        val repo =
            FakeIsolationRepository(
                initialPrs = initialPrs,
                initialRepos = initialRepos,
                initialPinnedIds = listOf("2", "1"),
                initialActivity = initialActivity,
                initialFollowing = initialEvents,
                initialTracked = initialTracked,
                initialWatchedRepos = listOf("xihale/lithub"),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            TodayViewModel(
                repository = repo,
                customScope = scope,
                ioDispatcher = Dispatchers.Unconfined,
                computeDispatcher = Dispatchers.Unconfined,
                initialTrackedDelayMs = 0L,
                initialFollowingDelayMs = 0L,
                followingFeedProcessor = { events, prefs ->
                    processCalls.incrementAndGet()
                    FollowingFeedProcessor.process(events, prefs)
                },
            )
        val collector: Job = scope.launch { viewModel.uiState.collect {} }

        try {
            val baseline = viewModel.uiState.value
            assertEquals(6, baseline.activePullRequests.size)
            assertEquals(4, baseline.visiblePullRequests.size)
            assertEquals(15, baseline.followingEvents.size)
            assertEquals(100, baseline.rawFollowingEventCount)
            assertEquals(2, baseline.displayRepos.size)
            assertEquals(2, baseline.recentActivity.size)
            assertTrue(processCalls.get() > 0)

            val callsAfterInit = processCalls.get()

            // 1. Toggle showAllPrs: only visiblePullRequests and showAllPrs should change
            viewModel.toggleShowAllPrs()
            val afterExpandPrs = viewModel.uiState.value
            assertTrue(afterExpandPrs.showAllPrs)
            assertEquals(6, afterExpandPrs.visiblePullRequests.size)
            assertEquals(callsAfterInit, processCalls.get())
            assertSame(baseline.activePullRequests, afterExpandPrs.activePullRequests)
            assertSame(baseline.followingEvents, afterExpandPrs.followingEvents)
            assertSame(baseline.pinnedRepos, afterExpandPrs.pinnedRepos)
            assertSame(baseline.displayRepos, afterExpandPrs.displayRepos)
            assertSame(baseline.allRepos, afterExpandPrs.allRepos)
            assertSame(baseline.recentActivity, afterExpandPrs.recentActivity)
            assertSame(baseline.trackedItems, afterExpandPrs.trackedItems)
            assertSame(baseline.trackedWatchedRepos, afterExpandPrs.trackedWatchedRepos)
            assertSame(baseline.maintainedRepos, afterExpandPrs.maintainedRepos)

            // 2. Update and clear quickFeedbackMessage: all list references must remain identical
            viewModel.addCustomWatchedRepo("not a valid repo")
            val afterFeedback = viewModel.uiState.value
            assertEquals("Enter owner/repo or a GitHub repository URL", afterFeedback.quickFeedbackMessage)
            assertEquals(callsAfterInit, processCalls.get())
            assertSame(afterExpandPrs.activePullRequests, afterFeedback.activePullRequests)
            assertSame(afterExpandPrs.visiblePullRequests, afterFeedback.visiblePullRequests)
            assertSame(afterExpandPrs.followingEvents, afterFeedback.followingEvents)
            assertSame(afterExpandPrs.displayRepos, afterFeedback.displayRepos)
            assertSame(afterExpandPrs.recentActivity, afterFeedback.recentActivity)
            assertSame(afterExpandPrs.trackedItems, afterFeedback.trackedItems)

            viewModel.clearQuickFeedback()
            val afterClearFeedback = viewModel.uiState.value
            assertNull(afterClearFeedback.quickFeedbackMessage)
            assertEquals(callsAfterInit, processCalls.get())
            assertSame(afterExpandPrs.activePullRequests, afterClearFeedback.activePullRequests)
            assertSame(afterExpandPrs.visiblePullRequests, afterClearFeedback.visiblePullRequests)
            assertSame(afterExpandPrs.followingEvents, afterClearFeedback.followingEvents)
            assertSame(afterExpandPrs.displayRepos, afterClearFeedback.displayRepos)
            assertSame(afterExpandPrs.recentActivity, afterClearFeedback.recentActivity)
            assertSame(afterExpandPrs.trackedItems, afterClearFeedback.trackedItems)

            // 3. Switch tracked filter: followingEvents, repos, activity, and PRs stay identical
            viewModel.selectTrackedFilter(TrackedFilter.REVIEW_REQUESTED)
            val afterFilterChange = viewModel.uiState.value
            assertEquals(TrackedFilter.REVIEW_REQUESTED, afterFilterChange.trackedFilter)
            assertEquals(callsAfterInit, processCalls.get())
            assertSame(afterExpandPrs.activePullRequests, afterFilterChange.activePullRequests)
            assertSame(afterExpandPrs.visiblePullRequests, afterFilterChange.visiblePullRequests)
            assertSame(afterExpandPrs.followingEvents, afterFilterChange.followingEvents)
            assertSame(afterExpandPrs.pinnedRepos, afterFilterChange.pinnedRepos)
            assertSame(afterExpandPrs.displayRepos, afterFilterChange.displayRepos)
            assertSame(afterExpandPrs.allRepos, afterFilterChange.allRepos)
            assertSame(afterExpandPrs.recentActivity, afterFilterChange.recentActivity)

            // 4. Switch tracked item kind: followingEvents, repos, activity, and PRs stay identical
            viewModel.selectTrackedKind(TrackedItemKind.PR)
            val afterKindChange = viewModel.uiState.value
            assertEquals(TrackedItemKind.PR, afterKindChange.trackedKind)
            assertEquals(callsAfterInit, processCalls.get())
            assertSame(afterExpandPrs.activePullRequests, afterKindChange.activePullRequests)
            assertSame(afterExpandPrs.visiblePullRequests, afterKindChange.visiblePullRequests)
            assertSame(afterExpandPrs.followingEvents, afterKindChange.followingEvents)
            assertSame(afterExpandPrs.pinnedRepos, afterKindChange.pinnedRepos)
            assertSame(afterExpandPrs.displayRepos, afterKindChange.displayRepos)
            assertSame(afterExpandPrs.allRepos, afterKindChange.allRepos)
            assertSame(afterExpandPrs.recentActivity, afterKindChange.recentActivity)

            // 5. Updating following feed preferences SHOULD re-run feed processing
            repo.followingPrefsFlow.value = FollowingFeedPreferences(mutedActors = setOf("actor100"))
            val afterPrefsChange = viewModel.uiState.value
            assertEquals(callsAfterInit + 1, processCalls.get())
            assertNotSame(afterKindChange.followingEvents, afterPrefsChange.followingEvents)
            assertSame(afterKindChange.displayRepos, afterPrefsChange.displayRepos)
            assertSame(afterKindChange.recentActivity, afterPrefsChange.recentActivity)
            assertSame(afterKindChange.activePullRequests, afterPrefsChange.activePullRequests)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    private class FakeIsolationRepository(
        initialPrs: List<PullRequestDetail>,
        initialRepos: List<RepoSummary>,
        initialPinnedIds: List<String>,
        initialActivity: List<ActivityEvent>,
        initialFollowing: List<GitHubEventItem>,
        initialTracked: List<TrackedItemSummary>,
        initialWatchedRepos: List<String>,
    ) : LitHubRepository by unimplementedRepo {
        val prsFlow = MutableStateFlow(initialPrs)
        val allReposFlow = MutableStateFlow(initialRepos)
        val pinnedIdsFlow = MutableStateFlow(initialPinnedIds)
        val activityFlow = MutableStateFlow(initialActivity)
        val followingFlow = MutableStateFlow(initialFollowing)
        val followingPrefsFlow = MutableStateFlow(FollowingFeedPreferences())
        val trackedFilterFlow = MutableStateFlow(TrackedFilter.ASSIGNED)
        val trackedKindFlow = MutableStateFlow(TrackedItemKind.ALL)
        val watchedReposFlow = MutableStateFlow(initialWatchedRepos)
        val trackedSnapshotFlow =
            MutableStateFlow<TrackedItemsCacheSnapshot?>(
                TrackedItemsCacheSnapshot(
                    items = initialTracked,
                    updatedAtEpochMs = 1L,
                    isFresh = true,
                ),
            )

        override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = prsFlow

        override fun observeAllRepos(): Flow<List<RepoSummary>> = allReposFlow

        override fun observePinnedRepoIds(): Flow<List<String>> = pinnedIdsFlow

        override fun observeActivityEvents(): Flow<List<ActivityEvent>> = activityFlow

        override fun observeSavedSearches() = MutableStateFlow(emptyList<com.lithub.android.core.model.SavedSearch>())

        override fun observePinnedSavedSearches() =
            MutableStateFlow(emptyList<com.lithub.android.core.model.SavedSearch>())

        override suspend fun refreshPinnedSavedSearchCounts(
            forceRefresh: Boolean,
            ttlMs: Long,
        ) = Result.success(emptyMap<Long, Int>())

        override fun observeFollowingEvents(): Flow<List<GitHubEventItem>> = followingFlow

        override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> = followingPrefsFlow

        override fun observeTrackedFilter(): Flow<TrackedFilter> = trackedFilterFlow

        override fun observeTrackedKind(): Flow<TrackedItemKind> = trackedKindFlow

        override fun observeTrackedWatchedRepos(): Flow<List<String>> = watchedReposFlow

        override suspend fun setTrackedFilter(filter: TrackedFilter) {
            trackedFilterFlow.value = filter
        }

        override suspend fun setTrackedKind(kind: TrackedItemKind) {
            trackedKindFlow.value = kind
        }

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
        ): Result<List<TrackedItemSummary>> = Result.success(trackedSnapshotFlow.value?.items.orEmpty())

        override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> =
            Result.success(followingFlow.value)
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
