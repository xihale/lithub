@file:Suppress("ktlint:standard:filename")

package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.lithub.android.core.designsystem.R

/**
 * State holder for [rememberLitHubUnsavedDraftGuard] managing discard confirmation dialog visibility
 * and guarded exit requests.
 */
@Stable
class LitHubUnsavedDraftGuardState internal constructor(
    private val hasUnsavedChangesProvider: () -> Boolean,
    private val isSubmittingProvider: () -> Boolean,
    private val onConfirmExitProvider: () -> Unit,
    initialShowDiscardDialog: Boolean = false,
) {
    var showDiscardDialog: Boolean by mutableStateOf(initialShowDiscardDialog)
        internal set

    /**
     * Attempts to exit the authoring surface:
     * - Ignored while a submit request is in flight (`isSubmitting == true`).
     * - Prompts with [LitHubUnsavedChangesDialog] when `hasUnsavedChanges == true`.
     * - Exits immediately via `onConfirmExit` when clean.
     */
    fun requestExit() {
        if (isSubmittingProvider()) return
        if (hasUnsavedChangesProvider()) {
            showDiscardDialog = true
        } else {
            showDiscardDialog = false
            onConfirmExitProvider()
        }
    }

    /** Dismisses the discard confirmation dialog and keeps the current draft intact. */
    fun keepEditing() {
        showDiscardDialog = false
    }

    /** Confirms discarding the draft and exits via `onConfirmExit` (ignored while submitting). */
    fun confirmDiscard() {
        if (isSubmittingProvider()) return
        showDiscardDialog = false
        onConfirmExitProvider()
    }
}

/**
 * Remembers and wires an unsaved-draft exit guard with [LitHubBackHandler] and
 * [LitHubUnsavedChangesDialog].
 *
 * Callers can invoke [LitHubUnsavedDraftGuardState.requestExit] from top-bar back/close buttons,
 * Cancel actions, or dialog `onDismissRequest` handlers.
 */
@Composable
fun rememberLitHubUnsavedDraftGuard(
    hasUnsavedChanges: Boolean,
    onConfirmExit: () -> Unit,
    isSubmitting: Boolean = false,
    interceptSystemBack: Boolean = true,
    alwaysInterceptSystemBack: Boolean = false,
    title: String = stringResource(R.string.designsystem_unsaved_changes_title),
    message: String = stringResource(R.string.designsystem_unsaved_changes_message),
    keepEditingLabel: String = stringResource(R.string.designsystem_unsaved_changes_keep_editing),
    discardLabel: String = stringResource(R.string.designsystem_unsaved_changes_discard),
): LitHubUnsavedDraftGuardState {
    val latestHasUnsavedChanges by rememberUpdatedState(hasUnsavedChanges)
    val latestIsSubmitting by rememberUpdatedState(isSubmitting)
    val latestOnConfirmExit by rememberUpdatedState(onConfirmExit)

    var savedShowDialog by rememberSaveable { mutableStateOf(false) }
    val state =
        remember {
            LitHubUnsavedDraftGuardState(
                hasUnsavedChangesProvider = { latestHasUnsavedChanges },
                isSubmittingProvider = { latestIsSubmitting },
                onConfirmExitProvider = { latestOnConfirmExit() },
                initialShowDiscardDialog = savedShowDialog,
            )
        }

    LaunchedEffect(state.showDiscardDialog) {
        savedShowDialog = state.showDiscardDialog
    }

    LaunchedEffect(isSubmitting) {
        if (isSubmitting && state.showDiscardDialog) {
            state.showDiscardDialog = false
        }
    }

    LitHubBackHandler(
        enabled = interceptSystemBack && (alwaysInterceptSystemBack || hasUnsavedChanges || isSubmitting),
        onBack = state::requestExit,
    )

    if (state.showDiscardDialog && !isSubmitting) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = state::keepEditing,
            onDiscard = state::confirmDiscard,
            title = title,
            message = message,
            keepEditingLabel = keepEditingLabel,
            discardLabel = discardLabel,
        )
    }

    return state
}
