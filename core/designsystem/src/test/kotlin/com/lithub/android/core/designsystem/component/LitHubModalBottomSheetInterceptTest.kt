package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubModalBottomSheetInterceptTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun modalBottomSheet_cleanDragDismissesAndHidesSheet() {
        var dismissCount = 0
        lateinit var capturedSheetState: SheetState

        composeRule.setContent {
            LitHubTheme {
                val sheetState =
                    rememberBottomSheetState(
                        initialValue = SheetValue.Hidden,
                        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    )
                capturedSheetState = sheetState
                LitHubModalBottomSheet(
                    onDismissRequest = { dismissCount++ },
                    sheetState = sheetState,
                    shouldInterceptDismiss = { false },
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .testTag("sheet_body"),
                    ) {
                        Text("Clean sheet body")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(capturedSheetState.isVisible)

        composeRule.onNodeWithTag("sheet_body").performTouchInput {
            swipeDown(startY = top + 20f, endY = bottom - 10f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        assertFalse(capturedSheetState.isVisible)
    }

    @Test
    fun modalBottomSheet_interceptedDragKeepsSheetVisibleAndPromptsGuard() {
        var dismissCount = 0
        var hasUnsaved by mutableStateOf(true)
        lateinit var capturedSheetState: SheetState

        composeRule.setContent {
            LitHubTheme {
                val guard =
                    rememberLitHubUnsavedDraftGuard(
                        hasUnsavedChanges = hasUnsaved,
                        onConfirmExit = { dismissCount++ },
                        interceptSystemBack = false,
                    )
                val sheetState =
                    rememberBottomSheetState(
                        initialValue = SheetValue.Hidden,
                        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    )
                capturedSheetState = sheetState
                LitHubModalBottomSheet(
                    onDismissRequest = guard::requestExit,
                    sheetState = sheetState,
                    shouldInterceptDismiss = { hasUnsaved },
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .testTag("sheet_body"),
                    ) {
                        Text("Dirty sheet body")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(capturedSheetState.isVisible)

        composeRule.onNodeWithTag("sheet_body").performTouchInput {
            swipeDown(startY = top + 20f, endY = bottom - 10f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(0, dismissCount)
        assertTrue(capturedSheetState.isVisible)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing keeps the sheet visible
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        assertTrue(capturedSheetState.isVisible)
        composeRule.onNodeWithText("Dirty sheet body").assertIsDisplayed()

        // Dragging again and choosing Discard invokes onConfirmExit
        composeRule.onNodeWithTag("sheet_body").performTouchInput {
            swipeDown(startY = top + 20f, endY = bottom - 10f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun modalBottomSheet_dismissDisabledBlocksDragDismissal() {
        var dismissCount = 0
        lateinit var capturedSheetState: SheetState

        composeRule.setContent {
            LitHubTheme {
                val sheetState =
                    rememberBottomSheetState(
                        initialValue = SheetValue.Hidden,
                        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    )
                capturedSheetState = sheetState
                LitHubModalBottomSheet(
                    onDismissRequest = { dismissCount++ },
                    sheetState = sheetState,
                    dismissEnabled = false,
                    shouldInterceptDismiss = { true },
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .testTag("sheet_body"),
                    ) {
                        Text("Locked sheet body")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(capturedSheetState.isVisible)

        composeRule.onNodeWithTag("sheet_body").performTouchInput {
            swipeDown(startY = top + 20f, endY = bottom - 10f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(0, dismissCount)
        assertTrue(capturedSheetState.isVisible)
    }
}
