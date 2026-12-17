package com.lithub.android.feature.pr

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PrReviewAction(val label: String) {
    APPROVE("Approve"),
    REQUEST_CHANGES("Request Changes"),
    SQUASH_AND_MERGE("Squash & Merge"),
}

@Immutable
data class PrCheckRunItem(
    val id: String,
    val name: String,
    val status: CheckStatus,
    val duration: String,
)

@Immutable
data class PrDetailUiState(
    val pr: PullRequestDetail? = null,
    val effectivePrState: PrState = PrState.OPEN,
    val reviewDecision: PrReviewAction? = null,
    val checksExpanded: Boolean = false,
    val checkRuns: List<PrCheckRunItem> = emptyList(),
    val descriptionReactions: Map<String, Int> = emptyMap(),
    val reactionOverrides: Map<String, Map<String, Int>> = emptyMap(),
    val userReactedKeys: Set<String> = emptySet(),
    val isCommentSheetOpen: Boolean = false,
    val commentDraft: String = "",
    val replyToAuthor: String? = null,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
) {
    fun reactionsFor(targetId: String, base: Map<String, Int>): Map<String, Int> =
        reactionOverrides[targetId] ?: base

    fun isReactedByUser(targetId: String, emoji: String): Boolean =
        "$targetId::$emoji" in userReactedKeys
}

private data class PrKey(val repoFullName: String, val prNumber: Int)

private data class PrLocalOverrides(
    val stateOverride: PrState? = null,
    val reviewDecision: PrReviewAction? = null,
    val checksExpanded: Boolean = false,
    val descriptionReactions: Map<String, Int> = emptyMap(),
    val reactionOverrides: Map<String, Map<String, Int>> = emptyMap(),
    val userReactedKeys: Set<String> = emptySet(),
    val isCommentSheetOpen: Boolean = false,
    val commentDraft: String = "",
    val replyToAuthor: String? = null,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PrDetailViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val prKey = MutableStateFlow<PrKey?>(null)
    private val localState = MutableStateFlow(PrLocalOverrides())

    private val observedPr = prKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observePullRequest(key.repoFullName, key.prNumber)
        }

    val uiState: StateFlow<PrDetailUiState> = combine(
        observedPr,
        localState,
    ) { pr, local ->
        val effectiveState = local.stateOverride ?: pr?.state ?: PrState.OPEN
        PrDetailUiState(
            pr = pr,
            effectivePrState = effectiveState,
            reviewDecision = local.reviewDecision,
            checksExpanded = local.checksExpanded,
            checkRuns = pr?.checks?.toCheckRuns().orEmpty(),
            descriptionReactions = local.descriptionReactions,
            reactionOverrides = local.reactionOverrides,
            userReactedKeys = local.userReactedKeys,
            isCommentSheetOpen = local.isCommentSheetOpen,
            commentDraft = local.commentDraft,
            replyToAuthor = local.replyToAuthor,
            snackbarMessage = local.snackbarMessage,
            isLoading = local.isLoading && pr == null,
            isRefreshing = local.isRefreshing,
            errorMessage = local.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrDetailUiState(),
    )

    fun bind(repoFullName: String, prNumber: Int) {
        val next = PrKey(repoFullName, prNumber)
        if (prKey.value != next) {
            prKey.value = next
            localState.update { it.copy(isLoading = true, errorMessage = null) }
            viewModelScope.launch {
                val loaded = repository.getPullRequestDetail(repoFullName, prNumber)
                localState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (loaded == null) "Could not load PR #$prNumber" else null,
                    )
                }
            }
        }
    }

    fun refresh() {
        val key = prKey.value ?: return
        if (localState.value.isRefreshing) return
        viewModelScope.launch {
            localState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val loaded = repository.getPullRequestDetail(key.repoFullName, key.prNumber)
            localState.update {
                it.copy(
                    isRefreshing = false,
                    isLoading = false,
                    errorMessage = if (loaded == null) "Unable to refresh PR #${key.prNumber}" else null,
                )
            }
        }
    }

    fun toggleChecksExpanded() {
        localState.update { it.copy(checksExpanded = !it.checksExpanded) }
    }

    fun toggleReaction(targetId: String, emoji: String, baseReactions: Map<String, Int>) {
        localState.update { state ->
            val key = "$targetId::$emoji"
            val alreadyReacted = key in state.userReactedKeys
            val nextKeys = if (alreadyReacted) {
                state.userReactedKeys - key
            } else {
                state.userReactedKeys + key
            }

            if (targetId == DESCRIPTION_REACTION_ID) {
                val current = state.descriptionReactions.toMutableMap()
                val nextCount = (current[emoji] ?: 0) + if (alreadyReacted) -1 else 1
                if (nextCount <= 0) current.remove(emoji) else current[emoji] = nextCount
                state.copy(
                    descriptionReactions = current,
                    userReactedKeys = nextKeys,
                )
            } else {
                val current = (state.reactionOverrides[targetId] ?: baseReactions).toMutableMap()
                val nextCount = (current[emoji] ?: 0) + if (alreadyReacted) -1 else 1
                if (nextCount <= 0) current.remove(emoji) else current[emoji] = nextCount
                state.copy(
                    reactionOverrides = state.reactionOverrides + (targetId to current),
                    userReactedKeys = nextKeys,
                )
            }
        }
    }

    fun openCommentSheet(replyTo: String? = null) {
        localState.update { state ->
            val initialDraft = if (replyTo != null && state.commentDraft.isBlank()) {
                "@$replyTo "
            } else {
                state.commentDraft
            }
            state.copy(
                isCommentSheetOpen = true,
                replyToAuthor = replyTo,
                commentDraft = initialDraft,
            )
        }
    }

    fun dismissCommentSheet() {
        localState.update { it.copy(isCommentSheetOpen = false, replyToAuthor = null) }
    }

    fun updateCommentDraft(text: String) {
        localState.update { it.copy(commentDraft = text) }
    }

    fun submitComment() {
        val key = prKey.value ?: return
        val pr = uiState.value.pr
        val repoName = pr?.repoFullName ?: key.repoFullName
        val number = pr?.number ?: key.prNumber
        val body = localState.value.commentDraft.trim()
        if (body.isEmpty()) return

        viewModelScope.launch {
            repository.postPullRequestComment(repoName, number, body)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isCommentSheetOpen = false,
                            commentDraft = "",
                            replyToAuthor = null,
                            snackbarMessage = "Comment posted to #$number",
                        )
                    }
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            snackbarMessage = error.message ?: "Failed to post comment",
                        )
                    }
                }
        }
    }

    fun performReviewAction(action: PrReviewAction) {
        val key = prKey.value ?: return
        val pr = uiState.value.pr
        val repoName = pr?.repoFullName ?: key.repoFullName
        val number = pr?.number ?: key.prNumber

        viewModelScope.launch {
            when (action) {
                PrReviewAction.APPROVE -> {
                    repository.submitPullRequestReview(
                        repoFullName = repoName,
                        prNumber = number,
                        event = "APPROVE",
                        body = "Approved changes — LGTM!",
                    ).onSuccess {
                        localState.update {
                            it.copy(
                                reviewDecision = PrReviewAction.APPROVE,
                                snackbarMessage = "Approved PR #$number",
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(snackbarMessage = error.message ?: "Failed to approve PR #$number")
                        }
                    }
                }
                PrReviewAction.REQUEST_CHANGES -> {
                    repository.submitPullRequestReview(
                        repoFullName = repoName,
                        prNumber = number,
                        event = "REQUEST_CHANGES",
                        body = "Requested changes.",
                    ).onSuccess {
                        localState.update {
                            it.copy(
                                reviewDecision = PrReviewAction.REQUEST_CHANGES,
                                snackbarMessage = "Requested changes on #$number",
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(snackbarMessage = error.message ?: "Failed to request changes on #$number")
                        }
                    }
                }
                PrReviewAction.SQUASH_AND_MERGE -> {
                    repository.mergePullRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        mergeMethod = "squash",
                    ).onSuccess {
                        localState.update {
                            it.copy(
                                stateOverride = PrState.MERGED,
                                reviewDecision = PrReviewAction.SQUASH_AND_MERGE,
                                snackbarMessage = "Squashed & merged #$number",
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(snackbarMessage = error.message ?: "Failed to merge PR #$number")
                        }
                    }
                }
            }
        }
    }

    fun clearSnackbar() {
        localState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        const val DESCRIPTION_REACTION_ID = "pr-description"
    }
}

private fun PrCheckSummary.toCheckRuns(): List<PrCheckRunItem> =
    runs.map { run ->
        PrCheckRunItem(
            id = run.id,
            name = run.name,
            status = run.status,
            duration = run.duration,
        )
    }
