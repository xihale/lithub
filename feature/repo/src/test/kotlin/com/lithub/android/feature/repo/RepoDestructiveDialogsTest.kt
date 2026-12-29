package com.lithub.android.feature.repo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.UserStarList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoDestructiveDialogsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun branchTagSwitcherSheet_deleteDialogLocksWhileDeletingAndDismissesOnCompletion() {
        val deleted = mutableListOf<String>()
        var sheetState by mutableStateOf(
            RepoBranchSheetState(
                branches =
                    persistentListOf(
                        RepoBranchItem(name = "main", sha = "abc1234", isProtected = true),
                        RepoBranchItem(name = "feat/cleanup", sha = "def5678", isProtected = false),
                    ),
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sheetState,
                    activeBranch = "main",
                    defaultBranch = "main",
                    canManageBranches = true,
                    onSelectTab = {},
                    onSelectRef = {},
                    onDeleteBranch = { branch ->
                        deleted += branch
                        sheetState = sheetState.copy(deletingBranchName = branch)
                    },
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Delete branch feat/cleanup").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete branch?").assertIsDisplayed()

        // Confirm starts deletion and keeps dialog open in loading state
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("feat/cleanup"), deleted)
        composeRule.onNodeWithText("Delete branch?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()

        // Clearing deletingBranchName dismisses the dialog
        composeRule.runOnIdle { sheetState = sheetState.copy(deletingBranchName = null) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete branch?").assertDoesNotExist()
    }

    @Test
    fun branchTagSwitcherSheet_deleteDialogCancelDoesNotInvokeDelete() {
        val deleted = mutableListOf<String>()
        val sheetState =
            RepoBranchSheetState(
                branches =
                    persistentListOf(
                        RepoBranchItem(name = "main", sha = "abc1234", isProtected = true),
                        RepoBranchItem(name = "feat/cancel-me", sha = "def5678", isProtected = false),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sheetState,
                    activeBranch = "main",
                    defaultBranch = "main",
                    canManageBranches = true,
                    onSelectTab = {},
                    onSelectRef = {},
                    onDeleteBranch = { deleted += it },
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Delete branch feat/cancel-me").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete branch?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Delete branch?").assertDoesNotExist()
        assertEquals(emptyList<String>(), deleted)
    }

    @Test
    fun newIssueComposer_templateOverwriteCancelsAndConfirms() {
        val template =
            IssueTemplate.Markdown(
                id = "bug_report",
                fileName = "bug_report.md",
                path = ".github/ISSUE_TEMPLATE/bug_report.md",
                name = "Bug Report",
                about = "Report a bug",
                title = "Bug: ",
                body = "## Steps to reproduce",
                labels = emptyList(),
                assignees = emptyList(),
            )

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = RepoIssuesSheetState(issueTemplates = persistentListOf(template)),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Custom draft title")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Templates").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace current draft?").assertIsDisplayed()

        // Cancel preserves the user's draft
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace current draft?").assertDoesNotExist()

        // Confirm replaces the draft with the template
        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace current draft?").assertDoesNotExist()
        composeRule.onNodeWithText("Bug: ").assertIsDisplayed()
    }

    @Test
    fun createPullRequestComposer_templateOverwriteCancelsAndConfirms() {
        val defaultTemplate =
            PullRequestTemplate(
                name = "Default",
                path = ".github/pull_request_template.md",
                body = "## Default body",
            )
        val releaseTemplate =
            PullRequestTemplate(
                name = "Release",
                path = ".github/PULL_REQUEST_TEMPLATE/release.md",
                body = "## Release checklist",
            )

        composeRule.setContent {
            LitHubTheme {
                RepoPullRequestsScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    defaultBranch = "main",
                    activeBranch = "feat/dialogs",
                    state =
                        RepoPullRequestsSheetState(
                            isComposerOpen = true,
                            initialBaseBranch = "main",
                            initialHeadBranch = "feat/dialogs",
                            prTemplates = persistentListOf(defaultTemplate, releaseTemplate),
                        ),
                    onSelectFilter = {},
                    onRetry = {},
                    onRefresh = {},
                    onOpenPr = { _, _ -> },
                    onOpenComposer = {},
                    onDismissComposer = {},
                    onRetryBranches = {},
                    onCreatePullRequest = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        // Edit the body so switching templates requires confirmation
        composeRule.onAllNodes(hasSetTextAction())[1].performTextInput(" extra notes")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Release").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace pull request description?").assertIsDisplayed()

        // Cancel keeps the edited body
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace pull request description?").assertDoesNotExist()

        // Confirm replaces the body with the selected template
        composeRule.onNodeWithText("Release").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Replace pull request description?").assertDoesNotExist()
        composeRule.onNodeWithText("## Release checklist").assertIsDisplayed()
    }

    @Test
    fun starListsSheet_deleteDialogLocksWhileDeletingAndDismissesOnCompletion() {
        val deletedIds = mutableListOf<String>()
        var sheetState by mutableStateOf(
            RepoStarListsSheetState(
                isOpen = true,
                lists =
                    persistentListOf(
                        UserStarList(
                            id = "SL_1",
                            name = "Android Favorites",
                        ),
                    ),
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                StarListsSheet(
                    repoFullName = "xihale/lithub",
                    state = sheetState,
                    onToggleList = {},
                    onCreateList = { _, _, _ -> },
                    onDeleteList = { listId ->
                        deletedIds += listId
                        sheetState = sheetState.copy(deletingListId = listId)
                    },
                    onSave = {},
                    onUnstar = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Delete list Android Favorites").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete star list?").assertIsDisplayed()

        // Confirm starts deletion and keeps dialog open in loading state
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("SL_1"), deletedIds)
        composeRule.onNodeWithText("Delete star list?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()

        // Clearing deletingListId dismisses the dialog
        composeRule.runOnIdle { sheetState = sheetState.copy(deletingListId = null) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete star list?").assertDoesNotExist()
    }
}
