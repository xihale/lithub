package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle

/**
 * Shared full-screen sheet scaffold providing:
 * - [LitHubPredictiveBackContainer] for consistent edge-swipe dismissal
 * - [Scaffold] with calm `background` container and caller-controlled content insets
 * - [LitHubTopAppBar] with [defaultLitHubTopAppBarWindowInsets] (status bar, display cutout,
 *   and zen status bar support)
 * - Standardized `titleMedium` SemiBold title with optional subtitle or custom [titleContent]
 * - Optional [topBarBanner] below the top bar and optional [snackbarHost]
 */
@Composable
fun LitHubFullScreenSheetScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleStyle: TextStyle = LitHubMonoMetaTextStyle,
    backEnabled: Boolean = true,
    interceptBackExit: Boolean = false,
    navigationIcon: ImageVector = LitHubIcons.ArrowBack,
    navigationContentDescription: String = stringResource(R.string.designsystem_action_back),
    navigationEnabled: Boolean = true,
    titleContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    topBarBanner: (@Composable ColumnScope.() -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    LitHubPredictiveBackContainer(
        enabled = backEnabled,
        interceptExit = interceptBackExit,
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = snackbarHost,
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        windowInsets = defaultLitHubTopAppBarWindowInsets(),
                        navigationIcon = {
                            IconButton(onClick = onBack, enabled = navigationEnabled) {
                                Icon(
                                    imageVector = navigationIcon,
                                    contentDescription = navigationContentDescription,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            if (titleContent != null) {
                                titleContent()
                            } else {
                                FullScreenSheetTopBarTitle(
                                    title = title,
                                    subtitle = subtitle,
                                    subtitleStyle = subtitleStyle,
                                )
                            }
                        },
                        actions = actions,
                    )
                    topBarBanner?.invoke(this)
                }
            },
            content = content,
        )
    }
}

@Composable
private fun FullScreenSheetTopBarTitle(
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
