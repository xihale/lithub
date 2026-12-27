package com.lithub.android.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun shouldCancelFreePan2DOnSlop_handlesVerticalEdgesWhenPrimarilyVertical() {
        assertTrue(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = 4f, y = 20f),
                canScrollBackwardY = false,
                canScrollForwardY = true,
                scrollX = 50f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = 4f, y = 20f),
                canScrollBackwardY = true,
                canScrollForwardY = false,
                scrollX = 0f,
                maxScrollX = 0f,
            ),
        )
        assertTrue(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = -4f, y = -20f),
                canScrollBackwardY = true,
                canScrollForwardY = false,
                scrollX = 50f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = -4f, y = -20f),
                canScrollBackwardY = false,
                canScrollForwardY = true,
                scrollX = 0f,
                maxScrollX = 0f,
            ),
        )
    }

    @Test
    fun shouldCancelFreePan2DOnSlop_handlesHorizontalEdgesAndEqualDiagonal() {
        assertTrue(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = -20f, y = 4f),
                canScrollBackwardY = true,
                canScrollForwardY = true,
                scrollX = 0f,
                maxScrollX = 0f,
            ),
        )
        assertTrue(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = 20f, y = 4f),
                canScrollBackwardY = true,
                canScrollForwardY = true,
                scrollX = 0f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = 20f, y = 4f),
                canScrollBackwardY = false,
                canScrollForwardY = false,
                scrollX = 25f,
                maxScrollX = 200f,
            ),
        )
        assertTrue(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = -20f, y = 20f),
                canScrollBackwardY = true,
                canScrollForwardY = true,
                scrollX = 200f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelFreePan2DOnSlop(
                accumulated = Offset(x = -20f, y = 20f),
                canScrollBackwardY = false,
                canScrollForwardY = false,
                scrollX = 100f,
                maxScrollX = 200f,
            ),
        )
    }

    @Test
    fun shouldCancelInlineFreePanOnSlop_cancelsWhenNoHorizontalOverflow() {
        assertTrue(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = 0f, y = -20f),
                scrollX = 0f,
                maxScrollX = 0f,
            ),
        )
        assertTrue(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = -20f, y = 0f),
                scrollX = 0f,
                maxScrollX = -10f,
            ),
        )
        assertTrue(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = -20f, y = 0f),
                scrollX = 0f,
                maxScrollX = Float.NaN,
            ),
        )
    }

    @Test
    fun shouldCancelInlineFreePanOnSlop_respectsHorizontalEdgesAndAllowsVerticalPan() {
        assertTrue(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = 20f, y = 10f),
                scrollX = 0f,
                maxScrollX = 200f,
            ),
        )
        assertTrue(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = -20f, y = 20f),
                scrollX = 200f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = -20f, y = 10f),
                scrollX = 50f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = 10f, y = 25f),
                scrollX = 0f,
                maxScrollX = 200f,
            ),
        )
        assertFalse(
            shouldCancelInlineFreePanOnSlop(
                accumulated = Offset(x = -10f, y = -25f),
                scrollX = 200f,
                maxScrollX = 200f,
            ),
        )
    }

    @Test
    fun clampHorizontalScrollStep_clampsBoundsAndDetectsFlingStopThreshold() {
        val inBounds =
            clampHorizontalScrollStep(
                currentScrollX = 50f,
                deltaX = -20f,
                maxScrollX = 200f,
            )
        assertEquals(70f, inBounds.nextScrollX, 0.001f)
        assertEquals(-20f, inBounds.consumedX, 0.001f)
        assertFalse(inBounds.shouldStopFling)

        val withinStartEpsilon =
            clampHorizontalScrollStep(
                currentScrollX = 10f,
                deltaX = 10.5f,
                maxScrollX = 200f,
            )
        assertEquals(0f, withinStartEpsilon.nextScrollX, 0.001f)
        assertEquals(10f, withinStartEpsilon.consumedX, 0.001f)
        assertFalse(withinStartEpsilon.shouldStopFling)

        val beyondStartEpsilon =
            clampHorizontalScrollStep(
                currentScrollX = 10f,
                deltaX = 10.6f,
                maxScrollX = 200f,
            )
        assertEquals(0f, beyondStartEpsilon.nextScrollX, 0.001f)
        assertEquals(10f, beyondStartEpsilon.consumedX, 0.001f)
        assertTrue(beyondStartEpsilon.shouldStopFling)

        val withinEndEpsilon =
            clampHorizontalScrollStep(
                currentScrollX = 195f,
                deltaX = -5.5f,
                maxScrollX = 200f,
            )
        assertEquals(200f, withinEndEpsilon.nextScrollX, 0.001f)
        assertEquals(-5f, withinEndEpsilon.consumedX, 0.001f)
        assertFalse(withinEndEpsilon.shouldStopFling)

        val beyondEndEpsilon =
            clampHorizontalScrollStep(
                currentScrollX = 195f,
                deltaX = -5.6f,
                maxScrollX = 200f,
            )
        assertEquals(200f, beyondEndEpsilon.nextScrollX, 0.001f)
        assertEquals(-5f, beyondEndEpsilon.consumedX, 0.001f)
        assertTrue(beyondEndEpsilon.shouldStopFling)

        val nonPositiveMax =
            clampHorizontalScrollStep(
                currentScrollX = 10f,
                deltaX = -5f,
                maxScrollX = 0f,
            )
        assertEquals(0f, nonPositiveMax.nextScrollX, 0.001f)
        assertEquals(0f, nonPositiveMax.consumedX, 0.001f)
        assertTrue(nonPositiveMax.shouldStopFling)
    }
}
