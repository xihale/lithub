package com.lithub.android.feature.pr

import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.PullRequestReviewThread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffHunkHighlightSliceTest {
    private fun buildKotlinDiffLines(count: Int): List<DiffLine> = List(count) { index ->
        val lineNumber = index + 1
        DiffLine(
            oldLineNumber = lineNumber,
            newLineNumber = lineNumber,
            content = "\tval item$lineNumber: String = \"value_$lineNumber\"",
            type = if (index % 3 == 0) DiffLineType.ADD else DiffLineType.CONTEXT,
        )
    }

    @Test
    fun `capped hunk slices visible lines and normalizes only first 200 lines`() {
        val hunkLines = buildKotlinDiffLines(2_000)
        val threadsBySideLine = buildThreadsBySideLine(emptyList())
        val hasActivityBeyondCap =
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = threadsBySideLine,
                activeComposerLine = null,
                composerSide = "RIGHT",
            )
        assertFalse(hasActivityBeyondCap)

        val isCapped = hunkLines.size > DIFF_HUNK_MAX_INITIAL_LINES && !hasActivityBeyondCap
        assertTrue(isCapped)

        val visibleLines = sliceVisibleDiffLines(hunkLines, isCapped = isCapped)
        val normalizedLines = normalizeDiffLinesForHighlighting(visibleLines)
        val joinedCode = normalizedLines.joinToString("\n")

        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, visibleLines.size)
        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, normalizedLines.size)
        assertEquals(
            "    val item1: String = \"value_1\"",
            normalizedLines.first(),
        )
        assertEquals(
            "    val item200: String = \"value_200\"",
            normalizedLines.last(),
        )
        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, joinedCode.split('\n').size)
        assertFalse(joinedCode.contains("item201"))
    }

    @Test
    fun `uncapped hunk via showAllLines expands visible lines and normalized input to full hunk`() {
        val hunkLines = buildKotlinDiffLines(2_000)
        val showAllLines = true
        val isCapped = hunkLines.size > DIFF_HUNK_MAX_INITIAL_LINES && !showAllLines

        assertFalse(isCapped)

        val visibleLines = sliceVisibleDiffLines(hunkLines, isCapped = isCapped)
        val normalizedLines = normalizeDiffLinesForHighlighting(visibleLines)
        val joinedCode = normalizedLines.joinToString("\n")

        assertEquals(2_000, visibleLines.size)
        assertEquals(2_000, normalizedLines.size)
        assertEquals(2_000, joinedCode.split('\n').size)
        assertTrue(joinedCode.contains("item2000"))
    }

    @Test
    fun `review thread or active composer past cap forces uncapped expansion`() {
        val hunkLines = buildKotlinDiffLines(500)

        val threadWithinCap =
            PullRequestReviewThread(
                threadId = "t-early",
                isResolved = false,
                line = 50,
                diffSide = "RIGHT",
            )
        assertFalse(
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = buildThreadsBySideLine(listOf(threadWithinCap)),
                activeComposerLine = null,
                composerSide = "RIGHT",
            ),
        )

        val threadBeyondCap =
            PullRequestReviewThread(
                threadId = "t-late",
                isResolved = false,
                line = 350,
                diffSide = "RIGHT",
            )
        val hasThreadActivity =
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = buildThreadsBySideLine(listOf(threadBeyondCap)),
                activeComposerLine = null,
                composerSide = "RIGHT",
            )
        assertTrue(hasThreadActivity)
        assertEquals(500, sliceVisibleDiffLines(hunkLines, isCapped = !hasThreadActivity).size)

        val hasComposerActivity =
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = emptyMap(),
                activeComposerLine = 420,
                composerSide = "RIGHT",
            )
        assertTrue(hasComposerActivity)
        assertEquals(500, sliceVisibleDiffLines(hunkLines, isCapped = !hasComposerActivity).size)
    }

    @Test
    fun `normalization replaces tabs and embedded line breaks`() {
        val lines =
            listOf(
                DiffLine(1, 1, "\tfoo\r\nbar\rbaz\nqux", DiffLineType.ADD),
            )
        val normalized = normalizeDiffLinesForHighlighting(lines)
        assertEquals(listOf("    foo bar baz qux"), normalized)
    }

    @Test
    fun `benchmark compares full 2000-line highlighting vs capped 200-line highlighting and confirms cache hit`() {
        val hunkLines = buildKotlinDiffLines(2_000)
        val language = LitHubSyntaxHighlighter.inferLanguage("LargeGeneratedFile.kt")

        // Pre-fix path: normalize and join all 2,000 lines before highlighting
        val fullNormalized = normalizeDiffLinesForHighlighting(hunkLines)
        val fullJoinedCode = fullNormalized.joinToString("\n")
        assertTrue(
            "Expected full 2,000-line hunk to exceed 24,000-char cache threshold, got ${fullJoinedCode.length}",
            fullJoinedCode.length > 24_000,
        )

        // Post-fix path: slice visible lines to 200 before normalizing and joining
        val cappedVisibleLines = sliceVisibleDiffLines(hunkLines, isCapped = true)
        val cappedNormalized = normalizeDiffLinesForHighlighting(cappedVisibleLines)
        val cappedJoinedCode = cappedNormalized.joinToString("\n")
        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, cappedNormalized.size)
        assertTrue(
            "Expected capped 200-line slice to stay within 24,000-char cache threshold, got ${cappedJoinedCode.length}",
            cappedJoinedCode.length <= 24_000,
        )

        // Warm up highlighter runtime on a small snippet
        LitHubSyntaxHighlighter.highlightLines("val warmup = 1", language, isDark = true, codeTheme = CodeTheme.VITESSE)

        val fullStartNs = System.nanoTime()
        val fullHighlighted =
            LitHubSyntaxHighlighter.highlightLines(
                code = fullJoinedCode,
                language = language,
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            )
        val fullDurationMs = (System.nanoTime() - fullStartNs) / 1_000_000.0
        assertEquals(2_000, fullHighlighted.size)
        // Full 2,000-line hunk exceeds 24,000 chars so it misses linesCache on re-entry
        assertNull(
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = fullJoinedCode,
                language = language,
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            ),
        )

        val cappedStartNs = System.nanoTime()
        val cappedHighlighted =
            LitHubSyntaxHighlighter.highlightLines(
                code = cappedJoinedCode,
                language = language,
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            )
        val cappedDurationMs = (System.nanoTime() - cappedStartNs) / 1_000_000.0
        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, cappedHighlighted.size)

        // Second lookup on scroll re-entry must hit linesCache
        val cacheLookupStartNs = System.nanoTime()
        val cachedReentry =
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = cappedJoinedCode,
                language = language,
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            )
        val cacheLookupMs = (System.nanoTime() - cacheLookupStartNs) / 1_000_000.0
        assertNotNull("Expected cache hit for capped 200-line slice on scroll re-entry", cachedReentry)
        assertEquals(DIFF_HUNK_MAX_INITIAL_LINES, cachedReentry!!.size)

        println(
            "DiffHunkHighlightBenchmark: full2000Chars=${fullJoinedCode.length}, " +
                "full2000Ms=${"%.2f".format(fullDurationMs)}, " +
                "capped200Chars=${cappedJoinedCode.length}, " +
                "capped200Ms=${"%.2f".format(cappedDurationMs)}, " +
                "cachedReentryMs=${"%.4f".format(cacheLookupMs)}",
        )
    }
}
