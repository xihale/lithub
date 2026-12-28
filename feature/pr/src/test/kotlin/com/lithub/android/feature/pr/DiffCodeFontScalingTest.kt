package com.lithub.android.feature.pr

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiffCodeFontScalingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun SemanticsNodeInteraction.renderedFontSize(): TextUnit {
        val results = mutableListOf<TextLayoutResult>()
        val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
        assertTrue(checkNotNull(action).invoke(results))
        return results
            .first()
            .layoutInput.style.fontSize
    }

    @Test
    fun unifiedCodeRun_scalesFontSizeAndGutterWidthBetween11SpAnd18Sp() {
        var fontSizeState by mutableIntStateOf(11)
        val lines =
            persistentListOf(
                DiffLine(
                    oldLineNumber = 1024,
                    newLineNumber = 1025,
                    content = "val answer = 42",
                    type = DiffLineType.ADD,
                ),
            )
        val highlighted = persistentListOf(AnnotatedString("val answer = 42"))

        composeRule.setContent {
            LitHubTheme(codeFontSizeSp = fontSizeState) {
                UnifiedCodeRun(
                    lines = lines,
                    highlightedLines = highlighted,
                    wrapLines = false,
                    horizontalScrollState = rememberScrollState(),
                    composerRange = null,
                    composerSide = "RIGHT",
                    rangeAnchorLine = null,
                    rangeAnchorSide = "RIGHT",
                    onLineClick = { _, _ -> },
                    clipboardFeedbackHost = rememberTestClipboardFeedbackHost(),
                )
            }
        }

        val oldNum11 = composeRule.onNodeWithText("1024", useUnmergedTree = true)
        val newNum11 = composeRule.onNodeWithText("1025", useUnmergedTree = true)
        val code11 = composeRule.onNodeWithText("val answer = 42", useUnmergedTree = true)
        val oldWidth11 = oldNum11.getUnclippedBoundsInRoot().let { it.right - it.left }

        assertEquals(11.sp, code11.renderedFontSize())
        assertEquals(10.sp, oldNum11.renderedFontSize())
        assertTrue(oldNum11.getUnclippedBoundsInRoot().right <= newNum11.getUnclippedBoundsInRoot().left)

        fontSizeState = 18
        composeRule.waitForIdle()

        val oldNum18 = composeRule.onNodeWithText("1024", useUnmergedTree = true)
        val newNum18 = composeRule.onNodeWithText("1025", useUnmergedTree = true)
        val code18 = composeRule.onNodeWithText("val answer = 42", useUnmergedTree = true)
        val oldWidth18 = oldNum18.getUnclippedBoundsInRoot().let { it.right - it.left }

        assertEquals(18.sp, code18.renderedFontSize())
        assertEquals(16.5.sp, oldNum18.renderedFontSize())
        assertTrue("Expected gutter width at 18sp ($oldWidth18) > 11sp ($oldWidth11)", oldWidth18 > oldWidth11)
        assertTrue(newNum18.getUnclippedBoundsInRoot().right <= code18.getUnclippedBoundsInRoot().left)
    }

    @Test
    fun splitCodeRun_scalesFontSizeAndGutterWidthBetween11SpAnd18Sp() {
        var fontSizeState by mutableIntStateOf(11)
        val lines =
            persistentListOf(
                DiffLine(
                    oldLineNumber = 2048,
                    newLineNumber = null,
                    content = "val oldVal = 1",
                    type = DiffLineType.DELETE,
                ),
                DiffLine(
                    oldLineNumber = null,
                    newLineNumber = 2049,
                    content = "val newVal = 2",
                    type = DiffLineType.ADD,
                ),
            )
        val highlighted = persistentListOf(AnnotatedString("val oldVal = 1"), AnnotatedString("val newVal = 2"))

        composeRule.setContent {
            LitHubTheme(codeFontSizeSp = fontSizeState) {
                Box(modifier = Modifier.width(420.dp)) {
                    SplitCodeRun(
                        lines = lines,
                        highlightedLines = highlighted,
                        wrapLines = false,
                        horizontalScrollState = rememberScrollState(),
                        composerRange = null,
                        composerSide = "RIGHT",
                        rangeAnchorLine = null,
                        rangeAnchorSide = "RIGHT",
                        onLineClick = { _, _ -> },
                        clipboardFeedbackHost = rememberTestClipboardFeedbackHost(),
                    )
                }
            }
        }

        val leftNum11 = composeRule.onNodeWithText("2048", useUnmergedTree = true)
        val leftCode11 = composeRule.onNodeWithText("val oldVal = 1", useUnmergedTree = true)
        val leftWidth11 = leftNum11.getUnclippedBoundsInRoot().let { it.right - it.left }

        assertEquals(10.5.sp, leftCode11.renderedFontSize())
        assertEquals(10.sp, leftNum11.renderedFontSize())

        fontSizeState = 18
        composeRule.waitForIdle()

        val leftNum18 = composeRule.onNodeWithText("2048", useUnmergedTree = true)
        val leftCode18 = composeRule.onNodeWithText("val oldVal = 1", useUnmergedTree = true)
        val leftWidth18 = leftNum18.getUnclippedBoundsInRoot().let { it.right - it.left }

        assertEquals(17.5.sp, leftCode18.renderedFontSize())
        assertEquals(16.5.sp, leftNum18.renderedFontSize())
        assertTrue("Expected gutter width at 18sp ($leftWidth18) > 11sp ($leftWidth11)", leftWidth18 > leftWidth11)
        assertTrue(leftNum18.getUnclippedBoundsInRoot().right <= leftCode18.getUnclippedBoundsInRoot().left)
    }
}

@Composable
private fun rememberTestClipboardFeedbackHost(): ClipboardFeedbackHost {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberLitHubHaptics()
    return remember(scope, snackbarHostState, haptics) {
        ClipboardFeedbackHost(scope, snackbarHostState, haptics)
    }
}
