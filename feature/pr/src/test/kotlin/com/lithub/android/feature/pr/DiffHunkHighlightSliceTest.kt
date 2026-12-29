package com.lithub.android.feature.pr

import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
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
    private fun buildKotlinDiffLines(count: Int): List<DiffLine> =
        List(count) { index ->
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

    @Test
    fun `split view left pane context line highlights only left cell and matches composer and suggestions`() {
        val lines =
            listOf(
                DiffLine(oldLineNumber = 10, newLineNumber = 20, content = "val a = 1", type = DiffLineType.CONTEXT),
                DiffLine(
                    oldLineNumber = 11,
                    newLineNumber = null,
                    content = "val removed = 2",
                    type = DiffLineType.DELETE,
                ),
                DiffLine(oldLineNumber = null, newLineNumber = 21, content = "val added = 3", type = DiffLineType.ADD),
                DiffLine(oldLineNumber = 12, newLineNumber = 22, content = "val b = 4", type = DiffLineType.CONTEXT),
            )
        val contextLine = lines[0]

        // Unified mode default still maps CONTEXT to RIGHT with newLineNumber
        assertEquals("RIGHT" to 20, diffLineSideAndNumber(contextLine))
        // Split left-pane sideOverride maps CONTEXT to LEFT with oldLineNumber
        assertEquals("LEFT" to 10, diffLineSideAndNumber(contextLine, sideOverride = "LEFT"))
        assertEquals("RIGHT" to 20, diffLineSideAndNumber(contextLine, sideOverride = "RIGHT"))

        // Left-pane highlight matches only LEFT cell and not RIGHT cell
        assertTrue(
            isDiffLineHighlighted(
                line = contextLine,
                composerRange = 10..12,
                composerSide = "LEFT",
                rangeAnchorLine = null,
                rangeAnchorSide = "RIGHT",
                sideOverride = "LEFT",
            ),
        )
        assertFalse(
            isDiffLineHighlighted(
                line = contextLine,
                composerRange = 10..12,
                composerSide = "LEFT",
                rangeAnchorLine = null,
                rangeAnchorSide = "RIGHT",
                sideOverride = "RIGHT",
            ),
        )

        // Range anchor on LEFT context line highlights only LEFT cell
        assertTrue(
            isDiffLineHighlighted(
                line = contextLine,
                composerRange = null,
                composerSide = "RIGHT",
                rangeAnchorLine = 10,
                rangeAnchorSide = "LEFT",
                sideOverride = "LEFT",
            ),
        )
        assertFalse(
            isDiffLineHighlighted(
                line = contextLine,
                composerRange = null,
                composerSide = "RIGHT",
                rangeAnchorLine = 10,
                rangeAnchorSide = "LEFT",
                sideOverride = "RIGHT",
            ),
        )

        // Composer placement matches CONTEXT line on LEFT using oldLineNumber
        assertTrue(diffLineMatchesComposer(contextLine, activeComposerLine = 10, composerSide = "LEFT"))
        assertFalse(diffLineMatchesComposer(contextLine, activeComposerLine = 20, composerSide = "LEFT"))
        assertTrue(diffLineMatchesComposer(contextLine, activeComposerLine = 20, composerSide = "RIGHT"))

        // Suggestion extraction pulls matching LEFT lines (CONTEXT + DELETE, excluding ADD)
        assertEquals(
            listOf("val a = 1", "val removed = 2", "val b = 4"),
            selectDiffLinesForRange(lines, composerRange = 10..12, composerSide = "LEFT"),
        )
        // Suggestion extraction pulls matching RIGHT lines (CONTEXT + ADD, excluding DELETE)
        assertEquals(
            listOf("val a = 1", "val added = 3", "val b = 4"),
            selectDiffLinesForRange(lines, composerRange = 20..22, composerSide = "RIGHT"),
        )
    }

    @Test
    fun `left pane context composer beyond cap expands capped hunk`() {
        val hunkLines =
            List(300) { idx ->
                DiffLine(
                    oldLineNumber = idx + 1,
                    newLineNumber = idx + 101,
                    content = "line $idx",
                    type = DiffLineType.CONTEXT,
                )
            }
        assertTrue(
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = emptyMap(),
                activeComposerLine = 250,
                composerSide = "LEFT",
            ),
        )
        assertFalse(
            hasDiffHunkActivityBeyondCap(
                lines = hunkLines,
                threadsBySideLine = emptyMap(),
                activeComposerLine = 250,
                composerSide = "RIGHT",
            ),
        )
    }

    @Test
    fun `empty hunk reason classifies renamed binary deleted added and truncated files`() {
        fun file(
            status: String,
            additions: Int = 0,
            deletions: Int = 0,
        ) = DiffFile(
            path = "src/Sample.bin",
            fileName = "Sample.bin",
            status = status,
            additions = additions,
            deletions = deletions,
            hunks = emptyList(),
        )

        assertEquals(EmptyDiffHunkReason.RENAMED, resolveEmptyDiffHunkReason(file("renamed")))
        assertEquals(EmptyDiffHunkReason.COPIED, resolveEmptyDiffHunkReason(file("copied")))
        assertEquals(EmptyDiffHunkReason.DELETED, resolveEmptyDiffHunkReason(file("removed", deletions = 12)))
        assertEquals(EmptyDiffHunkReason.ADDED, resolveEmptyDiffHunkReason(file("added")))
        assertEquals(EmptyDiffHunkReason.BINARY_OR_NO_CHANGES, resolveEmptyDiffHunkReason(file("modified")))
        assertEquals(
            EmptyDiffHunkReason.UNAVAILABLE,
            resolveEmptyDiffHunkReason(file("modified", additions = 500, deletions = 20)),
        )
    }

    @Test
    fun `target diff anchor locates hunk and highlights unified and split lines`() {
        val hunks = sampleTargetAnchorHunks()
        val hunk0 = hunks[0]
        val hunk1 = hunks[1]

        assertEquals(1, findTargetDiffAnchorHunkIndex(hunks, targetSide = "RIGHT", targetStartLine = 42))
        assertEquals(0, findTargetDiffAnchorHunkIndex(hunks, targetSide = "LEFT", targetStartLine = 2))
        assertEquals(null, findTargetDiffAnchorHunkIndex(hunks, targetSide = "RIGHT", targetStartLine = 2))
        assertEquals(
            1,
            findTargetDiffAnchorHunkIndex(hunks, targetSide = "RIGHT", targetStartLine = 39, targetEndLine = 41),
        )

        val rightRange = DiffLineAnchorHighlight(side = "RIGHT", startLine = 40, endLine = 42)
        val leftSingle = DiffLineAnchorHighlight(side = "LEFT", startLine = 10)
        val contextLine = hunk1.lines[0]
        val addedLine = hunk1.lines[1]
        val deletedLine = hunk0.lines[1]

        // Unified mode (sideOverride = null)
        assertTrue(isDiffLineMatchingAnchor(contextLine, rightRange))
        assertTrue(isDiffLineMatchingAnchor(addedLine, rightRange))
        assertFalse(isDiffLineMatchingAnchor(deletedLine, rightRange))
        assertTrue(isDiffLineMatchingAnchor(contextLine, leftSingle))

        // Split mode respects sideOverride
        assertTrue(isDiffLineMatchingAnchor(contextLine, rightRange, sideOverride = "RIGHT"))
        assertFalse(isDiffLineMatchingAnchor(contextLine, rightRange, sideOverride = "LEFT"))
        assertTrue(isDiffLineMatchingAnchor(contextLine, leftSingle, sideOverride = "LEFT"))
        assertFalse(isDiffLineMatchingAnchor(contextLine, leftSingle, sideOverride = "RIGHT"))
    }

    @Test
    fun `target diff anchor expands capped hunks when target line sits beyond initial cap`() {
        val longHunkLines =
            List(260) { idx ->
                DiffLine(
                    oldLineNumber = idx + 1,
                    newLineNumber = idx + 101,
                    content = "line $idx",
                    type = DiffLineType.CONTEXT,
                )
            }
        assertTrue(
            hasDiffHunkTargetAnchorBeyondCap(
                lines = longHunkLines,
                targetAnchor = DiffLineAnchorHighlight(side = "RIGHT", startLine = 340, endLine = 345),
            ),
        )
        assertFalse(
            hasDiffHunkTargetAnchorBeyondCap(
                lines = longHunkLines,
                targetAnchor = DiffLineAnchorHighlight(side = "RIGHT", startLine = 110, endLine = 115),
            ),
        )
    }

    private fun sampleTargetAnchorHunks(): List<DiffHunk> =
        listOf(
            DiffHunk(
                header = "@@ -1,2 +1,2 @@",
                lines =
                    listOf(
                        DiffLine(
                            oldLineNumber = 1,
                            newLineNumber = 1,
                            content = "val a = 1",
                            type = DiffLineType.CONTEXT,
                        ),
                        DiffLine(
                            oldLineNumber = 2,
                            newLineNumber = null,
                            content = "val old = 2",
                            type = DiffLineType.DELETE,
                        ),
                    ),
            ),
            DiffHunk(
                header = "@@ -10,2 +40,3 @@",
                lines =
                    listOf(
                        DiffLine(
                            oldLineNumber = 10,
                            newLineNumber = 40,
                            content = "val c = 10",
                            type = DiffLineType.CONTEXT,
                        ),
                        DiffLine(
                            oldLineNumber = null,
                            newLineNumber = 41,
                            content = "val added = 41",
                            type = DiffLineType.ADD,
                        ),
                        DiffLine(
                            oldLineNumber = null,
                            newLineNumber = 42,
                            content = "val added2 = 42",
                            type = DiffLineType.ADD,
                        ),
                    ),
            ),
        )
}
