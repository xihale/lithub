package com.lithub.android.feature.user

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GistEditorDialogGuardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gistEditorDialog_cleanCancelDismissesImmediately() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                GistEditorDialog(
                    existingGist = null,
                    isSubmitting = false,
                    errorMessage = null,
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun gistEditorDialog_dirtyCancelShowsDialog_keepEditingAndConfirmDiscard() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                GistEditorDialog(
                    existingGist = null,
                    isSubmitting = false,
                    errorMessage = null,
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Filename").performTextInput("draft.kt")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("draft.kt").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun gistEditorDialog_submittingDisablesCancel() {
        var isSubmitting by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                GistEditorDialog(
                    existingGist = null,
                    isSubmitting = isSubmitting,
                    errorMessage = null,
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun gistEditorDialog_preservesFieldsAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            LitHubTheme {
                GistEditorDialog(
                    existingGist = null,
                    isSubmitting = false,
                    errorMessage = null,
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Description (optional)").performTextInput("My snippet")
        composeRule.onNodeWithText("Filename").performTextInput("hello.kt")
        composeRule.onNodeWithText("Content").performTextInput("fun main() {}")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("My snippet").assertIsDisplayed()
        composeRule.onNodeWithText("hello.kt").assertIsDisplayed()
        composeRule.onNodeWithText("fun main() {}").assertIsDisplayed()
    }
}
