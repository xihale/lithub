package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
    shape: Shape = RoundedCornerShape(8.dp),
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
 * Grouped-card list skeleton matching LitHub's Things 3 card rhythm.
 * Powered by a single shared shimmer transition across all rows.
 */
@Composable
fun LitHubListSkeleton(
    itemCount: Int = 5,
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        LitHubGroupedCard(
            modifier = modifier,
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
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
                            shape = RoundedCornerShape(6.dp),
                        )
                        LitHubShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(if (index % 3 == 0) 0.90f else 0.76f)
                                .height(11.dp),
                            shape = RoundedCornerShape(6.dp),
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
 * Calm Things 3 empty state card with optional action button.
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
    val extended = LitHubTheme.extendedColors
    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(extended.surfaceInset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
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
                    shape = RoundedCornerShape(10.dp),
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
}

/**
 * Calm error state card with optional retry action.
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
    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(extended.coralContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LitHubIcons.ErrorOutline,
                    contentDescription = null,
                    tint = extended.coral,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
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
                FilledTonalButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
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
}
