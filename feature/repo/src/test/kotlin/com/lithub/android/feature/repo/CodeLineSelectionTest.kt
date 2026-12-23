package com.lithub.android.feature.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodeLineSelectionTest {

    @Test
    fun `toggleCodeLineSelection selects single line, expands forward and backward, and clears`() {
        val first = toggleCodeLineSelection(current = null, clickedIndex = 9, totalLines = 50)
        assertEquals(9..9, first)

        // Tapping same single line clears selection
        val cleared = toggleCodeLineSelection(current = first, clickedIndex = 9, totalLines = 50)
        assertNull(cleared)

        // Tapping a later line expands to a forward range
        val forward = toggleCodeLineSelection(current = first, clickedIndex = 14, totalLines = 50)
        assertEquals(9..14, forward)

        // Tapping an earlier line expands start backward
        val backward = toggleCodeLineSelection(current = forward, clickedIndex = 4, totalLines = 50)
        assertEquals(4..14, backward)

        // Tapping inside range narrows end to tapped line
        val narrowed = toggleCodeLineSelection(current = backward, clickedIndex = 7, totalLines = 50)
        assertEquals(4..7, narrowed)
    }

    @Test
    fun `toggleCodeLineSelection handles empty files and out-of-bounds indices safely`() {
        assertNull(toggleCodeLineSelection(current = null, clickedIndex = 0, totalLines = 0))
        assertEquals(9..9, toggleCodeLineSelection(current = null, clickedIndex = 999, totalLines = 10))
        assertEquals(0..0, toggleCodeLineSelection(current = null, clickedIndex = -5, totalLines = 10))
    }

    @Test
    fun `clampTargetLineRange clamps and normalizes deep link and search line numbers`() {
        assertEquals(9..9, clampTargetLineRange(startLine = 10, endLine = null, totalLines = 50))
        assertEquals(9..24, clampTargetLineRange(startLine = 10, endLine = 25, totalLines = 50))
        assertEquals(9..24, clampTargetLineRange(startLine = 25, endLine = 10, totalLines = 50))
        assertEquals(49..49, clampTargetLineRange(startLine = 999, endLine = null, totalLines = 50))
        assertEquals(9..19, clampTargetLineRange(startLine = 10, endLine = 200, totalLines = 20))
        assertNull(clampTargetLineRange(startLine = null, endLine = null, totalLines = 50))
        assertNull(clampTargetLineRange(startLine = 0, endLine = null, totalLines = 50))
        assertNull(clampTargetLineRange(startLine = 10, endLine = 20, totalLines = 0))
    }

    @Test
    fun `buildCodePermalink formats single line and range anchors`() {
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/src/App.kt#L42",
            buildCodePermalink(
                owner = "xihale",
                repoName = "lithub",
                ref = "main",
                path = "src/App.kt",
                selectedLineRange = 41..41,
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav/src/App.kt#L10-L25",
            buildCodePermalink(
                owner = "xihale",
                repoName = "lithub",
                ref = "feature/nav",
                path = "/src/App.kt",
                selectedLineRange = 9..24,
            ),
        )
    }

    @Test
    fun `extractSelectedLinesText returns requested slice clamped to file bounds`() {
        val lines = listOf("line1", "line2", "line3", "line4")
        assertEquals("line2\nline3", extractSelectedLinesText(lines, 1..2))
        assertEquals("line3\nline4", extractSelectedLinesText(lines, 2..99))
        assertEquals("", extractSelectedLinesText(emptyList(), 0..0))
    }
}
