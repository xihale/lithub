package com.lithub.android.core.designsystem.component

import android.content.Context
import android.view.HapticFeedbackConstants
import android.widget.FrameLayout
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubSegmentedControlTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class RecordingHapticView(
        context: Context,
        private val recorded: MutableList<Int>,
    ) : FrameLayout(context) {
        override fun performHapticFeedback(feedbackConstant: Int): Boolean {
            recorded.add(feedbackConstant)
            return true
        }
    }

    @Test
    fun exposesTabRoleSemanticsAndSingleHapticDispatchOnSelectionChange() {
        var selectedIndex by mutableIntStateOf(0)
        var selectionCount = 0
        val recordedHaptics = mutableListOf<Int>()

        composeRule.setContent {
            val spyView = RecordingHapticView(LocalContext.current, recordedHaptics)
            CompositionLocalProvider(LocalView provides spyView) {
                LitHubTheme(hapticFeedbackEnabled = true) {
                    LitHubSegmentedControl(
                        options = listOf("One", "Two", "Three"),
                        selectedIndex = selectedIndex,
                        onSelect = { index ->
                            selectionCount++
                            selectedIndex = index
                        },
                    )
                }
            }
        }

        val one = composeRule.onNodeWithText("One")
        val two = composeRule.onNodeWithText("Two")
        val three = composeRule.onNodeWithText("Three")

        one
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        two
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()
            .assertHeightIsAtLeast(48.dp)
        three
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()

        // Tapping already-selected segment does not dispatch haptics or callback.
        one.performClick()
        composeRule.waitForIdle()
        assertEquals(0, selectionCount)
        assertTrue(recordedHaptics.isEmpty())

        // Changing selection dispatches exactly one SEGMENT_TICK haptic.
        two.performClick()
        composeRule.waitForIdle()
        assertEquals(1, selectedIndex)
        assertEquals(1, selectionCount)
        assertEquals(listOf(HapticFeedbackConstants.SEGMENT_TICK), recordedHaptics)
        one.assertIsNotSelected()
        two.assertIsSelected()

        // Tapping the newly selected segment again dispatches no extra haptic.
        two.performClick()
        composeRule.waitForIdle()
        assertEquals(1, selectionCount)
        assertEquals(1, recordedHaptics.size)
    }

    @Test
    fun disabledControlBlocksAllSelectionCallbacksAndHaptics() {
        var selectedIndex by mutableIntStateOf(0)
        var selectionCount = 0
        val recordedHaptics = mutableListOf<Int>()

        composeRule.setContent {
            val spyView = RecordingHapticView(LocalContext.current, recordedHaptics)
            CompositionLocalProvider(LocalView provides spyView) {
                LitHubTheme(hapticFeedbackEnabled = true) {
                    LitHubSegmentedControl(
                        options = listOf("All", "PRs", "Issues"),
                        selectedIndex = selectedIndex,
                        onSelect = { index ->
                            selectionCount++
                            selectedIndex = index
                        },
                        enabled = false,
                    )
                }
            }
        }

        composeRule.onNodeWithText("All").assertIsNotEnabled().assertIsSelected()
        composeRule.onNodeWithText("PRs").assertIsNotEnabled().performClick()
        composeRule.onNodeWithText("Issues").assertIsNotEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(0, selectedIndex)
        assertEquals(0, selectionCount)
        assertTrue(recordedHaptics.isEmpty())
    }

    @Test
    fun disabledIndicesAndValuesBlockOnlyDisabledSegments() {
        var selected by mutableStateOf("all")
        val recordedHaptics = mutableListOf<Int>()

        composeRule.setContent {
            val spyView = RecordingHapticView(LocalContext.current, recordedHaptics)
            CompositionLocalProvider(LocalView provides spyView) {
                LitHubTheme(hapticFeedbackEnabled = true) {
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                "all" to "All",
                                "pr" to "PRs",
                                "issue" to "Issues",
                            ),
                        selected = selected,
                        onSelect = { selected = it },
                        disabledValues = setOf("issue"),
                    )
                }
            }
        }

        composeRule.onNodeWithText("All").assertIsEnabled().assertIsSelected()
        composeRule.onNodeWithText("PRs").assertIsEnabled().assertIsNotSelected()
        composeRule.onNodeWithText("Issues").assertIsNotEnabled().assertIsNotSelected()

        composeRule.onNodeWithText("Issues").performClick()
        composeRule.waitForIdle()
        assertEquals("all", selected)
        assertTrue(recordedHaptics.isEmpty())

        composeRule.onNodeWithText("PRs").performClick()
        composeRule.waitForIdle()
        assertEquals("pr", selected)
        assertEquals(listOf(HapticFeedbackConstants.SEGMENT_TICK), recordedHaptics)
    }

    @Test
    fun unselectedNegativeIndexAndNullGenericValueRenderAllUnselectedUntilTapped() {
        var selectedPreset by mutableStateOf<String?>(null)
        val recordedHaptics = mutableListOf<Int>()

        composeRule.setContent {
            val spyView = RecordingHapticView(LocalContext.current, recordedHaptics)
            CompositionLocalProvider(LocalView provides spyView) {
                LitHubTheme(hapticFeedbackEnabled = true) {
                    LitHubSegmentedControl<String?>(
                        options =
                            listOf(
                                "full" to "Full Zen",
                                "reader" to "Reader",
                                "off" to "Standard",
                            ),
                        selected = selectedPreset,
                        onSelect = { selectedPreset = it },
                    )
                }
            }
        }

        val full = composeRule.onNodeWithText("Full Zen")
        val reader = composeRule.onNodeWithText("Reader")
        val standard = composeRule.onNodeWithText("Standard")

        full.assertIsNotSelected()
        reader.assertIsNotSelected()
        standard.assertIsNotSelected()

        reader.performClick()
        composeRule.waitForIdle()

        assertEquals("reader", selectedPreset)
        assertEquals(listOf(HapticFeedbackConstants.SEGMENT_TICK), recordedHaptics)
        full.assertIsNotSelected()
        reader.assertIsSelected()
        standard.assertIsNotSelected()
    }

    @Test
    fun compact136dpToggleRendersAndSwitchesSelectionWith48dpMinHeight() {
        var previewDark by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubSegmentedControl(
                    options =
                        listOf(
                            false to "Light",
                            true to "Dark",
                        ),
                    selected = previewDark,
                    onSelect = { previewDark = it },
                    modifier = Modifier.width(136.dp),
                    segmentHorizontalPadding = 4.dp,
                )
            }
        }

        val light = composeRule.onNodeWithText("Light")
        val dark = composeRule.onNodeWithText("Dark")

        light.assertIsDisplayed().assertIsSelected().assertHeightIsAtLeast(48.dp)
        dark.assertIsDisplayed().assertIsNotSelected().assertHeightIsAtLeast(48.dp)

        dark.performClick()
        composeRule.waitForIdle()

        assertTrue(previewDark)
        light.assertIsNotSelected()
        dark.assertIsSelected()
    }
}
