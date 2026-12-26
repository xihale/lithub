package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.lithub.android.core.designsystem.theme.LitHubMotion

/**
 * Coordinates dirty-state dismissal guarding for authoring composers, dialogs, and comment bars.
 *
 * - Clean composers (`hasUnsavedChanges == false`) dismiss immediately without prompting.
 * - Dirty composers (`hasUnsavedChanges == true && !isSubmitting`) open [LitHubUnsavedChangesDialog].
 * - In-flight submissions (`isSubmitting == true`) suppress dismissal prompts and ignore dismiss requests.
 */
@Stable
class LitHubUnsavedChangesGuardState internal constructor(
    hasUnsavedChanges: Boolean,
    isSubmitting: Boolean,
    onDiscard: () -> Unit,
    private val showDiscardDialogState: MutableState<Boolean>,
) {
    var hasUnsavedChanges: Boolean by mutableStateOf(hasUnsavedChanges)
        internal set

    var isSubmitting: Boolean by mutableStateOf(isSubmitting)
        internal set

    internal var onDiscardCallback: () -> Unit = onDiscard

    val showDiscardDialog: Boolean
        get() = showDiscardDialogState.value

    val isGuarded: Boolean
        get() = hasUnsavedChanges && !isSubmitting

    fun requestDismiss() {
        when {
            isSubmitting -> Unit
            hasUnsavedChanges -> showDiscardDialogState.value = true
            else -> onDiscardCallback()
        }
    }

    fun keepEditing() {
        showDiscardDialogState.value = false
    }

    fun confirmDiscard() {
        showDiscardDialogState.value = false
        onDiscardCallback()
    }

    internal fun dismissDialogIfNotGuarded() {
        if (!isGuarded && showDiscardDialogState.value) {
            showDiscardDialogState.value = false
        }
    }
}

/**
 * Remembers a [LitHubUnsavedChangesGuardState] whose confirmation dialog visibility survives
 * configuration changes via [rememberSaveable].
 */
@Composable
fun rememberLitHubUnsavedChangesGuardState(
    hasUnsavedChanges: Boolean,
    isSubmitting: Boolean = false,
    onDiscard: () -> Unit,
): LitHubUnsavedChangesGuardState {
    val showDiscardDialogState = rememberSaveable { mutableStateOf(false) }
    val state =
        remember(showDiscardDialogState) {
            LitHubUnsavedChangesGuardState(
                hasUnsavedChanges = hasUnsavedChanges,
                isSubmitting = isSubmitting,
                onDiscard = onDiscard,
                showDiscardDialogState = showDiscardDialogState,
            )
        }
    state.hasUnsavedChanges = hasUnsavedChanges
    state.isSubmitting = isSubmitting
    state.onDiscardCallback = onDiscard

    LaunchedEffect(hasUnsavedChanges, isSubmitting) {
        state.dismissDialogIfNotGuarded()
    }

    return state
}

/**
 * Renders [LitHubUnsavedChangesDialog] whenever [state.showDiscardDialog] is `true`.
 */
@Composable
fun LitHubUnsavedChangesDialogHost(
    state: LitHubUnsavedChangesGuardState,
    title: String = "Discard unsaved changes?",
    message: String = "Your changes haven't been saved yet. If you leave now, your draft will be lost.",
    keepEditingLabel: String = "Keep editing",
    discardLabel: String = "Discard",
) {
    if (state.showDiscardDialog) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = state::keepEditing,
            onDiscard = state::confirmDiscard,
            title = title,
            message = message,
            keepEditingLabel = keepEditingLabel,
            discardLabel = discardLabel,
        )
    }
}

/**
 * Binds [LitHubBackHandler] and [LitHubUnsavedChangesDialog] to a [LitHubUnsavedChangesGuardState].
 *
 * When [enabled] is `true` and [state.isGuarded] is `true`, system Back opens the discard dialog
 * instead of navigating away immediately. When clean or submitting, Back is not intercepted.
 */
@Composable
fun LitHubUnsavedChangesBackGuard(
    state: LitHubUnsavedChangesGuardState,
    enabled: Boolean = true,
    renderDialog: Boolean = true,
    title: String = "Discard unsaved changes?",
    message: String = "Your changes haven't been saved yet. If you leave now, your draft will be lost.",
    keepEditingLabel: String = "Keep editing",
    discardLabel: String = "Discard",
) {
    LitHubBackHandler(
        enabled = enabled && state.isGuarded,
        onBack = state::requestDismiss,
    )

    if (renderDialog) {
        LitHubUnsavedChangesDialogHost(
            state = state,
            title = title,
            message = message,
            keepEditingLabel = keepEditingLabel,
            discardLabel = discardLabel,
        )
    }
}

/**
 * Wraps full-screen authoring overlays in [LitHubPredictiveBackContainer] bound to [state].
 *
 * - Clean composers keep smooth predictive-back exit animations (`interceptExit = false`).
 * - Dirty composers intercept exit (`interceptExit = true`) and display [LitHubUnsavedChangesDialog].
 * - Submitting composers intercept exit and ignore dismiss requests without prompting.
 */
@Composable
fun LitHubGuardedPredictiveBackContainer(
    state: LitHubUnsavedChangesGuardState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showScrim: Boolean = true,
    dismissHandlesExit: Boolean = false,
    applyTransformToContent: Boolean = true,
    maxScaleDelta: Float = LitHubMotion.PredictiveBackScaleDelta,
    maxShiftFraction: Float = LitHubMotion.PredictiveBackShiftFraction,
    maxCornerRadius: Dp = LitHubMotion.PredictiveBackCornerRadius,
    maxShadowElevation: Dp = LitHubMotion.PredictiveBackShadowElevation,
    content: @Composable () -> Unit,
) {
    LitHubPredictiveBackContainer(
        enabled = enabled,
        onBack = state::requestDismiss,
        modifier = modifier,
        showScrim = showScrim,
        dismissHandlesExit = dismissHandlesExit,
        interceptExit = state.hasUnsavedChanges || state.isSubmitting,
        applyTransformToContent = applyTransformToContent,
        maxScaleDelta = maxScaleDelta,
        maxShiftFraction = maxShiftFraction,
        maxCornerRadius = maxCornerRadius,
        maxShadowElevation = maxShadowElevation,
        content = content,
    )

    LitHubUnsavedChangesDialogHost(state = state)
}
