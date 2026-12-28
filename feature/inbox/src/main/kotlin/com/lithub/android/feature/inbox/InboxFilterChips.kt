package com.lithub.android.feature.inbox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.ImmutableList

@Composable
internal fun InboxRepositoryFilterChip(
    availableRepos: ImmutableList<String>,
    selectedRepo: String?,
    onSelectRepo: (String?) -> Unit,
    modifier: Modifier = Modifier,
    maxLabelWidth: Dp = 160.dp,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        LitHubFilterChip(
            selected = selectedRepo != null,
            onClick = { menuExpanded = true },
            label = {
                Text(
                    text = selectedRepo?.substringAfter('/') ?: stringResource(R.string.inbox_filter_repository),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = maxLabelWidth),
                )
            },
            leadingIcon = {
                Icon(imageVector = LitHubIcons.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            trailingIcon = { FilterDropdownArrowIcon() },
        )
        LitHubDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            LitHubDropdownMenuItem(
                text = stringResource(R.string.inbox_filter_all_repositories),
                onClick = {
                    menuExpanded = false
                    onSelectRepo(null)
                },
                trailingIcon = filterCheckIconOrNull(selected = selectedRepo == null),
            )
            availableRepos.forEach { repo ->
                LitHubDropdownMenuItem(
                    text = repo,
                    onClick = {
                        menuExpanded = false
                        onSelectRepo(repo)
                    },
                    trailingIcon = filterCheckIconOrNull(selected = selectedRepo == repo),
                )
            }
        }
    }
}

@Composable
internal fun InboxReasonFilterChip(
    selectedReason: NotificationReason?,
    onSelectReason: (NotificationReason?) -> Unit,
    modifier: Modifier = Modifier,
    maxLabelWidth: Dp = Dp.Unspecified,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        LitHubFilterChip(
            selected = selectedReason != null,
            onClick = { menuExpanded = true },
            label = {
                Text(
                    text = selectedReason?.localizedFilterLabel() ?: stringResource(R.string.inbox_filter_reason),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (maxLabelWidth != Dp.Unspecified) Modifier.widthIn(max = maxLabelWidth) else Modifier,
                )
            },
            trailingIcon = { FilterDropdownArrowIcon() },
        )
        LitHubDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            LitHubDropdownMenuItem(
                text = stringResource(R.string.inbox_filter_all_reasons),
                onClick = {
                    menuExpanded = false
                    onSelectReason(null)
                },
                trailingIcon = filterCheckIconOrNull(selected = selectedReason == null),
            )
            NotificationReason.entries.forEach { reason ->
                LitHubDropdownMenuItem(
                    text = reason.localizedFilterLabel(),
                    onClick = {
                        menuExpanded = false
                        onSelectReason(reason)
                    },
                    trailingIcon = filterCheckIconOrNull(selected = selectedReason == reason),
                )
            }
        }
    }
}

@Composable
private fun FilterDropdownArrowIcon() {
    Icon(imageVector = LitHubIcons.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
}

private fun filterCheckIconOrNull(selected: Boolean): (@Composable () -> Unit)? =
    if (selected) {
        { Icon(imageVector = LitHubIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
    } else {
        null
    }
