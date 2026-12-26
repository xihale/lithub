package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubControlShape

/**
 * Minimum interactive touch target mandated by DESIGN.md §4.2.
 */
val LitHubMinTouchTargetSize: Dp = 48.dp

/**
 * Minimum spacing between adjacent 48dp touch targets in dense action clusters
 * on the 4dp baseline grid so neighboring hit boxes never overlap.
 */
val LitHubTouchTargetClusterSpacing: Dp = 4.dp

/**
 * Compact icon button that decouples its 48dp x 48dp interactive hit box from
 * the visual icon size inside it (e.g. 16dp–20dp).
 *
 * Uses flat 0dp [LitHubControlShape] geometry per DESIGN.md §4.1 and dims
 * [LocalContentColor] when disabled to match Material 3 icon button semantics.
 */
@Composable
fun LitHubIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val contentColor =
        if (enabled) {
            LocalContentColor.current
        } else {
            LocalContentColor.current.copy(alpha = 0.38f)
        }
    Box(
        modifier =
            modifier
                .sizeIn(
                    minWidth = LitHubMinTouchTargetSize,
                    minHeight = LitHubMinTouchTargetSize,
                ).clip(LitHubControlShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            content = content,
        )
    }
}

/**
 * Wraps a compact visual control (such as an inline tab, text action, or triage chip)
 * in a 48dp x 48dp minimum interactive hit box while keeping its visual surface compact.
 */
@Composable
fun LitHubTouchTarget(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    shape: Shape = LitHubControlShape,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .sizeIn(
                    minWidth = LitHubMinTouchTargetSize,
                    minHeight = LitHubMinTouchTargetSize,
                ).clip(shape)
                .clickable(
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                    onClick = onClick,
                ),
        contentAlignment = contentAlignment,
        content = content,
    )
}
