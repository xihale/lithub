package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme

private val LocalShimmerProgress = compositionLocalOf<State<Float>?> { null }

/**
 * Shares a single [rememberInfiniteTransition] across all descendant [LitHubShimmerBox]es
 * so an entire skeleton screen runs on ONE animation clock with zero recomposition.
 */
@Composable
fun LitHubShimmerGroup(
    content: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "lithubShimmerGroup")
    val progressState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lithubShimmerGroupOffset",
    )
    CompositionLocalProvider(LocalShimmerProgress provides progressState, content = content)
}

/**
 * Calm, tonal shimmer placeholder box. Reads animation state strictly in the draw phase
 * via [drawWithCache] with zero composition-phase reads and zero per-frame Brush allocations.
 */
@Composable
fun LitHubShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(4.dp),
) {
    val extended = LitHubTheme.extendedColors
    val baseColor = extended.shimmerBase
    val highlightColor = extended.shimmerHighlight

    val progressState: State<Float> = LocalShimmerProgress.current ?: run {
        val transition = rememberInfiniteTransition(label = "lithubShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "lithubShimmerOffset",
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val bandWidth = (size.width * 0.65f).coerceAtLeast(160f)
                val highlightBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        highlightColor,
                        Color.Transparent,
                    ),
                    start = Offset.Zero,
                    end = Offset(x = bandWidth, y = size.height * 0.35f),
                )
                onDrawBehind {
                    drawRect(color = baseColor)
                    val progress = progressState.value
                    val offsetX = progress * (size.width + bandWidth) - bandWidth
                    translate(left = offsetX) {
                        drawRect(
                            brush = highlightBrush,
                            size = Size(width = bandWidth, height = size.height),
                        )
                    }
                }
            },
    )
}

/**
 * Edge-to-edge flat architectural list skeleton separated by 0.5dp hairlines.
 * Powered by a single shared shimmer transition across all rows.
 */
@Composable
fun LitHubListSkeleton(
    itemCount: Int = 5,
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            repeat(itemCount) { index ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubShimmerBox(
                        modifier = Modifier.size(34.dp),
                        shape = CircleShape,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LitHubShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(if (index % 2 == 0) 0.68f else 0.52f)
                                .height(14.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                        LitHubShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(if (index % 3 == 0) 0.90f else 0.76f)
                                .height(11.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                    }
                }
                if (index < itemCount - 1) {
                    LitHubHairlineDivider(startIndent = 62.dp, endIndent = 16.dp)
                }
            }
        }
    }
}

/**
 * Architectural skeleton matching the Today screen layout:
 * Active PRs section + Pinned Repos section + Following Activity section.
 * Runs on a single shared shimmer clock with zero recomposition.
 */
@Composable
fun LitHubTodaySkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            // ACTIVE PRS section
            SkeletonSectionHeader(
                labelWidth = 0.24f,
                trailingWidth = 0.14f,
                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 20.dp,
                    iconShape = CircleShape,
                    titleWidth = if (index == 0) 0.72f else if (index == 1) 0.58f else 0.64f,
                    subtitleWidth = if (index == 0) 0.44f else 0.52f,
                    dividerIndent = 46.dp,
                    showDivider = index < 2,
                )
            }

            // PINNED / REPOS section
            SkeletonSectionHeader(
                labelWidth = 0.28f,
                trailingWidth = null,
                modifier = Modifier.padding(top = 18.dp, bottom = 2.dp),
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 22.dp,
                    iconShape = RoundedCornerShape(6.dp),
                    titleWidth = if (index == 0) 0.46f else if (index == 1) 0.56f else 0.40f,
                    subtitleWidth = if (index == 1) 0.80f else 0.66f,
                    dividerIndent = 16.dp,
                    showDivider = index < 2,
                )
            }

            // FOLLOWING ACTIVITY section
            SkeletonSectionHeader(
                labelWidth = 0.34f,
                trailingWidth = 0.15f,
                modifier = Modifier.padding(top = 18.dp, bottom = 2.dp),
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 30.dp,
                    iconShape = CircleShape,
                    titleWidth = if (index == 0) 0.76f else if (index == 1) 0.62f else 0.70f,
                    subtitleWidth = if (index == 0) 0.50f else 0.38f,
                    dividerIndent = 56.dp,
                    showDivider = index < 2,
                )
            }
        }
    }
}

/**
 * Architectural skeleton matching the Repo overview hero card (owner/name, description, stats).
 */
@Composable
fun LitHubRepoHeroSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LitHubShimmerBox(
                        modifier = Modifier.size(28.dp),
                        shape = CircleShape,
                    )
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .height(18.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(12.dp),
                    shape = RoundedCornerShape(4.dp),
                )
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(12.dp),
                    shape = RoundedCornerShape(4.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubShimmerBox(
                        modifier = Modifier
                            .width(64.dp)
                            .height(22.dp),
                        shape = RoundedCornerShape(11.dp),
                    )
                    LitHubShimmerBox(
                        modifier = Modifier
                            .width(64.dp)
                            .height(22.dp),
                        shape = RoundedCornerShape(11.dp),
                    )
                    LitHubShimmerBox(
                        modifier = Modifier
                            .width(56.dp)
                            .height(22.dp),
                        shape = RoundedCornerShape(11.dp),
                    )
                }
            }
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        }
    }
}

/**
 * Calm markdown / README shimmer placeholder with heading and varied paragraph lines.
 */
@Composable
fun LitHubMarkdownSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.46f)
                    .height(20.dp),
                shape = RoundedCornerShape(4.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .height(16.dp),
                shape = RoundedCornerShape(4.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.74f)
                    .height(12.dp),
                shape = RoundedCornerShape(4.dp),
            )
        }
    }
}

/**
 * Shimmer skeleton matching a code diff review surface (hunk header + varied code lines).
 */
@Composable
fun LitHubDiffSkeleton(
    hunkCount: Int = 2,
    modifier: Modifier = Modifier,
) {
    val lineWidths = floatArrayOf(0.58f, 0.82f, 0.66f, 0.44f, 0.78f, 0.52f, 0.70f)
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            repeat(hunkCount) { hunk ->
                // Hunk header band
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(if (hunk == 0) 0.52f else 0.44f)
                            .height(14.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lineWidths.forEachIndexed { i, width ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LitHubShimmerBox(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(10.dp),
                                shape = RoundedCornerShape(3.dp),
                            )
                            LitHubShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(((width + (hunk * 0.07f)) % 0.88f).coerceAtLeast(0.28f))
                                    .height(11.dp),
                                shape = RoundedCornerShape(3.dp),
                            )
                        }
                        if (i == lineWidths.lastIndex) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
                if (hunk < hunkCount - 1) {
                    LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            }
        }
    }
}

@Composable
private fun SkeletonSectionHeader(
    labelWidth: Float,
    trailingWidth: Float?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubShimmerBox(
            modifier = Modifier
                .fillMaxWidth(labelWidth)
                .height(10.dp),
            shape = RoundedCornerShape(3.dp),
        )
        if (trailingWidth != null) {
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(trailingWidth)
                    .height(10.dp),
                shape = RoundedCornerShape(3.dp),
            )
        }
    }
}

@Composable
private fun SkeletonCompactRow(
    iconSize: androidx.compose.ui.unit.Dp,
    iconShape: Shape,
    titleWidth: Float,
    subtitleWidth: Float,
    dividerIndent: androidx.compose.ui.unit.Dp,
    showDivider: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubShimmerBox(
                modifier = Modifier.size(iconSize),
                shape = iconShape,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(titleWidth)
                        .height(13.dp),
                    shape = RoundedCornerShape(4.dp),
                )
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(subtitleWidth)
                        .height(10.dp),
                    shape = RoundedCornerShape(4.dp),
                )
            }
        }
        if (showDivider) {
            LitHubHairlineDivider(startIndent = dividerIndent)
        }
    }
}

/**
 * Flat, editorial empty state sitting directly on the canvas with optional action button.
 */
@Composable
fun LitHubEmptyState(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = LitHubIcons.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(28.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * Flat, editorial error state sitting directly on the canvas with optional retry action.
 */
@Composable
fun LitHubErrorState(
    message: String,
    title: String = "Something went wrong",
    retryLabel: String = "Try again",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.ErrorOutline,
            contentDescription = null,
            tint = extended.coral.copy(alpha = 0.85f),
            modifier = Modifier.size(28.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, extended.cardBorder),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
