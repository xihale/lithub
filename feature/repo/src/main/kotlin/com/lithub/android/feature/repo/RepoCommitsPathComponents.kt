package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.designsystem.R as DesignSystemR

@Composable
internal fun CommitsPathFilterBar(
    pathFilter: String,
    onClear: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubFilterChip(
            selected = true,
            onClick = onClear,
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Description,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.repo_commits_path_filter_label, pathFilter),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        LitHubFilterChip(
            selected = false,
            onClick = onClear,
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Close,
                    contentDescription = stringResource(R.string.repo_commits_clear_path_filter_cd),
                    modifier = Modifier.size(16.dp),
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.repo_action_clear),
                    maxLines = 1,
                )
            },
        )
    }
}

@Composable
internal fun CommitsEmptyErrorState(
    error: GitHubError,
    onRetry: () -> Unit,
    onOpenInBrowser: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LitHubErrorState(
            error = error,
            onRetry = onRetry,
        )
        if (onOpenInBrowser != null) {
            OutlinedButton(
                onClick = onOpenInBrowser,
                shape = RoundedCornerShape(0.dp),
                border =
                    BorderStroke(
                        if (contrast == ThemeContrast.HIGH) 1.dp else 0.5.dp,
                        extended.cardBorder,
                    ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = extended.cardSurface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(DesignSystemR.string.designsystem_action_open_in_browser),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
