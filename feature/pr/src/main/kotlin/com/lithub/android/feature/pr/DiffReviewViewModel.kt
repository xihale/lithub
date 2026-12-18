package com.lithub.android.feature.pr

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.InlineReviewComment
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

enum class DiffViewMode(val label: String) {
    UNIFIED("Unified"),
    SPLIT("Split"),
}

enum class DiffReviewSubmitOption(val label: String) {
    APPROVE("Approve"),
    COMMENT("Comment"),
    REQUEST_CHANGES("Request Changes"),
}

@Immutable
data class DiffReviewUiState(
    val repoFullName: String = "",
    val prNumber: Int = 0,
    val files: List<DiffFile> = emptyList(),
    val selectedFileIndex: Int = 0,
    val diffMode: DiffViewMode = DiffViewMode.UNIFIED,
    val wrapLines: Boolean = false,
    val activeComposerLine: Int? = null,
    val composerDraft: String = "",
    val isFileTreeSheetOpen: Boolean = false,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val reviewSummaryDraft: String = "",
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
) {
    val currentFile: DiffFile?
        get() = files.getOrNull(selectedFileIndex)

    val viewedCount: Int
        get() = files.count { it.isViewed }

    val totalFiles: Int
        get() = files.size

    val canGoPrev: Boolean
        get() = selectedFileIndex > 0

    val canGoNext: Boolean
        get() = selectedFileIndex < files.lastIndex
}

private data class DiffKey(val repoFullName: String, val prNumber: Int)

private data class DiffLocalState(
    val selectedFileIndex: Int = 0,
    val diffMode: DiffViewMode = DiffViewMode.UNIFIED,
    val wrapLines: Boolean = false,
    val activeComposerLine: Int? = null,
    val composerDraft: String = "",
    val isFileTreeSheetOpen: Boolean = false,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val reviewSummaryDraft: String = "",
    val addedInlineComments: Map<String, List<InlineReviewComment>> = emptyMap(),
    val resolvedCommentIds: Set<String> = emptySet(),
    val headCommitSha: String? = null,
    val isSubmittingInlineComment: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiffReviewViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val diffKey = MutableStateFlow<DiffKey?>(null)
    private val localState = MutableStateFlow(DiffLocalState())

    private val observedFiles = diffKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observeDiffFiles(key.repoFullName, key.prNumber)
        }

    val uiState: StateFlow<DiffReviewUiState> = combine(
        diffKey,
        observedFiles,
        localState,
    ) { key, files, local ->
        val mergedFiles = files.map { file ->
            val extraComments = local.addedInlineComments[file.path].orEmpty()
            val hunkLineNumbers = if (extraComments.isNotEmpty()) {
                file.hunks.map { hunk ->
                    hunk.lines.mapNotNullTo(mutableSetOf()) { it.newLineNumber ?: it.oldLineNumber }
                }
            } else {
                emptyList()
            }
            val updatedHunks = file.hunks.mapIndexed { idx, hunk ->
                val matchingExtra = if (extraComments.isEmpty()) {
                    emptyList()
                } else {
                    extraComments.filter { comment ->
                        val targetIdx = hunkLineNumbers.indexOfFirst { comment.lineNumber in it }
                        if (targetIdx >= 0) targetIdx == idx else idx == 0
                    }
                }
                val combined = (hunk.inlineComments + matchingExtra)
                    .map { comment ->
                        if (comment.id in local.resolvedCommentIds) {
                            comment.copy(isResolved = !comment.isResolved)
                        } else {
                            comment
                        }
                    }
                hunk.copy(inlineComments = combined)
            }
            file.copy(hunks = updatedHunks)
        }
        val clampedIndex = if (mergedFiles.isEmpty()) 0 else local.selectedFileIndex.coerceIn(0, mergedFiles.lastIndex)
        DiffReviewUiState(
            repoFullName = key?.repoFullName.orEmpty(),
            prNumber = key?.prNumber ?: 0,
            files = mergedFiles,
            selectedFileIndex = clampedIndex,
            diffMode = local.diffMode,
            wrapLines = local.wrapLines,
            activeComposerLine = local.activeComposerLine,
            composerDraft = local.composerDraft,
            isFileTreeSheetOpen = local.isFileTreeSheetOpen,
            isReviewSheetOpen = local.isReviewSheetOpen,
            selectedReviewOption = local.selectedReviewOption,
            reviewSummaryDraft = local.reviewSummaryDraft,
            snackbarMessage = local.snackbarMessage,
            isLoading = local.isLoading && mergedFiles.isEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiffReviewUiState(),
    )

    fun bind(repoFullName: String, prNumber: Int) {
        val next = DiffKey(repoFullName, prNumber)
        if (diffKey.value != next) {
            diffKey.value = next
            localState.update { it.copy(isLoading = true, headCommitSha = null) }
            viewModelScope.launch {
                repository.getDiffFiles(repoFullName, prNumber)
                localState.update { it.copy(isLoading = false) }
            }
            viewModelScope.launch {
                repository.getPullRequestCommits(repoFullName, prNumber)
                    .onSuccess { commits ->
                        val headSha = commits.lastOrNull()?.sha?.takeIf { it.isNotBlank() }
                        if (headSha != null) {
                            localState.update { it.copy(headCommitSha = headSha) }
                        }
                    }
            }
        }
    }

    fun retry() {
        val key = diffKey.value ?: return
        localState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            repository.getDiffFiles(key.repoFullName, key.prNumber)
            localState.update { it.copy(isLoading = false) }
        }
        viewModelScope.launch {
            repository.getPullRequestCommits(key.repoFullName, key.prNumber)
                .onSuccess { commits ->
                    val headSha = commits.lastOrNull()?.sha?.takeIf { it.isNotBlank() }
                    if (headSha != null) {
                        localState.update { it.copy(headCommitSha = headSha) }
                    }
                }
        }
    }

    fun selectFile(index: Int) {
        localState.update {
            it.copy(
                selectedFileIndex = index,
                activeComposerLine = null,
                composerDraft = "",
                isFileTreeSheetOpen = false,
            )
        }
    }

    fun previousFile() {
        val current = uiState.value
        if (current.canGoPrev) {
            selectFile(current.selectedFileIndex - 1)
        }
    }

    fun nextFile() {
        val current = uiState.value
        if (current.canGoNext) {
            selectFile(current.selectedFileIndex + 1)
        }
    }

    fun toggleCurrentFileViewed() {
        val file = uiState.value.currentFile ?: return
        toggleFileViewed(file.path)
    }

    fun toggleFileViewed(filePath: String) {
        val key = diffKey.value ?: return
        viewModelScope.launch {
            repository.toggleDiffFileViewed(key.repoFullName, key.prNumber, filePath)
        }
    }

    fun setDiffMode(mode: DiffViewMode) {
        localState.update { it.copy(diffMode = mode) }
    }

    fun toggleWrapLines() {
        localState.update { it.copy(wrapLines = !it.wrapLines) }
    }

    fun openLineComposer(lineNumber: Int, replyTo: String? = null) {
        localState.update { state ->
            val draft = if (replyTo != null) "@$replyTo " else ""
            state.copy(
                activeComposerLine = lineNumber,
                composerDraft = draft,
            )
        }
    }

    fun dismissLineComposer() {
        localState.update { it.copy(activeComposerLine = null, composerDraft = "") }
    }

    fun updateComposerDraft(text: String) {
        localState.update { it.copy(composerDraft = text) }
    }

    fun submitInlineComment() {
        val key = diffKey.value ?: return
        val currentFile = uiState.value.currentFile ?: return
        val lineNumber = localState.value.activeComposerLine ?: return
        val body = localState.value.composerDraft.trim()
        if (body.isEmpty() || localState.value.isSubmittingInlineComment) return

        val commitId = localState.value.headCommitSha
        if (commitId.isNullOrBlank()) {
            val localComment = InlineReviewComment(
                id = "inline-${System.currentTimeMillis()}",
                lineNumber = lineNumber,
                authorLogin = "you",
                body = body,
                createdAtRelative = "just now",
                isResolved = false,
            )
            localState.update { state ->
                val existing = state.addedInlineComments[currentFile.path].orEmpty()
                state.copy(
                    addedInlineComments = state.addedInlineComments + (currentFile.path to (existing + localComment)),
                    activeComposerLine = null,
                    composerDraft = "",
                    snackbarMessage = "Saved locally on line $lineNumber (PR commit SHA unavailable)",
                )
            }
            return
        }

        viewModelScope.launch {
            localState.update { it.copy(isSubmittingInlineComment = true) }
            repository.createPullRequestInlineComment(
                repoFullName = key.repoFullName,
                prNumber = key.prNumber,
                body = body,
                commitId = commitId,
                path = currentFile.path,
                line = lineNumber,
                side = "RIGHT",
            ).onSuccess { posted ->
                localState.update { state ->
                    val existing = state.addedInlineComments[currentFile.path].orEmpty()
                    state.copy(
                        isSubmittingInlineComment = false,
                        addedInlineComments = state.addedInlineComments + (currentFile.path to (existing + posted)),
                        activeComposerLine = null,
                        composerDraft = "",
                        snackbarMessage = "Inline comment posted on line $lineNumber",
                    )
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isSubmittingInlineComment = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun toggleResolveComment(commentId: String) {
        localState.update { state ->
            val next = if (commentId in state.resolvedCommentIds) {
                state.resolvedCommentIds - commentId
            } else {
                state.resolvedCommentIds + commentId
            }
            state.copy(resolvedCommentIds = next)
        }
    }

    fun openFileTreeSheet() {
        localState.update { it.copy(isFileTreeSheetOpen = true) }
    }

    fun dismissFileTreeSheet() {
        localState.update { it.copy(isFileTreeSheetOpen = false) }
    }

    fun openReviewSheet() {
        localState.update { it.copy(isReviewSheetOpen = true) }
    }

    fun dismissReviewSheet() {
        localState.update { it.copy(isReviewSheetOpen = false) }
    }

    fun setReviewOption(option: DiffReviewSubmitOption) {
        localState.update { it.copy(selectedReviewOption = option) }
    }

    fun updateReviewSummaryDraft(text: String) {
        localState.update { it.copy(reviewSummaryDraft = text) }
    }

    fun submitReview() {
        val key = diffKey.value ?: return
        val option = localState.value.selectedReviewOption
        val summary = localState.value.reviewSummaryDraft.trim()

        val (event, body) = when (option) {
            DiffReviewSubmitOption.APPROVE -> "APPROVE" to summary
            DiffReviewSubmitOption.COMMENT -> "COMMENT" to summary.ifEmpty { "Reviewed diff files." }
            DiffReviewSubmitOption.REQUEST_CHANGES -> "REQUEST_CHANGES" to summary.ifEmpty {
                "Changes requested during mobile diff review."
            }
        }

        viewModelScope.launch {
            repository.submitPullRequestReview(
                repoFullName = key.repoFullName,
                prNumber = key.prNumber,
                event = event,
                body = body,
            ).onSuccess {
                localState.update {
                    it.copy(
                        isReviewSheetOpen = false,
                        reviewSummaryDraft = "",
                        snackbarMessage = "Review submitted (${option.label})",
                    )
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        localState.update { it.copy(snackbarMessage = null) }
    }
}
