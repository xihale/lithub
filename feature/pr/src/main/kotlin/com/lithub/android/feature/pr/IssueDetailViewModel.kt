package com.lithub.android.feature.pr

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssueDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class IssueDetailUiState(
    val owner: String = "",
    val repo: String = "",
    val issueNumber: Int = 0,
    val issue: IssueDetail? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val commentDraft: String = "",
    val isPostingComment: Boolean = false,
    val isEditSheetOpen: Boolean = false,
    val editTitleDraft: String = "",
    val editBodyDraft: String = "",
    val isSavingEdit: Boolean = false,
    val isUpdatingState: Boolean = false,
    val reactionCounts: Map<String, Int> = emptyMap(),
    val userReactedContents: Set<String> = emptySet(),
    val snackbarMessage: String? = null,
) {
    val isOpen: Boolean
        get() = !issue?.state.equals("CLOSED", ignoreCase = true)
}

@HiltViewModel
class IssueDetailViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(IssueDetailUiState())
    val uiState: StateFlow<IssueDetailUiState> = _uiState.asStateFlow()

    fun bind(owner: String, repo: String, issueNumber: Int) {
        val current = _uiState.value
        if (current.owner == owner && current.repo == repo && current.issueNumber == issueNumber && current.issue != null) {
            return
        }
        _uiState.update {
            it.copy(
                owner = owner,
                repo = repo,
                issueNumber = issueNumber,
                isLoading = true,
                errorMessage = null,
            )
        }
        loadIssue(owner, repo, issueNumber, isRefresh = false)
    }

    fun refresh() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0 || state.isRefreshing) return
        loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
    }

    private fun loadIssue(owner: String, repo: String, issueNumber: Int, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.issue == null,
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }
            repository.getIssueDetail(owner, repo, issueNumber)
                .onSuccess { detail ->
                    _uiState.update { state ->
                        state.copy(
                            issue = detail,
                            reactionCounts = detail.reactions,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = if (state.issue == null) {
                                GitHubErrorFormatter.format(error)
                            } else {
                                null
                            },
                            snackbarMessage = if (state.issue != null) {
                                GitHubErrorFormatter.format(error)
                            } else {
                                null
                            },
                        )
                    }
                }
        }
    }

    fun updateCommentDraft(draft: String) {
        _uiState.update { it.copy(commentDraft = draft) }
    }

    fun startReply(authorLogin: String) {
        _uiState.update { state ->
            val prefix = "@$authorLogin "
            val nextDraft = if (state.commentDraft.isBlank()) {
                prefix
            } else if (!state.commentDraft.contains("@$authorLogin")) {
                "${state.commentDraft.trimEnd()} $prefix"
            } else {
                state.commentDraft
            }
            state.copy(commentDraft = nextDraft)
        }
    }

    fun postComment() {
        val state = _uiState.value
        val body = state.commentDraft.trim()
        if (body.isEmpty() || state.isPostingComment || state.owner.isBlank() || state.repo.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isPostingComment = true) }
            repository.postIssueComment(state.owner, state.repo, state.issueNumber, body)
                .onSuccess { newComment ->
                    _uiState.update { current ->
                        val updatedIssue = current.issue?.let { existing ->
                            existing.copy(comments = existing.comments + newComment)
                        }
                        current.copy(
                            issue = updatedIssue,
                            commentDraft = "",
                            isPostingComment = false,
                            snackbarMessage = "Comment posted to #${current.issueNumber}",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isPostingComment = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                }
        }
    }

    fun addReaction(content: String) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0) return

        val alreadyReacted = content in state.userReactedContents
        if (alreadyReacted) {
            _uiState.update { it.copy(snackbarMessage = "Already reacted") }
            return
        }

        // Optimistic update
        _uiState.update { current ->
            val updatedCounts = current.reactionCounts.toMutableMap()
            updatedCounts[content] = (updatedCounts[content] ?: 0) + 1
            current.copy(
                reactionCounts = updatedCounts,
                userReactedContents = current.userReactedContents + content,
            )
        }

        viewModelScope.launch {
            repository.addIssueReaction(state.owner, state.repo, state.issueNumber, content)
                .onFailure { error ->
                    // Revert optimistic update on failure
                    _uiState.update { current ->
                        val reverted = current.reactionCounts.toMutableMap()
                        val next = (reverted[content] ?: 1) - 1
                        if (next <= 0) reverted.remove(content) else reverted[content] = next
                        current.copy(
                            reactionCounts = reverted,
                            userReactedContents = current.userReactedContents - content,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                }
        }
    }

    fun openEditSheet() {
        val issue = _uiState.value.issue ?: return
        if (!issue.viewerCanEdit) return
        _uiState.update {
            it.copy(
                isEditSheetOpen = true,
                editTitleDraft = issue.title,
                editBodyDraft = issue.body,
            )
        }
    }

    fun dismissEditSheet() {
        _uiState.update { it.copy(isEditSheetOpen = false) }
    }

    fun updateEditTitle(title: String) {
        _uiState.update { it.copy(editTitleDraft = title) }
    }

    fun updateEditBody(body: String) {
        _uiState.update { it.copy(editBodyDraft = body) }
    }

    fun saveIssueEdit() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit) return
        val title = state.editTitleDraft.trim()
        val body = state.editBodyDraft
        if (title.isEmpty() || state.isSavingEdit || state.owner.isBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingEdit = true) }
            repository.updateIssue(
                owner = state.owner,
                repo = state.repo,
                number = state.issueNumber,
                title = title,
                body = body,
            ).onSuccess { updated ->
                _uiState.update { current ->
                    val merged = updated.copy(
                        comments = updated.comments.ifEmpty { current.issue?.comments.orEmpty() },
                        reactions = updated.reactions.ifEmpty { current.reactionCounts },
                        viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                    )
                    current.copy(
                        issue = merged,
                        isSavingEdit = false,
                        isEditSheetOpen = false,
                        snackbarMessage = "Updated issue #${current.issueNumber}",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSavingEdit = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun toggleIssueState() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit || state.isUpdatingState) return

        val nextState = if (state.isOpen) "closed" else "open"
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingState = true) }
            repository.updateIssue(
                owner = state.owner,
                repo = state.repo,
                number = state.issueNumber,
                state = nextState,
            ).onSuccess { updated ->
                _uiState.update { current ->
                    val merged = updated.copy(
                        comments = updated.comments.ifEmpty { issue.comments },
                        reactions = updated.reactions.ifEmpty { current.reactionCounts },
                        viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                    )
                    current.copy(
                        issue = merged,
                        isUpdatingState = false,
                        snackbarMessage = if (nextState == "closed") {
                            "Closed issue #${current.issueNumber}"
                        } else {
                            "Reopened issue #${current.issueNumber}"
                        },
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isUpdatingState = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
