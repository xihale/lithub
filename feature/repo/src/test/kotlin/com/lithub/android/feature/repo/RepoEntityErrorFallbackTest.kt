package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubError
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoEntityErrorFallbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun commitsEmptyErrorState_usesSharedErrorStateSecondaryAction() {
        var retryClicks = 0
        var openInBrowserClicks = 0

        composeRule.setContent {
            LitHubTheme {
                CommitsEmptyErrorState(
                    error = GitHubError.NoInternet,
                    onRetry = { retryClicks++ },
                    onOpenInBrowser = { openInBrowserClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(1, retryClicks)
        assertEquals(1, openInBrowserClicks)
    }

    @Test
    fun commitsEmptyErrorState_hidesBrowserButtonWhenCallbackIsNull() {
        composeRule.setContent {
            LitHubTheme {
                CommitsEmptyErrorState(
                    error = GitHubError.NoInternet,
                    onRetry = {},
                    onOpenInBrowser = null,
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertDoesNotExist()
    }

    @Test
    fun repoCompareScreen_errorState_opensEncodedGhesCompareUrlInBrowser() {
        val openedExternalUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
            ) {
                LitHubTheme {
                    RepoCompareScreen(
                        owner = "acme",
                        repoName = "service",
                        defaultBranch = "main",
                        state =
                            RepoCompareSheetState(
                                baseRef = "main",
                                headRef = "feature/nav #1",
                                isLoading = false,
                                errorMessage = GitHubError.Timeout,
                            ),
                        onSelectBase = {},
                        onSelectHead = {},
                        onSwapRefs = {},
                        onSelectTab = {},
                        onSelectCommit = {},
                        onCreatePullRequest = { _, _ -> },
                        onOpenInBrowser = {},
                        onRefresh = {},
                        onRetry = {},
                        onUserClick = {},
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example:8443/acme/service/compare/main...feature/nav%20%231"),
            openedExternalUrls,
        )
    }

    @Test
    fun codeBlameSurface_errorState_showsOpenInBrowserWhenCallbackProvided() {
        var openInBrowserClicks = 0

        composeRule.setContent {
            LitHubTheme {
                CodeBlameSurface(
                    blameState =
                        BlameUiState(
                            isEnabled = true,
                            isLoading = false,
                            error = GitHubError.NotFound,
                        ),
                    highlightedLines = emptyList(),
                    wrapLines = false,
                    selectedLineRange = null,
                    onLineClick = {},
                    onOpenCommit = {},
                    onOpenPriorBlame = {},
                    onRetry = {},
                    onOpenInBrowser = { openInBrowserClicks++ },
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()
        assertEquals(1, openInBrowserClicks)
    }

    @Test
    fun discussionDetailBody_errorState_opensCanonicalGhesDiscussionUrl() {
        val openedExternalUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
            ) {
                LitHubTheme {
                    DiscussionDetailBody(
                        owner = "acme",
                        repo = "service",
                        uiState =
                            RepoDiscussionsUiState(
                                owner = "acme",
                                repo = "service",
                                activeDiscussionNumber = 17,
                                detailError = GitHubError.Timeout,
                            ),
                        onRetry = {},
                        onReplyTo = {},
                        onToggleMarkAsAnswer = {},
                        onSubmitComment = { _, _ -> },
                        onUserClick = {},
                        onLinkClick = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf("https://git.corp.example:8443/acme/service/discussions/17"),
            openedExternalUrls,
        )
    }

    @Test
    fun repoActionsScreen_runsAndWorkflowsErrorStates_openCanonicalActionsUrl() {
        val openedExternalUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
            ) {
                LitHubTheme {
                    RepoActionsScreen(
                        repoFullName = "acme/service",
                        defaultBranch = "main",
                        activeBranch = "main",
                        canManageActions = false,
                        state =
                            RepoActionsSheetState(
                                runs = persistentListOf(),
                                isLoading = false,
                                errorMessage = GitHubError.NoInternet,
                                workflows = persistentListOf(),
                                isLoadingWorkflows = false,
                                workflowsError = GitHubError.NoInternet,
                            ),
                        onRetry = {},
                        onRefresh = {},
                        onOpenRun = {},
                        onOpenJobLogs = {},
                        onRetryJobs = {},
                        onRetryJobLogs = {},
                        onCopyLogs = {},
                        onOpenUrl = {},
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

        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Workflows").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(
            listOf(
                "https://git.corp.example:8443/acme/service/actions",
                "https://git.corp.example:8443/acme/service/actions",
            ),
            openedExternalUrls,
        )
    }
}
