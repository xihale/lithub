package com.lithub.android.feature.user

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.component.LitHubBackHandler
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
class GistDetailDraftGuardTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleGist(): GistSummary =
        GistSummary(
            id = "gist-guard-1",
            description = "Guarded gist",
            isPublic = true,
            files =
                listOf(
                    GistFileItem(
                        filename = "guard.kt",
                        language = "Kotlin",
                        size = 24L,
                        content = "fun main() = Unit",
                    ),
                ),
        )

    @Test
    fun gistDetailScreen_guardsTopBarAndSystemBackOnDirtyDraftAndPostingLock() {
        var backCount = 0
        var parentBackCount = 0
        var isPosting by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true) {
                    parentBackCount++
                }
                GistDetailScreen(
                    gist = sampleGist(),
                    isLoading = false,
                    errorMessage = null,
                    isPostingComment = isPosting,
                    onRetry = {},
                    onOpenUrl = {},
                    onBack = { backCount++ },
                )
            }
        }

        // Clean top-bar back exits immediately
        composeRule.onNodeWithContentDescription("Back").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, backCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Dirty draft shows dialog on system Back and keeps draft on Keep editing
        composeRule.onNode(hasSetTextAction()).performTextInput("Unsaved gist comment")
        composeRule.waitForIdle()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, backCount)
        assertEquals(0, parentBackCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unsaved gist comment").assertIsDisplayed()

        // Posting locks top-bar Back and blocks system Back fall-through
        composeRule.runOnIdle { isPosting = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").assertIsNotEnabled()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, backCount)
        assertEquals(0, parentBackCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Confirm discard exits once no longer posting
        composeRule.runOnIdle { isPosting = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(2, backCount)
    }
}
