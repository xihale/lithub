package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.PendingPullRequestReview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class PrReviewSubmissionCoordinatorTest {
    private data class PendingSubmitCall(
        val repoFullName: String,
        val prNumber: Int,
        val reviewId: String,
        val event: String,
        val body: String,
    )

    private data class DirectSubmitCall(
        val repoFullName: String,
        val prNumber: Int,
        val event: String,
        val body: String,
    )

    private class FakeCoordinatorRepository : LitHubRepository by unimplementedCoordinatorRepo {
        val pendingSubmits = mutableListOf<PendingSubmitCall>()
        val directSubmits = mutableListOf<DirectSubmitCall>()
        val deletedReviewIds = mutableListOf<String>()

        var submitPendingGate: CompletableDeferred<Result<Unit>>? = null
        var submitDirectGate: CompletableDeferred<Result<Unit>>? = null
        var deletePendingGate: CompletableDeferred<Result<Unit>>? = null
        var serverPendingResult: Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun submitPendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
            event: String,
            body: String,
        ): Result<Unit> {
            pendingSubmits += PendingSubmitCall(repoFullName, prNumber, pullRequestReviewId, event, body)
            return submitPendingGate?.await() ?: Result.success(Unit)
        }

        override suspend fun submitPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            event: String,
            body: String,
        ): Result<Unit> {
            directSubmits += DirectSubmitCall(repoFullName, prNumber, event, body)
            return submitDirectGate?.await() ?: Result.success(Unit)
        }

        override suspend fun deletePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
        ): Result<Unit> {
            deletedReviewIds += pullRequestReviewId
            return deletePendingGate?.await() ?: Result.success(Unit)
        }

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = serverPendingResult
    }

    @Test
    fun sheetLifecycle_openDismissPrefillAndReset() {
        val repo = FakeCoordinatorRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = PrReviewSubmissionCoordinator(repo, scope)
        try {
            // canReview = false blocks opening
            coordinator.openReviewSheet(initialOption = DiffReviewSubmitOption.REQUEST_CHANGES, canReview = false)
            assertFalse(coordinator.state.value.isReviewSheetOpen)

            // Opens with requested option
            coordinator.openReviewSheet(initialOption = DiffReviewSubmitOption.REQUEST_CHANGES, canReview = true)
            assertTrue(coordinator.state.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.REQUEST_CHANGES, coordinator.state.value.selectedReviewOption)

            // Prefill fills blank draft, does not overwrite user text
            coordinator.prefillSummaryDraftIfBlank("Server draft")
            assertEquals("Server draft", coordinator.reviewSummaryDraft.value)
            coordinator.updateReviewSummaryDraft("User edited")
            coordinator.prefillSummaryDraftIfBlank("Should not overwrite")
            assertEquals("User edited", coordinator.reviewSummaryDraft.value)

            // Dirty draft intercepts dismiss when callback provided
            var dirtyIntercepted = false
            coordinator.dismissReviewSheet(onDirtyDraft = { dirtyIntercepted = true })
            assertTrue(dirtyIntercepted)
            assertTrue(coordinator.state.value.isReviewSheetOpen)

            // Confirmed dismiss clears draft and closes sheet
            var dismissed = false
            coordinator.dismissReviewSheet(clearDraft = true, onDismissed = { dismissed = true })
            assertTrue(dismissed)
            assertFalse(coordinator.state.value.isReviewSheetOpen)
            assertEquals("", coordinator.reviewSummaryDraft.value)

            // reset restores defaults
            coordinator.openReviewSheet(initialOption = DiffReviewSubmitOption.COMMENT)
            coordinator.updateReviewSummaryDraft("In progress")
            coordinator.reset()
            assertFalse(coordinator.state.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.APPROVE, coordinator.state.value.selectedReviewOption)
            assertEquals("", coordinator.reviewSummaryDraft.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun submitReview_validatesInputsAndMapsOptionsToApiEvents() {
        val repo = FakeCoordinatorRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = PrReviewSubmissionCoordinator(repo, scope)
        val validationErrors = mutableListOf<String>()
        val submittedMessages = mutableListOf<Pair<DiffReviewSubmitOption, String>>()
        try {
            coordinator.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 10,
                        pendingReview = null,
                        pendingCommentCount = 0,
                        isActivePullRequest = { true },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = { validationErrors += it },
                        onSubmitted = { opt, msg -> submittedMessages += opt to msg },
                        onStalePendingReview = { error("Unexpected stale callback") },
                        onError = { error("Unexpected error callback") },
                    ),
            )
            assertEquals(1, validationErrors.size)
            assertTrue(repo.directSubmits.isEmpty())

            // Pending comments allow blank summary for REQUEST_CHANGES
            val pending = PendingPullRequestReview(reviewId = "PRR_1", commentCount = 2)
            coordinator.setReviewOption(DiffReviewSubmitOption.REQUEST_CHANGES)
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 10,
                        pendingReview = pending,
                        pendingCommentCount = 2,
                        isActivePullRequest = { true },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = { error("Unexpected validation error") },
                        onSubmitted = { opt, msg -> submittedMessages += opt to msg },
                        onStalePendingReview = { error("Unexpected stale callback") },
                        onError = { error("Unexpected error callback") },
                    ),
            )
            assertEquals(1, repo.pendingSubmits.size)
            assertEquals("REQUEST_CHANGES", repo.pendingSubmits.single().event)
            assertEquals("PRR_1", repo.pendingSubmits.single().reviewId)
            assertEquals(
                DiffReviewSubmitOption.REQUEST_CHANGES to "Review submitted (Request Changes)",
                submittedMessages.single(),
            )
            assertFalse(coordinator.state.value.isReviewSheetOpen)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun atomicLock_blocksConcurrentSubmitAndDiscardMutations() {
        val repo = FakeCoordinatorRepository()
        val submitGate = CompletableDeferred<Result<Unit>>()
        repo.submitPendingGate = submitGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = PrReviewSubmissionCoordinator(repo, scope)
        val pending = PendingPullRequestReview(reviewId = "PRR_lock", commentCount = 1)
        try {
            coordinator.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 12,
                        pendingReview = pending,
                        pendingCommentCount = 1,
                        isActivePullRequest = { true },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = {},
                        onSubmitted = { _, _ -> },
                        onStalePendingReview = {},
                        onError = {},
                    ),
            )
            assertTrue(coordinator.state.value.isSubmittingReview)
            assertTrue(coordinator.isBusy)

            // Concurrent submit, discard, and sheet edits are ignored
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 12,
                        pendingReview = pending,
                        pendingCommentCount = 1,
                        isActivePullRequest = { true },
                    ),
                callbacks = PrReviewSubmitCallbacks({}, { _, _ -> }, {}, {}),
            )
            coordinator.discardPendingReview(
                request =
                    PrPendingReviewDiscardRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 12,
                        pendingReview = pending,
                        isActivePullRequest = { true },
                    ),
                callbacks = PrPendingReviewDiscardCallbacks({}, {}, {}),
            )
            coordinator.setReviewOption(DiffReviewSubmitOption.COMMENT)
            coordinator.updateReviewSummaryDraft("Blocked")

            assertEquals(1, repo.pendingSubmits.size)
            assertTrue(repo.deletedReviewIds.isEmpty())
            assertEquals(DiffReviewSubmitOption.APPROVE, coordinator.state.value.selectedReviewOption)
            assertEquals("", coordinator.reviewSummaryDraft.value)

            submitGate.complete(Result.success(Unit))
            assertFalse(coordinator.isBusy)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun stalePullRequestKey_ignoresLateSubmitAndDiscardCallbacks() {
        val repo = FakeCoordinatorRepository()
        val submitGate = CompletableDeferred<Result<Unit>>()
        val discardGate = CompletableDeferred<Result<Unit>>()
        repo.submitDirectGate = submitGate
        repo.deletePendingGate = discardGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = PrReviewSubmissionCoordinator(repo, scope)
        var activePr = 1
        var callbackCount = 0
        try {
            coordinator.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 1,
                        pendingReview = null,
                        pendingCommentCount = 0,
                        isActivePullRequest = { activePr == 1 },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = { callbackCount++ },
                        onSubmitted = { _, _ -> callbackCount++ },
                        onStalePendingReview = { callbackCount++ },
                        onError = { callbackCount++ },
                    ),
            )
            // Switch PR and reset coordinator for new PR
            activePr = 2
            coordinator.reset()
            coordinator.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            coordinator.updateReviewSummaryDraft("PR 2 draft")

            // Late success for PR 1 must not clobber PR 2 state or fire callbacks
            submitGate.complete(Result.success(Unit))
            assertEquals(0, callbackCount)
            assertTrue(coordinator.state.value.isReviewSheetOpen)
            assertEquals("PR 2 draft", coordinator.reviewSummaryDraft.value)

            // Now test discard stale PR guard on failure
            val pending = PendingPullRequestReview(reviewId = "PRR_2", commentCount = 1)
            coordinator.discardPendingReview(
                request =
                    PrPendingReviewDiscardRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 2,
                        pendingReview = pending,
                        isActivePullRequest = { activePr == 2 },
                    ),
                callbacks =
                    PrPendingReviewDiscardCallbacks(
                        onDiscarded = { callbackCount++ },
                        onStalePendingReview = { callbackCount++ },
                        onError = { callbackCount++ },
                    ),
            )
            activePr = 3
            coordinator.reset()
            coordinator.openReviewSheet(DiffReviewSubmitOption.APPROVE)

            discardGate.complete(Result.failure(IOException("Network error")))
            assertEquals(0, callbackCount)
            assertTrue(coordinator.state.value.isReviewSheetOpen)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun stalePendingRecovery_preservesDraftOnSubmitFailureAndClosesSheetOnDiscardFailure() {
        val repo = FakeCoordinatorRepository()
        val submitGate = CompletableDeferred<Result<Unit>>()
        val discardGate = CompletableDeferred<Result<Unit>>()
        repo.submitPendingGate = submitGate
        repo.deletePendingGate = discardGate
        repo.serverPendingResult = Result.success(null)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = PrReviewSubmissionCoordinator(repo, scope)
        val pending = PendingPullRequestReview(reviewId = "PRR_gone", commentCount = 1)
        val staleMessages = mutableListOf<String>()
        val errors = mutableListOf<GitHubError>()
        try {
            coordinator.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            coordinator.updateReviewSummaryDraft("Keep this summary")
            coordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 99,
                        pendingReview = pending,
                        pendingCommentCount = 1,
                        isActivePullRequest = { true },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = {},
                        onSubmitted = { _, _ -> },
                        onStalePendingReview = { staleMessages += it },
                        onError = { errors += it },
                    ),
            )
            submitGate.complete(Result.failure(IllegalStateException("Node not found")))

            assertEquals(1, staleMessages.size)
            assertTrue(errors.isEmpty())
            assertFalse(coordinator.state.value.isSubmittingReview)
            assertTrue(coordinator.state.value.isReviewSheetOpen)
            assertEquals("Keep this summary", coordinator.reviewSummaryDraft.value)

            coordinator.discardPendingReview(
                request =
                    PrPendingReviewDiscardRequest(
                        repoFullName = "acme/lithub",
                        prNumber = 99,
                        pendingReview = pending,
                        isActivePullRequest = { true },
                    ),
                callbacks =
                    PrPendingReviewDiscardCallbacks(
                        onDiscarded = {},
                        onStalePendingReview = { staleMessages += it },
                        onError = { errors += it },
                    ),
            )
            discardGate.complete(Result.failure(IllegalStateException("Already deleted")))

            assertEquals(2, staleMessages.size)
            assertTrue(errors.isEmpty())
            assertFalse(coordinator.state.value.isDiscardingReview)
            assertFalse(coordinator.state.value.isReviewSheetOpen)
        } finally {
            scope.cancel()
        }
    }

    companion object {
        private val unimplementedCoordinatorRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository
    }
}
