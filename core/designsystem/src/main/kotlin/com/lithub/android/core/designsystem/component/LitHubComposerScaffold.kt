package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle

/**
 * Shared full-screen modal composer scaffold layered on [LitHubFullScreenSheetScaffold], providing:
 * - [LitHubPredictiveBackContainer] with `enabled = !isSubmitting` and `interceptExit = hasUnsavedChanges`
 * - [LitHubBackHandler] fall-through lock while `isSubmitting == true`
 * - [LitHubTopAppBar] with standardized [LitHubIcons.Close] navigation icon disabled while submitting
 * - [LitHubUnsavedChangesDialog] confirmation when exiting with unsaved edits
 */
@Composable
fun LitHubComposerScaffold(
    title: String,
    hasUnsavedChanges: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleStyle: TextStyle = LitHubMonoMetaTextStyle,
    showTopDivider: Boolean = false,
    topBarBanner: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    closeContentDescription: String = stringResource(R.string.designsystem_action_close),
    draftGuard: LitHubUnsavedDraftGuardState =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasUnsavedChanges,
            isSubmitting = isSubmitting,
            onConfirmExit = onDismiss,
            interceptSystemBack = isSubmitting,
        ),
    content: @Composable (PaddingValues) -> Unit,
) {
    LitHubFullScreenSheetScaffold(
        title = title,
        onBack = draftGuard::requestExit,
        modifier = modifier,
        subtitle = subtitle,
        subtitleStyle = subtitleStyle,
        backEnabled = !isSubmitting,
        interceptBackExit = hasUnsavedChanges,
        navigationIcon = LitHubIcons.Close,
        navigationContentDescription = closeContentDescription,
        navigationEnabled = !isSubmitting,
        actions = actions,
        topBarBanner =
            topBarBanner
                ?: if (showTopDivider) {
                    { LitHubHairlineDivider() }
                } else {
                    null
                },
        content = content,
    )
}
