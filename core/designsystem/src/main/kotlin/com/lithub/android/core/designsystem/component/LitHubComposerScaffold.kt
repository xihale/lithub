package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle

/**
 * Shared full-screen modal composer scaffold providing:
 * - [LitHubPredictiveBackContainer] with `enabled = !isSubmitting` and `interceptExit = hasUnsavedChanges`
 * - [LitHubTopAppBar] with standardized [LitHubIcons.Close] navigation icon disabled while submitting
 * - [LitHubUnsavedChangesDialog] confirmation when exiting with unsaved edits
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    actions: @Composable RowScope.() -> Unit = {},
    closeContentDescription: String = stringResource(R.string.designsystem_action_close),
    content: @Composable (PaddingValues) -> Unit,
) {
    val guard = rememberLitHubUnsavedDraftGuard(
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = isSubmitting,
        onConfirmExit = onDismiss,
        interceptSystemBack = false,
    )

    LitHubPredictiveBackContainer(
        enabled = !isSubmitting,
        interceptExit = hasUnsavedChanges,
        onBack = guard::requestExit,
        modifier = modifier.fillMaxSize(),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = guard::requestExit, enabled = !isSubmitting) {
                                Icon(
                                    imageVector = LitHubIcons.Close,
                                    contentDescription = closeContentDescription,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = { ComposerTopBarTitle(title = title, subtitle = subtitle, subtitleStyle = subtitleStyle) },
                        actions = actions,
                    )
                    if (showTopDivider) {
                        LitHubHairlineDivider()
                    }
                }
            },
            content = content,
        )
    }
}

@Composable
private fun ComposerTopBarTitle(
    title: String,
    subtitle: String?,
    subtitleStyle: TextStyle,
) {
    if (subtitle.isNullOrBlank()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = subtitleStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
