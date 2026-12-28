package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

/**
 * Virtualized code surface with two rendering modes:
 * - **Free-pan mode (`wrapLines = false`)**: Smooth 2D/diagonal panning with independent X and Y
 *   spline-based decay flings driving a virtualized `LazyColumn` vertically and GPU
 *   `graphicsLayer` translation horizontally with a pinned line-number gutter.
 * - **Wrap mode (`wrapLines = true`)**: Virtualized `LazyColumn` with soft-wrapped lines.
 */
@Composable
fun LitHubFreePanCodeSurface(
    lines: List<AnnotatedString>,
    modifier: Modifier = Modifier,
    wrapLines: Boolean = LocalCodeWordWrapDefault.current,
    showLineNumbers: Boolean = true,
    lineNumbers: List<Int>? = null,
    lineBackgrounds: List<Color>? = null,
    selectedLineRange: IntRange? = null,
    onLineClick: ((Int) -> Unit)? = null,
    onRowClick: ((Int) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    scrollToLineIndex: Int? = null,
    scrollToLineRequestId: Int = 0,
    resetScrollOnLinesChange: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(top = 8.dp, bottom = 24.dp),
    overrideLineIndex: Int? = null,
    overrideLine: AnnotatedString? = null,
    lineTransform: ((index: Int, line: AnnotatedString) -> AnnotatedString)? = null,
) {
    if (lines.isEmpty()) {
        Box(modifier = modifier)
        return
    }

    if (wrapLines) {
        WrappedCodeSurface(
            lines = lines,
            showLineNumbers = showLineNumbers,
            lineNumbers = lineNumbers,
            lineBackgrounds = lineBackgrounds,
            selectedLineRange = selectedLineRange,
            onLineClick = onLineClick,
            onRowClick = onRowClick,
            listState = listState,
            scrollToLineIndex = scrollToLineIndex,
            scrollToLineRequestId = scrollToLineRequestId,
            resetScrollOnLinesChange = resetScrollOnLinesChange,
            contentPadding = contentPadding,
            overrideLineIndex = overrideLineIndex,
            overrideLine = overrideLine,
            lineTransform = lineTransform,
            modifier = modifier,
        )
    } else {
        FreePan2DCodeSurface(
            lines = lines,
            showLineNumbers = showLineNumbers,
            lineNumbers = lineNumbers,
            lineBackgrounds = lineBackgrounds,
            selectedLineRange = selectedLineRange,
            onLineClick = onLineClick,
            onRowClick = onRowClick,
            listState = listState,
            scrollToLineIndex = scrollToLineIndex,
            scrollToLineRequestId = scrollToLineRequestId,
            resetScrollOnLinesChange = resetScrollOnLinesChange,
            contentPadding = contentPadding,
            overrideLineIndex = overrideLineIndex,
            overrideLine = overrideLine,
            lineTransform = lineTransform,
            modifier = modifier,
        )
    }
}

@Composable
private fun WrappedCodeSurface(
    lines: List<AnnotatedString>,
    showLineNumbers: Boolean,
    lineNumbers: List<Int>?,
    lineBackgrounds: List<Color>?,
    selectedLineRange: IntRange?,
    onLineClick: ((Int) -> Unit)?,
    onRowClick: ((Int) -> Unit)?,
    listState: LazyListState,
    scrollToLineIndex: Int?,
    scrollToLineRequestId: Int,
    resetScrollOnLinesChange: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    overrideLineIndex: Int? = null,
    overrideLine: AnnotatedString? = null,
    lineTransform: ((index: Int, line: AnnotatedString) -> AnnotatedString)? = null,
) {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val gutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = lines.size,
            lineNumbers = lineNumbers,
            horizontalPadding = 18.dp,
            textStyle = codeTextStyle,
        )

    LaunchedEffect(lines, resetScrollOnLinesChange) {
        if (resetScrollOnLinesChange) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(scrollToLineIndex, scrollToLineRequestId, lines.size) {
        val target = scrollToLineIndex ?: return@LaunchedEffect
        if (target in lines.indices) {
            listState.scrollToItem((target - 2).coerceAtLeast(0))
        }
    }

    OptionalSelectionContainer(
        enabled = lines.size <= SELECTION_CONTAINER_MAX_LINES,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            itemsIndexed(
                items = lines,
                key = { index, _ -> index },
                contentType = { _, _ -> "code_line" },
            ) { index, line ->
                val isSelected = selectedLineRange != null && index in selectedLineRange
                val displayLineNumber = lineNumbers?.getOrNull(index) ?: (index + 1)
                val renderedLine =
                    when {
                        overrideLine != null && index == overrideLineIndex -> overrideLine
                        lineTransform != null -> lineTransform(index, line)
                        else -> line
                    }
                WrappedCodeLineRow(
                    line = renderedLine,
                    displayLineNumber = displayLineNumber,
                    showLineNumbers = showLineNumbers,
                    gutterWidthDp = gutterWidthDp,
                    isSelected = isSelected,
                    lineBackground = lineBackgrounds?.getOrNull(index) ?: Color.Transparent,
                    onRowClick = onRowClick?.let { callback -> { callback(index) } },
                    onLineNumberClick = onLineClick?.let { callback -> { callback(index) } },
                )
            }
        }
    }
}

@Composable
private fun FreePan2DCodeSurface(
    lines: List<AnnotatedString>,
    showLineNumbers: Boolean,
    lineNumbers: List<Int>?,
    lineBackgrounds: List<Color>?,
    selectedLineRange: IntRange?,
    onLineClick: ((Int) -> Unit)?,
    onRowClick: ((Int) -> Unit)?,
    listState: LazyListState,
    scrollToLineIndex: Int?,
    scrollToLineRequestId: Int,
    resetScrollOnLinesChange: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    overrideLineIndex: Int? = null,
    overrideLine: AnnotatedString? = null,
    lineTransform: ((index: Int, line: AnnotatedString) -> AnnotatedString)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val codeTextStyle = LitHubTheme.codeTextStyle
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
    val selectedLineBg = MaterialTheme.colorScheme.primary.copy(alpha = if (extended.isDark) 0.14f else 0.09f)
    val selectedAccent = MaterialTheme.colorScheme.primary
    val gutterBgColor = extended.codeWell
    val gutterBorderColor = extended.hairline
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val gutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = lines.size,
            lineNumbers = lineNumbers,
            horizontalPadding = 20.dp,
            textStyle = codeTextStyle,
        )
    val gutterWidthPx = if (showLineNumbers) with(density) { gutterWidthDp.toPx() } else 0f
    val horizontalPaddingPx = with(density) { 24.dp.toPx() }
    val dividerStrokePx = with(density) { 0.5.dp.toPx() }

    // Measure the widest line once (accounting for tabs & wide chars) for an accurate horizontal extent.
    // Scan synchronously for small files; offload larger scans to Dispatchers.Default.
    val widestLine by produceState(
        initialValue =
            remember(lines) {
                if (lines.size <= SYNC_MAX_LINE_SCAN_THRESHOLD) {
                    findWidestLine(lines)
                } else {
                    lines.firstOrNull() ?: AnnotatedString("")
                }
            },
        lines,
    ) {
        if (lines.size > SYNC_MAX_LINE_SCAN_THRESHOLD) {
            value =
                withContext(Dispatchers.Default) {
                    findWidestLine(lines, checkCancelled = coroutineContext::ensureActive)
                }
        }
    }
    val contentWidthPx =
        remember(widestLine, textMeasurer, horizontalPaddingPx, codeTextStyle) {
            val measured =
                textMeasurer
                    .measure(
                        text = widestLine,
                        style = codeTextStyle,
                        softWrap = false,
                        maxLines = 1,
                    ).size.width
            measured + horizontalPaddingPx
        }

    val (initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset) =
        remember {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
    val gutterListState =
        rememberLazyListState(
            initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
            initialFirstVisibleItemScrollOffset = initialFirstVisibleItemScrollOffset,
        )
    val viewportWidthPxState = remember { mutableIntStateOf(0) }
    val scrollXState = remember { mutableFloatStateOf(0f) }
    val freePanController = rememberFreePan2DController()
    val latestContentWidthPx = rememberUpdatedState(contentWidthPx)
    val latestGutterWidthPx = rememberUpdatedState(gutterWidthPx)

    fun currentMaxScrollX(): Float {
        val viewportWidth = viewportWidthPxState.intValue
        if (viewportWidth <= 0) return 0f
        val codeViewportWidth = (viewportWidth - latestGutterWidthPx.value).coerceAtLeast(0f)
        val raw = latestContentWidthPx.value - codeViewportWidth
        return if (raw.isFinite() && raw > 0f) raw else 0f
    }

    val horizontalAdapter =
        rememberFloatStateHorizontalScrollAdapter(
            scrollXState = scrollXState,
            maxScrollX = ::currentMaxScrollX,
        )

    LaunchedEffect(contentWidthPx, gutterWidthPx) {
        scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
    }

    LaunchedEffect(lines, resetScrollOnLinesChange) {
        if (resetScrollOnLinesChange) {
            freePanController.cancelFlings()
            scrollXState.floatValue = 0f
            listState.scrollToItem(0)
            if (showLineNumbers) {
                gutterListState.scrollToItem(0)
            }
        }
    }

    LaunchedEffect(scrollToLineIndex, scrollToLineRequestId, lines.size) {
        val target = scrollToLineIndex ?: return@LaunchedEffect
        if (target in lines.indices) {
            freePanController.cancelFlings()
            val clampedTarget = (target - 2).coerceAtLeast(0)
            listState.scrollToItem(clampedTarget)
            if (showLineNumbers) {
                gutterListState.scrollToItem(clampedTarget)
            }
        }
    }

    SideEffect {
        val maxScroll = currentMaxScrollX()
        val current = scrollXState.floatValue
        scrollXState.floatValue = if (current.isFinite()) current.coerceIn(0f, maxScroll) else 0f
    }

    Box(
        modifier =
            modifier
                .clipToBounds()
                .onSizeChanged { size ->
                    viewportWidthPxState.intValue = size.width
                    scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
                }.drawBehind {
                    val info = listState.layoutInfo
                    val hasSelection = selectedLineRange != null
                    val hasBackgrounds = !lineBackgrounds.isNullOrEmpty()
                    if (!hasSelection && !hasBackgrounds) return@drawBehind
                    val accentWidthPx = CODE_SELECTION_ACCENT_WIDTH.toPx()
                    info.visibleItemsInfo.forEach { item ->
                        val isSelected = selectedLineRange != null && item.index in selectedLineRange
                        val bg =
                            if (isSelected) {
                                selectedLineBg
                            } else {
                                lineBackgrounds?.getOrNull(item.index) ?: Color.Transparent
                            }
                        if (bg != Color.Transparent) {
                            drawRect(
                                color = bg,
                                topLeft = Offset(0f, item.offset.toFloat()),
                                size = Size(size.width, item.size.toFloat()),
                            )
                        }
                        if (isSelected) {
                            drawRect(
                                color = selectedAccent,
                                topLeft = Offset(0f, item.offset.toFloat()),
                                size = Size(accentWidthPx, item.size.toFloat()),
                            )
                        }
                    }
                }.litHubFreePan2DScroll(
                    listState = listState,
                    horizontalAdapter = horizontalAdapter,
                    controller = freePanController,
                    onVerticalScrollConsumed = { consumedY ->
                        if (showLineNumbers) {
                            gutterListState.dispatchRawDelta(consumedY)
                        }
                    },
                ),
    ) {
        OptionalSelectionContainer(
            enabled = lines.size <= SELECTION_CONTAINER_MAX_LINES,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(start = if (showLineNumbers) gutterWidthDp else 0.dp)
                            .clipToBounds(),
                ) {
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = false,
                        contentPadding = contentPadding,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { translationX = -scrollXState.floatValue },
                    ) {
                        itemsIndexed(
                            items = lines,
                            key = { index, _ -> index },
                            contentType = { _, _ -> "code_line" },
                        ) { index, line ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (onRowClick != null) {
                                                Modifier.clickable { onRowClick(index) }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                val renderedLine =
                                    when {
                                        overrideLine != null && index == overrideLineIndex -> overrideLine
                                        lineTransform != null -> lineTransform(index, line)
                                        else -> line
                                    }
                                Text(
                                    text = renderedLine,
                                    style = codeTextStyle,
                                    color = plainTextColor,
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Visible,
                                    modifier =
                                        Modifier
                                            .wrapContentWidth(align = Alignment.Start, unbounded = true)
                                            .padding(horizontal = 12.dp),
                                )
                            }
                        }
                    }
                }
                if (showLineNumbers) {
                    Box(
                        modifier =
                            Modifier
                                .width(gutterWidthDp)
                                .fillMaxHeight()
                                .background(gutterBgColor)
                                .drawBehind {
                                    drawLine(
                                        color = gutterBorderColor,
                                        start = Offset(size.width - dividerStrokePx / 2f, 0f),
                                        end = Offset(size.width - dividerStrokePx / 2f, size.height),
                                        strokeWidth = dividerStrokePx,
                                    )
                                },
                    ) {
                        LazyColumn(
                            state = gutterListState,
                            userScrollEnabled = false,
                            contentPadding = contentPadding,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                items = lines,
                                key = { index, _ -> index },
                                contentType = { _, _ -> "code_gutter" },
                            ) { index, _ ->
                                val isSelected = selectedLineRange != null && index in selectedLineRange
                                val displayLineNumber = lineNumbers?.getOrNull(index) ?: (index + 1)
                                CodeLineNumberCell(
                                    lineNumber = displayLineNumber,
                                    isSelected = isSelected,
                                    selectedAccent = selectedAccent,
                                    defaultTextColor = extended.textTertiary,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) selectedLineBg else Color.Transparent)
                                            .codeSelectionAccentBar(
                                                isSelected = isSelected,
                                                accentColor = selectedAccent,
                                            ),
                                    textStyle = codeTextStyle,
                                    onClick = onLineClick?.let { callback -> { callback(index) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Horizontal scroll adapter for [litHubFreePan2DScroll], enabling callers to drive either a GPU
 * `graphicsLayer` offset ([MutableFloatState]) or a Compose [ScrollState].
 */
interface FreePanHorizontalScrollAdapter {
    val currentScrollX: Float
    val maxScrollX: Float

    /** Applies a finger-space horizontal delta and returns the signed finger-space delta consumed. */
    fun applyDragDelta(deltaX: Float): Float

    /** Applies a horizontal decay fling step and returns true when the fling should stop at an edge. */
    fun applyFlingStep(stepX: Float): Boolean
}

/**
 * Controller for cancelling active 2D free-pan decay flings during programmatic scroll resets.
 */
@Stable
class FreePan2DController internal constructor() {
    internal var xFlingJob: Job? = null
    internal var yFlingJob: Job? = null

    fun cancelFlings() {
        xFlingJob?.cancel()
        yFlingJob?.cancel()
        xFlingJob = null
        yFlingJob = null
    }
}

@Composable
fun rememberFreePan2DController(): FreePan2DController {
    val controller = remember { FreePan2DController() }
    DisposableEffect(controller) {
        onDispose { controller.cancelFlings() }
    }
    return controller
}

@Composable
fun rememberFloatStateHorizontalScrollAdapter(
    scrollXState: MutableFloatState,
    maxScrollX: () -> Float,
): FreePanHorizontalScrollAdapter {
    val latestMaxScrollX by rememberUpdatedState(maxScrollX)
    return remember(scrollXState) {
        object : FreePanHorizontalScrollAdapter {
            override val currentScrollX: Float
                get() = scrollXState.floatValue

            override val maxScrollX: Float
                get() = latestMaxScrollX()

            override fun applyDragDelta(deltaX: Float): Float {
                val step = clampHorizontalScrollStep(scrollXState.floatValue, deltaX, this.maxScrollX)
                scrollXState.floatValue = step.nextScrollX
                return step.consumedX
            }

            override fun applyFlingStep(stepX: Float): Boolean {
                val step = clampHorizontalScrollStep(scrollXState.floatValue, stepX, this.maxScrollX)
                scrollXState.floatValue = step.nextScrollX
                return step.shouldStopFling
            }
        }
    }
}

@Composable
fun rememberScrollStateHorizontalScrollAdapter(scrollState: ScrollState): FreePanHorizontalScrollAdapter =
    remember(scrollState) {
        object : FreePanHorizontalScrollAdapter {
            override val currentScrollX: Float
                get() = scrollState.value.toFloat()

            override val maxScrollX: Float
                get() = if (scrollState.maxValue == Int.MAX_VALUE) 0f else scrollState.maxValue.toFloat()

            override fun applyDragDelta(deltaX: Float): Float = -scrollState.dispatchRawDelta(-deltaX)

            override fun applyFlingStep(stepX: Float): Boolean {
                val targetScrollX = -stepX
                val consumedScrollX = scrollState.dispatchRawDelta(targetScrollX)
                return consumedScrollX == 0f || abs(targetScrollX - consumedScrollX) > FLING_STOP_EPSILON_PX
            }
        }
    }

/**
 * Attaches 2D free-pan drag and independent X/Y spline decay flings to a container hosting a
 * [LazyListState] with `userScrollEnabled = false`, while dispatching vertical pre/post scroll
 * and pre/post fling through [NestedScrollDispatcher] so ancestor chrome (such as
 * [ZenAutoHideHeader]) reacts 1:1 with user gestures.
 */
@Composable
fun Modifier.litHubFreePan2DScroll(
    listState: LazyListState,
    horizontalScrollState: ScrollState,
    enabled: Boolean = true,
    controller: FreePan2DController = rememberFreePan2DController(),
    onVerticalScrollConsumed: (Float) -> Unit = {},
): Modifier {
    val horizontalAdapter = rememberScrollStateHorizontalScrollAdapter(horizontalScrollState)
    return litHubFreePan2DScroll(
        listState = listState,
        horizontalAdapter = horizontalAdapter,
        enabled = enabled,
        controller = controller,
        onVerticalScrollConsumed = onVerticalScrollConsumed,
    )
}

/**
 * Attaches 2D free-pan drag and independent X/Y spline decay flings with a pluggable
 * [FreePanHorizontalScrollAdapter] and full vertical [NestedScrollDispatcher] propagation.
 */
@Composable
fun Modifier.litHubFreePan2DScroll(
    listState: LazyListState,
    horizontalAdapter: FreePanHorizontalScrollAdapter,
    enabled: Boolean = true,
    controller: FreePan2DController = rememberFreePan2DController(),
    onVerticalScrollConsumed: (Float) -> Unit = {},
): Modifier {
    LaunchedEffect(enabled, controller) {
        if (!enabled) {
            controller.cancelFlings()
        }
    }
    if (!enabled) return this

    val coroutineScope = rememberCoroutineScope()
    val splineDecay = rememberSplineBasedDecay<Float>()
    val nestedScrollDispatcher = remember { NestedScrollDispatcher() }
    val noopNestedScrollConnection = remember { object : NestedScrollConnection {} }
    val latestOnVerticalScrollConsumed by rememberUpdatedState(onVerticalScrollConsumed)

    val verticalTarget =
        FreePanVerticalScrollTarget(
            listState = listState,
            nestedScrollDispatcher = nestedScrollDispatcher,
            onVerticalScrollConsumed = latestOnVerticalScrollConsumed,
        )

    fun applyDragDelta(delta: Offset) {
        val consumedX = if (delta.x != 0f) horizontalAdapter.applyDragDelta(delta.x) else 0f
        if (delta.y != 0f) {
            verticalTarget.dispatchScrollDelta(
                deltaY = delta.y,
                consumedX = consumedX,
                source = NestedScrollSource.UserInput,
            )
        }
    }

    fun launchIndependentFlings(velocity: Velocity) {
        controller.cancelFlings()
        controller.yFlingJob =
            coroutineScope.launchFreePanVerticalFling(
                velocityY = velocity.y,
                splineDecay = splineDecay,
                target = verticalTarget,
            )
        controller.xFlingJob =
            coroutineScope.launchFreePanHorizontalFling(
                velocityX = velocity.x,
                splineDecay = splineDecay,
                horizontalAdapter = horizontalAdapter,
            )
    }

    return this
        .nestedScroll(noopNestedScrollConnection, nestedScrollDispatcher)
        .freePanPointerInput(
            listState,
            horizontalAdapter,
            splineDecay,
            onGestureStart = controller::cancelFlings,
            shouldCancelOnSlop = { accumulated ->
                shouldCancelFreePan2DOnSlop(
                    accumulated = accumulated,
                    canScrollBackwardY = listState.canScrollBackward,
                    canScrollForwardY = listState.canScrollForward,
                    scrollX = horizontalAdapter.currentScrollX,
                    maxScrollX = horizontalAdapter.maxScrollX,
                )
            },
            onDragDelta = ::applyDragDelta,
            onFling = ::launchIndependentFlings,
        )
}

private class FreePanVerticalScrollTarget(
    private val listState: LazyListState,
    val nestedScrollDispatcher: NestedScrollDispatcher,
    private val onVerticalScrollConsumed: (Float) -> Unit,
) {
    fun dispatchScrollDelta(
        deltaY: Float,
        consumedX: Float,
        source: NestedScrollSource,
    ): Float {
        val preConsumed =
            nestedScrollDispatcher.dispatchPreScroll(
                available = Offset(0f, deltaY),
                source = source,
            )
        val remainingY = deltaY - preConsumed.y
        val consumedListScrollY =
            if (remainingY != 0f) {
                listState.dispatchRawDelta(-remainingY).also(onVerticalScrollConsumed)
            } else {
                0f
            }
        val totalConsumedY = preConsumed.y - consumedListScrollY
        val unconsumedY = deltaY - totalConsumedY
        nestedScrollDispatcher.dispatchPostScroll(
            consumed = Offset(consumedX, totalConsumedY),
            available = Offset(0f, unconsumedY),
            source = source,
        )
        return unconsumedY
    }
}

private fun CoroutineScope.launchFreePanVerticalFling(
    velocityY: Float,
    splineDecay: DecayAnimationSpec<Float>,
    target: FreePanVerticalScrollTarget,
): Job =
    launch {
        val initialVelocityY =
            if (velocityY.isFinite() && abs(velocityY) > MIN_FLING_VELOCITY_PX_PER_SEC) velocityY else 0f
        val verticalVelocity = Velocity(0f, initialVelocityY)
        val preConsumed = target.nestedScrollDispatcher.dispatchPreFling(verticalVelocity)
        val remainingVelocityY = verticalVelocity.y - preConsumed.y
        var velocityLeftY = remainingVelocityY
        if (remainingVelocityY.isFinite() && abs(remainingVelocityY) > MIN_FLING_VELOCITY_PX_PER_SEC) {
            var lastValue = 0f
            AnimationState(initialValue = 0f, initialVelocity = remainingVelocityY).animateDecay(splineDecay) {
                val stepY = value - lastValue
                lastValue = value
                velocityLeftY = this.velocity
                if (stepY != 0f) {
                    val unconsumedY =
                        target.dispatchScrollDelta(
                            deltaY = stepY,
                            consumedX = 0f,
                            source = NestedScrollSource.SideEffect,
                        )
                    if (abs(unconsumedY) > FLING_STOP_EPSILON_PX) {
                        cancelAnimation()
                    }
                }
            }
        }
        target.nestedScrollDispatcher.dispatchPostFling(
            consumed = Velocity(0f, verticalVelocity.y - velocityLeftY),
            available = Velocity(0f, velocityLeftY),
        )
    }

private fun CoroutineScope.launchFreePanHorizontalFling(
    velocityX: Float,
    splineDecay: DecayAnimationSpec<Float>,
    horizontalAdapter: FreePanHorizontalScrollAdapter,
): Job? {
    if (!velocityX.isFinite() || abs(velocityX) <= MIN_FLING_VELOCITY_PX_PER_SEC) return null
    return launch {
        var lastValue = 0f
        AnimationState(initialValue = 0f, initialVelocity = velocityX).animateDecay(splineDecay) {
            val stepX = value - lastValue
            lastValue = value
            if (stepX != 0f && horizontalAdapter.applyFlingStep(stepX)) {
                cancelAnimation()
            }
        }
    }
}

/**
 * Inline code viewport that supports 2D/diagonal panning inside an enclosing vertically scrollable
 * container (such as `LazyColumn` or `verticalScroll`). Horizontal panning is driven locally via
 * GPU `graphicsLayer` translation with independent spline-based decay flings, while vertical
 * panning and flings are forwarded to the parent scroll container through [NestedScrollDispatcher].
 */
@Composable
fun LitHubFreePanInlineCodeViewport(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val splineDecay = rememberSplineBasedDecay<Float>()
    val nestedScrollDispatcher = remember { NestedScrollDispatcher() }
    val noopNestedScrollConnection = remember { object : NestedScrollConnection {} }
    val scrollXState = remember { mutableFloatStateOf(0f) }
    val viewportWidthPxState = remember { mutableIntStateOf(0) }
    val contentWidthPxState = remember { mutableIntStateOf(0) }
    val flingJobs = remember { FreePanFlingJobs() }

    fun currentMaxScrollX(): Float = max(0, contentWidthPxState.intValue - viewportWidthPxState.intValue).toFloat()

    SideEffect {
        val maxScroll = currentMaxScrollX()
        val current = scrollXState.floatValue
        scrollXState.floatValue = if (current.isFinite()) current.coerceIn(0f, maxScroll) else 0f
    }

    DisposableEffect(flingJobs) {
        onDispose { flingJobs.cancelAll() }
    }

    fun applyDragDelta(delta: Offset) {
        var consumedX = 0f
        if (delta.x != 0f) {
            val step = clampHorizontalScrollStep(scrollXState.floatValue, delta.x, currentMaxScrollX())
            scrollXState.floatValue = step.nextScrollX
            consumedX = step.consumedX
        }
        if (delta.y != 0f) {
            val availableY = Offset(0f, delta.y)
            val preConsumed =
                nestedScrollDispatcher.dispatchPreScroll(
                    available = availableY,
                    source = NestedScrollSource.UserInput,
                )
            val remainingY = availableY - preConsumed
            nestedScrollDispatcher.dispatchPostScroll(
                consumed = Offset(consumedX, preConsumed.y),
                available = remainingY,
                source = NestedScrollSource.UserInput,
            )
        }
    }

    fun launchIndependentFlings(velocity: Velocity) {
        flingJobs.cancelAll()
        flingJobs.x =
            coroutineScope.launchHorizontalDecayFling(
                velocityX = velocity.x,
                splineDecay = splineDecay,
                scrollXState = scrollXState,
                currentMaxScrollX = ::currentMaxScrollX,
            )
        if (velocity.y.isFinite() && abs(velocity.y) > MIN_FLING_VELOCITY_PX_PER_SEC) {
            flingJobs.y =
                coroutineScope.launch {
                    val verticalVelocity = Velocity(0f, velocity.y)
                    val preConsumed = nestedScrollDispatcher.dispatchPreFling(verticalVelocity)
                    val remaining = verticalVelocity - preConsumed
                    nestedScrollDispatcher.dispatchPostFling(
                        consumed = preConsumed,
                        available = remaining,
                    )
                }
        }
    }

    Box(
        modifier =
            modifier
                .clipToBounds()
                .nestedScroll(noopNestedScrollConnection, nestedScrollDispatcher)
                .onSizeChanged { size ->
                    viewportWidthPxState.intValue = size.width
                    scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
                }.freePanPointerInput(
                    splineDecay,
                    onGestureStart = flingJobs::cancelAll,
                    shouldCancelOnSlop = { accumulated ->
                        shouldCancelInlineFreePanOnSlop(
                            accumulated = accumulated,
                            scrollX = scrollXState.floatValue,
                            maxScrollX = currentMaxScrollX(),
                        )
                    },
                    onDragDelta = ::applyDragDelta,
                    onFling = ::launchIndependentFlings,
                ),
    ) {
        Box(
            modifier =
                Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .onSizeChanged { size ->
                        contentWidthPxState.intValue = size.width
                        scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
                    }.graphicsLayer { translationX = -scrollXState.floatValue },
            content = content,
        )
    }
}

/**
 * Non-virtualized inline code block for use inside enclosing vertically scrollable containers
 * (such as `LazyColumn` or `verticalScroll`).
 * - **Wrap mode (`wrapLines = true`)**: Renders soft-wrapped lines inside a [SelectionContainer]
 *   with a non-selectable line-number gutter.
 * - **Unwrapped mode (`wrapLines = false`)**: Renders a pinned, non-selectable line-number gutter
 *   next to a horizontally pannable [LitHubFreePanInlineCodeViewport].
 */
@Composable
fun LitHubInlineCodeBlock(
    lines: List<AnnotatedString>,
    modifier: Modifier = Modifier,
    wrapLines: Boolean = LocalCodeWordWrapDefault.current,
    showLineNumbers: Boolean = true,
    lineNumbers: List<Int>? = null,
    selectedLineRange: IntRange? = null,
    onLineClick: ((Int) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val codeTextStyle = LitHubTheme.codeTextStyle
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
    val selectedLineBg = MaterialTheme.colorScheme.primary.copy(alpha = if (extended.isDark) 0.14f else 0.09f)
    val selectedAccent = MaterialTheme.colorScheme.primary
    val gutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = lines.size,
            lineNumbers = lineNumbers,
            horizontalPadding = 20.dp,
            textStyle = codeTextStyle,
        )

    val codeContainerModifier =
        modifier
            .fillMaxWidth()
            .background(extended.codeWell)
            .padding(vertical = 8.dp)

    if (wrapLines) {
        SelectionContainer {
            Column(modifier = codeContainerModifier) {
                lines.forEachIndexed { index, line ->
                    val isSelected = selectedLineRange != null && index in selectedLineRange
                    val displayLineNumber = lineNumbers?.getOrNull(index) ?: (index + 1)
                    WrappedCodeLineRow(
                        line = line,
                        displayLineNumber = displayLineNumber,
                        showLineNumbers = showLineNumbers,
                        gutterWidthDp = gutterWidthDp,
                        isSelected = isSelected,
                        onLineNumberClick = onLineClick?.let { callback -> { callback(index) } },
                    )
                }
            }
        }
    } else {
        Row(modifier = codeContainerModifier) {
            if (showLineNumbers) {
                Column(
                    modifier =
                        Modifier
                            .width(gutterWidthDp)
                            .drawBehind {
                                val stroke = 0.5.dp.toPx()
                                drawLine(
                                    color = extended.hairline,
                                    start = Offset(size.width - stroke / 2f, 0f),
                                    end = Offset(size.width - stroke / 2f, size.height),
                                    strokeWidth = stroke,
                                )
                            },
                ) {
                    lines.forEachIndexed { index, _ ->
                        val isSelected = selectedLineRange != null && index in selectedLineRange
                        val displayLineNumber = lineNumbers?.getOrNull(index) ?: (index + 1)
                        CodeLineNumberCell(
                            lineNumber = displayLineNumber,
                            isSelected = isSelected,
                            selectedAccent = selectedAccent,
                            defaultTextColor = extended.textTertiary,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) selectedLineBg else Color.Transparent)
                                    .codeSelectionAccentBar(
                                        isSelected = isSelected,
                                        accentColor = selectedAccent,
                                    ),
                            textStyle = codeTextStyle,
                            onClick = onLineClick?.let { callback -> { callback(index) } },
                        )
                    }
                }
            }
            LitHubFreePanInlineCodeViewport(
                modifier = Modifier.weight(1f),
            ) {
                SelectionContainer {
                    Column {
                        lines.forEachIndexed { index, line ->
                            val isSelected = selectedLineRange != null && index in selectedLineRange
                            Text(
                                text = line,
                                style = codeTextStyle,
                                color = plainTextColor,
                                softWrap = false,
                                maxLines = 1,
                                modifier =
                                    Modifier
                                        .background(if (isSelected) selectedLineBg else Color.Transparent)
                                        .padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal val CODE_SELECTION_ACCENT_WIDTH = 2.5.dp

internal fun calculateCodeGutterDigits(
    lineCount: Int,
    lineNumbers: List<Int>? = null,
): Int {
    val maxLineNumber = max(0, max(lineCount, lineNumbers?.maxOrNull() ?: 0))
    return max(2, maxLineNumber.toString().length)
}

@Composable
fun rememberCodeGutterWidthDp(
    lineCount: Int,
    lineNumbers: List<Int>? = null,
    horizontalPadding: Dp = 20.dp,
    textStyle: TextStyle = LitHubTheme.codeTextStyle,
): Dp {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val gutterDigits =
        remember(lineCount, lineNumbers) {
            calculateCodeGutterDigits(lineCount = lineCount, lineNumbers = lineNumbers)
        }
    return remember(gutterDigits, textMeasurer, density, horizontalPadding, textStyle) {
        val digitsWidthPx =
            textMeasurer
                .measure(
                    text = "9".repeat(gutterDigits),
                    style = textStyle,
                    softWrap = false,
                    maxLines = 1,
                ).size.width
        val measuredDigitsDp = with(density) { digitsWidthPx.toDp() }
        val minProportionalDigitsDp =
            with(density) {
                (textStyle.fontSize.toPx() * 0.6f * gutterDigits).toDp()
            }
        maxOf(measuredDigitsDp, minProportionalDigitsDp) + horizontalPadding
    }
}

internal fun Modifier.codeSelectionAccentBar(
    isSelected: Boolean,
    accentColor: Color,
): Modifier =
    drawBehind {
        if (isSelected) {
            drawRect(
                color = accentColor,
                topLeft = Offset.Zero,
                size = Size(CODE_SELECTION_ACCENT_WIDTH.toPx(), size.height),
            )
        }
    }

@Composable
internal fun CodeLineNumberCell(
    lineNumber: Int,
    isSelected: Boolean,
    selectedAccent: Color,
    defaultTextColor: Color,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = LitHubTheme.codeTextStyle,
    onClick: (() -> Unit)? = null,
) {
    DisableSelection {
        Text(
            text = lineNumber.toString(),
            style =
                if (isSelected) {
                    textStyle.copy(fontWeight = FontWeight.SemiBold)
                } else {
                    textStyle
                },
            color = if (isSelected) selectedAccent else defaultTextColor,
            textAlign = TextAlign.End,
            softWrap = false,
            maxLines = 1,
            modifier =
                modifier
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(onClick = onClick)
                        } else {
                            Modifier
                        },
                    ).padding(start = 8.dp, end = 10.dp),
        )
    }
}

@Composable
private fun WrappedCodeLineRow(
    line: AnnotatedString,
    displayLineNumber: Int,
    showLineNumbers: Boolean,
    gutterWidthDp: Dp,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    lineBackground: Color = Color.Transparent,
    onRowClick: (() -> Unit)? = null,
    onLineNumberClick: (() -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val codeTextStyle = LitHubTheme.codeTextStyle
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
    val selectedAccent = MaterialTheme.colorScheme.primary
    val selectedLineBg = selectedAccent.copy(alpha = if (extended.isDark) 0.14f else 0.09f)
    val bgColor = if (isSelected) selectedLineBg else lineBackground
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(bgColor)
                .then(if (onRowClick != null) Modifier.clickable(onClick = onRowClick) else Modifier)
                .codeSelectionAccentBar(isSelected = isSelected, accentColor = selectedAccent)
                .padding(end = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (showLineNumbers) {
            CodeLineNumberCell(
                lineNumber = displayLineNumber,
                isSelected = isSelected,
                selectedAccent = selectedAccent,
                defaultTextColor = extended.textTertiary,
                modifier = Modifier.width(gutterWidthDp),
                textStyle = codeTextStyle,
                onClick = onLineNumberClick,
            )
        }
        Text(
            text = line,
            style = codeTextStyle,
            color = plainTextColor,
            softWrap = true,
            modifier = Modifier.weight(1f).padding(start = if (showLineNumbers) 0.dp else 12.dp),
        )
    }
}

private fun CoroutineScope.launchHorizontalDecayFling(
    velocityX: Float,
    splineDecay: DecayAnimationSpec<Float>,
    scrollXState: MutableFloatState,
    currentMaxScrollX: () -> Float,
): Job? {
    if (!velocityX.isFinite() || abs(velocityX) <= MIN_FLING_VELOCITY_PX_PER_SEC) return null
    return launch {
        var lastValue = 0f
        AnimationState(initialValue = 0f, initialVelocity = velocityX).animateDecay(splineDecay) {
            val stepX = value - lastValue
            lastValue = value
            if (stepX != 0f) {
                val step = clampHorizontalScrollStep(scrollXState.floatValue, stepX, currentMaxScrollX())
                scrollXState.floatValue = step.nextScrollX
                if (step.shouldStopFling) cancelAnimation()
            }
        }
    }
}

private fun Modifier.freePanPointerInput(
    vararg keys: Any?,
    onGestureStart: () -> Unit,
    shouldCancelOnSlop: (Offset) -> Boolean,
    onDragDelta: (Offset) -> Unit,
    onFling: (Velocity) -> Unit,
): Modifier =
    pointerInput(*keys) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            onGestureStart()
            val velocityTracker = VelocityTracker().apply { addPointerInputChange(down) }
            val tracker =
                FreePanDragTracker(
                    activePointerId = down.id,
                    touchSlop = viewConfiguration.touchSlop,
                    velocityTracker = velocityTracker,
                    shouldCancelOnSlop = shouldCancelOnSlop,
                    onDragDelta = onDragDelta,
                )
            while (tracker.processChanges(awaitPointerEvent().changes)) {
                // Continue tracking until the gesture ends or is cancelled.
            }
            if (tracker.isFlingEligible) {
                val maxV = viewConfiguration.maximumFlingVelocity
                onFling(velocityTracker.calculateVelocity(Velocity(maxV, maxV)))
            }
        }
    }

private class FreePanDragTracker(
    private var activePointerId: PointerId,
    private val touchSlop: Float,
    private val velocityTracker: VelocityTracker,
    private val shouldCancelOnSlop: (Offset) -> Boolean,
    private val onDragDelta: (Offset) -> Unit,
) {
    private var dragStarted = false
    private var accumulated = Offset.Zero
    private var cancelled = false

    val isFlingEligible: Boolean
        get() = dragStarted && !cancelled

    fun processChanges(changes: List<PointerInputChange>): Boolean {
        val change = changes.findActiveOrPressed(activePointerId) ?: return false
        return when {
            change.id != activePointerId -> {
                switchPointer(change)
                true
            }
            !change.pressed -> handlePointerRelease(change, changes)
            change.isConsumed -> {
                cancelled = true
                false
            }
            else -> handleActiveMove(change)
        }
    }

    private fun handlePointerRelease(
        change: PointerInputChange,
        changes: List<PointerInputChange>,
    ): Boolean {
        val nextPressed = changes.firstOrNull { it.pressed }
        if (nextPressed != null) {
            switchPointer(nextPressed)
            return true
        }
        cancelled = change.isConsumed
        if (!cancelled) velocityTracker.addPointerInputChange(change)
        return false
    }

    private fun handleActiveMove(change: PointerInputChange): Boolean {
        val delta = change.positionChange()
        velocityTracker.addPointerInputChange(change)
        if (!dragStarted) {
            accumulated += delta
            if (accumulated.getDistance() < touchSlop) return true
            if (shouldCancelOnSlop(accumulated)) {
                cancelled = true
            } else {
                dragStarted = true
            }
        }
        if (dragStarted && delta != Offset.Zero) {
            onDragDelta(delta)
            change.consume()
        }
        return !cancelled
    }

    private fun switchPointer(change: PointerInputChange) {
        activePointerId = change.id
        velocityTracker.resetTracking()
        velocityTracker.addPointerInputChange(change)
    }
}

private fun List<PointerInputChange>.findActiveOrPressed(activePointerId: PointerId): PointerInputChange? =
    firstOrNull { it.id == activePointerId } ?: firstOrNull { it.pressed }

internal data class HorizontalScrollStep(
    val nextScrollX: Float,
    val consumedX: Float,
    val shouldStopFling: Boolean,
)

internal fun clampHorizontalScrollStep(
    currentScrollX: Float,
    deltaX: Float,
    maxScrollX: Float,
): HorizontalScrollStep {
    val safeMaxScrollX = if (maxScrollX.isFinite() && maxScrollX > 0f) maxScrollX else 0f
    val prevX = if (currentScrollX.isFinite()) currentScrollX.coerceIn(0f, safeMaxScrollX) else 0f
    val nextX = (prevX - deltaX).coerceIn(0f, safeMaxScrollX)
    val consumedX = prevX - nextX
    return HorizontalScrollStep(nextX, consumedX, abs(deltaX - consumedX) > FLING_STOP_EPSILON_PX)
}

internal fun shouldCancelFreePan2DOnSlop(
    accumulated: Offset,
    canScrollBackwardY: Boolean,
    canScrollForwardY: Boolean,
    scrollX: Float,
    maxScrollX: Float,
): Boolean =
    if (abs(accumulated.y) > abs(accumulated.x)) {
        val atTopEdge = accumulated.y > 0f && !canScrollBackwardY
        val atBottomEdge = accumulated.y < 0f && !canScrollForwardY
        atTopEdge || atBottomEdge
    } else {
        isAtHorizontalEdge(deltaX = accumulated.x, scrollX = scrollX, maxScrollX = maxScrollX)
    }

internal fun shouldCancelInlineFreePanOnSlop(
    accumulated: Offset,
    scrollX: Float,
    maxScrollX: Float,
): Boolean {
    if (!maxScrollX.isFinite() || maxScrollX <= 0f) return true
    return abs(accumulated.x) >= abs(accumulated.y) &&
        isAtHorizontalEdge(deltaX = accumulated.x, scrollX = scrollX, maxScrollX = maxScrollX)
}

private fun isAtHorizontalEdge(
    deltaX: Float,
    scrollX: Float,
    maxScrollX: Float,
): Boolean {
    val safeMaxScrollX = if (maxScrollX.isFinite() && maxScrollX > 0f) maxScrollX else 0f
    if (safeMaxScrollX <= 0f) return true
    val currentX = if (scrollX.isFinite()) scrollX.coerceIn(0f, safeMaxScrollX) else 0f
    val atStartEdge = deltaX > 0f && currentX <= 0f
    val atEndEdge = deltaX < 0f && currentX >= safeMaxScrollX
    return atStartEdge || atEndEdge
}

@Composable
private fun OptionalSelectionContainer(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (enabled) {
        SelectionContainer(modifier = modifier) {
            content()
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}

internal fun findWidestLine(
    lines: List<AnnotatedString>,
    checkCancelled: () -> Unit = {},
): AnnotatedString {
    var widest: AnnotatedString? = null
    var maxWeight = -1
    lines.forEachIndexed { index, line ->
        if (index and WIDEST_LINE_CANCELLATION_CHECK_MASK == 0) {
            checkCancelled()
        }
        var weight = 0
        val text = line.text
        for (i in text.indices) {
            weight +=
                when (val ch = text[i]) {
                    '\t' -> TAB_WIDTH_WEIGHT
                    else -> if (ch.code > ASCII_MAX_CODE) WIDE_CHAR_WEIGHT else 1
                }
        }
        if (weight > maxWeight) {
            maxWeight = weight
            widest = line
        }
    }
    return widest ?: AnnotatedString("")
}

private const val WIDEST_LINE_CANCELLATION_CHECK_MASK = 0xFF
private const val TAB_WIDTH_WEIGHT = 4
private const val ASCII_MAX_CODE = 0x7F
private const val WIDE_CHAR_WEIGHT = 2
private const val SYNC_MAX_LINE_SCAN_THRESHOLD = 200
private const val SELECTION_CONTAINER_MAX_LINES = 1_000
private const val MIN_FLING_VELOCITY_PX_PER_SEC = 1f
private const val FLING_STOP_EPSILON_PX = 0.5f

private class FreePanFlingJobs {
    var x: Job? = null
    var y: Job? = null

    fun cancelAll() {
        x?.cancel()
        y?.cancel()
        x = null
        y = null
    }
}
