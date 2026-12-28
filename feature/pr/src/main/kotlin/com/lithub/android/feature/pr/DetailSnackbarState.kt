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

@Immutable
sealed interface DiffSnackbarAction {
    @Immutable
    data object RefreshDiff : DiffSnackbarAction
}

internal class DetailSnackbarController {
    private var counter: Long = 0L

    fun <T> plain(message: String): DetailSnackbarState<T> =
        DetailSnackbarState(
            id = ++counter,
            message = message,
        )

    fun <T> withUndo(
        message: String,
        undoAction: T,
        actionLabel: String = "Undo",
    ): DetailSnackbarState<T> =
        DetailSnackbarState(
            id = ++counter,
            message = message,
            actionLabel = actionLabel,
            undoAction = undoAction,
        )

    fun <T> withAction(
        message: String,
        action: T,
    ): DetailSnackbarState<T> =
        DetailSnackbarState(
            id = ++counter,
            message = message,
            undoAction = action,
        )
}

internal fun <T> DetailSnackbarState<T>?.clearIfMatching(expectedId: Long?): DetailSnackbarState<T>? =
    if (expectedId == null || this?.id == expectedId) {
        null
    } else {
        this
    }
