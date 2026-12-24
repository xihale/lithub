package com.lithub.android.feature.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
}
