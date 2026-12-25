package com.lithub.android.feature.repo

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoComposerSaveableAndGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun newIssueComposer_preservesTextAndCursorSelectionAcrossRestore_andGuardsDirtyExit() {
        val restorationTester = StateRestorationTester(composeRule)
        var cancelCount = 0
        var submittedTitle = ""
        var submittedBody = ""

        restorationTester.setContent {
            LitHubTheme {
                NewIssueComposerContent(
                    repoFullName = "xihale/lithub",
                    isSubmitting = false,
                    onCancel = { cancelCount++ },
                    onSubmit = { title, body ->
                        submittedTitle = title
                        submittedBody = body
                    },
                )
            }
        }

        // Clean composer closes immediately
        composeRule.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Type title and body, move cursor to index 5 ("Hello| world")
        val textFields = composeRule.onAllNodes(hasSetTextAction())
        textFields[0].performTextInput("Bug report")
        textFields[1].performTextInput("Hello world")
        textFields[1].performTextInputSelection(TextRange(5))

        // Simulate configuration change
        restorationTester.emulateSavedInstanceStateRestore()

        // Text survived restoration
        composeRule.onNodeWithText("Bug report").assertIsDisplayed()
        composeRule.onNodeWithText("Hello world").assertIsDisplayed()

        // Inserting markdown shortcut uses the restored cursor selection (index 5)
        composeRule.onNodeWithText("B").performClick()
        composeRule.onNodeWithText("Create").performClick()
        assertEquals("Bug report", submittedTitle)
        assertEquals("Hello**** world", submittedBody)

        // Dirty close shows dialog; Keep editing preserves text; Discard invokes onCancel
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Bug report").assertIsDisplayed()
        assertEquals(1, cancelCount)

        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(2, cancelCount)
    }

    @Test
    fun createPullRequestComposer_preservesDraftAcrossRestore_andGuardsDirtyBack() {
        val restorationTester = StateRestorationTester(composeRule)
        var cancelCount = 0
        var triggerBack: (() -> Unit)? = null

        restorationTester.setContent {
            LitHubTheme {
                val backOwner = LocalOnBackPressedDispatcherOwner.current
                triggerBack = { backOwner?.onBackPressedDispatcher?.onBackPressed() }
                CreatePullRequestSheetContent(
                    repoFullName = "xihale/lithub",
                    defaultBranch = "main",
                    activeBranch = "feat/composer",
                    branches = listOf(
                        RepoBranchItem(name = "main", sha = "aaa"),
                        RepoBranchItem(name = "feat/composer", sha = "bbb"),
                    ),
                    isLoadingBranches = false,
                    branchesError = null,
                    isSubmitting = false,
                    onRetryBranches = {},
                    onCancel = { cancelCount++ },
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        // Clean back dismisses immediately
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, cancelCount)

        // Type PR title and simulate rotation
        composeRule.onNodeWithText("Title").performTextInput("Standardize composer state")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Standardize composer state").assertIsDisplayed()

        // System back opens discard confirmation dialog
        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        assertEquals(1, cancelCount)

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(2, cancelCount)
    }

    @Test
    fun releaseComposer_preservesDraftAcrossRestore_andGuardsDirtyExit() {
        val restorationTester = StateRestorationTester(composeRule)
        var dismissCount = 0

        restorationTester.setContent {
            LitHubTheme {
                ReleaseComposerSheet(
                    editingRelease = ReleaseItem(
                        id = "rel-1",
                        tagName = "v1.0.0",
                        name = "Initial",
                        body = "Notes",
                    ),
                    isSaving = false,
                    isGeneratingNotes = false,
                    onGenerateNotes = { _, _ -> },
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = { dismissCount++ },
                )
            }
        }

        // Clean edit composer dismisses immediately
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, dismissCount)

        // Modify tag name -> survives restore and guards exit
        composeRule.onNodeWithText("v1.0.0").performTextReplacement("v1.0.0-rc1")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("v1.0.0-rc1").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(2, dismissCount)
    }

    @Test
    fun createDiscussionComposer_preservesDraftAcrossRestore_andGuardsDirtyExit() {
        val restorationTester = StateRestorationTester(composeRule)
        var dismissCount = 0

        restorationTester.setContent {
            LitHubTheme {
                CreateDiscussionComposerContent(
                    repoFullName = "xihale/lithub",
                    categories = listOf(
                        DiscussionCategory(id = "cat-1", name = "General"),
                        DiscussionCategory(id = "cat-2", name = "Q&A"),
                    ),
                    initialCategoryId = "cat-1",
                    isSubmitting = false,
                    errorMessage = null,
                    isScopeError = false,
                    onDismiss = { dismissCount++ },
                    onCreate = { _, _, _ -> },
                )
            }
        }

        // Clean close dismisses immediately
        composeRule.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, dismissCount)

        // Dirty title survives restore and triggers guard
        composeRule.onNodeWithText("Title").performTextInput("Architecture RFC")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Architecture RFC").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(2, dismissCount)
    }

    @Test
    fun discussionDetailBody_preservesCommentDraftAcrossRestore_andGuardsBack() {
        val restorationTester = StateRestorationTester(composeRule)
        var closeCount = 0
        var triggerBack: (() -> Unit)? = null

        val uiState = RepoDiscussionsUiState(
            owner = "xihale",
            repo = "lithub",
            activeDiscussionNumber = 42,
            activeDetail = DiscussionDetail(
                summary = DiscussionSummary(
                    id = "disc-42",
                    number = 42,
                    title = "RFC: Composer state",
                    authorLogin = "alice",
                    categoryName = "General",
                ),
                body = "Let's discuss composer state.",
                comments = persistentListOf(),
            ),
        )

        restorationTester.setContent {
            LitHubTheme {
                val backOwner = LocalOnBackPressedDispatcherOwner.current
                triggerBack = { backOwner?.onBackPressedDispatcher?.onBackPressed() }
                DiscussionDetailBody(
                    owner = "xihale",
                    repo = "lithub",
                    uiState = uiState,
                    onRetry = {},
                    onReplyTo = {},
                    onToggleMarkAsAnswer = {},
                    onSubmitComment = { _, _ -> },
                    onLinkClick = {},
                    onRequestClose = { closeCount++ },
                )
            }
        }

        // Clean back does not show dialog
        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Type comment -> survives rotation -> Back shows discard dialog
        composeRule.onNode(hasSetTextAction()).performTextInput("Looks solid!")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Looks solid!").assertIsDisplayed()

        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Looks solid!").assertIsDisplayed()
        assertEquals(0, closeCount)

        composeRule.runOnIdle { triggerBack?.invoke() }
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(1, closeCount)
    }
}
