package com.lithub.android.feature.repo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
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
class RepoSettingsTextEditDialogGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repoSettingsTextEditDialog_cleanCancelDismissesImmediately() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                RepoSettingsTextEditDialog(
                    title = "Edit description",
                    initialValue = "Initial description",
                    placeholder = "Repository description",
                    singleLine = false,
                    onDismiss = { dismissCount++ },
                    onSave = {},
                )
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun repoSettingsTextEditDialog_dirtyCancelShowsPrompt_keepEditingAndConfirmDiscard() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                RepoSettingsTextEditDialog(
                    title = "Edit description",
                    initialValue = "Initial",
                    placeholder = "Repository description",
                    singleLine = false,
                    onDismiss = { dismissCount++ },
                    onSave = {},
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput(" updated")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun repoSettingsTextEditDialog_preservesEditedTextAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var savedValue: String? = null

        restorationTester.setContent {
            LitHubTheme {
                RepoSettingsTextEditDialog(
                    title = "Edit description",
                    initialValue = "Initial",
                    placeholder = "Repository description",
                    singleLine = false,
                    onDismiss = {},
                    onSave = { savedValue = it },
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput(" draft")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals("Initial draft", savedValue)
    }
}
