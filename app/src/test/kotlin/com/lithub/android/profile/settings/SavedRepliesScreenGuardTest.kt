package com.lithub.android.profile.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
class SavedRepliesScreenGuardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun savedRepliesContent_cleanTopBarAndSystemBackInvokeOnBackImmediately() {
        var backCount = 0

        composeRule.setContent {
            LitHubTheme {
                SavedRepliesContent(
                    savedReplies = emptyList(),
                    snackbarHostState = remember { SnackbarHostState() },
                    onSaveReply = { _, _ -> },
                    onDeleteReply = {},
                    onBack = { backCount++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        assertEquals(1, backCount)

        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(2, backCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun savedRepliesContent_dirtyDraftPromptsOnTopBarAndSystemBack() {
        var backCount = 0

        composeRule.setContent {
            LitHubTheme {
                SavedRepliesContent(
                    savedReplies = emptyList(),
                    snackbarHostState = remember { SnackbarHostState() },
                    onSaveReply = { _, _ -> },
                    onDeleteReply = {},
                    onBack = { backCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Reply title").performTextInput("LGTM")
        composeRule.waitForIdle()

        // Top-bar back prompts
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        assertEquals(0, backCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing preserves draft
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, backCount)
        composeRule.onNodeWithText("LGTM").assertIsDisplayed()

        // System back also prompts, and Discard invokes onBack
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, backCount)
    }
}
