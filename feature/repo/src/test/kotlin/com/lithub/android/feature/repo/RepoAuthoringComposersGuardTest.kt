package com.lithub.android.feature.repo

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.PullRequestTemplate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoAuthoringComposersGuardTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun newIssueComposer_guardsDirtyExitAndBlocksBackWhileSubmitting() {
        var cancelCount = 0
        var parentBackCount = 0
        var isCreating by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true) { parentBackCount++ }
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = RepoIssuesSheetState(isCreatingIssue = isCreating),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = { cancelCount++ },
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        // Clean Close exits immediately
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)

        // Dirty draft triggers discard dialog on Close
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Bug title")
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()

        // Submitting disables Close and blocks system Back fall-through
        composeRule.runOnIdle { isCreating = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        assertEquals(0, parentBackCount)
    }

    @Test
    fun createPullRequestComposer_treatsAutoPrefilledTemplateAsCleanAndGuardsEdits() {
        var dismissCount = 0
        val template =
            PullRequestTemplate(
                name = "Default",
                path = ".github/pull_request_template.md",
                body = "## Summary\n- ",
            )

        composeRule.setContent {
            LitHubTheme {
                RepoPullRequestsScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    defaultBranch = "main",
                    activeBranch = "feat/guard",
                    state =
                        RepoPullRequestsSheetState(
                            isComposerOpen = true,
                            initialBaseBranch = "main",
                            initialHeadBranch = "feat/guard",
                            prTemplates = persistentListOf(template),
                        ),
                    onSelectFilter = {},
                    onRetry = {},
                    onRefresh = {},
                    onOpenPr = { _, _ -> },
                    onOpenComposer = {},
                    onDismissComposer = { dismissCount++ },
                    onRetryBranches = {},
                    onCreatePullRequest = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        // Auto-prefilled template without edits exits immediately via Close
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)

        // Typing a title makes it dirty and triggers discard dialog
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Add guard")
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(2, dismissCount)
    }

    @Test
    fun releaseComposer_preservesDraftAcrossRestore_rendersMarkdownComposer_andGuardsExit() {
        val restorationTester = StateRestorationTester(composeRule)
        var dismissCount = 0
        var savedTag: String? = null
        var savedNotes: String? = null

        restorationTester.setContent {
            LitHubTheme {
                ReleaseComposerSheet(
                    repoFullName = "xihale/lithub",
                    editingRelease = null,
                    isSaving = false,
                    isGeneratingNotes = false,
                    onGenerateNotes = { _, onGenerated -> onGenerated("## Changes\n- Added guard") },
                    onSave = { tag, _, body, _, _ ->
                        savedTag = tag
                        savedNotes = body
                    },
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Bold").assertExists()
        composeRule.onNodeWithContentDescription("Insert saved reply").assertExists()

        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("v2.0.0")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Auto-generate notes").performClick()
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("v2.0.0").assertIsDisplayed()
        composeRule.onNodeWithText("## Changes\n- Added guard").assertIsDisplayed()

        // Dirty Close opens discard dialog
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Publish release").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("v2.0.0", savedTag)
        assertEquals("## Changes\n- Added guard", savedNotes)
        assertEquals(0, dismissCount)
    }

    @Test
    fun repoCodeEditSheet_usesCloseChromeAndGuardsDirtyAndSubmittingExit() {
        var confirmDiscardCount = 0
        var parentBackCount = 0
        var sheetState by mutableStateOf(
            FileEditSheetState(
                isOpen = true,
                mode = FileEditMode.EDIT,
            ),
        )
        setRepoCodeEditSheetContent(
            stateProvider = { sheetState },
            onParentBack = { parentBackCount++ },
            onConfirmDiscard = { confirmDiscardCount++ },
        )

        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle { sheetState = sheetState.copy(isSubmitting = true) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").assertIsNotEnabled()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(0, confirmDiscardCount)
        assertEquals(0, parentBackCount)

        composeRule.runOnIdle { sheetState = sheetState.copy(isSubmitting = false) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirmDiscardCount)
    }

    @Test
    fun createDiscussionComposer_preservesDraftAcrossRestore() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            LitHubTheme {
                CreateDiscussionComposerContent(
                    repoFullName = "xihale/lithub",
                    categories =
                        listOf(
                            DiscussionCategory(id = "cat-1", name = "General"),
                            DiscussionCategory(id = "cat-2", name = "Ideas"),
                        ),
                    initialCategoryId = "cat-1",
                    isSubmitting = false,
                    errorMessage = null,
                    isScopeError = false,
                    onDismiss = {},
                    onCreate = { _, _, _ -> },
                )
            }
        }

        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Saved discussion title")
        fields[1].performTextInput("Saved discussion body")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Saved discussion title").assertIsDisplayed()
        composeRule.onNodeWithText("Saved discussion body").assertIsDisplayed()
    }

    @Test
    fun discussionCommentComposer_preservesDraftAcrossRestore() {
        val restorationTester = StateRestorationTester(composeRule)
        var hasCommentDraft = false

        restorationTester.setContent {
            LitHubTheme {
                val focusRequester = remember { FocusRequester() }
                DiscussionCommentComposer(
                    discussionNumber = 42,
                    replyingTo = null,
                    onCancelReply = {},
                    isSubmitting = false,
                    focusRequester = focusRequester,
                    onSubmitComment = { _, clear -> clear() },
                    onHasUnsavedDraftChange = { hasCommentDraft = it },
                )
            }
        }

        assertFalse(hasCommentDraft)
        composeRule.onNode(hasSetTextAction()).performTextInput("Comment draft")
        composeRule.waitForIdle()
        assertTrue(hasCommentDraft)

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Comment draft").assertIsDisplayed()
        assertTrue(hasCommentDraft)
    }

    private fun setRepoCodeEditSheetContent(
        stateProvider: () -> FileEditSheetState,
        onParentBack: () -> Unit,
        onConfirmDiscard: () -> Unit,
    ) {
        val pathFlow = MutableStateFlow("README.md")
        val contentFlow = MutableStateFlow("new")
        val commitMessageFlow = MutableStateFlow("")
        val newBranchNameFlow = MutableStateFlow("")
        val prTitleFlow = MutableStateFlow("")
        val prBodyFlow = MutableStateFlow("")
        val hasUnsavedChangesFlow = MutableStateFlow(true)

        composeRule.setContent {
            LitHubTheme {
                LitHubBackHandler(enabled = true, onBack = onParentBack)
                RepoCodeEditSheet(
                    baseBranch = "main",
                    state = stateProvider(),
                    pathFlow = pathFlow,
                    contentFlow = contentFlow,
                    commitMessageFlow = commitMessageFlow,
                    newBranchNameFlow = newBranchNameFlow,
                    prTitleFlow = prTitleFlow,
                    prBodyFlow = prBodyFlow,
                    hasUnsavedChangesFlow = hasUnsavedChangesFlow,
                    onPathChange = {},
                    onContentChange = {},
                    onCommitMessageChange = {},
                    onCommitTargetChange = {},
                    onNewBranchNameChange = {},
                    onPrTitleChange = {},
                    onPrBodyChange = {},
                    onSubmit = {},
                    onDismiss = {},
                    onKeepEditing = {},
                    onConfirmDiscard = onConfirmDiscard,
                )
            }
        }
    }
}
