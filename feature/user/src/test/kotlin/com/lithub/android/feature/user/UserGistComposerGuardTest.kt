package com.lithub.android.feature.user

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserGistComposerGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun gistEditorDialog_preservesDraftAcrossRestore_andGuardsDirtyDismiss() {
        val restorationTester = StateRestorationTester(composeRule)
        var dismissCount = 0

        restorationTester.setContent {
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

        // Clean Cancel dismisses immediately
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Type filename and content -> survives restoration
        composeRule.onNodeWithText("Filename").performTextInput("Main.kt")
        composeRule.onNodeWithText("Content").performTextInput("fun main() = Unit")
        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Main.kt").assertIsDisplayed()
        composeRule.onNodeWithText("fun main() = Unit").assertIsDisplayed()

        // Dirty Cancel opens discard dialog; Keep editing preserves draft; Discard dismisses
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Main.kt").assertIsDisplayed()
        assertEquals(1, dismissCount)

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(2, dismissCount)
    }

    @Test
    fun gistDetailScreen_retainsDraftOnFailedSubmit_andClearsOnlyAfterSuccess() {
        val restorationTester = StateRestorationTester(composeRule)
        var succeedNextSubmit = false
        val submittedBodies = mutableListOf<String>()

        val gist =
            GistSummary(
                id = "gist-1",
                description = "Sample gist",
                isPublic = true,
                files =
                    listOf(
                        GistFileItem(
                            filename = "sample.kt",
                            language = "Kotlin",
                            size = 32L,
                            content = "val x = 1\nval y = 2",
                        ),
                    ),
            )

        restorationTester.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist = gist,
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onOpenUrl = {},
                    onBack = {},
                    onPostComment = { body, onSuccess ->
                        submittedBodies += body
                        if (succeedNextSubmit) {
                            onSuccess()
                        }
                    },
                )
            }
        }

        // Type a draft comment and verify it survives recreation
        composeRule.onNode(hasSetTextAction()).performTextInput("Retryable comment")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Retryable comment").assertIsDisplayed()

        // Failed submit retains draft
        composeRule.onNodeWithText("Send").performClick()
        assertEquals(listOf("Retryable comment"), submittedBodies)
        composeRule.onNodeWithText("Retryable comment").assertIsDisplayed()

        // Successful retry clears draft
        succeedNextSubmit = true
        composeRule.onNodeWithText("Send").performClick()
        assertEquals(listOf("Retryable comment", "Retryable comment"), submittedBodies)
        composeRule.onNodeWithText("Retryable comment").assertDoesNotExist()
    }
}
