package com.lithub.android.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubComposerScaffoldTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun composerScaffold_cleanDraftExitsImmediatelyWithoutDialog() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubComposerScaffold(
                    title = "New Issue",
                    subtitle = "octocat/hello",
                    hasUnsavedChanges = false,
                    isSubmitting = false,
                    onDismiss = { dismissCount++ },
                ) { padding ->
                    Text("Body", modifier = Modifier.padding(padding))
                }
            }
        }

        composeRule.onNodeWithContentDescription("Close").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun composerScaffold_dirtyDraftShowsDialog_keepEditingAndConfirmDiscard() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubComposerScaffold(
                    title = "New Pull Request",
                    subtitle = "octocat/hello",
                    hasUnsavedChanges = true,
                    isSubmitting = false,
                    onDismiss = { dismissCount++ },
                ) { padding ->
                    Text("Draft body", modifier = Modifier.padding(padding))
                }
            }
        }

        // First attempt opens confirmation dialog without dismissing
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing dismisses dialog and keeps draft intact
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Second attempt + Discard invokes onDismiss
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun composerScaffold_submittingDisablesCloseAndLocksExit() {
        var dismissCount = 0
        var parentBackCount = 0
        var isSubmitting by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true) {
                    parentBackCount++
                }
                LitHubComposerScaffold(
                    title = "New release",
                    hasUnsavedChanges = true,
                    isSubmitting = isSubmitting,
                    onDismiss = { dismissCount++ },
                ) { padding ->
                    Text("Release notes", modifier = Modifier.padding(padding))
                }
            }
        }

        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertEquals(0, dismissCount)
        assertEquals(0, parentBackCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun unsavedDraftGuard_handlesCleanDirtyAndSubmitLockViaRequestExitAndSystemBack() {
        var exitCount = 0
        var hasUnsaved by mutableStateOf(false)
        var isSubmitting by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                val guard =
                    rememberLitHubUnsavedDraftGuard(
                        hasUnsavedChanges = hasUnsaved,
                        isSubmitting = isSubmitting,
                        onConfirmExit = { exitCount++ },
                    )
                Column {
                    Button(onClick = guard::requestExit) {
                        Text("Leave")
                    }
                }
            }
        }

        // Clean exit
        composeRule.onNodeWithText("Leave").performClick()
        composeRule.waitForIdle()
        assertEquals(1, exitCount)

        // Dirty exit via system back shows dialog
        composeRule.runOnIdle { hasUnsaved = true }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(1, exitCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing keeps screen open
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Submitting locks exit
        composeRule.runOnIdle { isSubmitting = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Leave").performClick()
        composeRule.waitForIdle()
        assertEquals(1, exitCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Confirm discard once no longer submitting
        composeRule.runOnIdle { isSubmitting = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Leave").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(2, exitCount)
    }
}
