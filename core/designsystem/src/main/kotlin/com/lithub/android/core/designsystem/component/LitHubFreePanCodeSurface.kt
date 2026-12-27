package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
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
import androidx.compose.runtime.SideEffect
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
    val extended = LitHubTheme.extendedColors
    val codeTextStyle = LitHubTheme.codeTextStyle
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
    val selectedLineBg = MaterialTheme.colorScheme.primary.copy(alpha = if (extended.isDark) 0.14f else 0.09f)
    val selectedAccent = MaterialTheme.colorScheme.primary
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
                val bgColor =
                    when {
                        isSelected -> selectedLineBg
                        else -> lineBackgrounds?.getOrNull(index) ?: Color.Transparent
                    }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                            .then(
                                if (onRowClick != null) {
                                    Modifier.clickable { onRowClick(index) }
                                } else {
                                    Modifier
                                },
                            ).codeSelectionAccentBar(
                                isSelected = isSelected,
                                accentColor = selectedAccent,
                            ).padding(end = 12.dp),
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
                            onClick = onLineClick?.let { callback -> { callback(index) } },
                        )
                    }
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
                        softWrap = true,
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(start = if (showLineNumbers) 0.dp else 12.dp),
                    )
                }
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
    val coroutineScope = rememberCoroutineScope()
    val splineDecay = rememberSplineBasedDecay<Float>()
    val flingJobs = remember { FreePanFlingJobs() }
    val latestContentWidthPx = rememberUpdatedState(contentWidthPx)
    val latestGutterWidthPx = rememberUpdatedState(gutterWidthPx)

    fun currentMaxScrollX(): Float {
        val viewportWidth = viewportWidthPxState.intValue
        if (viewportWidth <= 0) return 0f
        val codeViewportWidth = (viewportWidth - latestGutterWidthPx.value).coerceAtLeast(0f)
        val raw = latestContentWidthPx.value - codeViewportWidth
        return if (raw.isFinite() && raw > 0f) raw else 0f
    }

    LaunchedEffect(contentWidthPx, gutterWidthPx) {
        scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
    }

    LaunchedEffect(lines, resetScrollOnLinesChange) {
        if (resetScrollOnLinesChange) {
            flingJobs.cancelAll()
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
            flingJobs.cancelAll()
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

    DisposableEffect(flingJobs) {
        onDispose { flingJobs.cancelAll() }
    }

    fun applyDragDelta(delta: Offset) {
        if (delta.x != 0f) {
            val maxScrollX = currentMaxScrollX()
            val prevX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
            scrollXState.floatValue = (prevX - delta.x).coerceIn(0f, maxScrollX)
        }
        if (delta.y != 0f) {
            val consumedY = listState.dispatchRawDelta(-delta.y)
            if (showLineNumbers) {
                gutterListState.dispatchRawDelta(consumedY)
            }
        }
    }

    fun launchIndependentFlings(velocity: Velocity) {
        flingJobs.cancelAll()
        if (velocity.y.isFinite() && abs(velocity.y) > MIN_FLING_VELOCITY_PX_PER_SEC) {
            flingJobs.y =
                coroutineScope.launch {
                    var lastValue = 0f
                    AnimationState(
                        initialValue = 0f,
                        initialVelocity = velocity.y,
                    ).animateDecay(splineDecay) {
                        val stepY = value - lastValue
                        lastValue = value
                        if (stepY != 0f) {
                            val targetScrollY = -stepY
                            val consumedY = listState.dispatchRawDelta(targetScrollY)
                            if (showLineNumbers) {
                                gutterListState.dispatchRawDelta(consumedY)
                            }
                            if (consumedY == 0f || abs(targetScrollY - consumedY) > FLING_STOP_EPSILON_PX) {
                                cancelAnimation()
                            }
                        }
                    }
                }
        }
        if (velocity.x.isFinite() && abs(velocity.x) > MIN_FLING_VELOCITY_PX_PER_SEC) {
            flingJobs.x =
                coroutineScope.launch {
                    var lastValue = 0f
                    AnimationState(
                        initialValue = 0f,
                        initialVelocity = velocity.x,
                    ).animateDecay(splineDecay) {
                        val stepX = value - lastValue
                        lastValue = value
                        if (stepX != 0f) {
                            val maxScrollX = currentMaxScrollX()
                            val prevX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
                            val nextX = (prevX - stepX).coerceIn(0f, maxScrollX)
                            scrollXState.floatValue = nextX
                            val consumedX = prevX - nextX
                            if (abs(stepX - consumedX) > FLING_STOP_EPSILON_PX) {
                                cancelAnimation()
                            }
                        }
                    }
                }
        }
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
                }.pointerInput(listState, splineDecay) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        flingJobs.cancelAll()

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPointerInputChange(down)

                        val touchSlop = viewConfiguration.touchSlop
                        var activePointerId = down.id
                        var dragStarted = false
                        var accumulated = Offset.Zero
                        var cancelled = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change =
                                event.changes.firstOrNull { it.id == activePointerId }
                                    ?: event.changes.firstOrNull { it.pressed }
                                    ?: break

                            if (change.id != activePointerId) {
                                activePointerId = change.id
                                velocityTracker.resetTracking()
                                velocityTracker.addPointerInputChange(change)
                                continue
                            }

                            if (!change.pressed) {
                                val nextPressed = event.changes.firstOrNull { it.pressed }
                                if (nextPressed != null) {
                                    activePointerId = nextPressed.id
                                    velocityTracker.resetTracking()
                                    velocityTracker.addPointerInputChange(nextPressed)
                                    continue
                                }
                                if (change.isConsumed) {
                                    cancelled = true
                                } else {
                                    velocityTracker.addPointerInputChange(change)
                                }
                                break
                            }

                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }

                            val delta = change.positionChange()
                            velocityTracker.addPointerInputChange(change)

                            if (!dragStarted) {
                                accumulated += delta
                                if (accumulated.getDistance() >= touchSlop) {
                                    val primarilyVertical = abs(accumulated.y) > abs(accumulated.x)
                                    val atVerticalEdge =
                                        (accumulated.y > 0f && !listState.canScrollBackward) ||
                                            (accumulated.y < 0f && !listState.canScrollForward)
                                    val maxScrollX = currentMaxScrollX()
                                    val currentX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
                                    val atHorizontalEdge =
                                        maxScrollX <= 0f ||
                                            (accumulated.x > 0f && currentX <= 0f) ||
                                            (accumulated.x < 0f && currentX >= maxScrollX)
                                    if ((primarilyVertical && atVerticalEdge) ||
                                        (!primarilyVertical && atHorizontalEdge)
                                    ) {
                                        cancelled = true
                                        break
                                    }
                                    dragStarted = true
                                    if (delta != Offset.Zero) {
                                        applyDragDelta(delta)
                                        change.consume()
                                    }
                                }
                            } else if (delta != Offset.Zero) {
                                applyDragDelta(delta)
                                change.consume()
                            }
                        }

                        if (dragStarted && !cancelled) {
                            val maxV = viewConfiguration.maximumFlingVelocity
                            val velocity = velocityTracker.calculateVelocity(Velocity(maxV, maxV))
                            launchIndependentFlings(velocity)
                        }
                    }
                },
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
            val maxScrollX = currentMaxScrollX()
            val prevX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
            val nextX = (prevX - delta.x).coerceIn(0f, maxScrollX)
            scrollXState.floatValue = nextX
            consumedX = prevX - nextX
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
        if (velocity.x.isFinite() && abs(velocity.x) > MIN_FLING_VELOCITY_PX_PER_SEC) {
            flingJobs.x =
                coroutineScope.launch {
                    var lastValue = 0f
                    AnimationState(
                        initialValue = 0f,
                        initialVelocity = velocity.x,
                    ).animateDecay(splineDecay) {
                        val stepX = value - lastValue
                        lastValue = value
                        if (stepX != 0f) {
                            val maxScrollX = currentMaxScrollX()
                            val prevX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
                            val nextX = (prevX - stepX).coerceIn(0f, maxScrollX)
                            scrollXState.floatValue = nextX
                            val consumedX = prevX - nextX
                            if (abs(stepX - consumedX) > FLING_STOP_EPSILON_PX) {
                                cancelAnimation()
                            }
                        }
                    }
                }
        }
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
                }.pointerInput(splineDecay) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        flingJobs.cancelAll()

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPointerInputChange(down)

                        val touchSlop = viewConfiguration.touchSlop
                        var activePointerId = down.id
                        var dragStarted = false
                        var accumulated = Offset.Zero
                        var cancelled = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change =
                                event.changes.firstOrNull { it.id == activePointerId }
                                    ?: event.changes.firstOrNull { it.pressed }
                                    ?: break

                            if (change.id != activePointerId) {
                                activePointerId = change.id
                                velocityTracker.resetTracking()
                                velocityTracker.addPointerInputChange(change)
                                continue
                            }

                            if (!change.pressed) {
                                val nextPressed = event.changes.firstOrNull { it.pressed }
                                if (nextPressed != null) {
                                    activePointerId = nextPressed.id
                                    velocityTracker.resetTracking()
                                    velocityTracker.addPointerInputChange(nextPressed)
                                    continue
                                }
                                if (change.isConsumed) {
                                    cancelled = true
                                } else {
                                    velocityTracker.addPointerInputChange(change)
                                }
                                break
                            }

                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }

                            val delta = change.positionChange()
                            velocityTracker.addPointerInputChange(change)

                            if (!dragStarted) {
                                accumulated += delta
                                if (accumulated.getDistance() >= touchSlop) {
                                    val maxScrollX = currentMaxScrollX()
                                    if (maxScrollX <= 0f) {
                                        cancelled = true
                                        break
                                    }
                                    val primarilyHorizontal = abs(accumulated.x) >= abs(accumulated.y)
                                    val currentX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
                                    val atHorizontalEdge =
                                        (accumulated.x > 0f && currentX <= 0f) ||
                                            (accumulated.x < 0f && currentX >= maxScrollX)
                                    if (primarilyHorizontal && atHorizontalEdge) {
                                        cancelled = true
                                        break
                                    }
                                    dragStarted = true
                                    if (delta != Offset.Zero) {
                                        applyDragDelta(delta)
                                        change.consume()
                                    }
                                }
                            } else if (delta != Offset.Zero) {
                                applyDragDelta(delta)
                                change.consume()
                            }
                        }

                        if (dragStarted && !cancelled) {
                            val maxV = viewConfiguration.maximumFlingVelocity
                            val velocity = velocityTracker.calculateVelocity(Velocity(maxV, maxV))
                            launchIndependentFlings(velocity)
                        }
                    }
                },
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
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) selectedLineBg else Color.Transparent)
                                .codeSelectionAccentBar(
                                    isSelected = isSelected,
                                    accentColor = selectedAccent,
                                ).padding(end = 12.dp),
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
                                onClick = onLineClick?.let { callback -> { callback(index) } },
                            )
                        }
                        Text(
                            text = line,
                            style = codeTextStyle,
                            color = plainTextColor,
                            softWrap = true,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .padding(start = if (showLineNumbers) 0.dp else 12.dp),
                        )
                    }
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
internal fun rememberCodeGutterWidthDp(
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
