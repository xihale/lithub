package com.lithub.android.feature.repo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.RepoMilestone
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoIssueComposerDeepLinkTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val bugYamlTemplate =
        IssueTemplate.YamlForm(
            id = "bug-yaml",
            fileName = "bug_report.yml",
            path = ".github/ISSUE_TEMPLATE/bug_report.yml",
            name = "Bug Report",
            title = "[Bug]: ",
            labels = listOf("template-bug"),
            assignees = listOf("maintainer"),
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

    private val bugMarkdownTemplate =
        IssueTemplate.Markdown(
            id = "bug-md",
            fileName = "bug.md",
            path = ".github/ISSUE_TEMPLATE/bug.md",
            name = "Markdown Bug",
            title = "[Default]: ",
            body = "Default body",
            labels = listOf("bug"),
            assignees = listOf("maintainer"),
        )

    @Test
    fun yamlTemplateDeepLink_autoOpensFormPreselectsTriageAndTreatsPrefillAsClean() {
        var cancelCount = 0
        var submittedTitle = ""
        var submittedLabels = emptyList<String>()
        var submittedAssignees = emptyList<String>()
        var submittedMilestone: Int? = null
        var sheetState by mutableStateOf(
            RepoIssuesSheetState(
                composerInitialTemplate = "bug_report.yml",
                composerInitialLabels = persistentListOf("bug"),
                composerInitialAssignees = persistentListOf("alice", "bob"),
                composerInitialMilestone = "v2.0",
                hasLoadedTemplates = false,
                isLoadingTemplates = true,
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = sheetState,
                    canTriageIssues = true,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = { cancelCount++ },
                    onSubmit = { title, _, labels, assignees, milestone ->
                        submittedTitle = title
                        submittedLabels = labels
                        submittedAssignees = assignees
                        submittedMilestone = milestone
                    },
                )
            }
        }

        composeRule.runOnIdle {
            sheetState =
                sheetState.copy(
                    issueTemplates = persistentListOf(bugYamlTemplate),
                    hasLoadedTemplates = true,
                    isLoadingTemplates = false,
                    availableMilestones = persistentListOf(RepoMilestone(number = 7, title = "v2.0")),
                )
        }
        composeRule.waitForIdle()

        // YAML form header and Details field are displayed
        composeRule.onNodeWithText("Bug Report").assertIsDisplayed()
        composeRule.onNodeWithText("Details").assertIsDisplayed()

        // Closing without user edits does NOT trigger discard-draft warning
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancelCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

        // Submitting forwards merged labels, merged assignees, and resolved milestone
        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()
        assertEquals("[Bug]:", submittedTitle)
        assertEquals(setOf("template-bug", "bug"), submittedLabels.toSet())
        assertEquals(setOf("maintainer", "alice", "bob"), submittedAssignees.toSet())
        assertEquals(7, submittedMilestone)
    }

    @Test
    fun markdownTemplateDeepLink_urlTitleAndBodyOverrideTemplateDefaults() {
        var submittedTitle = ""
        var submittedBody = ""
        var submittedLabels = emptyList<String>()
        var submittedAssignees = emptyList<String>()
        var submittedMilestone: Int? = null

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            composerInitialTemplate = "bug.md",
                            composerInitialTitle = "Crash",
                            composerInitialBody = "Trace",
                            composerInitialLabels = persistentListOf("p1"),
                            composerInitialAssignees = persistentListOf("alice"),
                            composerInitialMilestone = "v2.0",
                            issueTemplates = persistentListOf(bugMarkdownTemplate),
                            hasLoadedTemplates = true,
                            availableMilestones = persistentListOf(RepoMilestone(number = 2, title = "v2.0")),
                        ),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { title, body, labels, assignees, milestone ->
                        submittedTitle = title
                        submittedBody = body
                        submittedLabels = labels
                        submittedAssignees = assignees
                        submittedMilestone = milestone
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()

        assertEquals("Crash", submittedTitle)
        assertEquals("Trace", submittedBody)
        assertEquals(emptyList<String>(), submittedLabels)
        assertEquals(emptyList<String>(), submittedAssignees)
        assertNull(submittedMilestone)
    }

    @Test
    fun unknownTemplateDeepLink_fallsBackToChooserWhenTemplatesExist() {
        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            composerInitialTemplate = "missing.yml",
                            composerInitialLabels = persistentListOf("bug"),
                            issueTemplates = persistentListOf(bugYamlTemplate),
                            hasLoadedTemplates = true,
                        ),
                    canTriageIssues = true,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Bug Report").assertIsDisplayed()
        composeRule.onNodeWithText("Create").assertDoesNotExist()
    }

    @Test
    fun unknownTemplateDeepLink_staysInMarkdownWithPrefilledLabelsWhenNoChooserOptionsExist() {
        var submittedLabels = emptyList<String>()

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state =
                        RepoIssuesSheetState(
                            composerInitialTemplate = "missing.yml",
                            composerInitialLabels = persistentListOf("bug"),
                            issueTemplates = persistentListOf(),
                            hasLoadedTemplates = true,
                        ),
                    canTriageIssues = true,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { _, _, labels, _, _ -> submittedLabels = labels },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Fallback issue")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("bug"), submittedLabels)
    }

    @Test
    fun userEditsBeforeAsyncTemplateLoad_areNotOverwritten() {
        var submittedTitle = ""
        var sheetState by mutableStateOf(
            RepoIssuesSheetState(
                composerInitialTemplate = "bug_report.yml",
                hasLoadedTemplates = false,
                isLoadingTemplates = true,
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = sheetState,
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = {},
                    onCancel = {},
                    onSubmit = { title, _, _, _, _ -> submittedTitle = title },
                )
            }
        }
        composeRule.waitForIdle()

        // User starts typing before template fetch completes
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Manual title")
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            sheetState =
                sheetState.copy(
                    issueTemplates = persistentListOf(bugYamlTemplate),
                    hasLoadedTemplates = true,
                    isLoadingTemplates = false,
                )
        }
        composeRule.waitForIdle()

        // Should stay in Markdown editor with user's manual title
        composeRule.onNodeWithText("Details").assertDoesNotExist()
        composeRule.onNodeWithText("Create").performClick()
        composeRule.waitForIdle()
        assertEquals("Manual title", submittedTitle)
    }
}
