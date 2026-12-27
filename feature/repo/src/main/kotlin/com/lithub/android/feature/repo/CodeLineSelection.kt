package com.lithub.android.feature.repo

import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUrlBuilder

/**
 * Toggles a 0-based line selection range in a source file using the same single-line / range
 * behavior as Gist code blocks:
 * - Tapping a line with no selection selects that single line.
 * - Tapping the only selected line clears the selection.
 * - Tapping a line before the current range expands the start backward.
 * - Tapping any other line sets the range end to that line.
 */
internal fun toggleCodeLineSelection(
    current: IntRange?,
    clickedIndex: Int,
    totalLines: Int,
): IntRange? {
    if (totalLines <= 0) return null
    val lastIndex = totalLines - 1
    val clampedClicked = clickedIndex.coerceIn(0, lastIndex)
    val next =
        when {
            current == null -> clampedClicked..clampedClicked
            current.first == current.last && current.first == clampedClicked -> null
            clampedClicked < current.first -> clampedClicked..current.last
            else -> current.first..clampedClicked
        } ?: return null

    val startIdx = next.first.coerceIn(0, lastIndex)
    val endIdx = next.last.coerceIn(startIdx, lastIndex)
    return startIdx..endIdx
}

/**
 * Clamps 1-based target line bounds (from `#L` deep links or code search matches) into a valid
 * 0-based [IntRange] within `0 until totalLines`, returning `null` if no valid line is requested
 * or the file is empty.
 */
internal fun clampTargetLineRange(
    startLine: Int?,
    endLine: Int?,
    totalLines: Int,
): IntRange? {
    if (totalLines <= 0 || startLine == null || startLine <= 0) return null
    val clampedStart = startLine.coerceIn(1, totalLines)
    val clampedEnd = (endLine?.takeIf { it > 0 } ?: startLine).coerceIn(1, totalLines)
    val low = minOf(clampedStart, clampedEnd) - 1
    val high = maxOf(clampedStart, clampedEnd) - 1
    return low..high
}

/**
 * Formats a 0-based selected line range as `L<start>` or `L<start>-L<end>`.
 */
internal fun formatLineRangeLabel(selectedLineRange: IntRange): String {
    val startLine = selectedLineRange.first + 1
    val endLine = selectedLineRange.last + 1
    return if (startLine == endLine) "L$startLine" else "L$startLine-L$endLine"
}

/**
 * Builds a GitHub blob permalink for the given 0-based selected line range.
 */
@Suppress("LongParameterList")
internal fun buildCodePermalink(
    owner: String,
    repoName: String,
    ref: String,
    path: String,
    selectedLineRange: IntRange,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String {
    val resolvedRef = ref.trim().ifBlank { "HEAD" }
    val cleanPath = path.trim().trimStart('/')
    val anchor = formatLineRangeLabel(selectedLineRange)
    val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    return "$base/$owner/$repoName/blob/$resolvedRef/$cleanPath#$anchor"
}

/**
 * Extracts the raw text of the 0-based [selectedLineRange] from [lines], clamped safely to bounds.
 */
internal fun extractSelectedLinesText(
    lines: List<String>,
    selectedLineRange: IntRange,
): String {
    if (lines.isEmpty()) return ""
    val startIdx = selectedLineRange.first.coerceIn(0, lines.lastIndex)
    val endIdx = selectedLineRange.last.coerceIn(startIdx, lines.lastIndex)
    return lines.subList(startIdx, endIdx + 1).joinToString("\n")
}
