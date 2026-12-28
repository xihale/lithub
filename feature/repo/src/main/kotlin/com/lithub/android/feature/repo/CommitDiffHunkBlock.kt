package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType

private const val DIFF_HUNK_INITIAL_MAX_LINES = 200
private const val DIFF_HUNK_HEADER_ALPHA = 0.55f
private const val DIFF_HUNK_LINE_NUM_FONT_DELTA_SP = 1f
private const val DIFF_HUNK_LINE_NUM_MIN_FONT_SP = 10f
private const val DIFF_HUNK_ASCII_MAX_CODE = 0x7F
private const val DIFF_HUNK_LINE_NUM_PAD_WIDTH = 4

@Composable
internal fun CommitDiffHunkBlock(
    hunk: DiffHunk,
    inferredLanguage: String,
    isDark: Boolean,
    codeTheme: CodeTheme,
    wrapLines: Boolean = LocalCodeWordWrapDefault.current,
) {
    var showAllLines by remember(hunk) { mutableStateOf(false) }
    val hasMoreLines = !showAllLines && hunk.lines.size > DIFF_HUNK_INITIAL_MAX_LINES
    val visibleLines =
        remember(hunk.lines, showAllLines) {
            if (showAllLines || hunk.lines.size <= DIFF_HUNK_INITIAL_MAX_LINES) {
                hunk.lines
            } else {
                hunk.lines.take(DIFF_HUNK_INITIAL_MAX_LINES)
            }
        }
    val normalizedLines =
        remember(visibleLines) {
            visibleLines.map { line ->
                line.content
                    .replace("\t", "    ")
                    .replace("\r\n", " ")
                    .replace('\r', ' ')
                    .replace('\n', ' ')
            }
        }
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = normalizedLines,
            languageOrFileName = inferredLanguage,
            isDark = isDark,
            codeTheme = codeTheme,
        )

    if (hunk.header.isNotBlank()) {
        CommitDiffHunkHeader(header = hunk.header)
    }
    CommitDiffHunkViewport(
        visibleLines = visibleLines,
        normalizedLines = normalizedLines,
        highlightedLines = highlightedLines,
        wrapLines = wrapLines,
    )
    if (hasMoreLines) {
        CommitDiffExpandFooter(
            totalLineCount = hunk.lines.size,
            onShowAllLines = { showAllLines = true },
        )
    }
}

@Composable
private fun CommitDiffHunkHeader(header: String) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = DIFF_HUNK_HEADER_ALPHA))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = header,
            style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CommitDiffHunkViewport(
    visibleLines: List<DiffLine>,
    normalizedLines: List<String>,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
) {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val prefixTextStyle = remember(codeTextStyle) { codeTextStyle.copy(fontWeight = FontWeight.SemiBold) }
    val lineNumTextStyle =
        remember(codeTextStyle) {
            codeTextStyle.copy(
                fontSize =
                    (codeTextStyle.fontSize.value - DIFF_HUNK_LINE_NUM_FONT_DELTA_SP)
                        .coerceAtLeast(DIFF_HUNK_LINE_NUM_MIN_FONT_SP)
                        .sp,
                lineHeight = codeTextStyle.lineHeight,
            )
        }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val measuredContentWidth =
            rememberCommitDiffHunkWidthDp(
                visibleLines = visibleLines,
                minContentWidth = maxWidth,
                codeTextStyle = codeTextStyle,
                prefixTextStyle = prefixTextStyle,
                lineNumTextStyle = lineNumTextStyle,
            )
        if (wrapLines) {
            CommitDiffLinesColumn(
                visibleLines = visibleLines,
                normalizedLines = normalizedLines,
                highlightedLines = highlightedLines,
                codeTextStyle = codeTextStyle,
                prefixTextStyle = prefixTextStyle,
                lineNumTextStyle = lineNumTextStyle,
                wrapLines = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LitHubFreePanInlineCodeViewport(modifier = Modifier.fillMaxWidth()) {
                CommitDiffLinesColumn(
                    visibleLines = visibleLines,
                    normalizedLines = normalizedLines,
                    highlightedLines = highlightedLines,
                    codeTextStyle = codeTextStyle,
                    prefixTextStyle = prefixTextStyle,
                    lineNumTextStyle = lineNumTextStyle,
                    wrapLines = false,
                    modifier = Modifier.width(measuredContentWidth),
                )
            }
        }
    }
}

@Composable
private fun rememberCommitDiffHunkWidthDp(
    visibleLines: List<DiffLine>,
    minContentWidth: Dp,
    codeTextStyle: TextStyle,
    prefixTextStyle: TextStyle,
    lineNumTextStyle: TextStyle,
): Dp {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(
        visibleLines,
        textMeasurer,
        density,
        minContentWidth,
        codeTextStyle,
        prefixTextStyle,
        lineNumTextStyle,
    ) {
        val widestText =
            visibleLines
                .maxByOrNull { line ->
                    var weight = 0
                    val s = line.content
                    for (i in s.indices) {
                        weight += if (s[i].code > DIFF_HUNK_ASCII_MAX_CODE) 2 else 1
                    }
                    weight
                }?.content
                .orEmpty()
        val gutterPx =
            textMeasurer
                .measure(AnnotatedString("00000000"), style = lineNumTextStyle)
                .size.width +
                textMeasurer.measure(AnnotatedString("+"), style = prefixTextStyle).size.width
        val textPx =
            if (widestText.isEmpty()) {
                0
            } else {
                textMeasurer
                    .measure(AnnotatedString(widestText), style = codeTextStyle, softWrap = false)
                    .size.width
            }
        val totalDp = with(density) { (gutterPx + textPx).toDp() } + 36.dp
        maxOf(minContentWidth, totalDp)
    }
}

@Composable
private fun CommitDiffLinesColumn(
    visibleLines: List<DiffLine>,
    normalizedLines: List<String>,
    highlightedLines: List<AnnotatedString>,
    codeTextStyle: TextStyle,
    prefixTextStyle: TextStyle,
    lineNumTextStyle: TextStyle,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        visibleLines.forEachIndexed { index, line ->
            val highlightedLine =
                highlightedLines.getOrElse(index) {
                    AnnotatedString(normalizedLines[index])
                }
            CommitDiffLineRow(
                line = line,
                highlightedLine = highlightedLine,
                codeTextStyle = codeTextStyle,
                prefixTextStyle = prefixTextStyle,
                lineNumTextStyle = lineNumTextStyle,
                wrapLines = wrapLines,
            )
        }
    }
}

@Composable
private fun CommitDiffLineRow(
    line: DiffLine,
    highlightedLine: AnnotatedString,
    codeTextStyle: TextStyle,
    prefixTextStyle: TextStyle,
    lineNumTextStyle: TextStyle,
    wrapLines: Boolean,
) {
    val extended = LitHubTheme.extendedColors
    val rowBg =
        when (line.type) {
            DiffLineType.ADD -> extended.diffAddBackground
            DiffLineType.DELETE -> extended.diffDeleteBackground
            DiffLineType.CONTEXT -> Color.Transparent
        }
    val prefix =
        when (line.type) {
            DiffLineType.ADD -> "+"
            DiffLineType.DELETE -> "-"
            DiffLineType.CONTEXT -> " "
        }
    val prefixColor =
        when (line.type) {
            DiffLineType.ADD -> extended.emerald
            DiffLineType.DELETE -> extended.coral
            DiffLineType.CONTEXT -> extended.textTertiary
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(rowBg)
                .padding(horizontal = 8.dp, vertical = 1.5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = line.oldLineNumber?.toString()?.padStart(DIFF_HUNK_LINE_NUM_PAD_WIDTH) ?: "    ",
            style = lineNumTextStyle,
            color = extended.textTertiary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = line.newLineNumber?.toString()?.padStart(DIFF_HUNK_LINE_NUM_PAD_WIDTH) ?: "    ",
            style = lineNumTextStyle,
            color = extended.textTertiary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = prefix,
            style = prefixTextStyle,
            color = prefixColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = highlightedLine,
            style = codeTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = wrapLines,
            modifier = if (wrapLines) Modifier.weight(1f) else Modifier,
        )
    }
}

@Composable
private fun CommitDiffExpandFooter(
    totalLineCount: Int,
    onShowAllLines: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.codeWell)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                pluralStringResource(
                    R.plurals.repo_commits_showing_first_lines,
                    totalLineCount,
                    DIFF_HUNK_INITIAL_MAX_LINES,
                    totalLineCount,
                ),
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onShowAllLines,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.repo_commits_show_all_lines,
                        totalLineCount,
                        totalLineCount,
                    ),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            )
        }
    }
}
