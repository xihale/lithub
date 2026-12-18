package com.lithub.android.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

private const val CODE_CHUNK_LINES = 100

/**
 * High-performance code surface with two rendering modes:
 * - **Free-pan mode (`wrapLines = false`)**: True 2D omnidirectional panning & diagonal
 *   inertia fling (no axis lock), powered by `Animatable` + `rememberSplineBasedDecay` and
 *   zero-recomposition `graphicsLayer` transforms. The line-number gutter stays horizontally
 *   pinned while moving vertically in lockstep with the code viewport.
 * - **Wrap mode (`wrapLines = true`)**: Smooth `LazyColumn` with soft-wrapped lines and
 *   top-aligned line numbers.
 */
@Composable
fun LitHubFreePanCodeSurface(
    lines: List<AnnotatedString>,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
    showLineNumbers: Boolean = true,
    lineBackgrounds: List<Color>? = null,
) {
    if (lines.isEmpty()) {
        Box(modifier = modifier)
        return
    }

    if (wrapLines) {
        WrappedCodeSurface(
            lines = lines,
            showLineNumbers = showLineNumbers,
            lineBackgrounds = lineBackgrounds,
            modifier = modifier,
        )
    } else {
        FreePan2DCodeSurface(
            lines = lines,
            showLineNumbers = showLineNumbers,
            lineBackgrounds = lineBackgrounds,
            modifier = modifier,
        )
    }
}

@Composable
private fun WrappedCodeSurface(
    lines: List<AnnotatedString>,
    showLineNumbers: Boolean,
    lineBackgrounds: List<Color>?,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val codeTheme = LocalCodeTheme.current
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, codeTheme)
    val gutterDigits = remember(lines.size) { max(2, lines.size.toString().length) }
    val gutterWidthDp = remember(gutterDigits) { (gutterDigits * 8 + 18).dp }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        itemsIndexed(
            items = lines,
            key = { index, _ -> index },
        ) { index, line ->
            val bgColor = lineBackgrounds?.getOrNull(index) ?: Color.Transparent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (showLineNumbers) {
                    Text(
                        text = (index + 1).toString(),
                        style = LitHubCodeTextStyle,
                        color = extended.textTertiary,
                        textAlign = TextAlign.End,
                        softWrap = false,
                        modifier = Modifier
                            .width(gutterWidthDp)
                            .padding(start = 8.dp, end = 10.dp),
                    )
                }
                Text(
                    text = line,
                    style = LitHubCodeTextStyle,
                    color = plainTextColor,
                    softWrap = true,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (showLineNumbers) 0.dp else 12.dp),
                )
            }
        }
    }
}

private data class CodeChunk(
    val startLine: Int,
    val lineCount: Int,
    val codeText: AnnotatedString,
    val gutterText: String,
    val backgrounds: List<Color>?,
)

@Composable
private fun FreePan2DCodeSurface(
    lines: List<AnnotatedString>,
    showLineNumbers: Boolean,
    lineBackgrounds: List<Color>?,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val codeTheme = LocalCodeTheme.current
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, codeTheme)
    val gutterBgColor = extended.codeWell
    val gutterBorderColor = extended.hairline
    val scrollbarColor = extended.textTertiary.copy(alpha = 0.35f)

    val chunks = remember(lines, lineBackgrounds) {
        buildCodeChunks(lines = lines, lineBackgrounds = lineBackgrounds)
    }

    val gutterDigits = remember(lines.size) { max(2, lines.size.toString().length) }
    val gutterWidthDp = remember(gutterDigits) { (gutterDigits * 8 + 20).dp }

    val scrollX = remember { Animatable(0f) }
    val scrollY = remember { Animatable(0f) }
    val maxScrollXState = remember { mutableFloatStateOf(0f) }
    val maxScrollYState = remember { mutableFloatStateOf(0f) }
    val viewportWidthState = remember { mutableFloatStateOf(0f) }
    val viewportHeightState = remember { mutableFloatStateOf(0f) }
    val contentWidthState = remember { mutableFloatStateOf(0f) }
    val contentHeightState = remember { mutableFloatStateOf(0f) }

    val flingSpec = rememberSplineBasedDecay<Float>()
    val scope = rememberCoroutineScope()
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val density = LocalDensity.current
    val dividerStrokePx = with(density) { 0.5.dp.toPx() }
    val scrollbarThicknessPx = with(density) { 3.dp.toPx() }
    val scrollbarPaddingPx = with(density) { 3.dp.toPx() }
    val minScrollbarThumbPx = with(density) { 24.dp.toPx() }

    // Keep scroll offsets clamped if content shrinks or viewport grows.
    LaunchedEffect(maxScrollXState.floatValue, maxScrollYState.floatValue) {
        val maxX = maxScrollXState.floatValue
        val maxY = maxScrollYState.floatValue
        scrollX.updateBounds(lowerBound = 0f, upperBound = maxX)
        scrollY.updateBounds(lowerBound = 0f, upperBound = maxY)
        if (scrollX.value > maxX) scrollX.snapTo(maxX)
        if (scrollY.value > maxY) scrollY.snapTo(maxY)
    }

    var flingJobX: Job? = remember { null }
    var flingJobY: Job? = remember { null }

    Box(
        modifier = modifier
            .clipToBounds()
            .pointerInput(touchSlop) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id

                    // Immediately cancel any ongoing inertia fling on touch down.
                    flingJobX?.cancel()
                    flingJobY?.cancel()
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        scrollX.stop()
                        scrollY.stop()
                    }

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    var totalDx = 0f
                    var totalDy = 0f
                    var dragging = false
                    var yieldedToParent = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull()
                            ?: break

                        if (!change.pressed) {
                            if (dragging && !change.isConsumed) {
                                val velocity = velocityTracker.calculateVelocity()
                                val maxX = maxScrollXState.floatValue
                                val maxY = maxScrollYState.floatValue
                                if (maxX > 0f && abs(velocity.x) > 10f) {
                                    flingJobX = scope.launch {
                                        scrollX.updateBounds(0f, maxX)
                                        scrollX.animateDecay(-velocity.x, flingSpec)
                                    }
                                }
                                if (maxY > 0f && abs(velocity.y) > 10f) {
                                    flingJobY = scope.launch {
                                        scrollY.updateBounds(0f, maxY)
                                        scrollY.animateDecay(-velocity.y, flingSpec)
                                    }
                                }
                            }
                            break
                        }

                        if (yieldedToParent) continue

                        val delta = change.positionChange()
                        if (delta == Offset.Zero) continue

                        val maxX = maxScrollXState.floatValue
                        val maxY = maxScrollYState.floatValue
                        if (maxX <= 0f && maxY <= 0f) {
                            yieldedToParent = true
                            continue
                        }

                        if (!dragging) {
                            totalDx += delta.x
                            totalDy += delta.y
                            if (hypot(totalDx, totalDy) >= touchSlop) {
                                // Yield vertical-only drags to parent scroller when we cannot
                                // scroll vertically (e.g. short wide Markdown code block) or
                                // when already at vertical boundary dragging strictly past edge.
                                val verticalDominant = abs(totalDy) > abs(totalDx) * 1.5f
                                val atTopPullingDown = scrollY.value <= 0.5f && totalDy > 0f
                                val atBottomPullingUp = scrollY.value >= maxY - 0.5f && totalDy < 0f
                                if ((maxY <= 0f && abs(totalDy) > abs(totalDx)) ||
                                    (maxY > 0f && verticalDominant && (atTopPullingDown || atBottomPullingUp))
                                ) {
                                    yieldedToParent = true
                                    continue
                                }
                                dragging = true
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val targetX = (scrollX.value - totalDx).coerceIn(0f, maxX)
                                val targetY = (scrollY.value - totalDy).coerceIn(0f, maxY)
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    scrollX.updateBounds(0f, maxX)
                                    scrollY.updateBounds(0f, maxY)
                                    scrollX.snapTo(targetX)
                                    scrollY.snapTo(targetY)
                                }
                            }
                        } else {
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val targetX = (scrollX.value - delta.x).coerceIn(0f, maxX)
                            val targetY = (scrollY.value - delta.y).coerceIn(0f, maxY)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                scrollX.updateBounds(0f, maxX)
                                scrollY.updateBounds(0f, maxY)
                                scrollX.snapTo(targetX)
                                scrollY.snapTo(targetY)
                            }
                        }
                    }
                }
            }
            .drawWithContent {
                drawContent()

                // Subtle 2D scrollbar indicators (drawn in draw phase: zero recomposition)
                val maxX = maxScrollXState.floatValue
                val maxY = maxScrollYState.floatValue
                val vw = viewportWidthState.floatValue
                val vh = viewportHeightState.floatValue
                val cw = contentWidthState.floatValue
                val ch = contentHeightState.floatValue

                if (maxY > 0.5f && ch > 0f && vh > 0f) {
                    val trackHeight = (vh - scrollbarPaddingPx * 2f).coerceAtLeast(1f)
                    val thumbHeight = (trackHeight * (vh / ch)).coerceIn(minScrollbarThumbPx, trackHeight)
                    val progress = (scrollY.value / maxY).coerceIn(0f, 1f)
                    val thumbTop = scrollbarPaddingPx + (trackHeight - thumbHeight) * progress
                    drawRoundRect(
                        color = scrollbarColor,
                        topLeft = Offset(size.width - scrollbarThicknessPx - scrollbarPaddingPx, thumbTop),
                        size = Size(scrollbarThicknessPx, thumbHeight),
                        cornerRadius = CornerRadius(scrollbarThicknessPx / 2f),
                    )
                }

                if (maxX > 0.5f && cw > 0f && vw > 0f) {
                    val trackWidth = (vw - scrollbarPaddingPx * 2f).coerceAtLeast(1f)
                    val thumbWidth = (trackWidth * (vw / cw)).coerceIn(minScrollbarThumbPx, trackWidth)
                    val progress = (scrollX.value / maxX).coerceIn(0f, 1f)
                    val leftOffset = size.width - vw + scrollbarPaddingPx + (trackWidth - thumbWidth) * progress
                    drawRoundRect(
                        color = scrollbarColor,
                        topLeft = Offset(leftOffset, size.height - scrollbarThicknessPx - scrollbarPaddingPx),
                        size = Size(thumbWidth, scrollbarThicknessPx),
                        cornerRadius = CornerRadius(scrollbarThicknessPx / 2f),
                    )
                }
            },
    ) {
        Layout(
            content = {
                // Child 0: Code chunks column (unconstrained width & height)
                Column(
                    modifier = Modifier.padding(
                        start = if (showLineNumbers) 10.dp else 12.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = 10.dp,
                    ),
                ) {
                    chunks.forEach { chunk ->
                        ChunkedCodeText(
                            text = chunk.codeText,
                            color = plainTextColor,
                            backgrounds = chunk.backgrounds,
                        )
                    }
                }

                // Child 1 (optional): Horizontally pinned line-number gutter
                if (showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .width(gutterWidthDp)
                            .background(gutterBgColor)
                            .drawBehind {
                                drawLine(
                                    color = gutterBorderColor,
                                    start = Offset(size.width - dividerStrokePx / 2f, 0f),
                                    end = Offset(size.width - dividerStrokePx / 2f, size.height),
                                    strokeWidth = dividerStrokePx,
                                )
                            }
                            .padding(start = 6.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        chunks.forEach { chunk ->
                            ChunkedGutterText(
                                text = chunk.gutterText,
                                color = extended.textTertiary,
                                backgrounds = chunk.backgrounds,
                            )
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val unbounded = Constraints(
                minWidth = 0,
                maxWidth = Constraints.Infinity,
                minHeight = 0,
                maxHeight = Constraints.Infinity,
            )

            val codePlaceable = measurables[0].measure(unbounded)
            val gutterPlaceable = if (showLineNumbers && measurables.size > 1) {
                measurables[1].measure(unbounded)
            } else {
                null
            }

            val gutterW = gutterPlaceable?.width ?: 0
            val totalContentW = gutterW + codePlaceable.width
            val totalContentH = max(gutterPlaceable?.height ?: 0, codePlaceable.height)

            val layoutW = if (constraints.hasBoundedWidth) {
                constraints.maxWidth.coerceAtLeast(constraints.minWidth)
            } else {
                totalContentW.coerceAtLeast(constraints.minWidth)
            }
            val layoutH = if (constraints.hasBoundedHeight) {
                totalContentH.coerceIn(constraints.minHeight, constraints.maxHeight)
            } else {
                totalContentH.coerceAtLeast(constraints.minHeight)
            }

            val codeViewportW = (layoutW - gutterW).coerceAtLeast(0)
            val maxX = (codePlaceable.width - codeViewportW).coerceAtLeast(0).toFloat()
            val maxY = (totalContentH - layoutH).coerceAtLeast(0).toFloat()

            maxScrollXState.floatValue = maxX
            maxScrollYState.floatValue = maxY
            viewportWidthState.floatValue = codeViewportW.toFloat()
            viewportHeightState.floatValue = layoutH.toFloat()
            contentWidthState.floatValue = codePlaceable.width.toFloat()
            contentHeightState.floatValue = totalContentH.toFloat()

            layout(layoutW, layoutH) {
                // Place code surface first so the opaque gutter cleanly masks any panned text.
                codePlaceable.placeRelativeWithLayer(x = gutterW, y = 0) {
                    translationX = -scrollX.value.coerceIn(0f, maxX)
                    translationY = -scrollY.value.coerceIn(0f, maxY)
                }

                gutterPlaceable?.placeRelativeWithLayer(x = 0, y = 0) {
                    translationY = -scrollY.value.coerceIn(0f, maxY)
                }
            }
        }
    }
}

@Composable
private fun ChunkedCodeText(
    text: AnnotatedString,
    color: Color,
    backgrounds: List<Color>?,
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val hasHighlights = backgrounds != null

    Text(
        text = text,
        style = LitHubCodeTextStyle,
        color = color,
        softWrap = false,
        onTextLayout = if (hasHighlights) {
            { layoutResult = it }
        } else {
            {}
        },
        modifier = if (hasHighlights) {
            Modifier.drawBehind {
                val lr = layoutResult ?: return@drawBehind
                val count = minOf(backgrounds.size, lr.lineCount)
                for (i in 0 until count) {
                    val bg = backgrounds[i]
                    if (bg != Color.Transparent) {
                        val top = lr.getLineTop(i)
                        val bottom = lr.getLineBottom(i)
                        drawRect(
                            color = bg,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, bottom - top),
                        )
                    }
                }
            }
        } else {
            Modifier
        },
    )
}

@Composable
private fun ChunkedGutterText(
    text: String,
    color: Color,
    backgrounds: List<Color>?,
) {
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val hasHighlights = backgrounds != null

    Text(
        text = text,
        style = LitHubCodeTextStyle,
        color = color,
        textAlign = TextAlign.End,
        softWrap = false,
        onTextLayout = if (hasHighlights) {
            { layoutResult = it }
        } else {
            {}
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (hasHighlights) {
                    Modifier.drawBehind {
                        val lr = layoutResult ?: return@drawBehind
                        val count = minOf(backgrounds.size, lr.lineCount)
                        for (i in 0 until count) {
                            val bg = backgrounds[i]
                            if (bg != Color.Transparent) {
                                val top = lr.getLineTop(i)
                                val bottom = lr.getLineBottom(i)
                                drawRect(
                                    color = bg,
                                    topLeft = Offset(0f, top),
                                    size = Size(size.width, bottom - top),
                                )
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    )
}

private fun buildCodeChunks(
    lines: List<AnnotatedString>,
    lineBackgrounds: List<Color>?,
): List<CodeChunk> {
    if (lines.isEmpty()) return emptyList()
    val result = ArrayList<CodeChunk>((lines.size + CODE_CHUNK_LINES - 1) / CODE_CHUNK_LINES)
    var start = 0
    while (start < lines.size) {
        val end = minOf(start + CODE_CHUNK_LINES, lines.size)
        val count = end - start

        val codeChunk = buildAnnotatedString {
            for (i in start until end) {
                if (i > start) append('\n')
                append(lines[i])
            }
        }

        val gutterChunk = buildString(count * 5) {
            for (i in start until end) {
                if (i > start) append('\n')
                append(i + 1)
            }
        }

        val bgSlice = if (lineBackgrounds != null) {
            val slice = List(count) { offset ->
                lineBackgrounds.getOrNull(start + offset) ?: Color.Transparent
            }
            if (slice.any { it != Color.Transparent }) slice else null
        } else {
            null
        }

        result.add(
            CodeChunk(
                startLine = start,
                lineCount = count,
                codeText = codeChunk,
                gutterText = gutterChunk,
                backgrounds = bgSlice,
            ),
        )
        start = end
    }
    return result
}
