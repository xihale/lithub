package com.lithub.android.core.designsystem.component

import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class LitHubFreePanCodeSurfaceTest {
    @Test
    fun calculateCodeGutterDigits_enforcesMinimumTwoDigits() {
        assertEquals(2, calculateCodeGutterDigits(lineCount = 0))
        assertEquals(2, calculateCodeGutterDigits(lineCount = -5))
        assertEquals(2, calculateCodeGutterDigits(lineCount = 1))
        assertEquals(2, calculateCodeGutterDigits(lineCount = 9))
        assertEquals(2, calculateCodeGutterDigits(lineCount = 99))
    }

    @Test
    fun calculateCodeGutterDigits_scalesWithLineCount() {
        assertEquals(3, calculateCodeGutterDigits(lineCount = 100))
        assertEquals(3, calculateCodeGutterDigits(lineCount = 999))
        assertEquals(4, calculateCodeGutterDigits(lineCount = 1_000))
        assertEquals(5, calculateCodeGutterDigits(lineCount = 12_345))
    }

    @Test
    fun calculateCodeGutterDigits_usesMaxOfLineCountAndCustomLineNumbers() {
        assertEquals(
            4,
            calculateCodeGutterDigits(
                lineCount = 12,
                lineNumbers = listOf(10, 100, 1_024),
            ),
        )
        assertEquals(
            3,
            calculateCodeGutterDigits(
                lineCount = 250,
                lineNumbers = listOf(1, 2, 3),
            ),
        )
        assertEquals(
            2,
            calculateCodeGutterDigits(
                lineCount = 0,
                lineNumbers = emptyList(),
            ),
        )
        assertEquals(
            2,
            calculateCodeGutterDigits(
                lineCount = -10,
                lineNumbers = listOf(-100, -1),
            ),
        )
    }

    @Test
    fun findWidestLine_selectsWidestLineAccountingForTabsAndWideChars() {
        assertEquals(AnnotatedString(""), findWidestLine(emptyList()))
        val lines =
            listOf(
                AnnotatedString("short"),
                AnnotatedString("\t\t\t"), // weight 12
                AnnotatedString("1234567890"), // weight 10
                AnnotatedString("你好世界你好世界"), // 8 wide chars -> weight 16
            )
        assertEquals(lines[3], findWidestLine(lines))
    }

    @Test
    fun findWidestLine_stopsWhenCancelled() {
        val lines = List(1_024) { i -> AnnotatedString("line $i content") }
        var checkCount = 0

        try {
            findWidestLine(lines) {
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
}
