package com.lithub.android.feature.pr

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class DiffReviewExternalActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun diffReviewScreen_failedRangeLoad_showsOpenInBrowserAndDispatchesGhesRangeUrl() {
        val openedExternalUrls = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            DiffReviewViewModel(
                repository = FailingDiffRepository(),
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                    LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
                ) {
                    LitHubTheme {
                        DiffReviewScreen(
                            repoFullName = "acme/service",
                            prNumber = 42,
                            baseSha = "abc1234",
                            headSha = "def5678",
                            viewModel = viewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Retry").assertIsDisplayed()
            composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

            assertEquals(
                listOf("https://git.corp.example:8443/acme/service/pull/42/changes/abc1234..def5678"),
                openedExternalUrls,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun diffReviewScreen_failedDefaultLoad_topBarOverflowDispatchesGhesFilesUrl() {
        val openedExternalUrls = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            DiffReviewViewModel(
                repository = FailingDiffRepository(),
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                    LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
                ) {
                    LitHubTheme {
                        DiffReviewScreen(
                            repoFullName = "acme/service",
                            prNumber = 19,
                            viewModel = viewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Share").assertIsDisplayed()
            composeRule.onNodeWithText("Copy URL").assertIsDisplayed()
            composeRule
                .onNode(hasText("Open in browser") and hasAnyAncestor(isPopup()))
                .assertIsDisplayed()
                .performClick()

            assertEquals(
                listOf("https://git.corp.example:8443/acme/service/pull/19/files"),
                openedExternalUrls,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun diffStickyHeader_exposesShareCopyUrlAndOpenInBrowserWhenFileIsNull() {
        val openedUrls = mutableListOf<String>()
        val expectedUrl = "https://git.corp.example/acme/service/pull/7/files"

        composeRule.setContent {
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }
            val feedbackHost = remember(scope, snackbarHostState) { ClipboardFeedbackHost(scope, snackbarHostState) }
            LitHubTheme {
                DiffStickyHeader(
                    file = null,
                    fileIndex = 0,
                    totalFiles = 0,
                    viewedCount = 0,
                    diffMode = DiffViewMode.UNIFIED,
                    wrapLines = false,
                    isSelectingRange = false,
                    rangeAnchorLine = null,
                    onBack = {},
                    onToggleViewed = {},
                    onSelectDiffMode = {},
                    onToggleWrap = {},
                    onToggleRangeSelect = {},
                    onCancelRangeSelect = {},
                    externalUrl = expectedUrl,
                    shareSubject = "acme/service#7",
                    clipboardFeedbackHost = feedbackHost,
                    onOpenInBrowser = { openedUrls += it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Copy URL").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(listOf(expectedUrl), openedUrls)
    }

    private class FailingDiffRepository : PrTestRepositoryBase() {
        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = MutableStateFlow(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = MutableStateFlow(null)

        override suspend fun getPullRequestDiffReviewMetadata(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PullRequestDiffReviewMetadata> = Result.failure(IOException("Network unavailable"))

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> = Result.failure(IOException("Network unavailable"))

        override suspend fun getDiffFiles(
            repoFullName: String,
            number: Int,
        ): List<DiffFile> = emptyList()

        override suspend fun getCommitRangeDiffFiles(
            repoFullName: String,
            baseSha: String,
            headSha: String,
        ): Result<List<DiffFile>> = Result.failure(IOException("Network unavailable"))

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(emptyList())
    }
}
