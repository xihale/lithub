package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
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
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
) : Modifier.Node(), LayoutModifierNode {
    private val scale = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    fun updateParams(newSource: InteractionSource, newPressedScale: Float) {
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
        collectJob = coroutineScope.launch {
            val pressSpec = spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        launch { scale.animateTo(pressedScale, pressSpec) }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        launch { scale.animateTo(1f, pressSpec) }
                    }
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val currentScale = scale.value
                scaleX = currentScale
                scaleY = currentScale
            }
        }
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
    val hairlineColor = extended.hairline
    val hairlineModifier = Modifier
        .fillMaxWidth()
        .drawBehind {
            val strokePx = 0.5.dp.toPx()
            val halfStroke = strokePx / 2f
            drawLine(
                color = hairlineColor,
                start = Offset(0f, halfStroke),
                end = Offset(size.width, halfStroke),
                strokeWidth = strokePx,
            )
            drawLine(
                color = hairlineColor,
                start = Offset(0f, size.height - halfStroke),
                end = Offset(size.width, size.height - halfStroke),
                strokeWidth = strokePx,
            )
        }
        .padding(contentPadding)

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = extended.cardSurface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            interactionSource = interactionSource,
        ) {
            Column(modifier = hairlineModifier, content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RectangleShape,
            color = extended.cardSurface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = hairlineModifier, content = content)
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
        modifier = modifier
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
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textTertiary = extended.textTertiary
    val showLanguage = !language.isNullOrBlank() && !language.equals("Unknown", ignoreCase = true)
    val formattedUpdatedAt = remember(updatedAt) {
        updatedAt?.takeIf { it.isNotBlank() }?.let { formatRelativeTime(it) }.orEmpty()
    }
    val titleText = remember(owner, name, showOwner, onSurface, onSurfaceVariant, textTertiary) {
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showOwner && titleText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = ownerAvatarUrl,
                    fallbackName = owner,
                    size = 18.dp,
                    onClick = onOwnerClick,
                )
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
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showLanguage) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LitHubLanguageDot(language = language!!, size = 8.dp)
                    Text(
                        text = language,
                        style = LitHubMetaTextStyle,
                        color = onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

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
                    text = formatCompactCount(starsCount),
                    style = LitHubMetaTextStyle,
                    color = onSurfaceVariant,
                    maxLines = 1,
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
                        text = formatCompactCount(forksCount),
                        style = LitHubMetaTextStyle,
                        color = onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (formattedUpdatedAt.isNotEmpty()) {
                Text(
                    text = formattedUpdatedAt,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LitHubTheme.extendedColors.textTertiary,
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
    val content = when (tone) {
        LitHubStatusTone.OPEN -> extended.emerald
        LitHubStatusTone.MERGED -> extended.purple
        LitHubStatusTone.CLOSED -> extended.coral
        LitHubStatusTone.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
        LitHubStatusTone.WARNING -> extended.amber
        LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primary
        LitHubStatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val container = content.copy(alpha = 0.12f)
    val shape = RoundedCornerShape(4.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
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
fun LitHubCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
    softWrap: Boolean = false,
    textStyle: TextStyle = LitHubCodeTextStyle,
) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(6.dp)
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
        shape = RoundedCornerShape(8.dp),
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
        shape = RoundedCornerShape(6.dp),
        containerColor = MaterialTheme.colorScheme.onSurface,
        contentColor = extended.cardSurface,
        actionColor = MaterialTheme.colorScheme.primaryContainer,
        dismissActionContentColor = extended.cardSurface,
    )
}
