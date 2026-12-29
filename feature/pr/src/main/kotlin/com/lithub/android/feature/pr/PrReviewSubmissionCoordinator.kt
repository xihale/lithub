package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.PendingPullRequestReview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class PrReviewSubmissionState(
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
) {
    val isBusy: Boolean
        get() = isSubmittingReview || isDiscardingReview
}

internal data class PrReviewSubmitRequest(
    val repoFullName: String,
    val prNumber: Int,
    val pendingReview: PendingPullRequestReview?,
    val pendingCommentCount: Int,
    val canReview: Boolean = true,
    val isActivePullRequest: () -> Boolean,
)

internal data class PrReviewSubmitCallbacks(
    val onValidationError: (UiText) -> Unit,
    val onSubmitted: (option: DiffReviewSubmitOption, message: UiText) -> Unit,
    val onStalePendingReview: (UiText) -> Unit,
    val onError: (GitHubError) -> Unit,
)

internal data class PrPendingReviewDiscardRequest(
    val repoFullName: String,
    val prNumber: Int,
    val pendingReview: PendingPullRequestReview,
    val isActivePullRequest: () -> Boolean,
)

internal data class PrPendingReviewDiscardCallbacks(
    val onDiscarded: (UiText) -> Unit,
    val onStalePendingReview: (UiText) -> Unit,
    val onError: (GitHubError) -> Unit,
)

internal class PrReviewSubmissionCoordinator(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PrReviewSubmissionState())
    val state: StateFlow<PrReviewSubmissionState> = _state.asStateFlow()

    private val _reviewSummaryDraft = MutableStateFlow("")
    val reviewSummaryDraft: StateFlow<String> = _reviewSummaryDraft.asStateFlow()

    val isBusy: Boolean
        get() = _state.value.isBusy

    val hasDirtySummaryDraft: Boolean
        get() = _reviewSummaryDraft.value.isNotBlank()

    fun reset() {
        _reviewSummaryDraft.value = ""
        _state.value = PrReviewSubmissionState()
    }

    fun prefillSummaryDraftIfBlank(body: String?) {
        if (!body.isNullOrBlank()) {
            _reviewSummaryDraft.update { current ->
                if (current.isBlank()) body else current
            }
        }
    }

    fun openReviewSheet(
        initialOption: DiffReviewSubmitOption? = null,
        canReview: Boolean = true,
    ) {
        if (!canReview) return
        _state.update { current ->
            if (current.isBusy) {
                current
            } else {
                current.copy(
                    isReviewSheetOpen = true,
                    selectedReviewOption = initialOption ?: current.selectedReviewOption,
                )
            }
        }
    }

    fun dismissReviewSheet(
        onDirtyDraft: (() -> Unit)? = null,
        clearDraft: Boolean = false,
        onDismissed: () -> Unit = {},
    ) {
        if (_state.value.isBusy) return
        if (onDirtyDraft != null && hasDirtySummaryDraft) {
            onDirtyDraft()
            return
        }
        if (clearDraft) {
            _reviewSummaryDraft.value = ""
        }
        _state.update { it.copy(isReviewSheetOpen = false) }
        onDismissed()
    }

    fun setReviewOption(option: DiffReviewSubmitOption) {
        _state.update { current ->
            if (current.isBusy) current else current.copy(selectedReviewOption = option)
        }
    }

    fun updateReviewSummaryDraft(text: String) {
        if (!_state.value.isBusy) {
            _reviewSummaryDraft.value = text
        }
    }

    fun submitReview(
        request: PrReviewSubmitRequest,
        callbacks: PrReviewSubmitCallbacks,
    ) {
        if (!request.canReview) return
        val option = _state.value.selectedReviewOption
        val summary = _reviewSummaryDraft.value.trim()
        val effectivePendingCount = if (request.pendingReview != null) request.pendingCommentCount else 0

        if (!canSubmitPrReview(option, summary, effectivePendingCount)) {
            callbacks.onValidationError(
                reviewSummaryValidationMessage(option, summary, effectivePendingCount)
                    ?: DEFAULT_SUMMARY_REQUIRED_MESSAGE,
            )
        } else if (tryAcquireBusyLock { it.copy(isSubmittingReview = true) }) {
            val event = option.toGitHubReviewEvent()
            scope.launch {
                val activePending = request.pendingReview
                val result =
                    if (activePending != null) {
                        repository.submitPendingPullRequestReview(
                            repoFullName = request.repoFullName,
                            prNumber = request.prNumber,
                            pullRequestReviewId = activePending.reviewId,
                            event = event,
                            body = summary,
                        )
                    } else {
                        repository.submitPullRequestReview(
                            repoFullName = request.repoFullName,
                            prNumber = request.prNumber,
                            event = event,
                            body = summary,
                        )
                    }
                result
                    .onSuccess {
                        if (request.isActivePullRequest()) {
                            _reviewSummaryDraft.value = ""
                            _state.update { it.copy(isSubmittingReview = false, isReviewSheetOpen = false) }
                            callbacks.onSubmitted(
                                option,
                                UiText.StringResource(
                                    R.string.pr_review_submitted_with_option,
                                    UiText.StringResource(option.labelRes),
                                ),
                            )
                        }
                    }.onFailure { error ->
                        handleSubmitFailure(request, callbacks, error)
                    }
            }
        }
    }

    fun discardPendingReview(
        request: PrPendingReviewDiscardRequest,
        callbacks: PrPendingReviewDiscardCallbacks,
    ) {
        if (!tryAcquireBusyLock { it.copy(isDiscardingReview = true) }) return
        scope.launch {
            repository
                .deletePendingPullRequestReview(
                    repoFullName = request.repoFullName,
                    prNumber = request.prNumber,
                    pullRequestReviewId = request.pendingReview.reviewId,
                ).onSuccess {
                    if (request.isActivePullRequest()) {
                        _state.update { it.copy(isDiscardingReview = false, isReviewSheetOpen = false) }
                        callbacks.onDiscarded(DISCARDED_MESSAGE)
                    }
                }.onFailure { error ->
                    handleDiscardFailure(request, callbacks, error)
                }
        }
    }

    private fun tryAcquireBusyLock(markBusy: (PrReviewSubmissionState) -> PrReviewSubmissionState): Boolean {
        var acquired = false
        _state.update { current ->
            if (current.isBusy) {
                current
            } else {
                acquired = true
                markBusy(current)
            }
        }
        return acquired
    }

    private suspend fun handleSubmitFailure(
        request: PrReviewSubmitRequest,
        callbacks: PrReviewSubmitCallbacks,
        error: Throwable,
    ) {
        if (!request.isActivePullRequest()) return
        val isStalePending =
            request.pendingReview != null &&
                isPendingReviewGoneOnServer(repository, request.repoFullName, request.prNumber)
        if (!request.isActivePullRequest()) return
        _state.update { it.copy(isSubmittingReview = false) }
        if (isStalePending) {
            callbacks.onStalePendingReview(STALE_SUBMIT_MESSAGE)
        } else {
            callbacks.onError(GitHubErrorFormatter.classify(error))
        }
    }

    private suspend fun handleDiscardFailure(
        request: PrPendingReviewDiscardRequest,
        callbacks: PrPendingReviewDiscardCallbacks,
        error: Throwable,
    ) {
        if (!request.isActivePullRequest()) return
        val isStalePending = isPendingReviewGoneOnServer(repository, request.repoFullName, request.prNumber)
        if (!request.isActivePullRequest()) return
        if (isStalePending) {
            _state.update { it.copy(isDiscardingReview = false, isReviewSheetOpen = false) }
            callbacks.onStalePendingReview(STALE_DISCARD_MESSAGE)
        } else {
            _state.update { it.copy(isDiscardingReview = false) }
            callbacks.onError(GitHubErrorFormatter.classify(error))
        }
    }

    private companion object {
        val DEFAULT_SUMMARY_REQUIRED_MESSAGE: UiText =
            UiText.StringResource(R.string.pr_review_validation_default_required)
        val DISCARDED_MESSAGE: UiText =
            UiText.StringResource(R.string.pr_review_discarded)
        val STALE_SUBMIT_MESSAGE: UiText =
            UiText.StringResource(R.string.pr_review_stale_submit)
        val STALE_DISCARD_MESSAGE: UiText =
            UiText.StringResource(R.string.pr_review_stale_discard)
    }
}

private suspend fun isPendingReviewGoneOnServer(
    repository: LitHubRepository,
    repoFullName: String,
    prNumber: Int,
): Boolean {
    val parts = repoFullName.split("/")
    val isValidRepo = parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()
    if (!isValidRepo) return false
    val refreshed =
        repository.withForceRefreshCompat {
            repository.getPendingPullRequestReview(parts[0], parts[1], prNumber)
        }
    return refreshed.isSuccess && refreshed.getOrNull() == null
}

private fun DiffReviewSubmitOption.toGitHubReviewEvent(): String =
    when (this) {
        DiffReviewSubmitOption.APPROVE -> "APPROVE"
        DiffReviewSubmitOption.COMMENT -> "COMMENT"
        DiffReviewSubmitOption.REQUEST_CHANGES -> "REQUEST_CHANGES"
    }
