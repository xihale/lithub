package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PrAndIssueTieredSafetyTest {
    private data class PrUpdateCall(
        val repoFullName: String,
        val prNumber: Int,
        val state: String?,
    )

    private data class IssueUpdateCall(
        val owner: String,
        val repo: String,
        val number: Int,
        val state: String?,
        val stateReason: String?,
    )

    private class FakeSafetyRepository(
        var prDetail: PullRequestDetail = samplePr(),
        var issueDetail: IssueDetail = sampleIssue(),
    ) : LitHubRepository by unimplementedRepo() {
        val updatePrCalls = mutableListOf<PrUpdateCall>()
        val convertToDraftCalls = mutableListOf<String>()
        val markReadyCalls = mutableListOf<String>()
        val prDetailFetches = mutableListOf<Pair<String, Int>>()
        val timelineFetches = mutableListOf<Triple<String, String, Int>>()
        val updateIssueCalls = mutableListOf<IssueUpdateCall>()

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail.copy(repoFullName = repoFullName, number = number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail {
            prDetailFetches += repoFullName to number
            return prDetail.copy(repoFullName = repoFullName, number = number)
        }

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(null)

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> {
            timelineFetches += Triple(owner, repo, number)
            return Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun updatePullRequest(
            repoFullName: String,
            prNumber: Int,
            title: String?,
            body: String?,
            state: String?,
        ): Result<PullRequestDetail> {
            updatePrCalls += PrUpdateCall(repoFullName, prNumber, state)
            if (state != null) {
                prDetail =
                    prDetail.copy(
                        state = if (state == "closed") PrState.CLOSED else PrState.OPEN,
                    )
            }
            return Result.success(prDetail.copy(repoFullName = repoFullName, number = prNumber))
        }

        override suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit> {
            convertToDraftCalls += pullRequestNodeId
            prDetail = prDetail.copy(isDraft = true, state = PrState.DRAFT)
            return Result.success(Unit)
        }

        override suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit> {
            markReadyCalls += pullRequestNodeId
            prDetail = prDetail.copy(isDraft = false, state = PrState.OPEN)
            return Result.success(Unit)
        }

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = Result.success(issueDetail.copy(owner = owner, repo = repo, number = number))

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
        ): Result<IssueDetail> {
            updateIssueCalls += IssueUpdateCall(owner, repo, number, state, stateReason)
            val nextState =
                when (state?.lowercase()) {
                    "closed" -> "CLOSED"
                    "open" -> "OPEN"
                    else -> issueDetail.state
                }
            val updated =
                issueDetail.copy(
                    owner = owner,
                    repo = repo,
                    number = number,
                    state = nextState,
                    stateReason = if (nextState == "CLOSED") stateReason else null,
                )
            issueDetail = updated
            return Result.success(updated)
        }
    }

    private class FakeAuthRepository(
        login: String = "alice",
    ) : AuthRepository by unimplementedAuth() {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    @Test
    fun `openClosePrDialog gates close without API call and dismiss leaves PR open`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.OPEN))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)
            assertFalse(vm.uiState.value.isClosePrDialogOpen)

            vm.openClosePrDialog()
            assertTrue(vm.uiState.value.isClosePrDialogOpen)
            assertTrue(repo.updatePrCalls.isEmpty())

            vm.dismissClosePrDialog()
            assertFalse(vm.uiState.value.isClosePrDialogOpen)
            assertTrue(repo.updatePrCalls.isEmpty())
            assertEquals(PrState.OPEN, vm.uiState.value.effectivePrState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `confirmClosePullRequest closes dialog and closes PR`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.OPEN))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)
            vm.openClosePrDialog()
            assertTrue(vm.uiState.value.isClosePrDialogOpen)

            vm.confirmClosePullRequest()
            assertFalse(vm.uiState.value.isClosePrDialogOpen)
            assertEquals(listOf(PrUpdateCall("acme/lithub", 42, "closed")), repo.updatePrCalls)
            assertEquals(PrState.CLOSED, vm.uiState.value.effectivePrState)
            assertEquals(
                UiText.StringResource(R.string.pr_closed_number, 42),
                vm.uiState.value.snackbarMessage,
            )
            assertNull(
                vm.uiState.value.snackbar
                    ?.undoAction,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `reopen closed PR executes immediately without confirmation dialog`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.CLOSED))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)

            vm.openClosePrDialog()
            assertFalse(vm.uiState.value.isClosePrDialogOpen)

            vm.togglePullRequestState()
            assertEquals(listOf(PrUpdateCall("acme/lithub", 42, "open")), repo.updatePrCalls)
            assertEquals(PrState.OPEN, vm.uiState.value.effectivePrState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `toggleDraftState emits Undo snackbar and Undo reverts state and refreshes timeline`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.OPEN, isDraft = false))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)
            val initialTimelineFetches = repo.timelineFetches.size

            vm.toggleDraftState()
            assertEquals(listOf("PR_node_42"), repo.convertToDraftCalls)
            assertTrue(vm.uiState.value.effectiveIsDraft)
            assertEquals(PrState.DRAFT, vm.uiState.value.effectivePrState)

            val snackbar = vm.uiState.value.snackbar
            assertNotNull(snackbar)
            assertEquals(UiText.StringResource(R.string.pr_action_undo), snackbar?.actionLabel)
            val undoAction = snackbar?.undoAction as? PrSnackbarUndoAction.RevertDraftState
            assertNotNull(undoAction)
            assertFalse(undoAction!!.targetIsDraft)

            val timelineAfterToggle = repo.timelineFetches.size
            assertTrue(timelineAfterToggle > initialTimelineFetches)

            vm.performSnackbarUndo(undoAction)
            assertEquals(listOf("PR_node_42"), repo.markReadyCalls)
            assertFalse(vm.uiState.value.effectiveIsDraft)
            assertEquals(PrState.OPEN, vm.uiState.value.effectivePrState)
            assertNull(
                vm.uiState.value.snackbar
                    ?.undoAction,
            )
            assertTrue(repo.timelineFetches.size > timelineAfterToggle)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `marking draft PR ready emits Undo snackbar that converts back to draft`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.DRAFT, isDraft = true))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)

            vm.toggleDraftState()
            assertEquals(listOf("PR_node_42"), repo.markReadyCalls)
            assertFalse(vm.uiState.value.effectiveIsDraft)
            val undoAction =
                vm.uiState.value.snackbar
                    ?.undoAction as? PrSnackbarUndoAction.RevertDraftState
            assertNotNull(undoAction)
            assertTrue(undoAction!!.targetIsDraft)

            vm.performSnackbarUndo(undoAction)
            assertEquals(listOf("PR_node_42"), repo.convertToDraftCalls)
            assertTrue(vm.uiState.value.effectiveIsDraft)
            assertEquals(PrState.DRAFT, vm.uiState.value.effectivePrState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `stale PR draft Undo is ignored on duplicate tap, after PR close, or after binding another PR`() {
        val repo = FakeSafetyRepository(prDetail = samplePr(state = PrState.OPEN, isDraft = false))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme/lithub", 42)
            vm.toggleDraftState()
            val firstUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as PrSnackbarUndoAction.RevertDraftState

            // Duplicate Undo only executes once
            vm.performSnackbarUndo(firstUndo)
            vm.performSnackbarUndo(firstUndo)
            assertEquals(1, repo.markReadyCalls.size)

            // Undo after PR close is ignored
            vm.toggleDraftState()
            val secondUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as PrSnackbarUndoAction.RevertDraftState
            vm.togglePullRequestState()
            vm.performSnackbarUndo(secondUndo)
            assertEquals(1, repo.markReadyCalls.size)

            // Reopen and toggle draft, then switch PR -> Undo ignored
            vm.togglePullRequestState()
            vm.toggleDraftState()
            val thirdUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as PrSnackbarUndoAction.RevertDraftState
            vm.bind("acme/lithub", 99)
            vm.performSnackbarUndo(thirdUndo)
            assertEquals(1, repo.markReadyCalls.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `closing issue with any close reason emits Undo snackbar and Undo reopens and refreshes timeline`() {
        val reasons = listOf("completed", "not_planned", "duplicate")
        for (reason in reasons) {
            val repo = FakeSafetyRepository(issueDetail = sampleIssue(state = "OPEN"))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
            try {
                vm.bind("acme", "lithub", 7)
                val initialTimelines = repo.timelineFetches.size

                vm.toggleIssueState(reason)
                assertFalse(vm.uiState.value.isOpen)
                val snackbar = vm.uiState.value.snackbar
                assertNotNull("Expected snackbar for reason=$reason", snackbar)
                assertEquals(UiText.StringResource(R.string.pr_action_undo), snackbar?.actionLabel)
                val undoAction = snackbar?.undoAction as? IssueSnackbarUndoAction.ReopenIssue
                assertNotNull("Expected ReopenIssue undo action for reason=$reason", undoAction)
                val timelinesAfterClose = repo.timelineFetches.size
                assertTrue(timelinesAfterClose > initialTimelines)

                vm.performSnackbarUndo(undoAction!!)
                assertTrue(vm.uiState.value.isOpen)
                assertEquals(
                    listOf(
                        IssueUpdateCall("acme", "lithub", 7, "closed", reason),
                        IssueUpdateCall("acme", "lithub", 7, "open", null),
                    ),
                    repo.updateIssueCalls,
                )
                assertNull(
                    vm.uiState.value.snackbar
                        ?.undoAction,
                )
                assertTrue(repo.timelineFetches.size > timelinesAfterClose)
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `reopening closed issue emits plain snackbar without Undo`() {
        val repo = FakeSafetyRepository(issueDetail = sampleIssue(state = "CLOSED"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme", "lithub", 7)
            assertFalse(vm.uiState.value.isOpen)

            vm.toggleIssueState(null)
            assertTrue(vm.uiState.value.isOpen)
            assertEquals(
                UiText.StringResource(R.string.pr_issue_reopened_number, 7),
                vm.uiState.value.snackbarMessage,
            )
            assertNull(
                vm.uiState.value.snackbar
                    ?.actionLabel,
            )
            assertNull(
                vm.uiState.value.snackbar
                    ?.undoAction,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `stale issue Undo is ignored on duplicate tap, after state change, or after binding another issue`() {
        val repo = FakeSafetyRepository(issueDetail = sampleIssue(state = "OPEN"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        try {
            vm.bind("acme", "lithub", 7)
            vm.toggleIssueState("completed")
            val firstUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as IssueSnackbarUndoAction.ReopenIssue

            // Duplicate tap only reopens once
            vm.performSnackbarUndo(firstUndo)
            vm.performSnackbarUndo(firstUndo)
            assertEquals(1, repo.updateIssueCalls.count { it.state == "open" })

            // Close, manually reopen, then tap stale Undo -> no extra reopen
            vm.toggleIssueState("not_planned")
            val secondUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as IssueSnackbarUndoAction.ReopenIssue
            vm.toggleIssueState(null)
            val reopenCountBeforeStale = repo.updateIssueCalls.count { it.state == "open" }
            vm.performSnackbarUndo(secondUndo)
            assertEquals(reopenCountBeforeStale, repo.updateIssueCalls.count { it.state == "open" })

            // Close on #7, switch to #8, tap stale Undo -> ignored
            vm.toggleIssueState("duplicate")
            val thirdUndo =
                vm.uiState.value.snackbar
                    ?.undoAction as IssueSnackbarUndoAction.ReopenIssue
            vm.bind("acme", "lithub", 8)
            vm.performSnackbarUndo(thirdUndo)
            assertEquals(reopenCountBeforeStale, repo.updateIssueCalls.count { it.state == "open" })
        } finally {
            scope.cancel()
        }
    }

    companion object {
        private fun samplePr(
            state: PrState = PrState.OPEN,
            isDraft: Boolean = false,
        ): PullRequestDetail =
            PullRequestDetail(
                id = "pr-42",
                nodeId = "PR_node_42",
                repoFullName = "acme/lithub",
                number = 42,
                title = "Tiered safety",
                body = "PR description",
                authorLogin = "alice",
                state = state,
                isDraft = isDraft,
                sourceBranch = "feat/tiered-safety",
                targetBranch = "main",
                createdAtRelative = "5m ago",
                additions = 10,
                deletions = 2,
                changedFilesCount = 1,
                checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
                viewerCanReview = true,
                viewerCanMerge = true,
                viewerCanClose = true,
            )

        private fun sampleIssue(state: String = "OPEN"): IssueDetail =
            IssueDetail(
                owner = "acme",
                repo = "lithub",
                number = 7,
                title = "Sample issue",
                body = "Issue body",
                state = state,
                author = "alice",
                viewerCanEdit = true,
            )

        private fun unimplementedRepo(): LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected repo call: ${method.name}")
            } as LitHubRepository

        private fun unimplementedAuth(): AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected auth call: ${method.name}")
            } as AuthRepository
    }
}
