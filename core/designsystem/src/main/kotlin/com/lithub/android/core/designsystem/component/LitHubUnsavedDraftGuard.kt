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

/**
 * State holder for [LitHubUnsavedDraftGuard] managing discard confirmation dialog visibility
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
    title: String = "Discard unsaved changes?",
    message: String = "Your changes haven't been saved yet. If you leave now, your draft will be lost.",
    keepEditingLabel: String = "Keep editing",
    discardLabel: String = "Discard",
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

/**
 * Wrapper composable around [rememberLitHubUnsavedDraftGuard] that exposes the guarded
 * `requestExit` callback directly to [content].
 */
@Composable
fun LitHubUnsavedDraftGuard(
    hasUnsavedChanges: Boolean,
    onConfirmExit: () -> Unit,
    isSubmitting: Boolean = false,
    interceptSystemBack: Boolean = true,
    alwaysInterceptSystemBack: Boolean = false,
    title: String = "Discard unsaved changes?",
    message: String = "Your changes haven't been saved yet. If you leave now, your draft will be lost.",
    keepEditingLabel: String = "Keep editing",
    discardLabel: String = "Discard",
    content: @Composable (requestExit: () -> Unit) -> Unit,
) {
    val guard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasUnsavedChanges,
            onConfirmExit = onConfirmExit,
            isSubmitting = isSubmitting,
            interceptSystemBack = interceptSystemBack,
            alwaysInterceptSystemBack = alwaysInterceptSystemBack,
            title = title,
            message = message,
            keepEditingLabel = keepEditingLabel,
            discardLabel = discardLabel,
        )
    content(guard::requestExit)
}
