package com.lithub.android.core.designsystem.component

import android.os.Build
import android.view.View
import android.view.ViewParent
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubDialogShape
import com.lithub.android.core.designsystem.theme.LitHubMenuShape
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubSheetShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.view.WindowInsets as PlatformWindowInsets
import android.view.WindowInsetsController as PlatformWindowInsetsController

/**
 * Unified container color for modals, sheets, dialogs, menus, popups, and refresh indicators:
 * - Pure Black (AMOLED): `surfaceContainer` (`#121215` lifted off `#000000` canvas)
 * - Dark / Dynamic Dark: `surfaceContainer` (`#151922` lifted off `#0B0D11` Obsidian canvas)
 * - Light / Dynamic Light: `surfaceContainer` (`#FFFFFF` crisp paper with subtle border/shadow)
 */
@Composable
fun litHubOverlayContainerColor(): Color = MaterialTheme.colorScheme.surfaceContainer

/**
 * Unified container color for transient floating bars (snackbars, undo bars) that sit over canvas:
 * - Dark / AMOLED: `surfaceContainerHigh` (`#1C212C` Obsidian / `#1A1A1E` AMOLED)
 * - Light / Dynamic Light: `surfaceContainerLowest` (`#FFFFFF` crisp paper)
 */
@Composable
fun litHubFloatingBarContainerColor(): Color =
    when {
        LitHubTheme.extendedColors.isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

/**
 * Lightweight pull-to-refresh container using LitHub's overlay container color and primary accent
 * spinner without initializing Material 3's heavy `LoadingIndicatorDefaults` / `RoundedPolygon`
 * tables on the startup critical path.
 *
 * `LitHubPullToRefreshState.animateTo` short-circuits to an instant snap when `reducedMotion` is true.
 */
@Suppress("LitHubReducedMotionGuardrail")
private val PullToRefreshSettleSpec =
    spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

@Stable
internal class LitHubPullToRefreshState(
    internal val thresholdPx: Float,
    internal val maxPullPx: Float,
    internal val refreshingOffsetPx: Float,
) {
    var offsetPx: Float by mutableFloatStateOf(0f)
        private set

    private var settleJob: Job? = null
    private var activeTargetPx: Float? = null
    private var hasCrossedThreshold: Boolean = false

    fun onDragUp(availableY: Float): Float {
        if (availableY >= 0f || offsetPx <= 0f) return 0f
        cancelSettle()
        val consumed = availableY.coerceAtLeast(-offsetPx)
        offsetPx = (offsetPx + consumed).coerceAtLeast(0f)
        if (offsetPx < thresholdPx) {
            hasCrossedThreshold = false
        }
        return consumed
    }

    fun onPullDelta(
        availableY: Float,
        onThresholdCrossed: () -> Unit = {},
    ): Float {
        if (availableY <= 0f) return 0f
        cancelSettle()
        offsetPx = (offsetPx + availableY * 0.5f).coerceAtMost(maxPullPx)
        if (!hasCrossedThreshold && offsetPx >= thresholdPx) {
            hasCrossedThreshold = true
            onThresholdCrossed()
        }
        return availableY
    }

    fun resolveRelease(
        availableVelocityY: Float,
        onRefresh: () -> Unit,
        onSettleTo: (targetPx: Float) -> Unit,
    ): Float {
        hasCrossedThreshold = false
        val current = offsetPx
        if (current <= 0f) return 0f
        val shouldRefresh = current >= thresholdPx
        if (shouldRefresh) {
            onRefresh()
        }
        onSettleTo(if (shouldRefresh) refreshingOffsetPx else 0f)
        // Consume positive downward fling velocity whenever releasing an active pull so
        // native stretch overscroll doesn't fire right after the indicator settles/refreshes.
        return availableVelocityY.coerceAtLeast(0f)
    }

    fun animateTo(
        targetPx: Float,
        scope: CoroutineScope,
        reducedMotion: Boolean = false,
    ) {
        if (reducedMotion) {
            cancelSettle()
            offsetPx = targetPx
            if (targetPx < thresholdPx) {
                hasCrossedThreshold = false
            }
        } else if (offsetPx == targetPx) {
            cancelSettle()
        } else if (activeTargetPx != targetPx || settleJob?.isActive != true) {
            settleJob?.cancel()
            activeTargetPx = targetPx
            settleJob =
                scope.launch {
                    try {
                        animate(
                            initialValue = offsetPx,
                            targetValue = targetPx,
                            animationSpec = PullToRefreshSettleSpec,
                        ) { value, _ ->
                            offsetPx = value
                        }
                    } finally {
                        if (activeTargetPx == targetPx) {
                            activeTargetPx = null
                            settleJob = null
                        }
                    }
                }
        }
    }

    fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
        activeTargetPx = null
    }
}

@Composable
fun LitHubPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 80.dp.toPx() }
    val maxPullPx = thresholdPx * 1.45f
    val refreshingOffsetPx = with(density) { 56.dp.toPx() }
    val indicatorSize = 40.dp
    val indicatorStartOffsetPx = with(density) { (-48).dp.toPx() }

    val scope = rememberCoroutineScope()
    val state =
        remember(thresholdPx, maxPullPx, refreshingOffsetPx) {
            LitHubPullToRefreshState(
                thresholdPx = thresholdPx,
                maxPullPx = maxPullPx,
                refreshingOffsetPx = refreshingOffsetPx,
            )
        }
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberLitHubHaptics()
    val currentRefreshing by rememberUpdatedState(isRefreshing)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)
    val currentHaptics by rememberUpdatedState(haptics)

    LaunchedEffect(isRefreshing, state) {
        if (isRefreshing) {
            state.animateTo(refreshingOffsetPx, scope, reducedMotion = currentReducedMotion)
        } else if (state.offsetPx > 0f) {
            state.animateTo(0f, scope, reducedMotion = currentReducedMotion)
        }
    }

    val nestedScrollConnection =
        remember(state, scope) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput || available.y >= 0f || currentRefreshing) {
                        return Offset.Zero
                    }
                    val consumed = state.onDragUp(available.y)
                    return if (consumed == 0f) Offset.Zero else Offset(0f, consumed)
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput || available.y <= 0f || currentRefreshing) {
                        return Offset.Zero
                    }
                    val consumedY =
                        state.onPullDelta(
                            availableY = available.y,
                            onThresholdCrossed = { currentHaptics.gestureActivate() },
                        )
                    return if (consumedY == 0f) Offset.Zero else Offset(0f, consumedY)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (currentRefreshing) return Velocity.Zero
                    // Settle asynchronously so onPreFling never stalls the nested scroll fling chain
                    // (which otherwise releases stale velocity into LazyColumn overscroll after a delay).
                    val consumedVelocityY =
                        state.resolveRelease(
                            availableVelocityY = available.y,
                            onRefresh = { currentOnRefresh() },
                            onSettleTo = { target ->
                                state.animateTo(target, scope, reducedMotion = currentReducedMotion)
                            },
                        )
                    return if (consumedVelocityY == 0f) Velocity.Zero else Velocity(0f, consumedVelocityY)
                }
            }
        }

    Box(
        modifier = modifier.nestedScroll(nestedScrollConnection),
        contentAlignment = contentAlignment,
    ) {
        content()
        val offsetPx = state.offsetPx
        if (isRefreshing || offsetPx > 0.5f) {
            val progress = (offsetPx / thresholdPx).coerceIn(0f, 1f)
            Surface(
                shape = CircleShape,
                color = litHubOverlayContainerColor(),
                shadowElevation = if (LitHubTheme.extendedColors.isDark) 0.dp else 3.dp,
                border = BorderStroke(0.5.dp, LitHubTheme.extendedColors.cardBorder),
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .size(indicatorSize)
                        .graphicsLayer {
                            translationY = indicatorStartOffsetPx + offsetPx
                            alpha = if (isRefreshing) 1f else progress.coerceIn(0f, 1f)
                        },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.2.dp,
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { progress * 0.85f },
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.2.dp,
                            trackColor = Color.Transparent,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Crisp Things 3 × MD3E dropdown menu without Material 3's default gray `surfaceContainer`
 * tint or tonal wash.
 */
@Composable
fun LitHubDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = LitHubMenuShape,
    containerColor: Color = litHubOverlayContainerColor(),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = if (LitHubTheme.extendedColors.isDark) 0.dp else 3.dp,
    border: BorderStroke? = BorderStroke(0.5.dp, LitHubTheme.extendedColors.cardBorder),
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
    ) {
        SyncOverlayZenStatusBar()
        content()
    }
}

/**
 * Standard menu row for [LitHubDropdownMenu] with `bodyMedium` typography,
 * `20.dp` icon sizing, optional [selected] emphasis, optional [secondary] muted label styling,
 * and optional coral [destructive] styling.
 */
@Composable
fun LitHubDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    secondary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
) {
    val extended = LitHubTheme.extendedColors
    val textColor =
        when {
            destructive -> extended.coral
            secondary -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        }
    val iconColor = if (destructive) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant
    val resolvedLeadingIconColor = leadingIconTint ?: iconColor
    val textStyle =
        if (selected) {
            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
        } else {
            MaterialTheme.typography.bodyMedium
        }

    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = textStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onClick = onClick,
        modifier = modifier,
        leadingIcon =
            leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        trailingIcon = trailingIcon,
        enabled = enabled,
        colors =
            MenuDefaults.itemColors(
                textColor = textColor,
                leadingIconColor = resolvedLeadingIconColor,
                trailingIconColor = iconColor,
                disabledTextColor = textColor.copy(alpha = 0.38f),
                disabledLeadingIconColor = resolvedLeadingIconColor.copy(alpha = 0.38f),
                disabledTrailingIconColor = iconColor.copy(alpha = 0.38f),
            ),
        contentPadding = contentPadding,
    )
}

/**
 * Minimalist sheet grabber pill for [LitHubModalBottomSheet].
 */
@Composable
fun LitHubSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        )
    }
}

/**
 * Crisp Things 3 × MD3E modal bottom sheet using `surfaceContainerLowest`, `0.dp` tonal
 * elevation, `20.dp` top corners, subtle scrim, and [LitHubSheetDragHandle].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LitHubModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = LitHubSheetShape,
    containerColor: Color = litHubOverlayContainerColor(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    scrimColor: Color =
        if (LitHubTheme.extendedColors.isDark) {
            Color.Black.copy(alpha = 0.52f)
        } else {
            Color.Black.copy(alpha = 0.30f)
        },
    dragHandle: (@Composable () -> Unit)? = { LitHubSheetDragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    dismissEnabled: Boolean = true,
    shouldInterceptDismiss: () -> Boolean = { false },
    content: @Composable ColumnScope.() -> Unit,
) {
    // Work around a Material 3 1.5.0-alpha10 ModalBottomSheet bug where
    // ConsumeSwipeWithinBottomSheetBoundsNestedScrollConnection.onPostFling unconditionally
    // suspends in sheetState.anchoredDrag(...) for ~250-330ms even on upward flings when the
    // sheet is already Expanded. That freezes inner LazyColumn overscroll and causes a delayed
    // stretch + bounce back after finger lift. Disabling ModalBottomSheet's internal gesture
    // connection and handling downward-only drag-to-dismiss here preserves native LazyColumn
    // scroll/overscroll physics while keeping drag-to-dismiss smooth.
    val parentSaveableStateRegistry = LocalSaveableStateRegistry.current
    val dragController =
        rememberModalSheetDragController(
            sheetState = sheetState,
            onDismissRequest = onDismissRequest,
            dismissEnabled = dismissEnabled,
            shouldInterceptDismiss = shouldInterceptDismiss,
        )

    ModalBottomSheet(
        onDismissRequest = { if (dismissEnabled) dragController.onDismiss() },
        modifier =
            modifier
                .graphicsLayer { translationY = dragController.offsetY }
                .draggable(
                    state = dragController.draggableState,
                    orientation = Orientation.Vertical,
                    enabled = dismissEnabled,
                    onDragStopped = { velocity -> dragController.settle(velocity) },
                ),
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        sheetGesturesEnabled = false,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties =
            if (dismissEnabled) {
                properties
            } else {
                ModalBottomSheetProperties(shouldDismissOnBackPress = false)
            },
    ) {
        SyncOverlayZenStatusBar()
        CompositionLocalProvider(LocalSaveableStateRegistry provides parentSaveableStateRegistry) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .then(
                            if (LocalZenStatusBarHidden.current) {
                                Modifier.consumeWindowInsets(
                                    WindowInsets.statusBars.only(WindowInsetsSides.Top),
                                )
                            } else {
                                Modifier
                            },
                        ).nestedScroll(dragController.nestedScrollConnection),
                content = content,
            )
        }
    }
}

private class ModalSheetDragController(
    val offsetY: Float,
    val draggableState: androidx.compose.foundation.gestures.DraggableState,
    val nestedScrollConnection: NestedScrollConnection,
    val settle: (Float) -> Unit,
    val onDismiss: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberModalSheetDragController(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    dismissEnabled: Boolean,
    shouldInterceptDismiss: () -> Boolean,
): ModalSheetDragController {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissDistancePx = with(density) { 112.dp.toPx() }
    val dismissVelocityPx = with(density) { 900.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val currentSheetState by rememberUpdatedState(sheetState)
    val currentDismissEnabled by rememberUpdatedState(dismissEnabled)
    val currentShouldInterceptDismiss by rememberUpdatedState(shouldInterceptDismiss)
    val currentSpringResetSpec by rememberUpdatedState(
        LitHubMotion.specOrSnap(
            spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ),
    )

    val handleRelease: (Float, Boolean) -> Unit = { velocityY, forceDismiss ->
        if (!isDismissing) {
            val shouldDismiss =
                forceDismiss ||
                    (
                        currentDismissEnabled &&
                            isOverDismissThreshold(dragOffsetY.value, dismissDistancePx, velocityY, dismissVelocityPx)
                    )
            coroutineScope.launch {
                if (shouldDismiss && currentShouldInterceptDismiss()) {
                    currentOnDismissRequest()
                    resetDragOffsetIfNeeded(dragOffsetY, currentSpringResetSpec)
                } else if (shouldDismiss) {
                    isDismissing = true
                    runSheetHideAndReset(
                        currentSheetState,
                        currentOnDismissRequest,
                        dragOffsetY,
                        currentSpringResetSpec,
                    ) { isDismissing = false }
                } else {
                    resetDragOffsetIfNeeded(dragOffsetY, currentSpringResetSpec)
                }
            }
        }
    }

    val sheetDraggableState =
        rememberDraggableState { delta ->
            if (isDismissing || !currentDismissEnabled) return@rememberDraggableState
            val target = (dragOffsetY.value + delta).coerceAtLeast(0f)
            if (target != dragOffsetY.value) {
                coroutineScope.launch { dragOffsetY.snapTo(target) }
            }
        }

    val downwardDismissNestedScroll =
        remember(dismissDistancePx, dismissVelocityPx) {
            createDownwardDismissNestedScroll(
                dismissVelocityPx = dismissVelocityPx,
                dragOffsetY = dragOffsetY,
                coroutineScope = coroutineScope,
                isActive = { !isDismissing && currentDismissEnabled },
                onFlingRelease = handleRelease,
            )
        }

    return ModalSheetDragController(
        offsetY = dragOffsetY.value,
        draggableState = sheetDraggableState,
        nestedScrollConnection = downwardDismissNestedScroll,
        settle = { velocityY -> handleRelease(velocityY, false) },
        onDismiss = { currentOnDismissRequest() },
    )
}

private fun createDownwardDismissNestedScroll(
    dismissVelocityPx: Float,
    dragOffsetY: Animatable<Float, *>,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    isActive: () -> Boolean,
    onFlingRelease: (velocityY: Float, forceDismiss: Boolean) -> Unit,
): NestedScrollConnection =
    object : NestedScrollConnection {
        override fun onPreScroll(
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput || !isActive()) return Offset.Zero
            val current = dragOffsetY.value
            if (current > 0f && available.y < 0f) {
                val newOffset = (current + available.y).coerceAtLeast(0f)
                coroutineScope.launch { dragOffsetY.snapTo(newOffset) }
                return Offset(x = 0f, y = newOffset - current)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput || !isActive()) return Offset.Zero
            if (available.y > 0f) {
                val newOffset = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                val consumedY = newOffset - dragOffsetY.value
                coroutineScope.launch { dragOffsetY.snapTo(newOffset) }
                return Offset(x = 0f, y = consumedY)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (dragOffsetY.value > 0f) {
                onFlingRelease(available.y, false)
                return available
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(
            consumed: Velocity,
            available: Velocity,
        ): Velocity {
            if (dragOffsetY.value > 0f) {
                onFlingRelease(available.y, false)
                return available
            }
            if (available.y > dismissVelocityPx && isActive()) {
                onFlingRelease(available.y, true)
                return available
            }
            return Velocity.Zero
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
private suspend fun runSheetHideAndReset(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    dragOffsetY: Animatable<Float, *>,
    resetSpec: FiniteAnimationSpec<Float>,
    onCancelDismiss: () -> Unit,
) {
    try {
        sheetState.hide()
    } finally {
        onDismissRequest()
        if (sheetState.isVisible) {
            onCancelDismiss()
            dragOffsetY.animateTo(targetValue = 0f, animationSpec = resetSpec)
        }
    }
}

private fun isOverDismissThreshold(
    dragOffsetPx: Float,
    dismissDistancePx: Float,
    velocityY: Float,
    dismissVelocityPx: Float,
): Boolean = dragOffsetPx > dismissDistancePx || (dragOffsetPx > 0f && velocityY > dismissVelocityPx)

private suspend fun resetDragOffsetIfNeeded(
    dragOffsetY: Animatable<Float, *>,
    resetSpec: FiniteAnimationSpec<Float>,
) {
    if (dragOffsetY.value > 0f) {
        dragOffsetY.animateTo(targetValue = 0f, animationSpec = resetSpec)
    }
}

/**
 * Crisp flat alert dialog with `surfaceContainer` container, `0.dp` tonal
 * elevation, `0.dp` corners, and quiet `0.5.dp` `cardBorder`.
 */
@Composable
fun LitHubAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = LitHubDialogShape,
    containerColor: Color = litHubOverlayContainerColor(),
    iconContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    border: BorderStroke? = BorderStroke(0.5.dp, LitHubTheme.extendedColors.cardBorder),
    properties: DialogProperties = DialogProperties(),
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        SyncOverlayZenStatusBar()
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = textContentColor,
            tonalElevation = 0.dp,
            shadowElevation = if (LitHubTheme.extendedColors.isDark) 0.dp else 3.dp,
            border = border,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
            ) {
                if (icon != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                        ProvideTextStyle(value = MaterialTheme.typography.titleLarge) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (icon != null) Alignment.Center else Alignment.CenterStart,
                            ) {
                                title()
                            }
                        }
                    }
                    if (text != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
                if (text != null) {
                    CompositionLocalProvider(LocalContentColor provides textContentColor) {
                        ProvideTextStyle(value = MaterialTheme.typography.bodyMedium) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false),
                            ) {
                                text()
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
        }
    }
}

/**
 * Shared confirmation dialog shown when the user attempts to leave or switch away
 * from an authoring surface with unsaved changes.
 */
@Composable
fun LitHubUnsavedChangesDialog(
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.designsystem_unsaved_changes_title),
    message: String = stringResource(R.string.designsystem_unsaved_changes_message),
    keepEditingLabel: String = stringResource(R.string.designsystem_unsaved_changes_keep_editing),
    discardLabel: String = stringResource(R.string.designsystem_unsaved_changes_discard),
) {
    LitHubAlertDialog(
        onDismissRequest = onKeepEditing,
        modifier = modifier,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text(keepEditingLabel)
            }
        },
        confirmButton = {
            Button(
                onClick = onDiscard,
                shape = LitHubControlShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
            ) {
                Text(discardLabel)
            }
        },
    )
}

/**
 * Shared destructive confirmation dialog built on [LitHubAlertDialog].
 * Uses `LitHubTheme.extendedColors.coral` for the confirm button, `"Cancel"` for
 * the dismiss button, optional inline loading state ([isLoading]), and triggers
 * [LitHubHaptics.segmentTick] on confirmation.
 */
@Composable
fun LitHubDestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = stringResource(R.string.designsystem_action_cancel),
    isLoading: Boolean = false,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()

    LitHubAlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        modifier = modifier,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.segmentTick()
                    onConfirm()
                },
                enabled = !isLoading,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = extended.coral,
                    )
                } else {
                    Text(confirmLabel, color = extended.coral)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading,
            ) {
                Text(dismissLabel)
            }
        },
    )
}

/**
 * Mirrors the activity window's Zen Mode status-bar hiding onto a Compose overlay window
 * (`Dialog`, `ModalBottomSheet`, `DropdownMenu`, or `Popup`) so taking window focus does
 * not cause SystemUI to restore the status bar.
 */
@Composable
fun SyncOverlayZenStatusBar(hideStatusBar: Boolean = LocalZenStatusBarHidden.current) {
    val view = LocalView.current
    DisposableEffect(view, hideStatusBar) {
        if (!hideStatusBar) return@DisposableEffect onDispose {}
        val applyNow = {
            val window = findDialogWindow(view)
            if (window != null) {
                applyWindowStatusBarMode(window, hideStatusBar = true)
            } else {
                applyZenStatusBarToView(view, hideStatusBar = true)
            }
        }
        applyNow()

        val attachListener =
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    applyNow()
                }

                override fun onViewDetachedFromWindow(v: View) = Unit
            }
        val focusListener =
            ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (hasFocus) {
                    applyNow()
                }
            }
        view.addOnAttachStateChangeListener(attachListener)
        val observer = view.viewTreeObserver
        if (observer.isAlive) {
            observer.addOnWindowFocusChangeListener(focusListener)
        }
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
            val currentObserver = view.viewTreeObserver
            if (currentObserver.isAlive) {
                currentObserver.removeOnWindowFocusChangeListener(focusListener)
            }
        }
    }
}

private fun findDialogWindow(view: View): Window? {
    if (view is DialogWindowProvider) return view.window
    var current: ViewParent? = view.parent
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent
    }
    return null
}

private fun applyZenStatusBarToView(
    view: View,
    hideStatusBar: Boolean,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val controller = view.windowInsetsController ?: view.rootView?.windowInsetsController ?: return
        controller.systemBarsBehavior =
            PlatformWindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hideStatusBar) {
            controller.hide(PlatformWindowInsets.Type.statusBars())
        } else {
            controller.show(PlatformWindowInsets.Type.statusBars())
        }
    }
}

/**
 * Applies Zen Mode status-bar visibility and display-cutout layout mode to [window],
 * preserving transient swipe-to-reveal behavior and skipping redundant attribute updates.
 */
fun applyWindowStatusBarMode(
    window: Window,
    hideStatusBar: Boolean,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val targetMode =
            if (hideStatusBar) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            }
        if (window.attributes.layoutInDisplayCutoutMode != targetMode) {
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode = targetMode
                }
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val targetMode =
            if (hideStatusBar) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            }
        if (window.attributes.layoutInDisplayCutoutMode != targetMode) {
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode = targetMode
                }
        }
    }
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (hideStatusBar) {
        controller.hide(WindowInsetsCompat.Type.statusBars())
    } else {
        controller.show(WindowInsetsCompat.Type.statusBars())
    }
}
