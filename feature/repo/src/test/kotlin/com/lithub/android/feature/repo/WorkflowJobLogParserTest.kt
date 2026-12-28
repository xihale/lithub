package com.lithub.android.feature.repo

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class WorkflowJobLogParserTest {
    @Test
    fun parseJobLog_detectsGroupsNestedGroupsAndErrors() {
        val raw =
            listOf(
                "2026-01-01T00:00:01Z ##[group]Build project",
                "2026-01-01T00:00:02Z Compiling sources...",
                "2026-01-01T00:00:03Z ##[group]Run unit tests",
                "2026-01-01T00:00:04Z \u001B[31m##[error]Assertion failed in FooTest\u001B[0m",
                "2026-01-01T00:00:05Z ##[endgroup]",
                "2026-01-01T00:00:06Z FAILURE: Build failed with an exception.",
                "2026-01-01T00:00:07Z ##[endgroup]",
                "2026-01-01T00:00:08Z Error: Process completed with exit code 1.",
                "2026-01-01T00:00:09Z Task :test FAILED",
            ).joinToString("\n")

        val parsed = parseJobLog(raw)

        assertEquals(9, parsed.totalLines)
        assertEquals(2, parsed.groups.size)

        val outerGroup = parsed.groups[0]
        assertNotNull(outerGroup)
        assertEquals("Build project", outerGroup!!.title)
        assertEquals(0, outerGroup.headerLineIndex)
        assertEquals(4, outerGroup.childLineCount)

        val innerGroup = parsed.groups[2]
        assertNotNull(innerGroup)
        assertEquals("Run unit tests", innerGroup!!.title)
        assertEquals(2, innerGroup.headerLineIndex)
        assertEquals(1, innerGroup.childLineCount)

        // Error lines: index 3 (##[error]), 5 (FAILURE:), 7 (Error:), 8 (FAILED)
        assertEquals(listOf(3, 5, 7, 8), parsed.errorLineIndices)

        // Inner error line is enclosed by both outer (0) and inner (2) groups
        assertEquals(listOf(0, 2), parsed.lines[3].enclosingGroupIds)
        // ANSI codes stripped
        assertEquals("##[error]Assertion failed in FooTest", parsed.lines[3].content)
    }

    @Test
    fun buildVisibleLogRows_collapsesGroupsAndPreservesOriginalLineNumbers() {
        val raw =
            listOf(
                "##[group]Setup",
                "Installing JDK",
                "Installing Gradle",
                "##[endgroup]",
                "Running tests",
            ).joinToString("\n")

        val parsed = parseJobLog(raw)

        // Expanded: ##[endgroup] marker is hidden, children are visible with true 1-based line numbers
        val expandedRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = emptySet(),
            )
        assertEquals(listOf(1, 2, 3, 5), expandedRows.map { it.displayLineNumber })
        assertFalse(expandedRows.first().isGroupCollapsed)

        // Collapsed: children inside group 0 are hidden, header shows collapsed state
        val collapsedRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = setOf(0),
            )
        assertEquals(listOf(1, 5), collapsedRows.map { it.displayLineNumber })
        assertTrue(collapsedRows.first().isGroupCollapsed)

        // Auto-expanding for line index 2 ("Installing Gradle") removes group 0 from collapsed set
        val afterAutoExpand =
            expandGroupsForLine(
                parsedLog = parsed,
                originalLineIndex = 2,
                collapsedGroupIds = setOf(0),
            )
        assertTrue(afterAutoExpand.isEmpty())
    }

    @Test
    fun findSearchMatchLineIndices_searchesAcrossFullLogPastInitialCap() {
        val lines =
            buildList {
                for (i in 1..1200) {
                    if (i == 1150) {
                        add("Line $i: TimeoutException while connecting")
                    } else {
                        add("Line $i: normal output")
                    }
                }
            }
        val parsed = parseJobLog(lines.joinToString("\n"))

        // Initial cap hides lines past 1000 when showAllLines = false
        val cappedRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = false,
                collapsedGroupIds = emptySet(),
                initialMaxLines = LOG_VIEWER_INITIAL_MAX_LINES,
            )
        assertEquals(LOG_VIEWER_INITIAL_MAX_LINES, cappedRows.size)

        // Case-insensitive search still finds line 1150 (0-based index 1149)
        val matches = findSearchMatchLineIndices(parsed, "timeoutexception")
        assertEquals(listOf(1149), matches)

        // Expanding showAllLines makes the matched line visible at index 1149
        val fullRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = emptySet(),
                initialMaxLines = LOG_VIEWER_INITIAL_MAX_LINES,
            )
        assertEquals(1200, fullRows.size)
        assertEquals(1149, fullRows[1149].originalLineIndex)
        assertEquals(1150, fullRows[1149].displayLineNumber)
    }

    @Test
    fun expandGroupsForLine_expandsAllNestedEnclosingGroups() {
        val raw =
            listOf(
                "##[group]Outer",
                "##[group]Inner",
                "Deep match needle",
                "##[endgroup]",
                "##[endgroup]",
                "##[group]Sibling",
                "Sibling line",
                "##[endgroup]",
            ).joinToString("\n")

        val parsed = parseJobLog(raw)
        val allCollapsed = parsed.groups.keys.toSet()
        assertEquals(setOf(0, 1, 5), allCollapsed)

        // Jumping to line 2 ("Deep match needle") expands 0 and 1, keeping sibling group 5 collapsed
        val updated = expandGroupsForLine(parsed, originalLineIndex = 2, collapsedGroupIds = allCollapsed)
        assertEquals(setOf(5), updated)
    }

    @Test
    fun findVisibleLogRowIndex_handlesFullCappedCollapsedAndMissingIndices() {
        // Empty list returns null
        assertNull(findVisibleLogRowIndex(emptyList(), 0))

        val raw =
            buildList {
                add("##[group]Setup")
                add("Install tool A")
                add("Install tool B")
                add("##[endgroup]")
                for (i in 4 until 1200) {
                    add("Line $i output")
                }
            }.joinToString("\n")
        val parsed = parseJobLog(raw)

        // Full expanded rows (##[endgroup] at original index 3 is omitted)
        val fullRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = emptySet(),
            )
        assertEquals(0, findVisibleLogRowIndex(fullRows, 0))
        assertEquals(1, findVisibleLogRowIndex(fullRows, 1))
        assertEquals(2, findVisibleLogRowIndex(fullRows, 2))
        assertNull(findVisibleLogRowIndex(fullRows, 3)) // ##[endgroup] marker
        assertEquals(3, findVisibleLogRowIndex(fullRows, 4))
        assertEquals(fullRows.lastIndex, findVisibleLogRowIndex(fullRows, 1199))
        assertNull(findVisibleLogRowIndex(fullRows, -1))
        assertNull(findVisibleLogRowIndex(fullRows, 1200))

        // Capped rows hide lines past LOG_VIEWER_INITIAL_MAX_LINES
        val cappedRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = false,
                collapsedGroupIds = emptySet(),
                initialMaxLines = LOG_VIEWER_INITIAL_MAX_LINES,
            )
        assertEquals(0, findVisibleLogRowIndex(cappedRows, 0))
        assertEquals(cappedRows.lastIndex, findVisibleLogRowIndex(cappedRows, LOG_VIEWER_INITIAL_MAX_LINES - 1))
        assertNull(findVisibleLogRowIndex(cappedRows, LOG_VIEWER_INITIAL_MAX_LINES))
        assertNull(findVisibleLogRowIndex(cappedRows, 1150))

        // Collapsed group hides child lines 1 and 2, shifts subsequent indices
        val collapsedRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = setOf(0),
            )
        assertEquals(0, findVisibleLogRowIndex(collapsedRows, 0))
        assertNull(findVisibleLogRowIndex(collapsedRows, 1))
        assertNull(findVisibleLogRowIndex(collapsedRows, 2))
        assertNull(findVisibleLogRowIndex(collapsedRows, 3))
        assertEquals(1, findVisibleLogRowIndex(collapsedRows, 4))
        assertEquals(collapsedRows.lastIndex, findVisibleLogRowIndex(collapsedRows, 1199))
    }

    @Test
    fun styleVisibleLogRowBase_andApplySearchHighlights_applyActiveAndInactiveMatchHighlightColors() {
        val parsed = parseJobLog("2026-01-01T00:00:01Z Error: needle found twice needle")
        val row = buildVisibleLogRows(parsed, showAllLines = true, collapsedGroupIds = emptySet()).single()

        val matchBg = Color(0xFFFFE082)
        val matchFg = Color(0xFF111111)
        val activeBg = Color(0xFF1976D2)
        val activeFg = Color(0xFFFFFFFF)
        val colors = testLogRowColors()

        val (base, rowBg) = styleVisibleLogRowBase(row = row, colors = colors)
        val inactiveStyled =
            applySearchHighlights(
                base = base,
                searchQuery = "needle",
                highlightBg = matchBg,
                highlightFg = matchFg,
            )
        val activeStyled =
            applySearchHighlights(
                base = base,
                searchQuery = "needle",
                highlightBg = activeBg,
                highlightFg = activeFg,
            )

        assertEquals(inactiveStyled.text, activeStyled.text)
        assertEquals(colors.error.background, rowBg)

        val inactiveMatchSpans = inactiveStyled.spanStyles.filter { it.item.background == matchBg }
        val activeMatchSpans = activeStyled.spanStyles.filter { it.item.background == activeBg }
        assertEquals(2, inactiveMatchSpans.size)
        assertEquals(2, activeMatchSpans.size)
        assertTrue(inactiveMatchSpans.all { it.item.color == matchFg })
        assertTrue(activeMatchSpans.all { it.item.color == activeFg })
        assertTrue(inactiveStyled.spanStyles.none { it.item.background == activeBg })
        assertTrue(activeStyled.spanStyles.none { it.item.background == matchBg })
    }

    @Test
    fun benchmark_tenThousandLineJumpLookupAndActiveRowRestyleIsFasterThanFullRebuild() {
        val lineCount = 10_000
        val raw =
            buildString(lineCount * 64) {
                for (i in 0 until lineCount) {
                    if (i % 500 == 499) {
                        append("2026-01-01T00:00:01Z Error: TimeoutException at step $i\n")
                    } else {
                        append("2026-01-01T00:00:01Z Executing build task step $i successfully\n")
                    }
                }
            }
        val parsed = parseJobLog(raw)
        val visibleRows =
            buildVisibleLogRows(
                parsedLog = parsed,
                showAllLines = true,
                collapsedGroupIds = emptySet(),
            )
        val query = "TimeoutException"
        val matches = findSearchMatchLineIndices(parsed, query)
        assertEquals(20, matches.size)

        val colors = testLogRowColors()

        // Warm up JIT
        repeat(3) {
            val target = matches.last()
            val idx = findVisibleLogRowIndex(visibleRows, target)!!
            styleRowForBenchmark(
                row = visibleRows[idx],
                query = query,
                isActiveTarget = true,
                colors = colors,
            )
        }

        val jumpTargets = listOf(matches[0], matches[matches.size / 2], matches.last())

        // Baseline: O(N) indexOfFirst + full rebuild of all 10,000 visibleRows per jump
        var baselineTargetIdx = -1
        var baselineActiveLineText = ""
        val baselineStartNs = System.nanoTime()
        for (target in jumpTargets) {
            baselineTargetIdx = visibleRows.indexOfFirst { it.originalLineIndex == target }
            val rebuilt =
                visibleRows.map { row ->
                    styleRowForBenchmark(
                        row = row,
                        query = query,
                        isActiveTarget = row.originalLineIndex == target,
                        colors = colors,
                    )
                }
            baselineActiveLineText = rebuilt[baselineTargetIdx].text
        }
        val baselineElapsedNs = System.nanoTime() - baselineStartNs

        // Optimized: O(log N) binary search + O(1) single active-row override per jump
        var optimizedTargetIdx = -1
        var optimizedActiveLineText = ""
        val optimizedStartNs = System.nanoTime()
        for (target in jumpTargets) {
            optimizedTargetIdx = findVisibleLogRowIndex(visibleRows, target)!!
            val override =
                styleRowForBenchmark(
                    row = visibleRows[optimizedTargetIdx],
                    query = query,
                    isActiveTarget = true,
                    colors = colors,
                )
            optimizedActiveLineText = override.text
        }
        val optimizedElapsedNs = System.nanoTime() - optimizedStartNs

        assertEquals(baselineTargetIdx, optimizedTargetIdx)
        assertEquals(baselineActiveLineText, optimizedActiveLineText)
        assertTrue(
            "Expected optimized O(log N)+O(1) jump ($optimizedElapsedNs ns) to be faster than baseline O(N) rebuild ($baselineElapsedNs ns)",
            optimizedElapsedNs < baselineElapsedNs,
        )
    }

    @Test
    fun applySearchHighlights_handlesMatchingNonMatchingAndActiveRows() {
        val parsed = parseJobLog("2026-01-01T00:00:01Z Error: needle found twice NEEDLE")
        val row = buildVisibleLogRows(parsed, showAllLines = true, collapsedGroupIds = emptySet()).single()
        val (base, _) = styleVisibleLogRowBase(row = row, colors = testLogRowColors())
        val matchBg = Color(0xFFFFE082)
        val matchFg = Color(0xFF111111)
        val activeBg = Color(0xFF1976D2)
        val activeFg = Color(0xFFFFFFFF)

        assertSame(base, applySearchHighlights(base, "", matchBg, matchFg))
        assertSame(base, applySearchHighlights(base, "absent", matchBg, matchFg))

        val inactive = applySearchHighlights(base, "needle", matchBg, matchFg)
        val active = applySearchHighlights(base, "needle", activeBg, activeFg)

        assertEquals(base.text, inactive.text)
        assertEquals(base.text, active.text)
        val inactiveSpans = inactive.spanStyles.filter { it.item.background == matchBg }
        val activeSpans = active.spanStyles.filter { it.item.background == activeBg }
        assertEquals(2, inactiveSpans.size)
        assertEquals(2, activeSpans.size)
        assertTrue(inactiveSpans.all { it.item.color == matchFg })
        assertTrue(activeSpans.all { it.item.color == activeFg })
        assertTrue(inactive.spanStyles.size > base.spanStyles.size)
    }

    @Test
    fun findSearchMatchLineIndices_stopsWhenCancelled() {
        val raw = (0 until 1_024).joinToString("\n") { i -> "Line $i: needle" }
        val parsed = parseJobLog(raw)
        var checkCount = 0

        try {
            findSearchMatchLineIndices(parsed, "needle") {
                checkCount += 1
                if (checkCount >= 2) {
                    throw CancellationException("cancelled")
                }
            }
            fail("Expected CancellationException")
        } catch (_: CancellationException) {
            assertEquals(2, checkCount)
        }
    }

    @Test
    fun benchmark_tenThousandLineSearchKeystrokesWithVisibleHighlightsBeatsFullRestyle() {
        val parsed = parseJobLog(buildBenchmarkLogText(lineCount = 10_000))
        val visibleRows = buildVisibleLogRows(parsed, showAllLines = true, collapsedGroupIds = emptySet())
        val colors = testLogRowColors()
        val matchBg = Color(0xFFFFE082)
        val matchFg = Color(0xFF111111)
        val activeBg = Color(0xFF1976D2)
        val activeFg = Color(0xFFFFFFFF)
        val queries = listOf("Time", "Timeo", "Timeout", "TimeoutE", "TimeoutException")
        val viewportIndices = 480 until 520

        val baseLines = visibleRows.map { styleVisibleLogRowBase(it, colors).first }
        repeat(2) { applySearchHighlights(baseLines[499], "TimeoutException", activeBg, activeFg) }

        val baselineStartNs = System.nanoTime()
        var baselineViewport = emptyList<androidx.compose.ui.text.AnnotatedString>()
        for (query in queries) {
            val activeIdx = findSearchMatchLineIndices(parsed, query).first()
            val fullStyled =
                visibleRows.map { row ->
                    styleRowForBenchmark(row, query, row.originalLineIndex == activeIdx, colors)
                }
            baselineViewport = viewportIndices.map { fullStyled[it] }
        }
        val baselineNs = System.nanoTime() - baselineStartNs

        val optimizedStartNs = System.nanoTime()
        var optimizedViewport = emptyList<androidx.compose.ui.text.AnnotatedString>()
        for (query in queries) {
            val matches = findSearchMatchLineIndices(parsed, query)
            val matchSet = matches.toHashSet()
            val activeIdx = matches.first()
            optimizedViewport =
                viewportIndices.map { i ->
                    val row = visibleRows[i]
                    if (row.originalLineIndex in matchSet) {
                        val isActive = row.originalLineIndex == activeIdx
                        applySearchHighlights(
                            base = baseLines[i],
                            searchQuery = query,
                            highlightBg = if (isActive) activeBg else matchBg,
                            highlightFg = if (isActive) activeFg else matchFg,
                        )
                    } else {
                        baseLines[i]
                    }
                }
        }
        val optimizedNs = System.nanoTime() - optimizedStartNs

        assertEquals(baselineViewport.map { it.text }, optimizedViewport.map { it.text })
        assertEquals(baselineViewport.map { it.spanStyles }, optimizedViewport.map { it.spanStyles })
        assertTrue(
            "Expected visible-row highlights ($optimizedNs ns) to beat full restyle ($baselineNs ns)",
            optimizedNs < baselineNs,
        )
    }

    @Test
    fun parseJobLog_reusesImmutableEnclosingGroupSnapshotsAcrossGroupTransitions() {
        val raw =
            listOf(
                "Top level line 1",
                "##[group]Outer",
                "Outer child 1",
                "Outer child 2",
                "##[group]Inner",
                "Inner child 1",
                "Inner child 2",
                "##[endgroup]",
                "Outer child 3",
                "Outer child 4",
                "##[endgroup]",
                "Top level line 2",
                "##[endgroup]",
                "##[group]Unclosed",
                "Unclosed child 1",
                "Unclosed child 2",
            ).joinToString("\n")

        val parsed = parseJobLog(raw)

        // Top-level lines share emptyList()
        assertTrue(parsed.lines[0].enclosingGroupIds.isEmpty())
        assertSame(parsed.lines[0].enclosingGroupIds, parsed.lines[1].enclosingGroupIds)
        assertSame(parsed.lines[0].enclosingGroupIds, parsed.lines[11].enclosingGroupIds)
        assertSame(parsed.lines[0].enclosingGroupIds, parsed.lines[12].enclosingGroupIds)
        assertFalse(parsed.lines[12].isGroupEnd)

        // Consecutive lines inside Outer share the same snapshot, including the Inner header
        assertEquals(listOf(1), parsed.lines[2].enclosingGroupIds)
        assertSame(parsed.lines[2].enclosingGroupIds, parsed.lines[3].enclosingGroupIds)
        assertSame(parsed.lines[2].enclosingGroupIds, parsed.lines[4].enclosingGroupIds)

        // Consecutive lines inside Inner share a distinct [1, 4] snapshot, including its endgroup
        assertEquals(listOf(1, 4), parsed.lines[5].enclosingGroupIds)
        assertNotSame(parsed.lines[2].enclosingGroupIds, parsed.lines[5].enclosingGroupIds)
        assertSame(parsed.lines[5].enclosingGroupIds, parsed.lines[6].enclosingGroupIds)
        assertSame(parsed.lines[5].enclosingGroupIds, parsed.lines[7].enclosingGroupIds)

        // After popping Inner, lines receive an updated [1] snapshot shared across consecutive lines
        assertEquals(listOf(1), parsed.lines[8].enclosingGroupIds)
        assertSame(parsed.lines[8].enclosingGroupIds, parsed.lines[9].enclosingGroupIds)
        assertSame(parsed.lines[8].enclosingGroupIds, parsed.lines[10].enclosingGroupIds)

        // Unclosed group at EOF shares snapshot for its children and still records LogGroupInfo
        assertEquals(listOf(13), parsed.lines[14].enclosingGroupIds)
        assertSame(parsed.lines[14].enclosingGroupIds, parsed.lines[15].enclosingGroupIds)
        assertEquals(2, parsed.groups[13]?.childLineCount)
    }

    @Test
    fun parseJobLog_sanitizesAnsiAndTabsWithFastPathEquivalence() {
        val raw =
            listOf(
                "2026-01-01T00:00:01Z Clean line without escape or tab",
                "2026-01-01T00:00:02Z \u001B[32mGreen ANSI only\u001B[0m",
                "2026-01-01T00:00:03Z Indented\twith\ttabs only",
                "\tLeading tab without timestamp",
                "2026-01-01T00:00:04Z \u001B[31m##[error]ANSI\tand tab combined\u001B[0m",
                "2026-01-01T00:00:05Z ##[group]Build\tStage",
                "2026-01-01T00:00:06Z \u001B[33mWarning:\tcheck deprecation\u001B[0m",
                "2026-01-01T00:00:07Z ##[endgroup]",
            ).joinToString("\r\n") + "\r\n"

        val actual = parseJobLog(raw)
        val expected = parseJobLogUnguardedBaseline(raw)

        assertEquals(expected, actual)
        assertEquals("Clean line without escape or tab", actual.lines[0].content)
        assertEquals("Green ANSI only", actual.lines[1].content)
        assertEquals("Indented    with    tabs only", actual.lines[2].content)
        assertEquals("    Leading tab without timestamp", actual.lines[3].cleanLine)
        assertEquals("##[error]ANSI    and tab combined", actual.lines[4].content)
        assertEquals("Build    Stage", actual.groups[5]?.title)
        assertTrue(actual.lines[4].isError)
        assertTrue(actual.lines[6].isWarning)
    }

    @Test
    fun benchmark_tenThousandLineGroupedLogParseBeatsUnguardedBaseline() {
        val raw = buildGroupedBenchmarkLogText(groupCount = 50, linesPerGroup = 200)

        // Warm up JIT for both implementations
        repeat(3) {
            parseJobLogUnguardedBaseline(raw)
            parseJobLog(raw)
        }

        val iterations = 5
        var baselineParsed = ParsedJobLog.EMPTY
        val baselineStartNs = System.nanoTime()
        repeat(iterations) {
            baselineParsed = parseJobLogUnguardedBaseline(raw)
        }
        val baselineNs = System.nanoTime() - baselineStartNs

        var optimizedParsed = ParsedJobLog.EMPTY
        val optimizedStartNs = System.nanoTime()
        repeat(iterations) {
            optimizedParsed = parseJobLog(raw)
        }
        val optimizedNs = System.nanoTime() - optimizedStartNs

        assertEquals(baselineParsed, optimizedParsed)
        assertTrue(
            "Expected optimized parseJobLog ($optimizedNs ns) to beat unguarded baseline ($baselineNs ns)",
            optimizedNs < baselineNs,
        )
    }

    private fun buildGroupedBenchmarkLogText(
        groupCount: Int,
        linesPerGroup: Int,
    ): String =
        buildString(groupCount * linesPerGroup * 72) {
            for (g in 0 until groupCount) {
                append("2026-01-01T00:00:01Z ##[group]Build step $g\n")
                append("2026-01-01T00:00:01Z ##[group]Subtask $g\n")
                for (i in 0 until linesPerGroup - 4) {
                    if (i == linesPerGroup / 2) {
                        append("2026-01-01T00:00:01Z Warning: deprecation notice at step $g line $i\n")
                    } else {
                        append("2026-01-01T00:00:01Z Executing task $g line $i successfully\n")
                    }
                }
                append("2026-01-01T00:00:01Z ##[endgroup]\n")
                append("2026-01-01T00:00:01Z ##[endgroup]\n")
            }
        }

    private fun parseJobLogUnguardedBaseline(rawLogs: String): ParsedJobLog = UnguardedBaselineParser().parse(rawLogs)

    private class UnguardedBaselineParser {
        private val openGroups = ArrayDeque<BaselineGroup>()
        private val completedGroups = LinkedHashMap<Int, LogGroupInfo>()
        private val errorLineIndices = ArrayList<Int>()

        fun parse(rawLogs: String): ParsedJobLog {
            val rawLines =
                rawLogs.replace("\r\n", "\n").replace("\r", "\n").split("\n").let { split ->
                    if (split.size > 1 && split.last().isEmpty()) split.dropLast(1) else split
                }
            val parsedLines = ArrayList<ParsedLogLine>(rawLines.size)
            rawLines.forEachIndexed { index, rawLine ->
                parsedLines.add(parseLine(index, rawLine))
            }
            while (openGroups.isNotEmpty()) {
                val open = openGroups.removeLast()
                completedGroups[open.groupId] =
                    LogGroupInfo(open.groupId, open.headerLineIndex, open.title, open.childCount)
            }
            return ParsedJobLog(parsedLines, completedGroups, errorLineIndices)
        }

        private fun parseLine(
            index: Int,
            rawLine: String,
        ): ParsedLogLine {
            val cleanLine = BASELINE_ANSI_REGEX.replace(rawLine, "").replace("\t", "    ")
            val tsEnd = BASELINE_TS_REGEX.find(cleanLine)?.let { it.range.last + 1 } ?: 0
            val content = if (tsEnd > 0) cleanLine.substring(tsEnd) else cleanLine
            val isStart = content.startsWith("##[group]")
            val isEnd = !isStart && content.startsWith("##[endgroup]")
            val isError = !isStart && !isEnd && isLogErrorContent(content)
            val isWarning = !isStart && !isEnd && !isError && isLogWarningContent(content)
            if (isError) errorLineIndices.add(index)
            val enclosing = openGroups.map { it.groupId }
            val closedEnd = updateGroups(index, content, isStart, isEnd)
            return ParsedLogLine(
                originalIndex = index,
                cleanLine = cleanLine,
                timestampEndIndex = tsEnd,
                content = content,
                isError = isError,
                isWarning = isWarning,
                groupStartId = if (isStart) index else null,
                isGroupEnd = closedEnd,
                enclosingGroupIds = enclosing,
            )
        }

        private fun updateGroups(
            index: Int,
            content: String,
            isStart: Boolean,
            isEnd: Boolean,
        ): Boolean =
            when {
                isStart -> {
                    val title = content.removePrefix("##[group]").trim().ifEmpty { "Group" }
                    openGroups.forEach { it.childCount++ }
                    openGroups.addLast(BaselineGroup(index, index, title))
                    false
                }
                isEnd -> {
                    val closed = if (openGroups.isNotEmpty()) openGroups.removeLast() else null
                    if (closed != null) {
                        completedGroups[closed.groupId] =
                            LogGroupInfo(closed.groupId, closed.headerLineIndex, closed.title, closed.childCount)
                    }
                    closed != null
                }
                else -> {
                    openGroups.forEach { it.childCount++ }
                    false
                }
            }

        private companion object {
            val BASELINE_ANSI_REGEX = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
            val BASELINE_TS_REGEX = Regex("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?Z)(\\s+|$)")
        }
    }

    private class BaselineGroup(
        val groupId: Int,
        val headerLineIndex: Int,
        val title: String,
        var childCount: Int = 0,
    )

    private fun styleRowForBenchmark(
        row: VisibleLogRow,
        query: String,
        isActiveTarget: Boolean,
        colors: LogRowColors,
    ) = applySearchHighlights(
        base = styleVisibleLogRowBase(row = row, colors = colors).first,
        searchQuery = query,
        highlightBg = if (isActiveTarget) Color(0xFF1976D2) else Color(0xFFFFE082),
        highlightFg = if (isActiveTarget) Color(0xFFFFFFFF) else Color(0xFF111111),
    )

    private fun testLogRowColors(): LogRowColors =
        LogRowColors(
            defaultColor = Color.Black,
            timestampColor = Color.Gray,
            error = LogToneColors(foreground = Color.Red, background = Color(0x33FF0000)),
            warning = LogToneColors(foreground = Color.Yellow, background = Color(0x33FFFF00)),
            group = LogToneColors(foreground = Color.Blue, background = Color(0x330000FF)),
        )

    private fun buildBenchmarkLogText(lineCount: Int): String =
        buildString(lineCount * 64) {
            for (i in 0 until lineCount) {
                if (i % 500 == 499) {
                    append("2026-01-01T00:00:01Z Error: TimeoutException at step $i\n")
                } else {
                    append("2026-01-01T00:00:01Z Executing build task step $i successfully\n")
                }
            }
        }
}
