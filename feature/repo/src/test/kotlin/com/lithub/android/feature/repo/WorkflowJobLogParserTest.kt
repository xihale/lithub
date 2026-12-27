package com.lithub.android.feature.repo

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        assertEquals(6, outerGroup.endLineIndex)
        assertEquals(4, outerGroup.childLineCount)

        val innerGroup = parsed.groups[2]
        assertNotNull(innerGroup)
        assertEquals("Run unit tests", innerGroup!!.title)
        assertEquals(2, innerGroup.headerLineIndex)
        assertEquals(4, innerGroup.endLineIndex)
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
    fun styleVisibleLogRow_appliesActiveAndInactiveMatchHighlightColors() {
        val parsed = parseJobLog("2026-01-01T00:00:01Z Error: needle found twice needle")
        val row = buildVisibleLogRows(parsed, showAllLines = true, collapsedGroupIds = emptySet()).single()

        val matchBg = Color(0xFFFFE082)
        val matchFg = Color(0xFF111111)
        val activeBg = Color(0xFF1976D2)
        val activeFg = Color(0xFFFFFFFF)

        val (inactiveStyled, inactiveRowBg) =
            styleVisibleLogRow(
                row = row,
                searchQuery = "needle",
                isActiveTarget = false,
                defaultColor = Color.Black,
                timestampColor = Color.Gray,
                errorColor = Color.Red,
                errorBgColor = Color(0x33FF0000),
                warningColor = Color.Yellow,
                warningBgColor = Color(0x33FFFF00),
                groupColor = Color.Blue,
                groupBgColor = Color(0x330000FF),
                matchHighlightBg = matchBg,
                matchHighlightFg = matchFg,
                activeMatchHighlightBg = activeBg,
                activeMatchHighlightFg = activeFg,
            )
        val (activeStyled, activeRowBg) =
            styleVisibleLogRow(
                row = row,
                searchQuery = "needle",
                isActiveTarget = true,
                defaultColor = Color.Black,
                timestampColor = Color.Gray,
                errorColor = Color.Red,
                errorBgColor = Color(0x33FF0000),
                warningColor = Color.Yellow,
                warningBgColor = Color(0x33FFFF00),
                groupColor = Color.Blue,
                groupBgColor = Color(0x330000FF),
                matchHighlightBg = matchBg,
                matchHighlightFg = matchFg,
                activeMatchHighlightBg = activeBg,
                activeMatchHighlightFg = activeFg,
            )

        assertEquals(inactiveStyled.text, activeStyled.text)
        assertEquals(inactiveRowBg, activeRowBg)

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

        val defaultColor = Color.Black
        val timestampColor = Color.Gray
        val errorColor = Color.Red
        val errorBgColor = Color(0x33FF0000)
        val warningColor = Color.Yellow
        val warningBgColor = Color(0x33FFFF00)
        val groupColor = Color.Blue
        val groupBgColor = Color(0x330000FF)
        val matchBg = Color(0xFFFFE082)
        val matchFg = Color(0xFF111111)
        val activeBg = Color(0xFF1976D2)
        val activeFg = Color(0xFFFFFFFF)

        // Warm up JIT
        repeat(3) {
            val target = matches.last()
            val idx = findVisibleLogRowIndex(visibleRows, target)!!
            styleVisibleLogRow(
                row = visibleRows[idx],
                searchQuery = query,
                isActiveTarget = true,
                defaultColor = defaultColor,
                timestampColor = timestampColor,
                errorColor = errorColor,
                errorBgColor = errorBgColor,
                warningColor = warningColor,
                warningBgColor = warningBgColor,
                groupColor = groupColor,
                groupBgColor = groupBgColor,
                matchHighlightBg = matchBg,
                matchHighlightFg = matchFg,
                activeMatchHighlightBg = activeBg,
                activeMatchHighlightFg = activeFg,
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
                    styleVisibleLogRow(
                        row = row,
                        searchQuery = query,
                        isActiveTarget = row.originalLineIndex == target,
                        defaultColor = defaultColor,
                        timestampColor = timestampColor,
                        errorColor = errorColor,
                        errorBgColor = errorBgColor,
                        warningColor = warningColor,
                        warningBgColor = warningBgColor,
                        groupColor = groupColor,
                        groupBgColor = groupBgColor,
                        matchHighlightBg = matchBg,
                        matchHighlightFg = matchFg,
                        activeMatchHighlightBg = activeBg,
                        activeMatchHighlightFg = activeFg,
                    ).first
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
                styleVisibleLogRow(
                    row = visibleRows[optimizedTargetIdx],
                    searchQuery = query,
                    isActiveTarget = true,
                    defaultColor = defaultColor,
                    timestampColor = timestampColor,
                    errorColor = errorColor,
                    errorBgColor = errorBgColor,
                    warningColor = warningColor,
                    warningBgColor = warningBgColor,
                    groupColor = groupColor,
                    groupBgColor = groupBgColor,
                    matchHighlightBg = matchBg,
                    matchHighlightFg = matchFg,
                    activeMatchHighlightBg = activeBg,
                    activeMatchHighlightFg = activeFg,
                ).first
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

    private fun styleRowForBenchmark(
        row: VisibleLogRow,
        query: String,
        isActiveTarget: Boolean,
        colors: LogRowColors,
    ) = styleVisibleLogRow(
        row = row,
        searchQuery = query,
        isActiveTarget = isActiveTarget,
        defaultColor = colors.defaultColor,
        timestampColor = colors.timestampColor,
        errorColor = colors.error.foreground,
        errorBgColor = colors.error.background,
        warningColor = colors.warning.foreground,
        warningBgColor = colors.warning.background,
        groupColor = colors.group.foreground,
        groupBgColor = colors.group.background,
        matchHighlightBg = Color(0xFFFFE082),
        matchHighlightFg = Color(0xFF111111),
        activeMatchHighlightBg = Color(0xFF1976D2),
        activeMatchHighlightFg = Color(0xFFFFFFFF),
    ).first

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
