package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.rememberScrollable2DState
import androidx.compose.foundation.gestures.scrollable2D
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import kotlin.math.max

/**
 * Virtualized code surface with two rendering modes:
 * - **Free-pan mode (`wrapLines = false`)**: Smooth 2D/diagonal panning powered by
 *   `Modifier.scrollable2D` driving a virtualized `LazyColumn` vertically and GPU
 *   `graphicsLayer` translation horizontally with a pinned line-number gutter.
 * - **Wrap mode (`wrapLines = true`)**: Virtualized `LazyColumn` with soft-wrapped lines.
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
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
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

@Composable
private fun FreePan2DCodeSurface(
    lines: List<AnnotatedString>,
    showLineNumbers: Boolean,
    lineBackgrounds: List<Color>?,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val plainTextColor = LitHubSyntaxHighlighter.plainColor(extended.isDark, LocalCodeTheme.current)
    val gutterBgColor = extended.codeWell
    val gutterBorderColor = extended.hairline
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val gutterDigits = remember(lines.size) { max(2, lines.size.toString().length) }
    val gutterWidthDp = remember(gutterDigits) { (gutterDigits * 8 + 20).dp }
    val gutterWidthPx = if (showLineNumbers) with(density) { gutterWidthDp.toPx() } else 0f
    val horizontalPaddingPx = with(density) { 24.dp.toPx() }
    val dividerStrokePx = with(density) { 0.5.dp.toPx() }

    // Measure the widest line once (accounting for tabs & wide chars) for an accurate horizontal extent.
    val contentWidthPx = remember(lines, textMeasurer, horizontalPaddingPx) {
        val widest = lines.maxByOrNull { line ->
            var weight = 0
            val text = line.text
            for (i in text.indices) {
                weight += when (val ch = text[i]) {
                    '\t' -> 4
                    else -> if (ch.code > 0x7F) 2 else 1
                }
            }
            weight
        } ?: AnnotatedString("")
        val measured = textMeasurer.measure(
            text = widest,
            style = LitHubCodeTextStyle,
            softWrap = false,
            maxLines = 1,
        ).size.width
        measured + horizontalPaddingPx
    }

    val listState = rememberLazyListState()
    val viewportWidthPxState = remember { mutableIntStateOf(0) }
    val scrollXState = remember { mutableFloatStateOf(0f) }
    val flingBehavior = ScrollableDefaults.flingBehavior()

    fun currentMaxScrollX(): Float {
        val codeViewportWidth = (viewportWidthPxState.intValue - gutterWidthPx).coerceAtLeast(0f)
        return (contentWidthPx - codeViewportWidth).coerceAtLeast(0f)
    }

    SideEffect {
        scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
    }

    val scrollable2DState = rememberScrollable2DState { delta ->
        val maxScrollX = currentMaxScrollX()
        val prevX = scrollXState.floatValue.coerceIn(0f, maxScrollX)
        val nextX = (prevX - delta.x).coerceIn(0f, maxScrollX)
        scrollXState.floatValue = nextX
        val consumedX = prevX - nextX
        val consumedY = if (delta.y != 0f) -listState.dispatchRawDelta(-delta.y) else 0f
        Offset(consumedX, consumedY)
    }

    LazyColumn(
        state = listState,
        userScrollEnabled = false,
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { size ->
                viewportWidthPxState.intValue = size.width
                scrollXState.floatValue = scrollXState.floatValue.coerceIn(0f, currentMaxScrollX())
            }
            .scrollable2D(
                state = scrollable2DState,
                flingBehavior = flingBehavior,
            ),
    ) {
        itemsIndexed(
            items = lines,
            key = { index, _ -> index },
        ) { index, line ->
            val bgColor = lineBackgrounds?.getOrNull(index) ?: Color.Transparent
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showLineNumbers) {
                    Text(
                        text = (index + 1).toString(),
                        style = LitHubCodeTextStyle,
                        color = extended.textTertiary,
                        textAlign = TextAlign.End,
                        softWrap = false,
                        maxLines = 1,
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
                            .padding(start = 8.dp, end = 10.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = line,
                        style = LitHubCodeTextStyle,
                        color = plainTextColor,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier
                            .wrapContentWidth(align = Alignment.Start, unbounded = true)
                            .graphicsLayer { translationX = -scrollXState.floatValue }
                            .padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
