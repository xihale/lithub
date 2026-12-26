package com.lithub.android.feature.repo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.IssueContactLink
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.RepoBranchItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoMarkdownRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codeBrowserMarkdown_routesLinksAndMentionsInApp_andKeepsOverflowExternal() {
        val openedInApp = mutableListOf<String>()
        val openedExternal = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        val previewedImages = mutableListOf<MediaPreviewRequest>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = noopRepoProxy(), customScope = scope)

        try {
            composeRule.setContent {
                LitHubTheme {
                    CompositionLocalProvider(LocalImagePreviewer provides { previewedImages += it }) {
                        CodeBrowserScreen(
                            owner = "xihale",
                            repoName = "lithub",
                            branch = "main",
                            browserState = sampleMarkdownBrowserState(),
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = { openedExternal += it },
                            onOpenUrl = { openedInApp += it },
                            onUserClick = { clickedUsers += it },
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Contributing").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Issue 42").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("@octocat").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Screenshot").assertIsDisplayed().performClick()
            assertEquals(
                listOf(
                    "https://github.com/xihale/lithub/blob/main/docs/CONTRIBUTING.md",
                    "https://github.com/xihale/lithub/issues/42",
                ),
                openedInApp,
            )
            assertEquals(listOf("octocat"), clickedUsers)
            assertEquals(listOf("https://example.com/screen.png"), previewedImages.map { it.imageUrl })
            assertTrue(openedExternal.isEmpty())

            composeRule.onNodeWithContentDescription("More actions").performClick()
            composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()
            assertEquals(listOf("https://github.com/xihale/lithub/blob/main/docs/GUIDE.md"), openedExternal)
            assertEquals(2, openedInApp.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueComposerPreviewAndYamlForm_routeInApp_andKeepContactLinksExternal() {
        val openedInApp = mutableListOf<String>()
        val openedExternal = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                NewIssueComposerFlow(
                    repoFullName = "xihale/lithub",
                    state = sampleIssueTemplatesState(),
                    canTriageIssues = false,
                    onLoadTriageOptions = { _, _ -> },
                    onOpenExternalUrl = { openedExternal += it },
                    onOpenUrl = { openedInApp += it },
                    onUserClick = { clickedUsers += it },
                    onCancel = {},
                    onSubmit = { _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Community Forum").assertIsDisplayed().performClick()
        assertEquals(listOf("https://example.org/forum"), openedExternal)
        assertTrue(openedInApp.isEmpty())

        composeRule.onNodeWithText("YAML Form").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Docs").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@hubot").assertIsDisplayed().performClick()
        assertEquals(listOf("https://github.com/xihale/lithub/blob/main/README.md"), openedInApp)
        assertEquals(listOf("hubot"), clickedUsers)

        composeRule.onNodeWithText("Templates").performClick()
        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.onNodeWithText("Preview").performClick()
        composeRule.onNodeWithText("Issue 9").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@monalisa").assertIsDisplayed().performClick()
        assertEquals(
            listOf(
                "https://github.com/xihale/lithub/blob/main/README.md",
                "https://github.com/xihale/lithub/issues/9",
            ),
            openedInApp,
        )
        assertEquals(listOf("hubot", "monalisa"), clickedUsers)
        assertEquals(listOf("https://example.org/forum"), openedExternal)
    }

    @Test
    fun prComposerPreview_routesLinksAndMentionsInApp_andPreservesStateAcrossNavigation() {
        val openedInApp = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var showComposer by mutableStateOf(true)
        val prState = samplePrComposerState()

        composeRule.setContent {
            LitHubTheme {
                val saveableStateHolder = rememberSaveableStateHolder()
                if (showComposer) {
                    saveableStateHolder.SaveableStateProvider("repo_pr_composer") {
                        RepoPullRequestsScreen(
                            owner = "xihale",
                            repoName = "lithub",
                            defaultBranch = "main",
                            activeBranch = "feat/routing",
                            state = prState,
                            onSelectFilter = {},
                            onRetry = {},
                            onRefresh = {},
                            onOpenPr = { _, _ -> },
                            onOpenComposer = {},
                            onDismissComposer = {},
                            onRetryBranches = {},
                            onOpenUrl = { openedInApp += it },
                            onUserClick = { clickedUsers += it },
                            onCreatePullRequest = { _, _, _, _, _ -> },
                            onDismiss = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.onNodeWithText("PR 7").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@octocat").assertIsDisplayed().performClick()
        assertEquals(listOf("https://github.com/xihale/lithub/pull/7"), openedInApp)
        assertEquals(listOf("octocat"), clickedUsers)

        composeRule.runOnIdle { showComposer = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { showComposer = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PR 7").assertIsDisplayed()
        composeRule.onNodeWithText("@octocat").assertIsDisplayed()
    }

    @Test
    fun issueComposerPreview_preservesDraftStateAcrossSaveableNavigation() {
        var showComposer by mutableStateOf(true)
        val markdownTemplate =
            IssueTemplate.Markdown(
                id = "bug.md",
                fileName = "bug.md",
                path = ".github/ISSUE_TEMPLATE/bug.md",
                name = "Bug Report",
                about = "Report a bug",
                title = "Unsaved title",
                body = "[Saved Link](https://github.com/xihale/lithub/issues/123)",
            )
        val state =
            RepoIssuesSheetState(
                hasLoadedTemplates = true,
                issueTemplates = persistentListOf(markdownTemplate),
            )

        composeRule.setContent {
            LitHubTheme {
                val saveableStateHolder = rememberSaveableStateHolder()
                if (showComposer) {
                    saveableStateHolder.SaveableStateProvider("repo_issue_composer") {
                        NewIssueComposerFlow(
                            repoFullName = "xihale/lithub",
                            state = state,
                            canTriageIssues = false,
                            onLoadTriageOptions = { _, _ -> },
                            onOpenExternalUrl = {},
                            onOpenUrl = {},
                            onUserClick = {},
                            onCancel = {},
                            onSubmit = { _, _, _, _, _ -> },
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Bug Report").performClick()
        composeRule.onNodeWithText("Preview").performClick()
        composeRule.onNodeWithText("Saved Link").assertIsDisplayed()

        composeRule.runOnIdle { showComposer = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { showComposer = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Unsaved title").assertIsDisplayed()
        composeRule.onNodeWithText("Saved Link").assertIsDisplayed()
    }

    private fun sampleMarkdownBrowserState(): RepoCodeBrowserState =
        RepoCodeBrowserState(
            currentPath = "docs/GUIDE.md",
            selectedFile =
                CodeFile(
                    repoFullName = "xihale/lithub",
                    branch = "main",
                    path = "docs/GUIDE.md",
                    language = "markdown",
                    lines =
                        listOf(
                            "[Contributing](CONTRIBUTING.md)",
                            "",
                            "[Issue 42](https://github.com/xihale/lithub/issues/42)",
                            "",
                            "@octocat",
                            "",
                            "[Screenshot](https://example.com/screen.png)",
                        ),
                ),
        )

    private fun sampleIssueTemplatesState(): RepoIssuesSheetState =
        RepoIssuesSheetState(
            hasLoadedTemplates = true,
            issueTemplates =
                persistentListOf(
                    IssueTemplate.Markdown(
                        id = "bug.md",
                        fileName = "bug.md",
                        path = ".github/ISSUE_TEMPLATE/bug.md",
                        name = "Bug Report",
                        about = "Report a bug",
                        title = "Preview draft",
                        body = "[Issue 9](https://github.com/xihale/lithub/issues/9)\n\n@monalisa",
                    ),
                    IssueTemplate.YamlForm(
                        id = "form.yml",
                        fileName = "form.yml",
                        path = ".github/ISSUE_TEMPLATE/form.yml",
                        name = "YAML Form",
                        description = "Structured report",
                        elements =
                            listOf(
                                IssueFormElement.MarkdownText(
                                    fieldKey = "md_0",
                                    value = "[Docs](https://github.com/xihale/lithub/blob/main/README.md)\n\n@hubot",
                                ),
                            ),
                    ),
                ),
            issueTemplateConfig =
                IssueTemplateConfig(
                    contactLinks =
                        listOf(
                            IssueContactLink(
                                name = "Community Forum",
                                url = "https://example.org/forum",
                                about = "Ask questions externally",
                            ),
                        ),
                ),
        )

    private fun samplePrComposerState(): RepoPullRequestsSheetState =
        RepoPullRequestsSheetState(
            isComposerOpen = true,
            branches =
                persistentListOf(
                    RepoBranchItem(name = "main", sha = "aaa"),
                    RepoBranchItem(name = "feat/routing", sha = "bbb"),
                ),
            prTemplates =
                persistentListOf(
                    PullRequestTemplate(
                        name = "Default",
                        path = ".github/pull_request_template.md",
                        body = "[PR 7](https://github.com/xihale/lithub/pull/7)\n\n@octocat",
                    ),
                ),
        )

    private fun noopRepoProxy(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
        } as LitHubRepository
}
