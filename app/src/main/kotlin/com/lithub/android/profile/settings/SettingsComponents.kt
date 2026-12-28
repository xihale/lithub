package com.lithub.android.profile.settings

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Elevated rounded container card for grouping related settings rows.
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    LitHubGroupedCard(
        modifier = modifier,
        content = content,
    )
}

/**
 * Calm editorial section label above a [SettingsGroupCard],
 * visually aligned with [com.lithub.android.core.designsystem.component.LitHubSectionHeader].
 */
@Composable
fun SettingsGroupLabel(
    title: String,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Text(
        text = title,
        style =
            MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
        color = extended.textTertiary,
        maxLines = 1,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

/**
 * Top-level category entry row on the Settings Hub with tonal icon badge,
 * title, live current-value summary, optional badge pill, and chevron.
 */
@Composable
fun SettingsCategoryRow(
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(0.dp),
            color = iconContainerColor,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    text = badgeText,
                    style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Shared scaffold for every Settings sub-screen with TopAppBar, Back button, and BackHandler.
 */
@Composable
fun SettingsSubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    registerBackHandler: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    if (registerBackHandler) {
        LitHubBackHandler(onBack = onBack)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // Parent shell container already applies topSafeInsets.
            @Suppress("LitHubDesignSystemGuardrail")
            LitHubTopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
            content = content,
        )
    }
}

@Composable
fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.55f)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
        )
    }
}

@Composable
fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = if (subtitle.isNullOrBlank()) 48.dp else 58.dp)
                .alpha(if (enabled) 1f else 0.55f)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
internal fun SystemPermissionStatusTrailing(
    statusText: String,
    isEnabled: Boolean,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = statusText,
            style = LitHubMetaTextStyle,
            color = if (isEnabled) MaterialTheme.colorScheme.primary else extended.textTertiary,
            maxLines = 1,
        )
        Icon(
            imageVector = LitHubIcons.OpenInNew,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SettingsChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = if (subtitle.isNullOrBlank()) 48.dp else 60.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = stringResource(R.string.widget_config_selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun <T> SettingsSegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(0.dp))
                .background(extended.segmentedTrack)
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = selected == value
            val segmentColorSpec = LitHubMotion.colorSpec()
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) extended.segmentedActive else Color.Transparent,
                animationSpec = segmentColorSpec,
                label = "settingsSegmentBg_$label",
            )
            val textColor by animateColorAsState(
                targetValue =
                    if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                animationSpec = segmentColorSpec,
                label = "settingsSegmentText_$label",
            )
            LitHubTouchTarget(
                onClick = { onSelect(value) },
                role = Role.Tab,
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    shape = RoundedCornerShape(0.dp),
                    color = bgColor,
                    border = if (isSelected) BorderStroke(0.5.dp, extended.hairline) else null,
                    shadowElevation = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable duration picker row matching the MD3 Expressive magnetic slider design:
 * title + animated current value label + [SettingsMagneticSlider] with haptic snap feedback.
 */
@Composable
fun SettingsMagneticDurationSliderRow(
    title: String,
    stops: List<MagneticSliderStop>,
    committedIndex: Int,
    onCommitIndex: (Int) -> Unit,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    showTopDivider: Boolean = true,
) {
    if (stops.isEmpty()) return
    val haptics = rememberLitHubHaptics()
    val safeCommitted = committedIndex.coerceIn(0, stops.lastIndex)
    var previewIndex by remember(safeCommitted) { mutableIntStateOf(safeCommitted) }
    val previewStop = stops[previewIndex.coerceIn(0, stops.lastIndex)]

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (showTopDivider) 14.dp else 12.dp,
                        bottom = 12.dp,
                    ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LitHubAnimatedContent(
                    targetState = previewStop.label,
                    transitionSpec = { reducedMotion ->
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (
                                fadeIn(LitHubMotion.FastFloatEffectsSpec) +
                                    slideInVertically(LitHubMotion.defaultSpatialSpec()) { it / 2 }
                            ) togetherWith
                                (
                                    fadeOut(LitHubMotion.ExitFloatEffectsSpec) +
                                        slideOutVertically(LitHubMotion.defaultSpatialSpec()) { -it / 2 }
                                )
                        }
                    },
                    label = "durationSliderLabel_$accessibilityLabel",
                ) { label ->
                    Text(
                        text = label,
                        style =
                            LitHubMetaTextStyle.tabularNumbers().copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            SettingsMagneticSlider(
                stops = stops,
                selectedIndex = previewIndex,
                onSnapIndexChanged = { index ->
                    previewIndex = index
                    haptics.segmentTick()
                },
                onCommitIndex = { index ->
                    previewIndex = index
                    onCommitIndex(index)
                },
                accessibilityLabel = accessibilityLabel,
            )
        }
    }
}

/**
 * MD3 Expressive magnetic detent slider with tactile snap-wells, stop notches,
 * spring-settled handle, and pixel-aligned clickable axis labels.
 */
@Composable
fun SettingsMagneticSlider(
    stops: List<MagneticSliderStop>,
    selectedIndex: Int,
    onSnapIndexChanged: (Int) -> Unit,
    onCommitIndex: (Int) -> Unit,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
) {
    if (stops.isEmpty()) return
    val lastIndex = (stops.size - 1).coerceAtLeast(1)
    val safeSelectedIndex = selectedIndex.coerceIn(0, stops.lastIndex)

    var isDragging by remember { mutableStateOf(false) }
    var rawDragIndex by remember { mutableFloatStateOf(safeSelectedIndex.toFloat()) }
    var activeSnapIndex by remember(safeSelectedIndex) { mutableIntStateOf(safeSelectedIndex) }

    val currentStops by rememberUpdatedState(stops)
    val currentOnSnap by rememberUpdatedState(onSnapIndexChanged)
    val currentOnCommit by rememberUpdatedState(onCommitIndex)
    val currentSafeSelected by rememberUpdatedState(safeSelectedIndex)

    val targetPosition =
        if (isDragging) {
            magneticDetentPosition(rawDragIndex, stops.size)
        } else {
            safeSelectedIndex.toFloat()
        }

    val animatedPosition by animateFloatAsState(
        targetValue = targetPosition,
        animationSpec =
            LitHubMotion.specOrSnap(
                if (isDragging) {
                    spring(dampingRatio = 0.78f, stiffness = 2200f)
                } else {
                    LitHubMotion.FastFloatSpatialSpec
                },
            ),
        label = "magneticSliderPosition",
    )
    val handleSpatialSpec = LitHubMotion.spatialSpec<Dp>(fast = true)
    val handleWidth by animateDpAsState(
        targetValue = if (isDragging) 3.5.dp else 4.5.dp,
        animationSpec = handleSpatialSpec,
        label = "magneticSliderHandleWidth",
    )
    val handleHeight by animateDpAsState(
        targetValue = if (isDragging) 28.dp else 22.dp,
        animationSpec = handleSpatialSpec,
        label = "magneticSliderHandleHeight",
    )
    val handleGap by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 5.dp,
        animationSpec = handleSpatialSpec,
        label = "magneticSliderHandleGap",
    )

    val extended = LitHubTheme.extendedColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val inactiveTrackColor = extended.segmentedTrack
    val inactiveDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val activeDotColor = onPrimaryColor.copy(alpha = 0.72f)
    val axisLabelMargin = 10.dp

    val displayIndex = if (isDragging) activeSnapIndex else safeSelectedIndex
    val axisStops =
        remember(stops) {
            stops.mapIndexedNotNull { index, stop ->
                if (stop.showAxisLabel) index to stop else null
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = false) {
                    contentDescription = accessibilityLabel
                    stateDescription = stops.getOrNull(displayIndex)?.label.orEmpty()
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(
                            current = displayIndex.toFloat(),
                            range = 0f..stops.lastIndex.toFloat(),
                            steps = (stops.size - 2).coerceAtLeast(0),
                        )
                    setProgress { requested ->
                        val target = requested.roundToInt().coerceIn(0, stops.lastIndex)
                        if (target != currentSafeSelected) {
                            currentOnSnap(target)
                            currentOnCommit(target)
                            true
                        } else {
                            false
                        }
                    }
                },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .pointerInput(stops.size) {
                        val marginPx = axisLabelMargin.toPx()

                        fun xToRawIndex(x: Float): Float {
                            val span = (size.width - marginPx * 2f).coerceAtLeast(1f)
                            return ((x - marginPx) / span * lastIndex).coerceIn(0f, lastIndex.toFloat())
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var currentX = down.position.x
                            var startedDrag = false

                            val dragStart =
                                awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                    startedDrag = true
                                    currentX = change.position.x
                                    change.consume()
                                }

                            if (!startedDrag || dragStart == null) {
                                val downChange = currentEvent.changes.firstOrNull { it.id == down.id }
                                if (downChange == null || (!downChange.pressed && !downChange.isConsumed)) {
                                    // Quick tap directly snaps to the nearest stop.
                                    val tappedIndex =
                                        xToRawIndex(currentX)
                                            .roundToInt()
                                            .coerceIn(0, currentStops.lastIndex)
                                    activeSnapIndex = tappedIndex
                                    if (tappedIndex != currentSafeSelected) {
                                        currentOnSnap(tappedIndex)
                                        currentOnCommit(tappedIndex)
                                    }
                                }
                                return@awaitEachGesture
                            }

                            isDragging = true
                            var lastSnap = currentSafeSelected
                            activeSnapIndex = lastSnap

                            fun updateAt(x: Float) {
                                val raw = xToRawIndex(x)
                                rawDragIndex = raw
                                val nearest = raw.roundToInt().coerceIn(0, currentStops.lastIndex)
                                if (nearest != lastSnap && abs(raw - nearest) <= 0.24f) {
                                    lastSnap = nearest
                                    activeSnapIndex = nearest
                                    currentOnSnap(nearest)
                                }
                            }

                            updateAt(currentX)

                            val finished =
                                horizontalDrag(down.id) { change ->
                                    currentX = change.position.x
                                    if (abs(change.positionChange().x) > 0f) {
                                        change.consume()
                                    }
                                    updateAt(currentX)
                                }

                            val finalIndex = rawDragIndex.roundToInt().coerceIn(0, currentStops.lastIndex)
                            isDragging = false
                            activeSnapIndex = finalIndex
                            if (finalIndex != lastSnap) {
                                currentOnSnap(finalIndex)
                            }
                            if (finished || finalIndex != currentSafeSelected) {
                                currentOnCommit(finalIndex)
                            }
                        }
                    },
        ) {
            val marginPx = axisLabelMargin.toPx()
            val trackSpan = (size.width - marginPx * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val trackHeightPx = 8.dp.toPx()
            val trackTop = centerY - trackHeightPx / 2f
            val trackCorner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            val thumbX = marginPx + (animatedPosition / lastIndex) * trackSpan
            val handleWidthPx = handleWidth.toPx()
            val handleHeightPx = handleHeight.toPx()
            val halfGapPx = handleGap.toPx() + handleWidthPx / 2f

            // Active track segment (left edge to thumb gap)
            val activeEnd = (thumbX - halfGapPx).coerceAtLeast(0f)
            if (activeEnd > 1f) {
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(0f, trackTop),
                    size = Size(activeEnd, trackHeightPx),
                    cornerRadius = trackCorner,
                )
            }

            // Inactive track segment (thumb gap to right edge)
            val inactiveStart = (thumbX + halfGapPx).coerceAtMost(size.width)
            if (size.width - inactiveStart > 1f) {
                drawRoundRect(
                    color = inactiveTrackColor,
                    topLeft = Offset(inactiveStart, trackTop),
                    size = Size(size.width - inactiveStart, trackHeightPx),
                    cornerRadius = trackCorner,
                )
            }

            // Stop detent dots (fade/skip right underneath the handle gap)
            val dotRadius = 2.dp.toPx()
            val clearZone = halfGapPx + dotRadius + 2.dp.toPx()
            for (index in stops.indices) {
                val stopX = marginPx + (index.toFloat() / lastIndex) * trackSpan
                if (abs(stopX - thumbX) < clearZone) continue
                val isActive = stopX < thumbX
                drawCircle(
                    color = if (isActive) activeDotColor else inactiveDotColor,
                    radius = dotRadius,
                    center = Offset(stopX, centerY),
                )
            }

            // MD3 Expressive pill handle
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(thumbX - handleWidthPx / 2f, centerY - handleHeightPx / 2f),
                size = Size(handleWidthPx, handleHeightPx),
                cornerRadius = CornerRadius(handleWidthPx / 2f, handleWidthPx / 2f),
            )
        }

        if (axisStops.isNotEmpty()) {
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    axisStops.forEach { (stopIndex, stop) ->
                        val isActive = stopIndex == displayIndex
                        val labelColor by animateColorAsState(
                            targetValue = if (isActive) primaryColor else extended.textTertiary,
                            animationSpec = LitHubMotion.colorSpec(),
                            label = "axisLabelColor_${stop.shortLabel}",
                        )
                        @Suppress("Sub48dpClickableControl")
                        Box(
                            modifier =
                                Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Button,
                                    ) {
                                        activeSnapIndex = stopIndex
                                        if (stopIndex != safeSelectedIndex) {
                                            onSnapIndexChanged(stopIndex)
                                            onCommitIndex(stopIndex)
                                        }
                                    }.padding(vertical = 2.dp, horizontal = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stop.shortLabel,
                                style =
                                    LitHubMetaTextStyle.tabularNumbers().copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                color = labelColor,
                                maxLines = 1,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(Constraints()) }
                val totalHeight = placeables.maxOfOrNull { it.height } ?: 0
                val marginPx = axisLabelMargin.roundToPx()
                val trackSpan = (constraints.maxWidth - marginPx * 2).coerceAtLeast(1)

                layout(constraints.maxWidth, totalHeight) {
                    placeables.forEachIndexed { i, placeable ->
                        val stopIndex = axisStops[i].first
                        val centerX = marginPx + (stopIndex.toFloat() / lastIndex * trackSpan).roundToInt()
                        val rawLeft = centerX - placeable.width / 2
                        val clampedLeft = rawLeft.coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                        placeable.placeRelative(clampedLeft, 0)
                    }
                }
            }
        }
    }
}

@Composable
fun CodeThemeRow(
    theme: CodeTheme,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val swatches = remember(theme, isDark) { codeThemeSwatches(theme, isDark) }
    SettingsChoiceRow(
        title = theme.label,
        selected = selected,
        onClick = onClick,
        leading = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                swatches.forEach { color ->
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(color = color)
                    }
                }
            }
        },
    )
}

fun codeThemeSwatches(
    theme: CodeTheme,
    isDark: Boolean,
): List<Color> =
    when (theme) {
        CodeTheme.VITESSE ->
            if (isDark) {
                listOf(Color(0xFF4D9375), Color(0xFF80A665), Color(0xFFC98A7D))
            } else {
                listOf(Color(0xFF1E754F), Color(0xFF59873A), Color(0xFFB56959))
            }
        CodeTheme.TOKYO_NIGHT ->
            if (isDark) {
                listOf(Color(0xFFBB9AF7), Color(0xFF7AA2F7), Color(0xFF9ECE6A))
            } else {
                listOf(Color(0xFF7847BD), Color(0xFF2E7DE9), Color(0xFF587539))
            }
        CodeTheme.FLEXOKI ->
            if (isDark) {
                listOf(Color(0xFF879A39), Color(0xFF4385BE), Color(0xFFDA702C))
            } else {
                listOf(Color(0xFF66800B), Color(0xFF205EA6), Color(0xFFBC5215))
            }
        CodeTheme.ATOM_ONE ->
            if (isDark) {
                listOf(Color(0xFFC678DD), Color(0xFF61AFEF), Color(0xFF98C379))
            } else {
                listOf(Color(0xFFA626A4), Color(0xFF4078F2), Color(0xFF50A14F))
            }
    }
