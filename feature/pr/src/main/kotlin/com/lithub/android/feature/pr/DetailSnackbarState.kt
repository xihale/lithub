package com.lithub.android.feature.pr

import androidx.compose.runtime.Immutable

@Immutable
data class DetailSnackbarState<out T>(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val undoAction: T? = null,
)

@Immutable
sealed interface PrSnackbarUndoAction {
    @Immutable
    data class RevertDraftState(
        val repoFullName: String,
        val prNumber: Int,
        val nodeId: String,
        val targetIsDraft: Boolean,
        val mutationVersion: Long,
    ) : PrSnackbarUndoAction
}

@Immutable
sealed interface IssueSnackbarUndoAction {
    @Immutable
    data class ReopenIssue(
        val owner: String,
        val repo: String,
        val issueNumber: Int,
        val mutationVersion: Long,
    ) : IssueSnackbarUndoAction
}
