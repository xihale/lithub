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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.model.GitHubError

private val LocalShimmerProgress = compositionLocalOf<State<Float>?> { null }

/**
 * Shares a single [rememberInfiniteTransition] across all descendant [LitHubShimmerBox]es
 * so an entire skeleton screen runs on ONE animation clock with zero recomposition.
 * When [LocalReducedMotion] is active, skips the infinite transition so placeholders stay static.
 */
@Composable
fun LitHubShimmerGroup(content: @Composable () -> Unit) {
    if (LocalReducedMotion.current) {
        CompositionLocalProvider(LocalShimmerProgress provides null, content = content)
        return
    }
    val transition = rememberInfiniteTransition(label = "lithubShimmerGroup")
    val progressState =
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
            infiniteRepeatable(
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
 * Renders a static [baseColor] fill without an infinite transition when [LocalReducedMotion] is active.
 */
@Composable
fun LitHubShimmerBox(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(0.dp)) {
    val extended = LitHubTheme.extendedColors
    val baseColor = extended.shimmerBase
    val reducedMotion = LocalReducedMotion.current

    if (reducedMotion) {
        Box(
            modifier =
            modifier
                .clip(shape)
                .drawWithCache {
                    onDrawBehind {
                        drawRect(color = baseColor)
                    }
                },
        )
        return
    }

    val highlightColor = extended.shimmerHighlight

    val progressState: State<Float> =
        LocalShimmerProgress.current ?: run {
            val transition = rememberInfiniteTransition(label = "lithubShimmer")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1250, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "lithubShimmerOffset",
            )
        }

    Box(
        modifier =
        modifier
            .clip(shape)
            .drawWithCache {
                val bandWidth = (size.width * 0.65f).coerceAtLeast(160f)
                val highlightBrush =
                    Brush.linearGradient(
                        colors =
                        listOf(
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
 * Edge-to-edge flat editorial list skeleton separated by quiet 0.5dp inset hairlines.
 * Powered by a single shared shimmer transition across all rows.
 */
@Composable
fun LitHubListSkeleton(itemCount: Int = 5, modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            repeat(itemCount) { index ->
                Row(
                    modifier =
                    Modifier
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
                            modifier =
                            Modifier
                                .fillMaxWidth(if (index % 2 == 0) 0.68f else 0.52f)
                                .height(14.dp),
                            shape = RoundedCornerShape(0.dp),
                        )
                        LitHubShimmerBox(
                            modifier =
                            Modifier
                                .fillMaxWidth(if (index % 3 == 0) 0.90f else 0.76f)
                                .height(11.dp),
                            shape = RoundedCornerShape(0.dp),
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
 * Flat edge-to-edge skeleton matching the Today screen layout:
 * Active PRs section + Pinned Repos section + Following Activity section.
 * Runs on a single shared shimmer clock with zero floating box padding.
 */
@Composable
fun LitHubTodaySkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            SkeletonSectionHeader(
                labelWidth = 0.24f,
                trailingWidth = 0.14f,
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 20.dp,
                    iconShape = CircleShape,
                    titleWidth =
                    if (index == 0) {
                        0.72f
                    } else if (index == 1) {
                        0.58f
                    } else {
                        0.64f
                    },
                    subtitleWidth = if (index == 0) 0.44f else 0.52f,
                    dividerIndent = 48.dp,
                    showDivider = index < 2,
                )
            }

            SkeletonSectionHeader(
                labelWidth = 0.28f,
                trailingWidth = null,
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 22.dp,
                    iconShape = RoundedCornerShape(0.dp),
                    titleWidth =
                    if (index == 0) {
                        0.46f
                    } else if (index == 1) {
                        0.56f
                    } else {
                        0.40f
                    },
                    subtitleWidth = if (index == 1) 0.80f else 0.66f,
                    dividerIndent = 16.dp,
                    showDivider = index < 2,
                )
            }

            SkeletonSectionHeader(
                labelWidth = 0.34f,
                trailingWidth = 0.15f,
            )
            repeat(3) { index ->
                SkeletonCompactRow(
                    iconSize = 30.dp,
                    iconShape = CircleShape,
                    titleWidth =
                    if (index == 0) {
                        0.76f
                    } else if (index == 1) {
                        0.62f
                    } else {
                        0.70f
                    },
                    subtitleWidth = if (index == 0) 0.50f else 0.38f,
                    dividerIndent = 58.dp,
                    showDivider = index < 2,
                )
            }
        }
    }
}

/**
 * Flat edge-to-edge skeleton matching the Repo overview hero section (owner/name, description, stats).
 */
@Composable
fun LitHubRepoHeroSkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier =
                Modifier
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
                        modifier =
                        Modifier
                            .fillMaxWidth(0.56f)
                            .height(18.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                }
                LitHubShimmerBox(
                    modifier =
                    Modifier
                        .fillMaxWidth(0.92f)
                        .height(12.dp),
                    shape = RoundedCornerShape(0.dp),
                )
                LitHubShimmerBox(
                    modifier =
                    Modifier
                        .fillMaxWidth(0.62f)
                        .height(12.dp),
                    shape = RoundedCornerShape(0.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubShimmerBox(
                        modifier =
                        Modifier
                            .width(64.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                    LitHubShimmerBox(
                        modifier =
                        Modifier
                            .width(64.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                    LitHubShimmerBox(
                        modifier =
                        Modifier
                            .width(56.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                }
            }
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }
    }
}

/**
 * Calm flat edge-to-edge markdown / README shimmer placeholder.
 */
@Composable
fun LitHubMarkdownSkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(
            modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.46f)
                    .height(20.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.88f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.62f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.36f)
                    .height(16.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.90f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(0.74f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
        }
    }
}

/**
 * Flat edge-to-edge code diff shimmer skeleton with tinted full-width `codeWell` blocks.
 */
@Composable
fun LitHubDiffSkeleton(hunkCount: Int = 2, modifier: Modifier = Modifier) {
    val lineWidths = floatArrayOf(0.58f, 0.82f, 0.66f, 0.44f, 0.78f, 0.52f, 0.70f)
    val extended = LitHubTheme.extendedColors
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            repeat(hunkCount) { hunk ->
                Box(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    LitHubShimmerBox(
                        modifier =
                        Modifier
                            .fillMaxWidth(if (hunk == 0) 0.52f else 0.44f)
                            .height(14.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                }
                Column(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.codeWell)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lineWidths.forEachIndexed { i, width ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LitHubShimmerBox(
                                modifier =
                                Modifier
                                    .width(24.dp)
                                    .height(10.dp),
                                shape = RoundedCornerShape(0.dp),
                            )
                            LitHubShimmerBox(
                                modifier =
                                Modifier
                                    .fillMaxWidth(((width + (hunk * 0.07f)) % 0.88f).coerceAtLeast(0.28f))
                                    .height(11.dp),
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                        if (i == lineWidths.lastIndex) {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
                if (hunk < hunkCount - 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun SkeletonSectionHeader(labelWidth: Float, trailingWidth: Float?, modifier: Modifier = Modifier) {
    Row(
        modifier =
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubShimmerBox(
            modifier =
            Modifier
                .fillMaxWidth(labelWidth)
                .height(10.dp),
            shape = RoundedCornerShape(0.dp),
        )
        if (trailingWidth != null) {
            LitHubShimmerBox(
                modifier =
                Modifier
                    .fillMaxWidth(trailingWidth)
                    .height(10.dp),
                shape = RoundedCornerShape(0.dp),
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
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    modifier =
                    Modifier
                        .fillMaxWidth(titleWidth)
                        .height(13.dp),
                    shape = RoundedCornerShape(0.dp),
                )
                LitHubShimmerBox(
                    modifier =
                    Modifier
                        .fillMaxWidth(subtitleWidth)
                        .height(10.dp),
                    shape = RoundedCornerShape(0.dp),
                )
            }
        }
        if (showDivider) {
            LitHubHairlineDivider(startIndent = dividerIndent, endIndent = 16.dp)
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
        modifier =
        modifier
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
                shape = RoundedCornerShape(0.dp),
                colors =
                ButtonDefaults.filledTonalButtonColors(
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
 * Flat, editorial error state sitting directly on the canvas with optional retry action,
 * accepting a typed [GitHubError] resolved dynamically for the active locale.
 */
@Composable
fun LitHubErrorState(
    error: GitHubError,
    title: String = stringResource(R.string.designsystem_error_title),
    retryLabel: String = stringResource(R.string.designsystem_error_retry),
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LitHubErrorState(
        message = error.asString(),
        title = title,
        retryLabel = retryLabel,
        onRetry = onRetry,
        modifier = modifier,
    )
}

/**
 * Flat, editorial error state sitting directly on the canvas with optional retry action.
 */
@Composable
fun LitHubErrorState(
    message: String,
    title: String = stringResource(R.string.designsystem_error_title),
    retryLabel: String = stringResource(R.string.designsystem_error_retry),
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
        modifier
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
            val contrast = LitHubTheme.themeContrast
            OutlinedButton(
                onClick = onRetry,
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
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * Compact inline sync-failure banner shown above cached content when a refresh or
 * pagination request fails while stale data remains visible.
 */
@Composable
fun LitHubSyncErrorBanner(
    message: String,
    title: String = "Sync failed",
    retryLabel: String = "Retry",
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extended.coral,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(retryLabel)
                }
            }
        }
    }
}

/**
 * Mutually exclusive visual states for a loadable section so loading, empty-with-error,
 * cached-with-error, genuine empty, and normal content never contradict each other.
 */
enum class LitHubLoadableSectionState {
    LOADING,
    ERROR_EMPTY,
    CONTENT_WITH_ERROR,
    EMPTY,
    CONTENT,
}

/**
 * Resolves the single active [LitHubLoadableSectionState] from loading, emptiness, and error flags.
 */
fun resolveLoadableSectionState(
    isLoading: Boolean,
    isEmpty: Boolean,
    errorMessage: String?,
): LitHubLoadableSectionState = when {
    isLoading && isEmpty -> LitHubLoadableSectionState.LOADING
    !errorMessage.isNullOrBlank() && isEmpty -> LitHubLoadableSectionState.ERROR_EMPTY
    !errorMessage.isNullOrBlank() -> LitHubLoadableSectionState.CONTENT_WITH_ERROR
    isEmpty -> LitHubLoadableSectionState.EMPTY
    else -> LitHubLoadableSectionState.CONTENT
}

/**
 * Shared state container enforcing mutual exclusion between loading, empty-with-error
 * ([LitHubErrorState]), cached-with-error ([LitHubSyncErrorBanner] plus content),
 * genuine empty ([LitHubEmptyState]), and normal content.
 */
@Composable
fun LitHubLoadableSection(
    isLoading: Boolean,
    isEmpty: Boolean,
    errorMessage: String?,
    onRetry: (() -> Unit)? = null,
    errorTitle: String = "Something went wrong",
    bannerTitle: String = "Sync failed",
    retryLabel: String = "Retry",
    modifier: Modifier = Modifier,
    loadingContent: @Composable () -> Unit,
    emptyContent: @Composable () -> Unit,
    errorContent: @Composable (message: String) -> Unit = { message ->
        LitHubErrorState(
            title = errorTitle,
            message = message,
            retryLabel = retryLabel,
            onRetry = onRetry,
        )
    },
    errorBannerContent: @Composable (message: String) -> Unit = { message ->
        LitHubSyncErrorBanner(
            title = bannerTitle,
            message = message,
            retryLabel = retryLabel,
            onRetry = onRetry,
        )
    },
    content: @Composable () -> Unit,
) {
    val state =
        resolveLoadableSectionState(
            isLoading = isLoading,
            isEmpty = isEmpty,
            errorMessage = errorMessage,
        )
    Column(modifier = modifier) {
        when (state) {
            LitHubLoadableSectionState.LOADING -> loadingContent()
            LitHubLoadableSectionState.ERROR_EMPTY -> errorContent(errorMessage.orEmpty())
            LitHubLoadableSectionState.CONTENT_WITH_ERROR -> {
                errorBannerContent(errorMessage.orEmpty())
                content()
            }
            LitHubLoadableSectionState.EMPTY -> emptyContent()
            LitHubLoadableSectionState.CONTENT -> content()
        }
    }
}
