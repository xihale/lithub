package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.toggleMarkdownTaskCheckbox
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ThreadCommentLifecycleState(
    val editingCommentId: Long? = null,
    val showEditCommentDiscardDialog: Boolean = false,
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
    val unminimizingCommentNodeIds: Set<String> = emptySet(),
)

internal data class ThreadCommentMutationRequest(
    val owner: String,
    val repo: String,
    val isActiveThread: () -> Boolean,
)

internal data class ThreadCommentEditCallbacks(
    val onSaved: (commentId: Long, updatedBody: String, message: UiText) -> Unit,
    val onError: (GitHubError) -> Unit,
)

internal data class ThreadCommentTaskToggleRequest(
    val owner: String,
    val repo: String,
    val comment: TimelineComment,
    val currentUserLogin: String?,
    val currentBody: String,
    val checkboxIndex: Int,
    val checked: Boolean,
    val isActiveThread: () -> Boolean,
)

internal data class ThreadCommentTaskToggleCallbacks(
    val onOptimisticBody: (commentId: Long, updatedBody: String) -> Unit,
    val onConfirmedBody: (commentId: Long, persistedBody: String) -> Unit,
    val onRollback: (commentId: Long, error: GitHubError) -> Unit,
)

internal data class ThreadCommentDeleteCallbacks(
    val onDeleted: (commentId: Long, message: UiText) -> Unit,
    val onError: (GitHubError) -> Unit,
)

internal data class ThreadCommentModerationCallbacks(
    val onUpdated: (state: CommentModerationState, message: UiText) -> Unit,
    val onError: (GitHubError) -> Unit,
)

@Suppress("TooManyFunctions")
internal class ThreadCommentLifecycleCoordinator(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    sharingStarted: SharingStarted = SharingStarted.Eagerly,
    private val onStateChanged: (ThreadCommentLifecycleState) -> Unit = {},
) {
    private val _state = MutableStateFlow(ThreadCommentLifecycleState())
    val state: StateFlow<ThreadCommentLifecycleState> = _state.asStateFlow()

    private val _editCommentDraft = MutableStateFlow("")
    val editCommentDraft: StateFlow<String> = _editCommentDraft.asStateFlow()

    private val editCommentInitialDraft = MutableStateFlow("")
    private val togglingCommentTaskIds = mutableSetOf<Long>()

    val hasUnsavedCommentEdit: StateFlow<Boolean> =
        combine(
            _state.map { it.editingCommentId }.distinctUntilChanged(),
            _editCommentDraft,
            editCommentInitialDraft,
        ) { editingId, draft, initial ->
            editingId != null && draft != initial
        }.distinctUntilChanged()
            .stateIn(
                scope = scope,
                started = sharingStarted,
                initialValue = false,
            )

    fun reset() {
        togglingCommentTaskIds.clear()
        _editCommentDraft.value = ""
        editCommentInitialDraft.value = ""
        val next = ThreadCommentLifecycleState()
        _state.value = next
        onStateChanged(next)
    }

    fun openEditComment(
        comment: TimelineComment,
        currentUserLogin: String?,
    ) {
        if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentUserLogin, ignoreCase = true)) return
        editCommentInitialDraft.value = comment.body
        _editCommentDraft.value = comment.body
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(
                editingCommentId = comment.databaseId,
                showEditCommentDiscardDialog = false,
                isSavingCommentEdit = false,
            )
        }
    }

    fun requestDismissEditComment() {
        val current = _state.value
        if (current.editingCommentId == null || current.isSavingCommentEdit) return
        if (_editCommentDraft.value != editCommentInitialDraft.value) {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(showEditCommentDiscardDialog = true)
            }
        } else {
            resolveEditCommentDiscard(discard = true)
        }
    }

    fun resolveEditCommentDiscard(discard: Boolean) {
        if (!discard) {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(showEditCommentDiscardDialog = false)
            }
            return
        }
        if (_state.value.isSavingCommentEdit) return
        _editCommentDraft.value = ""
        editCommentInitialDraft.value = ""
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(
                editingCommentId = null,
                showEditCommentDiscardDialog = false,
                isSavingCommentEdit = false,
            )
        }
    }

    fun updateEditCommentDraft(body: String) {
        _editCommentDraft.value = body
    }

    fun saveCommentEdit(
        request: ThreadCommentMutationRequest,
        callbacks: ThreadCommentEditCallbacks,
    ) {
        val current = _state.value
        val commentId = current.editingCommentId ?: return
        val body = _editCommentDraft.value.trim()
        val canSave =
            body.isNotEmpty() &&
                !current.isSavingCommentEdit &&
                request.owner.isNotBlank() &&
                request.repo.isNotBlank()
        if (!canSave) return

        scope.launch {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(isSavingCommentEdit = true, showEditCommentDiscardDialog = false)
            }
            repository
                .updateIssueComment(request.owner, request.repo, commentId, body)
                .onSuccess { updated ->
                    if (request.isActiveThread()) {
                        _editCommentDraft.value = ""
                        editCommentInitialDraft.value = ""
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(
                                editingCommentId = null,
                                showEditCommentDiscardDialog = false,
                                isSavingCommentEdit = false,
                            )
                        }
                        callbacks.onSaved(commentId, updated.body, COMMENT_UPDATED_MESSAGE)
                    }
                }.onFailure { error ->
                    if (request.isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(isSavingCommentEdit = false)
                        }
                        callbacks.onError(GitHubErrorFormatter.classify(error))
                    }
                }
        }
    }

    fun toggleCommentTaskCheckbox(
        request: ThreadCommentTaskToggleRequest,
        callbacks: ThreadCommentTaskToggleCallbacks,
    ) {
        val commentId = request.comment.databaseId
        val canToggle =
            commentId > 0L &&
                request.comment.authorLogin.equals(request.currentUserLogin, ignoreCase = true) &&
                request.owner.isNotBlank() &&
                request.repo.isNotBlank() &&
                commentId !in togglingCommentTaskIds
        if (!canToggle) return

        val updatedBody = toggleMarkdownTaskCheckbox(request.currentBody, request.checkboxIndex, request.checked)
        if (updatedBody == request.currentBody) return

        togglingCommentTaskIds.add(commentId)
        callbacks.onOptimisticBody(commentId, updatedBody)

        scope.launch {
            try {
                repository
                    .updateIssueComment(request.owner, request.repo, commentId, updatedBody)
                    .onSuccess { updated ->
                        if (request.isActiveThread()) {
                            callbacks.onConfirmedBody(commentId, updated.body)
                        }
                    }.onFailure { error ->
                        if (request.isActiveThread()) {
                            callbacks.onRollback(commentId, GitHubErrorFormatter.classify(error))
                        }
                    }
            } finally {
                togglingCommentTaskIds.remove(commentId)
            }
        }
    }

    fun requestDeleteComment(
        comment: TimelineComment,
        currentUserLogin: String?,
    ) {
        if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentUserLogin, ignoreCase = true)) return
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(
                deletingCommentId = comment.databaseId,
                isDeletingComment = false,
            )
        }
    }

    fun dismissDeleteComment() {
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(
                deletingCommentId = null,
                isDeletingComment = false,
            )
        }
    }

    fun confirmDeleteComment(
        request: ThreadCommentMutationRequest,
        callbacks: ThreadCommentDeleteCallbacks,
    ) {
        val current = _state.value
        val commentId = current.deletingCommentId ?: return
        val canDelete = !current.isDeletingComment && request.owner.isNotBlank() && request.repo.isNotBlank()
        if (!canDelete) return

        scope.launch {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(isDeletingComment = true)
            }
            repository
                .deleteIssueComment(request.owner, request.repo, commentId)
                .onSuccess {
                    if (request.isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(
                                deletingCommentId = null,
                                isDeletingComment = false,
                            )
                        }
                        callbacks.onDeleted(commentId, COMMENT_DELETED_MESSAGE)
                    }
                }.onFailure { error ->
                    if (request.isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(isDeletingComment = false)
                        }
                        callbacks.onError(GitHubErrorFormatter.classify(error))
                    }
                }
        }
    }

    fun requestMinimizeComment(comment: TimelineComment) {
        requestMinimizeComment(
            nodeId = comment.nodeId,
            canMinimize = comment.viewerCanMinimize,
            isMinimized = comment.isMinimized,
        )
    }

    fun requestMinimizeComment(
        nodeId: String,
        canMinimize: Boolean,
        isMinimized: Boolean,
    ) {
        val cleanNodeId = nodeId.trim()
        val eligible = cleanNodeId.isNotEmpty() && canMinimize && !isMinimized
        if (!eligible || _state.value.isMinimizingComment) return
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(minimizingCommentNodeId = cleanNodeId, isMinimizingComment = false)
        }
    }

    fun dismissMinimizeComment() {
        if (_state.value.isMinimizingComment) return
        updateCoordinatorState(_state, onStateChanged) {
            it.copy(minimizingCommentNodeId = null, isMinimizingComment = false)
        }
    }

    fun confirmMinimizeComment(
        classifier: String,
        isActiveThread: () -> Boolean,
        callbacks: ThreadCommentModerationCallbacks,
    ) {
        val current = _state.value
        val nodeId = current.minimizingCommentNodeId?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val cleanClassifier = classifier.trim()
        if (cleanClassifier.isEmpty() || current.isMinimizingComment) return

        scope.launch {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(isMinimizingComment = true)
            }
            repository
                .minimizeComment(nodeId, cleanClassifier)
                .onSuccess { updated ->
                    if (isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(minimizingCommentNodeId = null, isMinimizingComment = false)
                        }
                        callbacks.onUpdated(updated, COMMENT_MINIMIZED_MESSAGE)
                    }
                }.onFailure { error ->
                    if (isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(isMinimizingComment = false)
                        }
                        callbacks.onError(GitHubErrorFormatter.classify(error))
                    }
                }
        }
    }

    fun unminimizeComment(
        comment: TimelineComment,
        isActiveThread: () -> Boolean,
        callbacks: ThreadCommentModerationCallbacks,
    ) {
        unminimizeComment(
            nodeId = comment.nodeId,
            canUnminimize = comment.viewerCanUnminimize,
            isMinimized = comment.isMinimized,
            isActiveThread = isActiveThread,
            callbacks = callbacks,
        )
    }

    fun unminimizeComment(
        nodeId: String,
        canUnminimize: Boolean,
        isMinimized: Boolean,
        isActiveThread: () -> Boolean,
        callbacks: ThreadCommentModerationCallbacks,
    ) {
        val cleanNodeId = nodeId.trim()
        val canStart =
            cleanNodeId.isNotEmpty() &&
                canUnminimize &&
                isMinimized &&
                cleanNodeId !in _state.value.unminimizingCommentNodeIds
        if (!canStart) return

        scope.launch {
            updateCoordinatorState(_state, onStateChanged) {
                it.copy(unminimizingCommentNodeIds = it.unminimizingCommentNodeIds + cleanNodeId)
            }
            repository
                .unminimizeComment(cleanNodeId)
                .onSuccess { updated ->
                    if (isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(unminimizingCommentNodeIds = it.unminimizingCommentNodeIds - cleanNodeId)
                        }
                        callbacks.onUpdated(updated, COMMENT_UNMINIMIZED_MESSAGE)
                    }
                }.onFailure { error ->
                    if (isActiveThread()) {
                        updateCoordinatorState(_state, onStateChanged) {
                            it.copy(unminimizingCommentNodeIds = it.unminimizingCommentNodeIds - cleanNodeId)
                        }
                        callbacks.onError(GitHubErrorFormatter.classify(error))
                    }
                }
        }
    }

    private companion object {
        val COMMENT_UPDATED_MESSAGE: UiText = UiText.StringResource(R.string.pr_comment_updated)
        val COMMENT_DELETED_MESSAGE: UiText = UiText.StringResource(R.string.pr_comment_deleted)
        val COMMENT_MINIMIZED_MESSAGE: UiText = UiText.StringResource(R.string.pr_comment_minimized)
        val COMMENT_UNMINIMIZED_MESSAGE: UiText = UiText.StringResource(R.string.pr_comment_unminimized)
    }
}

private inline fun updateCoordinatorState(
    state: MutableStateFlow<ThreadCommentLifecycleState>,
    onStateChanged: (ThreadCommentLifecycleState) -> Unit,
    transform: (ThreadCommentLifecycleState) -> ThreadCommentLifecycleState,
) {
    var updated = state.value
    state.update { current ->
        transform(current).also { updated = it }
    }
    onStateChanged(updated)
}
