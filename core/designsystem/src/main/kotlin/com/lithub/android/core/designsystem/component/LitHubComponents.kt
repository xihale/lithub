package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme

enum class LitHubStatusTone {
    OPEN,
    MERGED,
    CLOSED,
    DRAFT,
    WARNING,
    INFO,
    NEUTRAL,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Modifier.lithubPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.985f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "lithubPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun LitHubGroupedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val shape = MaterialTheme.shapes.large // 14dp
    val border = BorderStroke(0.5.dp, extended.cardBorder)

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .lithubPressScale(interactionSource),
            shape = shape,
            color = extended.cardSurface,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            interactionSource = interactionSource,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = extended.cardSurface,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun LitHubHairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 16.dp,
    endIndent: Dp = 16.dp,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent, end = endIndent),
        thickness = 0.5.dp,
        color = LitHubTheme.extendedColors.hairline,
    )
}

@Composable
fun LitHubSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun LitHubStatusPill(
    label: String,
    tone: LitHubStatusTone,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val (container, content) = when (tone) {
        LitHubStatusTone.OPEN -> extended.emeraldContainer to extended.emerald
        LitHubStatusTone.MERGED -> extended.purpleContainer to extended.purple
        LitHubStatusTone.CLOSED -> extended.coralContainer to extended.coral
        LitHubStatusTone.DRAFT -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
        LitHubStatusTone.WARNING -> extended.amberContainer to extended.amber
        LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        LitHubStatusTone.NEUTRAL -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LitHubCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
    softWrap: Boolean = false,
    textStyle: TextStyle = LitHubCodeTextStyle,
) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(10.dp)
    val scrollModifier = if (softWrap) Modifier else Modifier.horizontalScroll(rememberScrollState())

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.codeWell)
            .border(0.5.dp, extended.hairline, shape)
            .then(scrollModifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = code,
            style = textStyle,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = softWrap,
        )
    }
}

@Composable
fun LitHubFloatingDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .heightIn(min = 52.dp),
        shape = CircleShape,
        color = extended.cardSurface,
        border = BorderStroke(0.5.dp, extended.hairline),
        shadowElevation = 2.dp,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun LitHubSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Snackbar(
        snackbarData = snackbarData,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        containerColor = MaterialTheme.colorScheme.onSurface,
        contentColor = extended.cardSurface,
        actionColor = MaterialTheme.colorScheme.primaryContainer,
        dismissActionContentColor = extended.cardSurface,
    )
}
