package com.lithub.android.feature.today

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.RepoSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayComposerDraftGuardTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newIssueSheet_cleanExitDirtyGuardAndSubmittingLock() {
        var cancelCount = 0
        var parentBackCount = 0
        var title by mutableStateOf("")
        var body by mutableStateOf("")
        var isSubmitting by mutableStateOf(false)
        val repo = sampleRepo()

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true) { parentBackCount++ }
                NewIssueSheetContent(
                    repos = listOf(repo),
                    selectedRepoFullName = repo.fullName,
                    title = title,
                    body = body,
                    isSubmitting = isSubmitting,
                    submitError = null,
                    onSelectRepo = {},
                    onTitleChange = { title = it },
                    onBodyChange = { body = it },
                    onCancel = { cancelCount++ },
                    onSubmit = {},
                )
            }
        }

        // Clean Close and Cancel exit immediately without prompt
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(2, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Dirty draft prompts on Close and Cancel
        composeRule.runOnIdle { title = "Fix draft guard" }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(2, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing keeps composer open
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Submitting disables Close/Cancel and locks system Back
        composeRule.runOnIdle { isSubmitting = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(2, cancelCount)
        assertEquals(0, parentBackCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // After submitting stops, Close + Discard exits
        composeRule.runOnIdle { isSubmitting = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(3, cancelCount)
    }

    @Test
    fun createRepoSheet_cleanExitDirtyGuardAndSubmittingLock() {
        var cancelCount = 0
        var parentBackCount = 0
        var name by mutableStateOf("")
        var description by mutableStateOf("")
        var isPrivate by mutableStateOf(false)
        var autoInit by mutableStateOf(true)
        var isCreating by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true) { parentBackCount++ }
                CreateRepoSheetContent(
                    name = name,
                    description = description,
                    isPrivate = isPrivate,
                    autoInit = autoInit,
                    isCreating = isCreating,
                    submitError = null,
                    onNameChange = { name = it },
                    onDescriptionChange = { description = it },
                    onPrivateChange = { isPrivate = it },
                    onAutoInitChange = { autoInit = it },
                    onCancel = { cancelCount++ },
                    onSubmit = {},
                )
            }
        }

        // Clean exit
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Dirty draft (toggle private) prompts on Cancel
        composeRule.runOnIdle { isPrivate = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Submitting locks Close, Cancel, and Back
        composeRule.runOnIdle { isCreating = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        assertEquals(0, parentBackCount)

        // Confirmed discard exits
        composeRule.runOnIdle { isCreating = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(2, cancelCount)
    }

    private fun sampleRepo(): RepoSummary =
        RepoSummary(
            id = "1",
            owner = "xihale",
            name = "lithub",
            description = "LitHub Android client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFF,
            starsCount = 42,
            forksCount = 5,
            openIssuesCount = 2,
            openPrsCount = 1,
            defaultBranch = "main",
            readmePreview = "# LitHub",
        )
}
