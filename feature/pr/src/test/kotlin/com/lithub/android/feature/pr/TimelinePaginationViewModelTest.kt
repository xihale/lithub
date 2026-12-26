package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TimelinePaginationViewModelTest {
    @Test
    fun mergeTimelineEvents_updatesExistingByIdAndAppendsNewInOrder() {
        val existing =
            listOf(
                timelineEvent("1", "commented", body = "old"),
                timelineEvent("2", "labeled"),
            )
        val incoming =
            listOf(
                timelineEvent("1", "commented", body = "updated"),
                timelineEvent("3", "closed"),
            )

        val merged = mergeTimelineEvents(existing, incoming)
        assertEquals(listOf("1", "2", "3"), merged.map { it.id })
        assertEquals("updated", merged[0].body)
    }

    @Test
    fun issueDetailViewModel_loadsSinglePagePaginatesOnDemandRefreshesTailOnMutationsAndResetsOnRefresh() =
        runBlocking {
            val repo = FakeTimelineRepository()
            val auth = FakeAuthRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = IssueDetailViewModel.createForTest(repo, auth, scope)

                // 1. Initial bind fetches only page 1 (not pages 2..5)
                vm.bind("octocat", "hello", 42)
                awaitCondition { !vm.uiState.value.isLoading && !vm.uiState.value.isLoadingTimeline }

                assertEquals(listOf(TimelineRequest(page = 1, forceRefresh = false)), repo.timelineRequests)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)
                assertEquals(5, vm.uiState.value.timelineLastPage)
                assertTrue(vm.uiState.value.timelineHasMore)
                assertEquals(
                    listOf("p1-0", "p1-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )

                // 2. loadNextTimelinePage fetches only page 2 and merges cleanly
                repo.timelineRequests.clear()
                vm.loadNextTimelinePage()
                awaitCondition { !vm.uiState.value.isLoadingMoreTimeline && vm.uiState.value.timelineCurrentPage == 2 }

                assertEquals(listOf(TimelineRequest(page = 2, forceRefresh = false)), repo.timelineRequests)
                assertEquals(
                    listOf("p1-0", "p1-1", "p2-0", "p2-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )
                assertTrue(vm.uiState.value.timelineHasMore)

                // 3. saveTriageSelection (LABELS) issues at most 1 tail refresh (page 5, forceRefresh = true)
                repo.timelineRequests.clear()
                repo.tailExtraEvents = listOf(timelineEvent("tail-label", "labeled"))
                vm.openTriagePicker(TriagePickerKind.LABELS)
                vm.toggleTriageLabel("bug")
                vm.saveTriageSelection()
                awaitCondition {
                    !vm.uiState.value.isSavingTriage &&
                        vm.uiState.value.timelineEvents
                            .any { it.id == "tail-label" }
                }

                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)
                // No duplicate IDs after merging tail page
                assertEquals(
                    vm.uiState.value.timelineEvents
                        .map { it.id }
                        .distinct(),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )
                // Current sequential page stays 2 so pages 3..4 can still be loaded
                assertEquals(2, vm.uiState.value.timelineCurrentPage)
                assertTrue(vm.uiState.value.timelineHasMore)

                // 4. postComment issues 1 tail refresh and merges without duplicates
                repo.timelineRequests.clear()
                repo.tailExtraEvents =
                    listOf(
                        timelineEvent("tail-label", "labeled"),
                        timelineEvent("tail-comment", "commented", body = "New comment"),
                    )
                vm.updateCommentDraft("New comment")
                vm.postComment()
                awaitCondition {
                    !vm.uiState.value.isPostingComment &&
                        vm.uiState.value.timelineEvents
                            .any { it.id == "tail-comment" }
                }

                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)
                assertEquals(
                    1,
                    vm.uiState.value.timelineEvents
                        .count { it.id == "tail-label" },
                )
                assertEquals(
                    1,
                    vm.uiState.value.timelineEvents
                        .count { it.id == "tail-comment" },
                )

                // 5. toggleIssueState, lockIssue, unlockIssue each issue 1 tail refresh
                repo.timelineRequests.clear()
                vm.toggleIssueState("completed")
                awaitCondition { !vm.uiState.value.isUpdatingState && repo.timelineRequests.size == 1 }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                repo.timelineRequests.clear()
                vm.lockIssue("resolved")
                awaitCondition { !vm.uiState.value.isUpdatingLock && repo.timelineRequests.size == 1 }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                repo.timelineRequests.clear()
                vm.unlockIssue()
                awaitCondition { !vm.uiState.value.isUpdatingLock && repo.timelineRequests.size == 1 }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                // 6. Pull-to-refresh resets to page 1 with forceRefresh and replaces stale events
                repo.timelineRequests.clear()
                repo.page1Replacement = listOf(timelineEvent("fresh-p1-0", "commented", body = "Fresh"))
                vm.refresh()
                awaitCondition {
                    !vm.uiState.value.isRefreshing &&
                        !vm.uiState.value.isLoadingTimeline &&
                        vm.uiState.value.timelineEvents
                            .firstOrNull()
                            ?.id == "fresh-p1-0"
                }

                assertEquals(listOf(TimelineRequest(page = 1, forceRefresh = true)), repo.timelineRequests)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)
                assertEquals(5, vm.uiState.value.timelineLastPage)
                assertTrue(vm.uiState.value.timelineHasMore)
                assertEquals(
                    listOf("fresh-p1-0"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun prDetailViewModel_loadsSinglePagePaginatesOnDemandRefreshesTailOnMutationsAndResetsOnRefresh() =
        runBlocking {
            val repo = FakeTimelineRepository()
            val auth = FakeAuthRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = PrDetailViewModel.createForTest(repo, auth, scope)

                // 1. Initial bind fetches only page 1 (not pages 2..5)
                vm.bind("octocat/hello", 99)
                awaitCondition {
                    vm.uiState.value.pr != null &&
                        !vm.uiState.value.isLoadingTimeline &&
                        vm.uiState.value.timelineCurrentPage == 1
                }

                assertEquals(listOf(TimelineRequest(page = 1, forceRefresh = false)), repo.timelineRequests)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)
                assertEquals(5, vm.uiState.value.timelineLastPage)
                assertTrue(vm.uiState.value.timelineHasMore)
                assertEquals(
                    listOf("p1-0", "p1-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )

                // 2. loadNextTimelinePage fetches only page 2
                repo.timelineRequests.clear()
                vm.loadNextTimelinePage()
                awaitCondition { !vm.uiState.value.isLoadingMoreTimeline && vm.uiState.value.timelineCurrentPage == 2 }

                assertEquals(listOf(TimelineRequest(page = 2, forceRefresh = false)), repo.timelineRequests)
                assertEquals(
                    listOf("p1-0", "p1-1", "p2-0", "p2-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )

                // 3. postComment issues 1 tail refresh (page 5, forceRefresh = true)
                repo.timelineRequests.clear()
                repo.tailExtraEvents = listOf(timelineEvent("pr-tail-comment", "commented", body = "Ship it"))
                vm.updateCommentDraft("Ship it")
                vm.submitComment()
                awaitCondition {
                    !vm.uiState.value.isPostingComment &&
                        vm.uiState.value.timelineEvents
                            .any { it.id == "pr-tail-comment" }
                }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                // 4. lockPullRequest and unlockPullRequest each issue 1 tail refresh
                repo.timelineRequests.clear()
                vm.lockPullRequest("resolved")
                awaitCondition { !vm.uiState.value.isUpdatingLock && repo.timelineRequests.size == 1 }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                repo.timelineRequests.clear()
                vm.unlockPullRequest()
                awaitCondition { !vm.uiState.value.isUpdatingLock && repo.timelineRequests.size == 1 }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                // 5. togglePullRequestState (close then reopen) issues 1 tail refresh each
                repo.timelineRequests.clear()
                vm.togglePullRequestState()
                awaitCondition {
                    !vm.uiState.value.isUpdatingState &&
                        vm.uiState.value.effectivePrState == PrState.CLOSED &&
                        repo.timelineRequests.size == 1
                }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                repo.timelineRequests.clear()
                vm.togglePullRequestState()
                awaitCondition {
                    !vm.uiState.value.isUpdatingState &&
                        vm.uiState.value.effectivePrState == PrState.OPEN &&
                        repo.timelineRequests.size == 1
                }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                // 6. openReviewSheet (APPROVE) + submitReview issues 1 tail refresh
                repo.timelineRequests.clear()
                repo.tailExtraEvents =
                    listOf(
                        timelineEvent("pr-tail-comment", "commented", body = "Ship it"),
                        timelineEvent("pr-tail-review", "reviewed", body = "Approved"),
                    )
                vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
                assertTrue(vm.uiState.value.isReviewSheetOpen)
                vm.submitReview()
                awaitCondition {
                    vm.uiState.value.reviewDecision == PrReviewAction.APPROVE &&
                        vm.uiState.value.timelineEvents
                            .any { it.id == "pr-tail-review" }
                }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)
                assertEquals(
                    1,
                    vm.uiState.value.timelineEvents
                        .count { it.id == "pr-tail-comment" },
                )

                // 7. confirmMerge issues 1 tail refresh
                repo.timelineRequests.clear()
                vm.confirmMerge()
                awaitCondition {
                    !vm.uiState.value.isMerging &&
                        vm.uiState.value.effectivePrState == PrState.MERGED &&
                        repo.timelineRequests.size == 1
                }
                assertEquals(listOf(TimelineRequest(page = 5, forceRefresh = true)), repo.timelineRequests)

                // 8. Pull-to-refresh resets to page 1 with forceRefresh and replaces stale events
                repo.timelineRequests.clear()
                repo.page1Replacement = listOf(timelineEvent("pr-fresh-p1-0", "commented", body = "Fresh PR"))
                vm.refresh()
                awaitCondition {
                    !vm.uiState.value.isRefreshing &&
                        !vm.uiState.value.isLoadingTimeline &&
                        vm.uiState.value.timelineEvents
                            .firstOrNull()
                            ?.id == "pr-fresh-p1-0"
                }

                assertEquals(listOf(TimelineRequest(page = 1, forceRefresh = true)), repo.timelineRequests)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)
                assertEquals(5, vm.uiState.value.timelineLastPage)
                assertTrue(vm.uiState.value.timelineHasMore)
                assertEquals(
                    listOf("pr-fresh-p1-0"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun issueDetailViewModel_timelineLoadMoreErrorSetsTypedErrorAndClearsOnRetryAndRefresh() =
        runBlocking {
            val repo = FakeTimelineRepository()
            val auth = FakeAuthRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = IssueDetailViewModel.createForTest(repo, auth, scope)
                vm.bind("octocat", "hello", 42)
                awaitCondition { !vm.uiState.value.isLoading && !vm.uiState.value.isLoadingTimeline }

                // Fail page 2
                repo.failTimelinePage = 2
                repo.timelineFailure = IOException("No network")
                vm.loadNextTimelinePage()
                awaitCondition {
                    !vm.uiState.value.isLoadingMoreTimeline &&
                        vm.uiState.value.timelineLoadMoreError != null
                }

                assertEquals(GitHubError.NetworkError, vm.uiState.value.timelineLoadMoreError)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)
                assertEquals(
                    listOf("p1-0", "p1-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )

                // Explicit retry succeeds and clears error
                repo.failTimelinePage = null
                vm.loadNextTimelinePage()
                awaitCondition { !vm.uiState.value.isLoadingMoreTimeline && vm.uiState.value.timelineCurrentPage == 2 }

                assertNull(vm.uiState.value.timelineLoadMoreError)
                assertEquals(
                    listOf("p1-0", "p1-1", "p2-0", "p2-1"),
                    vm.uiState.value.timelineEvents
                        .map { it.id },
                )

                // Fail page 3 then full refresh clears error
                repo.failTimelinePage = 3
                vm.loadNextTimelinePage()
                awaitCondition {
                    !vm.uiState.value.isLoadingMoreTimeline &&
                        vm.uiState.value.timelineLoadMoreError != null
                }
                assertEquals(GitHubError.NetworkError, vm.uiState.value.timelineLoadMoreError)

                repo.failTimelinePage = null
                vm.refresh()
                awaitCondition {
                    !vm.uiState.value.isRefreshing &&
                        !vm.uiState.value.isLoadingTimeline &&
                        vm.uiState.value.timelineLoadMoreError == null
                }
                assertNull(vm.uiState.value.timelineLoadMoreError)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun prDetailViewModel_timelineLoadMoreErrorSetsTypedErrorAndClearsOnRetryAndRefresh() =
        runBlocking {
            val repo = FakeTimelineRepository()
            val auth = FakeAuthRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = PrDetailViewModel.createForTest(repo, auth, scope)
                vm.bind("octocat/hello", 99)
                awaitCondition { vm.uiState.value.pr != null && !vm.uiState.value.isLoadingTimeline }

                // Fail page 2
                repo.failTimelinePage = 2
                repo.timelineFailure = IOException("Offline")
                vm.loadNextTimelinePage()
                awaitCondition {
                    !vm.uiState.value.isLoadingMoreTimeline &&
                        vm.uiState.value.timelineLoadMoreError != null
                }

                assertEquals(GitHubError.NetworkError, vm.uiState.value.timelineLoadMoreError)
                assertEquals(1, vm.uiState.value.timelineCurrentPage)

                // Retry succeeds and clears pagination error
                repo.failTimelinePage = null
                vm.loadNextTimelinePage()
                awaitCondition { !vm.uiState.value.isLoadingMoreTimeline && vm.uiState.value.timelineCurrentPage == 2 }
                assertNull(vm.uiState.value.timelineLoadMoreError)

                // Fail page 3 then full refresh clears error
                repo.failTimelinePage = 3
                vm.loadNextTimelinePage()
                awaitCondition {
                    !vm.uiState.value.isLoadingMoreTimeline &&
                        vm.uiState.value.timelineLoadMoreError != null
                }
                assertNotNull(vm.uiState.value.timelineLoadMoreError)

                repo.failTimelinePage = null
                vm.refresh()
                awaitCondition {
                    !vm.uiState.value.isRefreshing &&
                        !vm.uiState.value.isLoadingTimeline &&
                        vm.uiState.value.timelineLoadMoreError == null
                }
                assertNull(vm.uiState.value.timelineLoadMoreError)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun prDetailViewModel_failedRefreshPreservesCachedPrAndOptimisticOverridesAndSetsTypedError() =
        runBlocking {
            val repo = FakeTimelineRepository()
            val auth = FakeAuthRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = PrDetailViewModel.createForTest(repo, auth, scope)
                vm.bind("octocat/hello", 99)
                awaitCondition { vm.uiState.value.pr != null && !vm.uiState.value.isLoading }

                // Apply optimistic local overrides (close PR + lock PR)
                vm.togglePullRequestState()
                awaitCondition {
                    !vm.uiState.value.isUpdatingState &&
                        vm.uiState.value.effectivePrState == PrState.CLOSED
                }
                vm.lockPullRequest("resolved")
                awaitCondition {
                    !vm.uiState.value.isUpdatingLock &&
                        vm.uiState.value.pr
                            ?.locked == true
                }

                // Force refresh failure with IOException -> preserves PR + overrides + sets GitHubError.NetworkError
                repo.prDetailFailure = IOException("Network unreachable")
                vm.refresh()
                awaitCondition { !vm.uiState.value.isRefreshing && vm.uiState.value.errorMessage != null }

                assertEquals(GitHubError.NetworkError, vm.uiState.value.errorMessage)
                assertNotNull(vm.uiState.value.pr)
                assertEquals(PrState.CLOSED, vm.uiState.value.effectivePrState)
                assertEquals(
                    true,
                    vm.uiState.value.pr
                        ?.locked,
                )

                // Subsequent successful refresh clears overrides and errorMessage
                repo.prDetailFailure = null
                vm.refresh()
                awaitCondition {
                    !vm.uiState.value.isRefreshing &&
                        vm.uiState.value.errorMessage == null &&
                        vm.uiState.value.effectivePrState == PrState.OPEN
                }

                assertNull(vm.uiState.value.errorMessage)
                assertEquals(PrState.OPEN, vm.uiState.value.effectivePrState)
                assertEquals(
                    false,
                    vm.uiState.value.pr
                        ?.locked,
                )
            } finally {
                scope.cancel()
            }
        }

    private suspend fun awaitCondition(
        timeoutMs: Long = 2_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(10L)
        }
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }
}

private data class TimelineRequest(
    val page: Int,
    val forceRefresh: Boolean,
)

private fun timelineEvent(
    id: String,
    eventType: String,
    body: String = "",
): PrTimelineEvent =
    PrTimelineEvent(
        id = id,
        eventType = eventType,
        actorLogin = "octocat",
        createdAt = "just now",
        body = body,
    )

private class FakeAuthRepository : AuthRepository {
    override val authState: StateFlow<AuthState> =
        MutableStateFlow(
            AuthState.SignedIn(
                user =
                    GitHubUser(
                        login = "octocat",
                        name = "The Octocat",
                        avatarUrl = "",
                    ),
            ),
        )
    override val configuredClientId: Flow<String> = flowOf("")

    override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

    override fun cancelDeviceFlow() {}

    override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

    override suspend fun completePkceCallback(
        code: String,
        state: String,
    ): Result<AuthSession> = Result.failure(UnsupportedOperationException("unused"))

    override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
        Result.failure(UnsupportedOperationException("unused"))

    override suspend fun saveCustomClientId(clientId: String) {}

    override suspend fun signOut() {}
}

private class FakeTimelineRepository : LitHubRepository {
    val timelineRequests = mutableListOf<TimelineRequest>()
    var forceRefreshDepth = 0
    var tailExtraEvents: List<PrTimelineEvent> = emptyList()
    var page1Replacement: List<PrTimelineEvent>? = null
    var failTimelinePage: Int? = null
    var timelineFailure: Throwable = IOException("Network failure")
    var prDetailFailure: Throwable? = null

    private val baseIssue =
        IssueDetail(
            owner = "octocat",
            repo = "hello",
            number = 42,
            title = "Long issue",
            body = "Description",
            state = "OPEN",
            author = "octocat",
            createdAt = "1d ago",
            viewerCanEdit = true,
        )

    private val basePr =
        PullRequestDetail(
            id = "pr-99",
            repoFullName = "octocat/hello",
            number = 99,
            title = "Long PR",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            body = "PR description",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            createdAtRelative = "1d ago",
            viewerCanMerge = true,
            viewerCanClose = true,
            viewerCanReview = true,
        )

    override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
        forceRefreshDepth += 1
        return try {
            block()
        } finally {
            forceRefreshDepth -= 1
        }
    }

    override suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<PagedResult<PrTimelineEvent>> {
        val safePage = page.coerceAtLeast(1)
        timelineRequests += TimelineRequest(page = safePage, forceRefresh = forceRefreshDepth > 0)
        if (failTimelinePage == safePage) {
            return Result.failure(timelineFailure)
        }
        val items =
            when (safePage) {
                1 ->
                    page1Replacement ?: listOf(
                        timelineEvent("p1-0", "commented", body = "Page 1 A"),
                        timelineEvent("p1-1", "labeled"),
                    )
                5 ->
                    listOf(
                        timelineEvent("p5-0", "commented", body = "Page 5 A"),
                    ) + tailExtraEvents
                else ->
                    listOf(
                        timelineEvent("p$safePage-0", "commented", body = "Page $safePage A"),
                        timelineEvent("p$safePage-1", "labeled"),
                    )
            }
        return Result.success(
            PagedResult(
                items = items,
                page = safePage,
                hasNextPage = safePage < 5,
                lastPage = 5,
            ),
        )
    }

    override suspend fun getIssueTimeline(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<List<PrTimelineEvent>> = getIssueTimelinePaged(owner, repo, number, page).map { it.items }

    override suspend fun getPullRequestReviews(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PrReviewSummary>> = Result.success(emptyList())

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> = Result.success(baseIssue)

    override suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail = basePr

    override suspend fun getPullRequestDetailResult(
        repoFullName: String,
        number: Int,
    ): Result<PullRequestDetail> = prDetailFailure?.let { Result.failure(it) } ?: Result.success(basePr)

    override suspend fun setIssueLabels(
        owner: String,
        repo: String,
        number: Int,
        labels: List<String>,
    ): Result<List<RepoLabel>> = Result.success(labels.map { RepoLabel(name = it, colorHex = "ff0000") })

    override suspend fun setIssueAssignees(
        owner: String,
        repo: String,
        number: Int,
        assignees: List<String>,
    ): Result<IssueDetail> = Result.success(baseIssue.copy(assignees = assignees))

    override suspend fun setIssueMilestone(
        owner: String,
        repo: String,
        number: Int,
        milestoneNumber: Int?,
    ): Result<IssueDetail> = Result.success(baseIssue.copy(milestoneNumber = milestoneNumber))

    override suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment> =
        Result.success(
            TimelineComment(
                id = "c-new",
                authorLogin = "octocat",
                body = body,
                createdAtRelative = "now",
                databaseId = 500L,
            ),
        )

    override suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String?,
        body: String?,
        state: String?,
        stateReason: String?,
        assignees: List<String>?,
        milestone: Int?,
    ): Result<IssueDetail> = Result.success(baseIssue.copy(state = state?.uppercase() ?: baseIssue.state))

    override suspend fun lockIssue(
        owner: String,
        repo: String,
        number: Int,
        lockReason: String?,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun unlockIssue(
        owner: String,
        repo: String,
        number: Int,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment> =
        Result.success(
            TimelineComment(
                id = "pr-c-new",
                authorLogin = "octocat",
                body = body,
                createdAtRelative = "now",
                databaseId = 600L,
            ),
        )

    override suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String,
        commitTitle: String?,
        commitMessage: String?,
    ): Result<Unit> = Result.success(Unit)

    override suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<PullRequestDetail> =
        Result.success(
            basePr.copy(state = if (state == "closed") PrState.CLOSED else PrState.OPEN),
        )

    override suspend fun getRepoLabels(
        owner: String,
        repo: String,
    ): Result<List<RepoLabel>> = Result.success(listOf(RepoLabel(name = "bug", colorHex = "d73a4a")))

    override suspend fun getRepoAssignees(
        owner: String,
        repo: String,
    ): Result<List<SimpleUser>> = Result.success(listOf(SimpleUser(login = "octocat", avatarUrl = "")))

    override suspend fun getRepoMilestones(
        owner: String,
        repo: String,
        state: String,
    ): Result<List<RepoMilestone>> = Result.success(emptyList())

    override fun observeAllRepos(): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun observeRepo(
        owner: String,
        name: String,
    ): Flow<RepoSummary?> = flowOf(null)

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = flowOf(emptyList())

    override fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?> = flowOf(null)

    override fun observeNotifications(): Flow<List<NotificationItem>> = flowOf(emptyList())

    override fun observeDiffFiles(
        repoFullName: String,
        prNumber: Int,
    ): Flow<List<DiffFile>> = flowOf(emptyList())

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> = flowOf(emptyList())

    override suspend fun getRepoOverview(
        owner: String,
        name: String,
    ): RepoSummary? = null

    override suspend fun getDiffFiles(
        repoFullName: String,
        number: Int,
    ): List<DiffFile> = emptyList()

    override fun searchRepos(query: String): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun searchRepos(
        query: String,
        sort: String?,
    ): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun searchUsers(
        query: String,
        sort: String?,
    ): Flow<List<UserSummary>> = flowOf(emptyList())

    override fun searchCode(query: String): Flow<List<CodeSearchMatch>> = flowOf(emptyList())

    override suspend fun setThemeMode(mode: ThemeMode) {}

    override fun observeCodeTheme(): Flow<CodeTheme> = flowOf(CodeTheme.VITESSE)

    override suspend fun setCodeTheme(theme: CodeTheme) {}

    override suspend fun toggleStar(
        owner: String,
        name: String,
    ) {}

    override suspend fun toggleNotificationSaved(notificationId: String) {}

    override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> = Result.success(Unit)

    override suspend fun markAllNotificationsRead(): Result<Unit> = Result.success(Unit)

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {}

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ): Result<CreatedIssue> = TODO()

    override suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<List<RepoContentItem>> = TODO()

    override suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<CodeFile> = TODO()

    override suspend fun refreshAll(): Result<Unit> = Result.success(Unit)

    override suspend fun clearLocalData() {}

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> = TODO()

    override suspend fun getUserRepos(
        username: String,
        sort: String,
    ): Result<List<RepoSummary>> = TODO()

    override suspend fun getUserStarredRepos(username: String): Result<List<RepoSummary>> = TODO()

    override suspend fun getAuthenticatedUserStarredRepos(): Result<List<RepoSummary>> = TODO()

    override suspend fun getUserFollowers(username: String): Result<List<UserSummary>> = TODO()

    override suspend fun getUserFollowing(username: String): Result<List<UserSummary>> = TODO()

    override suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean,
    ): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> = TODO()

    override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserGists(username: String): Result<List<GistSummary>> = TODO()

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> = TODO()

    override suspend fun followUser(username: String): Result<Unit> = TODO()

    override suspend fun unfollowUser(username: String): Result<Unit> = TODO()

    override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> = TODO()

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getRepoTags(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getRepoCommits(
        owner: String,
        repo: String,
        branch: String?,
    ): Result<List<CommitSummary>> = TODO()

    override suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail> = TODO()

    override suspend fun getRepoReleases(
        owner: String,
        repo: String,
    ): Result<List<ReleaseItem>> = TODO()

    override suspend fun getRepoWorkflowRuns(
        owner: String,
        repo: String,
    ): Result<List<WorkflowRunItem>> = TODO()

    override suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>> = TODO()

    override suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String> = TODO()

    override suspend fun getRepoContributors(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun getRepoStargazers(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun setRepoWatchState(
        owner: String,
        repo: String,
        state: RepoWatchState,
    ): Result<RepoWatchState> = TODO()

    override suspend fun forkRepository(
        owner: String,
        repo: String,
    ): Result<RepoSummary> = TODO()

    override suspend fun getRepoForksPaged(
        owner: String,
        repo: String,
        sort: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> = TODO()

    override suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
    ): Result<List<IssueSummary>> = TODO()

    override suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>> = TODO()

    override suspend fun requestPullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun removePullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun getPullRequestReviewThreads(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PullRequestReviewThread>> = TODO()

    override suspend fun resolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun unresolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun updateIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun deleteIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<Unit> = TODO()

    override suspend fun getIssueCommentReactions(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<List<CommentReaction>> = TODO()

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<com.lithub.android.core.model.CommentReaction>> = TODO()

    override suspend fun deleteIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        reactionId: Long,
    ): Result<Unit> = TODO()

    override suspend fun toggleIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun deleteIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        reactionId: Long,
    ): Result<Unit> = TODO()

    override suspend fun toggleIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String?,
        head: String,
        base: String,
        draft: Boolean,
    ): Result<PullRequestDetail> = TODO()

    override suspend fun rerunWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun rerunWorkflowFailedJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun getRepoWorkflows(
        owner: String,
        repo: String,
    ): Result<List<WorkflowSummary>> = TODO()

    override suspend fun dispatchWorkflow(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>,
    ): Result<Unit> = TODO()
}
