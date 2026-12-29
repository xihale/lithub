package com.lithub.android.feature.repo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoActionsExternalActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun directRunLoadingState_showsExternalActionsWithCanonicalFallbackUrl() {
        val openedUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(LocalGitHubWebBaseUrl provides "https://git.corp.example/") {
                LitHubTheme {
                    RepoActionsScreen(
                        repoFullName = "acme/service",
                        defaultBranch = "main",
                        activeBranch = "main",
                        canManageActions = false,
                        state = RepoActionsSheetState(selectedAttemptNumber = 2),
                        directRunId = 456789L,
                        onRetry = {},
                        onRefresh = {},
                        onOpenRun = {},
                        onOpenJobLogs = {},
                        onRetryJobs = {},
                        onRetryJobLogs = {},
                        onCopyLogs = {},
                        onOpenUrl = { openedUrls += it },
                        onCancelRun = {},
                        onRerunAll = {},
                        onRerunFailedJobs = {},
                        onOpenDispatchSheet = {},
                        onDismissDispatchSheet = {},
                        onRetryWorkflows = {},
                        onDispatchWorkflow = { _, _, _ -> },
                        onNavigateUp = {},
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Share").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example/acme/service/actions/runs/456789/attempts/2"),
            openedUrls,
        )
    }

    @Test
    fun workflowRunErrorState_withBlankHtmlUrl_showsExternalActionsAndOpenInBrowserFallback() {
        val openedUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(LocalGitHubWebBaseUrl provides "https://git.corp.example/") {
                LitHubTheme {
                    RepoActionsScreen(
                        repoFullName = "acme/service",
                        defaultBranch = "main",
                        activeBranch = "main",
                        canManageActions = false,
                        state =
                            RepoActionsSheetState(
                                selectedRun =
                                    WorkflowRunItem(
                                        id = "12345",
                                        name = "Workflow Run #12345",
                                        htmlUrl = "",
                                    ),
                                selectedAttemptNumber = 3,
                                isLoadingJobs = false,
                                jobsError = GitHubError.NotFound,
                            ),
                        onRetry = {},
                        onRefresh = {},
                        onOpenRun = {},
                        onOpenJobLogs = {},
                        onRetryJobs = {},
                        onRetryJobLogs = {},
                        onCopyLogs = {},
                        onOpenUrl = { openedUrls += it },
                        onCancelRun = {},
                        onRerunAll = {},
                        onRerunFailedJobs = {},
                        onOpenDispatchSheet = {},
                        onDismissDispatchSheet = {},
                        onRetryWorkflows = {},
                        onDispatchWorkflow = { _, _, _ -> },
                        onNavigateUp = {},
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example/acme/service/actions/runs/12345/attempts/3"),
            openedUrls,
        )
    }

    @Test
    fun workflowJobLogsErrorState_withBlankUrls_fallsBackToCanonicalJobUrl() {
        val openedUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(LocalGitHubWebBaseUrl provides "https://git.corp.example/") {
                LitHubTheme {
                    RepoActionsScreen(
                        repoFullName = "acme/service",
                        defaultBranch = "main",
                        activeBranch = "main",
                        canManageActions = false,
                        state =
                            RepoActionsSheetState(
                                selectedRun =
                                    WorkflowRunItem(
                                        id = "12345",
                                        name = "Workflow Run #12345",
                                        htmlUrl = "",
                                    ),
                                selectedAttemptNumber = 2,
                                selectedJob =
                                    WorkflowJobItem(
                                        id = 67890L,
                                        name = "Unit Tests",
                                        status = "completed",
                                        conclusion = "failure",
                                        htmlUrl = "",
                                    ),
                                isLoadingLogs = false,
                                logsError = GitHubError.NotFound,
                            ),
                        onRetry = {},
                        onRefresh = {},
                        onOpenRun = {},
                        onOpenJobLogs = {},
                        onRetryJobs = {},
                        onRetryJobLogs = {},
                        onCopyLogs = {},
                        onOpenUrl = { openedUrls += it },
                        onCancelRun = {},
                        onRerunAll = {},
                        onRerunFailedJobs = {},
                        onOpenDispatchSheet = {},
                        onDismissDispatchSheet = {},
                        onRetryWorkflows = {},
                        onDispatchWorkflow = { _, _, _ -> },
                        onNavigateUp = {},
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example/acme/service/actions/runs/12345/attempts/2/job/67890"),
            openedUrls,
        )
    }
}
