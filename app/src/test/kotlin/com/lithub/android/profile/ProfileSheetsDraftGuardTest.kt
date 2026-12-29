package com.lithub.android.profile

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ProfileSheetsDraftGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun editProfileSheet_cleanDragDismissesImmediatelyWithoutPrompt() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                EditProfileSheet(
                    initialDraft = EditProfileDraft(name = "Octocat", bio = "Maintainer"),
                    isSaving = false,
                    errorMessage = null,
                    onSave = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit profile").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun editProfileSheet_dirtyDragPromptsAndSupportsKeepEditingAndDiscard_andLocksWhileSaving() {
        var dismissCount = 0
        var isSaving by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                EditProfileSheet(
                    initialDraft = EditProfileDraft(name = "Octocat"),
                    isSaving = isSaving,
                    errorMessage = null,
                    onSave = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput(" Jr")
        composeRule.waitForIdle()

        // Dirty drag opens discard prompt without dismissing
        composeRule.onNodeWithText("Edit profile").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing preserves typed edits
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()

        // Submitting locks dismissal
        composeRule.runOnIdle { isSaving = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit profile").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Once not saving, drag + Discard invokes onDismiss
        composeRule.runOnIdle { isSaving = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit profile").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun userStatusSheet_cleanDragDismissesImmediatelyWithoutPrompt() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = "💻", message = "Coding", indicatesLimitedAvailability = false),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, _, _, _ -> },
                    onClear = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit status").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun userStatusSheet_dirtyDragPromptsAndSupportsKeepEditingAndDiscard_andLocksWhileSaving() {
        var dismissCount = 0
        var isSaving by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = null,
                    isSaving = isSaving,
                    errorMessage = null,
                    onSave = { _, _, _, _ -> },
                    onClear = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("🚀").performClick()
        composeRule.waitForIdle()

        // Dirty drag prompts
        composeRule.onNodeWithText("Set status").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing keeps sheet visible
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Set status").assertIsDisplayed()

        // Saving locks drag dismissal
        composeRule.runOnIdle { isSaving = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set status").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Discard invokes onDismiss
        composeRule.runOnIdle { isSaving = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Set status").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }
}
