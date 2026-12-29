package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Velocity
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * 1:1 finger-coupled scroll-driven header/chrome visibility controller for Zen Mode.
 *
 * Uses [NestedScrollConnection.onPreScroll] (the exact physics of Material 3
 * `TopAppBarDefaults.enterAlwaysScrollBehavior`) so collapsing and expanding the header
 * consumes the exact finger drag pixels — keeping list content locked 1:1 under the user's
 * thumb with zero 2x velocity jump or slip.
 */
@Stable
class ZenScrollChromeState internal constructor(
    initialEnabled: Boolean,
    initialReducedMotion: Boolean = false,
) {
    var enabled: Boolean by mutableStateOf(initialEnabled)
        private set

    var reducedMotion: Boolean by mutableStateOf(initialReducedMotion)
        private set

    var heightLimitPx: Float by mutableFloatStateOf(0f)
        private set

    var heightOffsetPx: Float by mutableFloatStateOf(0f)
        private set

    var canScroll: Boolean by mutableStateOf(true)

    val collapsedFraction: Float
        get() = if (heightLimitPx > 0f) (-heightOffsetPx / heightLimitPx).coerceIn(0f, 1f) else 0f

    val isChromeVisible: Boolean
        get() = !enabled || collapsedFraction < 0.5f

    internal fun updateEnabled(enabled: Boolean) {
        if (this.enabled != enabled) {
            this.enabled = enabled
            if (!enabled) {
                heightOffsetPx = 0f
            }
        }
    }

    internal fun updateReducedMotion(reducedMotion: Boolean) {
        if (this.reducedMotion != reducedMotion) {
            this.reducedMotion = reducedMotion
        }
    }

    internal fun updateHeightLimit(limitPx: Float) {
        val sanitized = limitPx.coerceAtLeast(0f)
        if (heightLimitPx != sanitized) {
            heightLimitPx = sanitized
            val clamped = heightOffsetPx.coerceIn(-sanitized, 0f)
            if (heightOffsetPx != clamped) {
                heightOffsetPx = clamped
            }
        }
    }

    fun show() {
        if (heightOffsetPx != 0f) {
            heightOffsetPx = 0f
        }
    }

    fun hide() {
        if (enabled && heightLimitPx > 0f) {
            heightOffsetPx = -heightLimitPx
        }
    }

    val nestedScrollConnection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!enabled || !canScroll || heightLimitPx <= 0f) {
                    return Offset.Zero
                }
                val delta = available.y
                if (delta < 0f && heightOffsetPx > -heightLimitPx) {
                    val newOffset = (heightOffsetPx + delta).coerceIn(-heightLimitPx, 0f)
                    val consumedY = newOffset - heightOffsetPx
                    heightOffsetPx = newOffset
                    return Offset(0f, consumedY)
                }
                if (delta > 0f && heightOffsetPx < 0f) {
                    val newOffset = (heightOffsetPx + delta).coerceIn(-heightLimitPx, 0f)
                    val consumedY = newOffset - heightOffsetPx
                    heightOffsetPx = newOffset
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                if (enabled && heightLimitPx > 0f && heightOffsetPx < 0f && heightOffsetPx > -heightLimitPx) {
                    val target = if (collapsedFraction < 0.5f) 0f else -heightLimitPx
                    if (reducedMotion) {
                        heightOffsetPx = target
                    } else {
                        Animatable(heightOffsetPx).animateTo(
                            targetValue = target,
                            animationSpec = LitHubMotion.FastFloatSpatialSpec,
                        ) {
                            heightOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
}

@Composable
fun rememberZenScrollChromeState(enabled: Boolean): ZenScrollChromeState {
    val reducedMotion = LitHubTheme.reducedMotion
    val state =
        remember {
            ZenScrollChromeState(
                initialEnabled = enabled,
                initialReducedMotion = reducedMotion,
            )
        }
    state.updateEnabled(enabled)
    state.updateReducedMotion(reducedMotion)
    return state
}

@Composable
fun SyncZenChromeAtTop(
    listState: LazyListState,
    chromeState: ZenScrollChromeState,
) {
    LaunchedEffect(listState, chromeState) {
        snapshotFlow {
            val canScroll = listState.canScrollForward || listState.canScrollBackward
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            canScroll to atTop
        }.distinctUntilChanged()
            .collect { (canScroll, atTop) ->
                chromeState.canScroll = canScroll
                if (!canScroll || atTop) {
                    chromeState.show()
                }
            }
    }
}

@Composable
fun SyncZenChromeAtTop(
    scrollState: ScrollState,
    chromeState: ZenScrollChromeState,
) {
    LaunchedEffect(scrollState, chromeState) {
        snapshotFlow {
            val canScroll = scrollState.maxValue > 0
            val atTop = scrollState.value == 0
            canScroll to atTop
        }.distinctUntilChanged()
            .collect { (canScroll, atTop) ->
                chromeState.canScroll = canScroll
                if (!canScroll || atTop) {
                    chromeState.show()
                }
            }
    }
}

/**
 * 1:1 finger-coupled collapsing header for Zen Mode.
 * Tracks [state]'s measured height and shifts by [ZenScrollChromeState.heightOffsetPx] inside
 * a clipped [Layout], matching the finger drag pixel-for-pixel with zero bounce or jump.
 *
 * When [preserveTopInsets] is `true`, pins [defaultLitHubTopAppBarWindowInsets] in a non-collapsing
 * container with [MaterialTheme.colorScheme.background] outside the collapsible bar and provides
 * [LocalTopAppBarInsetsHandledByParent] so nested [LitHubTopAppBar] instances do not duplicate top
 * insets and [ZenScrollChromeState.heightLimitPx] measures only the collapsible bar height.
 */
@Composable
fun ZenAutoHideHeader(
    state: ZenScrollChromeState,
    modifier: Modifier = Modifier,
    forceVisible: Boolean = false,
    forceHidden: Boolean = false,
    preserveTopInsets: Boolean = false,
    content: @Composable () -> Unit,
) {
    LaunchedEffect(forceVisible) {
        if (forceVisible) {
            state.show()
        }
    }

    val reducedMotion = LitHubTheme.reducedMotion || state.reducedMotion
    if (preserveTopInsets) {
        val topInsets = defaultLitHubTopAppBarWindowInsets()
        Box(
            modifier =
                modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(topInsets),
        ) {
            CompositionLocalProvider(LocalTopAppBarInsetsHandledByParent provides true) {
                ZenAutoHideHeaderBody(
                    state = state,
                    modifier = Modifier,
                    forceVisible = forceVisible,
                    forceHidden = forceHidden,
                    reducedMotion = reducedMotion,
                    content = content,
                )
            }
        }
    } else {
        ZenAutoHideHeaderBody(
            state = state,
            modifier = modifier,
            forceVisible = forceVisible,
            forceHidden = forceHidden,
            reducedMotion = reducedMotion,
            content = content,
        )
    }
}

@Composable
private fun ZenAutoHideHeaderBody(
    state: ZenScrollChromeState,
    modifier: Modifier,
    forceVisible: Boolean,
    forceHidden: Boolean,
    reducedMotion: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = !forceHidden,
        modifier = modifier,
        enter =
            LitHubMotion.expandEnter(
                expandFrom = Alignment.Top,
                reducedMotion = reducedMotion,
            ),
        exit =
            LitHubMotion.collapseExit(
                shrinkTowards = Alignment.Top,
                reducedMotion = reducedMotion,
            ),
    ) {
        Layout(
            modifier = Modifier.clipToBounds(),
            content = content,
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(constraints) }
            val width = placeables.maxOfOrNull { it.width } ?: constraints.minWidth
            val naturalHeight = placeables.maxOfOrNull { it.height } ?: 0
            state.updateHeightLimit(naturalHeight.toFloat())

            val offsetPx =
                if (forceVisible || !state.enabled) {
                    0f
                } else {
                    state.heightOffsetPx.coerceIn(-naturalHeight.toFloat(), 0f)
                }
            val layoutHeight = (naturalHeight + offsetPx).roundToInt().coerceIn(0, naturalHeight)
            val contentAlpha =
                if (naturalHeight > 0) {
                    (1f + offsetPx / naturalHeight.toFloat()).coerceIn(0f, 1f)
                } else {
                    1f
                }
            val yOffset = offsetPx.roundToInt()

            layout(width, layoutHeight) {
                placeables.forEach { placeable ->
                    placeable.placeWithLayer(0, yOffset) {
                        alpha = contentAlpha
                    }
                }
            }
        }
    }
}
