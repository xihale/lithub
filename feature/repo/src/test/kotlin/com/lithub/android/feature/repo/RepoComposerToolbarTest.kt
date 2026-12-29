package com.lithub.android.feature.repo

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueTemplate
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoComposerToolbarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val expectedShortcuts =
        listOf(
            "Heading",
            "Bold",
            "Italic",
            "Strikethrough",
            "Inline code",
            "Code block",
            "Quote",
            "Bullet list",
            "Task list",
            "Insert link",
        )

    private fun assertSharedToolbarShortcutsPresent() {
        expectedShortcuts.forEach { contentDescription ->
            composeRule
                .onNodeWithContentDescription(contentDescription)
                .assertExists()
        }
        composeRule
            .onNodeWithContentDescription("Insert saved reply")
            .assertExists()
    }

    @Test
    fun newIssueComposer_rendersTenShortcutsAndWrapsSelectedText() {
        var submittedBody: String? = null
        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = RepoIssuesSheetState(),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, body, _, _, _ -> submittedBody = body },
                )
            }
        }

        assertSharedToolbarShortcutsPresent()
        composeRule
            .onNodeWithContentDescription("Bold")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        val textFields = composeRule.onAllNodes(hasSetTextAction())
        textFields[0].performTextInput("Fix crash")
        textFields[1].performTextInput("hello world")
        composeRule.waitForIdle()
        textFields[1].performTextInputSelection(TextRange(6, 11))
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Bold").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Bold").assertDoesNotExist()

        composeRule.onNodeWithText("Write").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Bold").assertExists()

        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()
        assertEquals("hello **world**", submittedBody)
    }

    @Test
    fun newIssueComposer_hidesToolbarInYamlFormMode() {
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = "bug-report",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Report",
                elements =
                    listOf(
                        IssueFormElement.Textarea(
                            fieldKey = "details",
                            id = "details",
                            label = "Details",
                            required = false,
                        ),
                    ),
            )
        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            issueTemplates = persistentListOf(yamlTemplate),
                            hasLoadedTemplates = true,
                        ),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Bold").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Heading").assertDoesNotExist()
    }

    @Test
    fun createPullRequestComposer_rendersTenShortcutsWrapsSelectionAndHidesInPreview() {
        var submittedBody: String? = null
        composeRule.setContent {
            LitHubTheme {
                RepoPullRequestsScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    defaultBranch = "main",
                    activeBranch = "feat/toolbar",
                    state =
                        RepoPullRequestsSheetState(
                            isComposerOpen = true,
                            initialBaseBranch = "main",
                            initialHeadBranch = "feat/toolbar",
                        ),
                    onSelectFilter = {},
                    onRetry = {},
                    onRefresh = {},
                    onOpenPr = { _, _ -> },
                    onOpenComposer = {},
                    onDismissComposer = {},
                    onRetryBranches = {},
                    onCreatePullRequest = { _, body, _, _, _ -> submittedBody = body },
                    onDismiss = {},
                )
            }
        }

        assertSharedToolbarShortcutsPresent()

        val textFields = composeRule.onAllNodes(hasSetTextAction())
        textFields[0].performTextInput("Adopt shared toolbar")
        textFields[1].performTextInput("hello world")
        composeRule.waitForIdle()
        textFields[1].performTextInputSelection(TextRange(6, 11))
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Bold").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Bold").assertDoesNotExist()

        composeRule.onNodeWithText("Write").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Bold").assertExists()

        composeRule.onNodeWithText("Create Pull Request").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("hello **world**", submittedBody)
    }

    @Test
    fun yamlFormValidation_switchesFromPreviewToWriteAndShowsErrorBanner() {
        var submitCount = 0
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = "bug-report",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Report",
                title = "[Bug]: Crash on startup",
                elements =
                    listOf(
                        IssueFormElement.Textarea(
                            fieldKey = "details",
                            id = "details",
                            label = "Details",
                            required = true,
                        ),
                    ),
            )
        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            issueTemplates = persistentListOf(yamlTemplate),
                            hasLoadedTemplates = true,
                        ),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> submitCount += 1 },
                )
            }
        }

        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.waitForIdle()

        // Switch to Preview tab where validation banner is not rendered
        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Please complete all required fields marked with *.").assertDoesNotExist()

        // Tapping Create with missing required field switches back to Write tab and shows error banner
        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()

        assertEquals(0, submitCount)
        composeRule.onNodeWithText("Please complete all required fields marked with *.").assertExists()
        composeRule.onNodeWithText("Details", substring = true).assertExists()
    }

    @Test
    fun templateLoadError_showsTemplatesButtonAndRetryInChooserWithBlankOption() {
        var retryClicks = 0
        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            hasLoadedTemplates = false,
                            templateLoadError = GitHubError.ServerUnavailable,
                        ),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onRetryTemplates = { retryClicks += 1 },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        // Top-bar Templates button is shown when templateLoadError is non-null
        composeRule.onNodeWithText("Templates").assertExists().performClick()
        composeRule.waitForIdle()

        // Chooser shows error retry action and keeps blank issue option available
        composeRule.onNodeWithText("Retry").assertExists().performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)

        composeRule.onNodeWithText("Open a blank issue").assertExists().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create").assertExists()
    }
}
