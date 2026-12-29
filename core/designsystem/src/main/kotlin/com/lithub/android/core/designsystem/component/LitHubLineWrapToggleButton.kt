package com.lithub.android.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme

@Composable
internal fun lineWrapToggleIconButtonColors(
    wrapped: Boolean,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
): IconButtonColors =
    if (wrapped) {
        IconButtonDefaults.iconButtonColors(
            containerColor = colorScheme.primaryContainer,
            contentColor = colorScheme.primary,
        )
    } else {
        IconButtonDefaults.iconButtonColors(
            contentColor = colorScheme.onSurfaceVariant,
        )
    }

/**
 * Shared icon-only toggle button for enabling or disabling line wrap in code, diff,
 * commit, log, and gist viewers.
 *
 * Exposes [ToggleableState] semantics with [Role.Button] inside a 48dp minimum touch target,
 * highlights the active state with [MaterialTheme.colorScheme.primaryContainer] and
 * [MaterialTheme.colorScheme.primary], and allows an optional [iconSize] override for
 * compact headers.
 */
@Composable
fun LitHubLineWrapToggleButton(
    wrapped: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = Dp.Unspecified,
) {
    IconButton(
        onClick = onToggle,
        modifier =
            modifier.semantics {
                toggleableState = ToggleableState(wrapped)
            },
        colors = lineWrapToggleIconButtonColors(wrapped = wrapped),
    ) {
        Icon(
            imageVector = LitHubIcons.WrapText,
            contentDescription =
                stringResource(
                    if (wrapped) {
                        R.string.designsystem_line_wrap_disable_cd
                    } else {
                        R.string.designsystem_line_wrap_enable_cd
                    },
                ),
            modifier = if (iconSize != Dp.Unspecified) Modifier.size(iconSize) else Modifier,
        )
    }
}

/**
 * Compact labeled variant of [LitHubLineWrapToggleButton] for quiet inline control strips
 * (such as the pull request diff sticky header).
 *
 * Uses [LitHubTouchTarget] with [Role.Button] and [ToggleableState] semantics, a decorative
 * 14dp icon (`contentDescription = null`), and animated tint between
 * [MaterialTheme.colorScheme.primary] and [LitHubTheme.extendedColors.textTertiary].
 */
@Composable
fun LitHubLineWrapLabeledToggleButton(
    wrapped: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val contentColor by animateColorAsState(
        targetValue =
            if (wrapped) {
                MaterialTheme.colorScheme.primary
            } else {
                extended.textTertiary
            },
        animationSpec = LitHubMotion.colorSpec(),
        label = "wrapPillContent",
    )

    LitHubTouchTarget(
        onClick = onToggle,
        modifier =
            modifier.semantics {
                toggleableState = ToggleableState(wrapped)
            },
        role = Role.Button,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.WrapText,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.designsystem_line_wrap_label),
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (wrapped) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color = contentColor,
            )
        }
    }
}
