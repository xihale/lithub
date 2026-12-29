package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.SearchScope

private const val DISABLED_ROW_ALPHA = 0.55f

/**
 * Maps a [SearchScope] to its canonical icon across Today, Search, and shortcut surfaces.
 */
fun searchScopeIcon(scope: SearchScope): ImageVector =
    when (scope) {
        SearchScope.REPOSITORIES -> LitHubIcons.Folder
        SearchScope.USERS -> LitHubIcons.Person
        SearchScope.ISSUES -> LitHubIcons.IssueOpened
        SearchScope.PULL_REQUESTS -> LitHubIcons.GitPullRequest
        SearchScope.CODE -> LitHubIcons.Code
        SearchScope.COMMITS -> LitHubIcons.Commit
    }

/**
 * Shared trailing action cluster for ordered preset rows (saved searches, Today shortcuts,
 * and saved Inbox filters).
 *
 * Move Up and Move Down buttons remain persistently rendered in fixed columns using [enabled]
 * states so rapid reordering never shifts touch targets horizontally. All controls use
 * [LitHubIconButton] (`48.dp` minimum touch targets) separated by [LitHubTouchTargetClusterSpacing].
 */
@Composable
fun LitHubPresetRowActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    moveUpContentDescription: String,
    moveDownContentDescription: String,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    editContentDescription: String? = null,
    onDelete: (() -> Unit)? = null,
    deleteContentDescription: String? = null,
    onUnpin: (() -> Unit)? = null,
    unpinContentDescription: String? = null,
    reorderIconSize: Dp = 18.dp,
    actionIconSize: Dp = 18.dp,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
    ) {
        LitHubIconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(
                imageVector = LitHubIcons.KeyboardArrowUp,
                contentDescription = moveUpContentDescription,
                modifier = Modifier.size(reorderIconSize),
            )
        }
        LitHubIconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(
                imageVector = LitHubIcons.KeyboardArrowDown,
                contentDescription = moveDownContentDescription,
                modifier = Modifier.size(reorderIconSize),
            )
        }
        if (onEdit != null) {
            LitHubIconButton(onClick = onEdit) {
                Icon(
                    imageVector = LitHubIcons.Edit,
                    contentDescription = editContentDescription,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(actionIconSize),
                )
            }
        }
        if (onDelete != null) {
            LitHubIconButton(onClick = onDelete) {
                Icon(
                    imageVector = LitHubIcons.DeleteOutline,
                    contentDescription = deleteContentDescription,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(actionIconSize),
                )
            }
        }
        if (onUnpin != null) {
            LitHubIconButton(onClick = onUnpin) {
                Icon(
                    imageVector = LitHubIcons.Close,
                    contentDescription = unpinContentDescription,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(actionIconSize),
                )
            }
        }
    }
}

/**
 * Accessible toggleable row with merged [Role.Switch] semantics on the row container
 * and `onCheckedChange = null` on the trailing [Switch].
 */
@Composable
fun LitHubSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(vertical = 4.dp),
    hapticFeedback: Boolean = false,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LitHubMinTouchTargetSize)
                .alpha(if (enabled) 1f else DISABLED_ROW_ALPHA)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { next ->
                        if (hapticFeedback) {
                            if (next) haptics.toggleOn() else haptics.toggleOff()
                        }
                        onCheckedChange(next)
                    },
                ).padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}
