package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val StatusPillShape = RectangleShape

enum class LitHubStatusTone {
    OPEN,
    MERGED,
    CLOSED,
    DRAFT,
    WARNING,
    INFO,
    NEUTRAL,
}

/**
 * Lightweight [ModifierNodeElement] press scale without deprecated `composed {}` overhead,
 * preserving Compose skipping inside `LazyColumn`s.
 */
fun Modifier.lithubPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.985f,
): Modifier = this then PressScaleElement(interactionSource, pressedScale)

private data class PressScaleElement(
    val interactionSource: InteractionSource,
    val pressedScale: Float,
) : ModifierNodeElement<PressScaleNode>() {
    override fun create(): PressScaleNode = PressScaleNode(interactionSource, pressedScale)

    override fun update(node: PressScaleNode) {
        node.updateParams(interactionSource, pressedScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "lithubPressScale"
        properties["pressedScale"] = pressedScale
    }
}

private class PressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float,
) : Modifier.Node(),
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode {
    private val scale = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    fun updateParams(
        newSource: InteractionSource,
        newPressedScale: Float,
    ) {
        pressedScale = newPressedScale
        if (interactionSource != newSource) {
            interactionSource = newSource
            if (isAttached) {
                startCollecting()
            }
        }
    }

    private fun startCollecting() {
        collectJob?.cancel()
        collectJob =
            coroutineScope.launch {
                if (scale.value != 1f) {
                    scale.snapTo(1f)
                }
                interactionSource.interactions.collect { interaction ->
                    val reducedMotion = isAttached && currentValueOf(LocalReducedMotion)
                    when (interaction) {
                        is PressInteraction.Press -> {
                            if (reducedMotion) {
                                if (scale.value != 1f) {
                                    launch { scale.snapTo(1f) }
                                }
                            } else {
                                launch { scale.animateTo(pressedScale, LitHubMotion.PressScaleSpec) }
                            }
                        }
                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            if (reducedMotion) {
                                if (scale.value != 1f) {
                                    launch { scale.snapTo(1f) }
                                }
                            } else {
                                launch { scale.animateTo(1f, LitHubMotion.PressScaleSpec) }
                            }
                        }
                    }
                }
            }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val reducedMotion = currentValueOf(LocalReducedMotion)
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val currentScale = if (reducedMotion) 1f else scale.value
                scaleX = currentScale
                scaleY = currentScale
            }
        }
    }
}

/**
 * Enforces a minimum interactive touch target (default 48×48dp per DESIGN.md §4.2)
 * using a lightweight [ModifierNodeElement] without deprecated `composed {}` wrappers.
 *
 * Applies minimum constraints so downstream clickable/semantics nodes measure at least
 * [minWidth] × [minHeight], and centers smaller children inside the expanded touch bounds.
 */
fun Modifier.litHubMinTouchTarget(
    minWidth: Dp = LitHubMinTouchTargetSize,
    minHeight: Dp = LitHubMinTouchTargetSize,
): Modifier = this then LitHubMinTouchTargetElement(minWidth, minHeight)

private data class LitHubMinTouchTargetElement(
    val minWidth: Dp,
    val minHeight: Dp,
) : ModifierNodeElement<LitHubMinTouchTargetNode>() {
    override fun create(): LitHubMinTouchTargetNode = LitHubMinTouchTargetNode(minWidth, minHeight)

    override fun update(node: LitHubMinTouchTargetNode) {
        node.minWidth = minWidth
        node.minHeight = minHeight
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "litHubMinTouchTarget"
        properties["minWidth"] = minWidth
        properties["minHeight"] = minHeight
    }
}

private class LitHubMinTouchTargetNode(
    var minWidth: Dp,
    var minHeight: Dp,
) : Modifier.Node(),
    LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val targetMinWidth = minWidth.roundToPx()
        val targetMinHeight = minHeight.roundToPx()
        val wrappedConstraints =
            Constraints(
                minWidth = targetMinWidth.coerceIn(constraints.minWidth, constraints.maxWidth),
                maxWidth = constraints.maxWidth,
                minHeight = targetMinHeight.coerceIn(constraints.minHeight, constraints.maxHeight),
                maxHeight = constraints.maxHeight,
            )
        val placeable = measurable.measure(wrappedConstraints)
        val width = maxOf(placeable.width, targetMinWidth.coerceAtMost(constraints.maxWidth))
        val height = maxOf(placeable.height, targetMinHeight.coerceAtMost(constraints.maxHeight))
        return layout(width, height) {
            val x = ((width - placeable.width) / 2f).roundToInt()
            val y = ((height - placeable.height) / 2f).roundToInt()
            placeable.placeRelative(x, y)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int,
    ): Int = maxOf(measurable.minIntrinsicWidth(height), minWidth.roundToPx())

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurable: IntrinsicMeasurable,
        height: Int,
    ): Int = maxOf(measurable.maxIntrinsicWidth(height), minWidth.roundToPx())

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int,
    ): Int = maxOf(measurable.minIntrinsicHeight(width), minHeight.roundToPx())

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurable: IntrinsicMeasurable,
        width: Int,
    ): Int = maxOf(measurable.maxIntrinsicHeight(width), minHeight.roundToPx())
}

/**
 * Compact icon action button rendering a configurable visual icon (such as 13dp or 18dp)
 * centered inside a guaranteed 48×48dp touch target with [Role.Button] semantics.
 */
@Composable
fun LitHubIconActionButton(
    imageVector: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconSize: Dp = 18.dp,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledTint: Color = tint.copy(alpha = 0.38f),
    onClickLabel: String? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .litHubMinTouchTarget()
                .clip(LitHubControlShape)
                .clickable(
                    interactionSource = resolvedInteractionSource,
                    indication = ripple(bounded = true),
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = if (enabled) tint else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Compact inline interactive container for text tabs, text buttons, and filter pills.
 * Enforces a minimum 48×48dp touch target without inflating inner visual pill or label height.
 */
@Composable
fun LitHubInlineAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClickLabel: String? = null,
    shape: Shape = LitHubControlShape,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.Center,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .litHubMinTouchTarget()
                .clip(shape)
                .clickable(
                    interactionSource = resolvedInteractionSource,
                    indication = ripple(bounded = true),
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                    onClick = onClick,
                ).padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content,
    )
}

@Composable
fun LitHubGroupedCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val contentModifier =
        Modifier
            .fillMaxWidth()
            .padding(contentPadding)
    val surfaceColor = MaterialTheme.colorScheme.background

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = surfaceColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            border = null,
            interactionSource = interactionSource,
        ) {
            Column(modifier = contentModifier, content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = surfaceColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            border = null,
        ) {
            Column(modifier = contentModifier, content = content)
        }
    }
}

/**
 * Unified Things 3 editorial screen header shared across top-level tabs.
 */
@Composable
fun LitHubScreenHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        }
    }
}

/**
 * Unified repository row shared across Today, Explore, Profile, and UserProfile.
 * When [showOwner] is true, displays the 18dp owner avatar + `owner / name`.
 * When [showOwner] is false (e.g., on a user's own profile lists), omits the repeated
 * owner avatar and prefix and renders the crisp repository name aligned at 16dp.
 */
@Composable
fun LitHubRepoRow(
    owner: String,
    name: String,
    ownerAvatarUrl: String?,
    description: String?,
    language: String?,
    starsCount: Int,
    forksCount: Int,
    updatedAt: String?,
    onClick: () -> Unit,
    onOwnerClick: (() -> Unit)? = null,
    showOwner: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val zenMode = LitHubTheme.zenMode
    val hideSocialMetrics = zenMode.isHideSocialMetricsActive
    val minimalistUi = zenMode.isMinimalistUiActive
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textTertiary = extended.textTertiary
    val showLanguage = !language.isNullOrBlank() && !language.equals("Unknown", ignoreCase = true)
    val formattedUpdatedAt =
        updatedAt?.takeIf { it.isNotBlank() }?.let { rememberFormattedRelativeTime(it) }.orEmpty()
    val formattedStars = remember(starsCount) { formatCompactCount(starsCount) }
    val formattedForks = remember(forksCount) { if (forksCount > 0) formatCompactCount(forksCount) else "" }
    val baseTitleStyle = MaterialTheme.typography.titleMedium
    val standaloneRepoTitleStyle =
        remember(baseTitleStyle) {
            baseTitleStyle.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    val titleText =
        remember(owner, name, showOwner, onSurface, onSurfaceVariant, textTertiary) {
            if (!showOwner) {
                null
            } else {
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = onSurfaceVariant,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    ) {
                        append(owner)
                    }
                    withStyle(
                        SpanStyle(
                            color = textTertiary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                    ) {
                        append("/")
                    }
                    withStyle(
                        SpanStyle(
                            color = onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    ) {
                        append(name)
                    }
                }
            }
        }

    val hasClickableOwner = showOwner && titleText != null && onOwnerClick != null

    val rowContent: @Composable (Modifier) -> Unit = { columnModifier ->
        Column(
            modifier =
                columnModifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (minimalistUi) 4.dp else 6.dp),
        ) {
            if (showOwner && titleText != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasClickableOwner) {
                        Spacer(modifier = Modifier.size(18.dp))
                    } else {
                        LitHubAvatar(
                            avatarUrl = ownerAvatarUrl,
                            fallbackName = owner,
                            size = 18.dp,
                            onClick = null,
                        )
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Text(
                    text = name,
                    style = standaloneRepoTitleStyle,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!description.isNullOrBlank()) {
                Text(
                    text = description.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariant,
                    maxLines = if (minimalistUi) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showLanguage) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            LitHubLanguageDot(language = language, size = 8.dp)
                            Text(
                                text = language,
                                style = LitHubMetaTextStyle,
                                color = onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (!hideSocialMetrics) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.StarBorder,
                                contentDescription = null,
                                tint = onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = formattedStars,
                                style = LitHubMetaTextStyle,
                                color = onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        if (forksCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.CallSplit,
                                    contentDescription = null,
                                    tint = onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = formattedForks,
                                    style = LitHubMetaTextStyle,
                                    color = onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                if (formattedUpdatedAt.isNotEmpty()) {
                    Text(
                        text = formattedUpdatedAt,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (hasClickableOwner) {
        Box(modifier = modifier.fillMaxWidth()) {
            rowContent(Modifier)
            LitHubAvatar(
                avatarUrl = ownerAvatarUrl,
                fallbackName = owner,
                size = 18.dp,
                onClick = onOwnerClick,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 1.dp),
            )
        }
    } else {
        rowContent(modifier)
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
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                ),
            color = LitHubTheme.extendedColors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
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
    val content =
        when (tone) {
            LitHubStatusTone.OPEN -> extended.emerald
            LitHubStatusTone.MERGED -> extended.purple
            LitHubStatusTone.CLOSED -> extended.coral
            LitHubStatusTone.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
            LitHubStatusTone.WARNING -> extended.amber
            LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primary
            LitHubStatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val container = content.copy(alpha = 0.12f)

    Row(
        modifier =
            modifier
                .background(container, StatusPillShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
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
fun LitHubSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val colorScheme = MaterialTheme.colorScheme
    key(snackbarData) {
        val dismissState =
            rememberSwipeToDismissBoxState(
                positionalThreshold = { totalDistance -> totalDistance * 0.3f },
            )
        SwipeToDismissBox(
            state = dismissState,
            onDismiss = { direction ->
                if (direction != SwipeToDismissBoxValue.Settled) {
                    snackbarData.dismiss()
                }
            },
            backgroundContent = {},
            modifier = modifier.fillMaxWidth(),
        ) {
            Snackbar(
                snackbarData = snackbarData,
                modifier = Modifier.border(0.5.dp, extended.cardBorder, RectangleShape),
                shape = RectangleShape,
                containerColor = litHubFloatingBarContainerColor(),
                contentColor = colorScheme.onSurface,
                actionColor = colorScheme.primary,
                actionContentColor = colorScheme.primary,
                dismissActionContentColor = colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Shared floating snackbar host that applies gesture inset clearance, standard `16.dp`
 * horizontal / `12.dp` vertical margins, optional [bottomClearance] above floating bottom docks,
 * and swipe-dismissible [LitHubSnackbar] rendering.
 *
 * When hosted inside a `Scaffold(snackbarHost = ...)` that already displays a bottom bar owning
 * the navigation bar inset, pass `windowInsets = WindowInsets(0, 0, 0, 0)` to avoid double insets.
 */
@Composable
fun LitHubSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
    windowInsets: WindowInsets = WindowInsets.navigationBars,
) {
    SnackbarHost(
        hostState = hostState,
        modifier =
            modifier
                .windowInsetsPadding(windowInsets)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 12.dp + bottomClearance,
                ),
    ) { data ->
        LitHubSnackbar(snackbarData = data)
    }
}

/**
 * Calm Things 3 expandable disclosure row for tucked secondary content in Zen Mode
 * (e.g., lower-priority Inbox updates, Following activity, or collapsed timeline events).
 */
@Composable
fun LitHubZenDisclosureRow(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    countText: String? = null,
    showCountInZen: Boolean = false,
    pillContainer: Boolean = false,
    subtitle: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    val zenMode = LitHubTheme.zenMode
    val reducedMotion = LitHubTheme.reducedMotion
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (reducedMotion) snap() else LitHubMotion.FastFloatEffectsSpec,
        label = "zenDisclosureChevron",
    )
    val shouldShowCount =
        !countText.isNullOrBlank() &&
            (showCountInZen || !zenMode.isHideSocialMetricsActive)

    val rowShape = if (pillContainer) LitHubControlShape else RectangleShape
    val containerColor =
        if (pillContainer) {
            extended.subtlePill.copy(alpha = 0.72f)
        } else {
            Color.Transparent
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(rowShape)
                .background(containerColor)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = if (subtitle.isNullOrBlank()) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (subtitle.isNullOrBlank()) 13.sp else 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                color =
                    if (subtitle.isNullOrBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (shouldShowCount) {
            Text(
                text = countText,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                softWrap = false,
            )
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription =
                stringResource(
                    if (expanded) {
                        com.lithub.android.core.designsystem.R.string.designsystem_action_collapse
                    } else {
                        com.lithub.android.core.designsystem.R.string.designsystem_action_expand
                    },
                ),
            tint = extended.textTertiary,
            modifier =
                Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
        )
    }
}

@Composable
fun LitHubPaginationLoadingFooter(
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.designsystem_pagination_loading_more),
    verticalPadding: Dp = 14.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodySmall,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    indicatorColor: Color = ProgressIndicatorDefaults.circularColor,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = indicatorColor,
            )
            Text(
                text = label,
                style = textStyle,
                color = textColor,
            )
        }
    }
}
