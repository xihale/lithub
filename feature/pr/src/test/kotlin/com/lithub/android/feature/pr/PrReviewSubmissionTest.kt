package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class PrReviewSubmissionTest {
    private data class RecordedReviewCall(
        val repoFullName: String,
        val prNumber: Int,
        val event: String,
        val body: String,
    )

    private class FakePrRepository(
        private val prDetail: PullRequestDetail,
        private val submitHandler: suspend (RecordedReviewCall) -> Result<Unit> = { Result.success(Unit) },
    ) : LitHubRepository by unimplementedRepository() {
        val submittedReviews = mutableListOf<RecordedReviewCall>()

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = prDetail

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = flowOf(emptyList())

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(emptyList())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(emptyList())

        override suspend fun submitPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            event: String,
            body: String,
        ): Result<Unit> {
            val call = RecordedReviewCall(repoFullName, prNumber, event, body)
            submittedReviews += call
            return submitHandler(call)
        }
    }

    private class FakeAuthRepository : AuthRepository by unimplementedAuthRepository() {
        override val authState: StateFlow<AuthState> = MutableStateFlow(AuthState.SignedOut)
    }

    private fun samplePr(
        viewerCanReview: Boolean = true,
        state: PrState = PrState.OPEN,
    ): PullRequestDetail =
        PullRequestDetail(
            id = "pr-418",
            repoFullName = "acme/lithub",
            number = 418,
            title = "Fix token refresh race condition",
            body = "Description",
            authorLogin = "elena-rostova",
            state = state,
            sourceBranch = "fix/token-refresh",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 48,
            deletions = 19,
            changedFilesCount = 4,
            checks = PrCheckSummary(passed = 2, total = 2, status = CheckStatus.PASSING),
            viewerCanReview = viewerCanReview,
            viewerCanMerge = true,
        )

    @Test
    fun prDetail_openReviewSheet_opensSheetPreselectedWithoutSubmitting() {
        val repo = FakePrRepository(samplePr())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)

            vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.APPROVE, vm.uiState.value.selectedReviewOption)
            assertTrue(repo.submittedReviews.isEmpty())

            vm.dismissReviewSheet()
            assertFalse(vm.uiState.value.isReviewSheetOpen)

            vm.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.REQUEST_CHANGES, vm.uiState.value.selectedReviewOption)
            assertTrue(repo.submittedReviews.isEmpty())
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_permissionChecksBlockOpeningReviewSheet() {
        val nonReviewerRepo = FakePrRepository(samplePr(viewerCanReview = false))
        val closedPrRepo = FakePrRepository(samplePr(viewerCanReview = true, state = PrState.CLOSED))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vmNonReviewer = PrDetailViewModel.createForTest(nonReviewerRepo, FakeAuthRepository(), scope)
        val vmClosed = PrDetailViewModel.createForTest(closedPrRepo, FakeAuthRepository(), scope)
        val c1 = scope.launch { vmNonReviewer.uiState.collect {} }
        val c2 = scope.launch { vmClosed.uiState.collect {} }
        try {
            vmNonReviewer.bind("acme/lithub", 418)
            vmNonReviewer.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            assertFalse(vmNonReviewer.uiState.value.isReviewSheetOpen)

            vmClosed.bind("acme/lithub", 418)
            vmClosed.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            assertFalse(vmClosed.uiState.value.isReviewSheetOpen)
        } finally {
            c1.cancel()
            c2.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_approveWithEmptyComment_postsEmptyBodyWithoutPlaceholder() {
        val repo = FakePrRepository(samplePr())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)
            vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            vm.submitReview()

            assertEquals(1, repo.submittedReviews.size)
            assertEquals("APPROVE", repo.submittedReviews[0].event)
            assertEquals("", repo.submittedReviews[0].body)
            assertFalse(vm.uiState.value.isReviewSheetOpen)
            assertFalse(vm.uiState.value.isSubmittingReview)
            assertEquals(PrReviewAction.APPROVE, vm.uiState.value.reviewDecision)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_commentAndRequestChangesRequireNonBlankSummary() {
        val repo = FakePrRepository(samplePr())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)
            vm.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("   ")
            vm.submitReview()
            assertTrue(repo.submittedReviews.isEmpty())
            assertTrue(vm.uiState.value.isReviewSheetOpen)

            vm.setReviewOption(DiffReviewSubmitOption.COMMENT)
            vm.submitReview()
            assertTrue(repo.submittedReviews.isEmpty())
            assertTrue(vm.uiState.value.isReviewSheetOpen)

            vm.setReviewOption(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("Please guard the retry loop.")
            vm.submitReview()
            assertEquals(1, repo.submittedReviews.size)
            assertEquals("REQUEST_CHANGES", repo.submittedReviews[0].event)
            assertEquals("Please guard the retry loop.", repo.submittedReviews[0].body)
            assertFalse(vm.uiState.value.isReviewSheetOpen)
            assertEquals("", vm.reviewSummaryDraft.value)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_duplicateSubmitAndDismissLockedWhileInFlight_andFailurePreservesDraft() {
        val gate = CompletableDeferred<Result<Unit>>()
        val repo = FakePrRepository(samplePr()) { gate.await() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)
            vm.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("Guard token refresh")

            vm.submitReview()
            assertTrue(vm.uiState.value.isSubmittingReview)

            // Duplicate taps, dismiss, option changes, and text edits are ignored while submitting
            vm.submitReview()
            vm.dismissReviewSheet()
            vm.setReviewOption(DiffReviewSubmitOption.APPROVE)
            vm.updateReviewSummaryDraft("Mutated while locked")

            assertEquals(1, repo.submittedReviews.size)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.REQUEST_CHANGES, vm.uiState.value.selectedReviewOption)
            assertEquals("Guard token refresh", vm.reviewSummaryDraft.value)

            gate.complete(Result.failure(IOException("Network unavailable")))

            assertFalse(vm.uiState.value.isSubmittingReview)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals("Guard token refresh", vm.reviewSummaryDraft.value)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_validatesBlankComment_preventsDuplicates_andPreservesDraftOnFailure() {
        val gate = CompletableDeferred<Result<Unit>>()
        val repo = FakePrRepository(samplePr()) { gate.await() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel.createForTest(repo, scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)
            vm.openReviewSheet()

            // Blank Comment and Request Changes are rejected with zero fallback strings
            vm.setReviewOption(DiffReviewSubmitOption.COMMENT)
            vm.submitReview()
            assertTrue(repo.submittedReviews.isEmpty())

            vm.setReviewOption(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("   ")
            vm.submitReview()
            assertTrue(repo.submittedReviews.isEmpty())

            // Valid Request Changes locks controls and deduplicates taps
            vm.updateReviewSummaryDraft("Fix null check on line 42")
            vm.submitReview()
            assertTrue(vm.uiState.value.isSubmittingReview)

            vm.submitReview()
            vm.dismissReviewSheet()
            vm.setReviewOption(DiffReviewSubmitOption.APPROVE)
            vm.updateReviewSummaryDraft("Ignored edit")

            assertEquals(1, repo.submittedReviews.size)
            assertEquals("REQUEST_CHANGES", repo.submittedReviews[0].event)
            assertEquals("Fix null check on line 42", repo.submittedReviews[0].body)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals("Fix null check on line 42", vm.reviewSummaryDraft.value)

            // Failure unlocks controls, keeps sheet open and preserves draft
            gate.complete(Result.failure(IOException("Timeout")))
            assertFalse(vm.uiState.value.isSubmittingReview)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals("Fix null check on line 42", vm.reviewSummaryDraft.value)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_approveWithEmptyComment_postsEmptyBodyAndClosesSheet() {
        val repo = FakePrRepository(samplePr())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel.createForTest(repo, scope)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", 418)
            vm.openReviewSheet()
            vm.setReviewOption(DiffReviewSubmitOption.APPROVE)
            vm.submitReview()

            assertEquals(1, repo.submittedReviews.size)
            assertEquals("APPROVE", repo.submittedReviews[0].event)
            assertEquals("", repo.submittedReviews[0].body)
            assertFalse(vm.uiState.value.isReviewSheetOpen)
            assertFalse(vm.uiState.value.isSubmittingReview)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }
}

private fun unimplementedRepository(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
    } as LitHubRepository

private fun unimplementedAuthRepository(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to AuthRepository.${method.name}")
    } as AuthRepository
