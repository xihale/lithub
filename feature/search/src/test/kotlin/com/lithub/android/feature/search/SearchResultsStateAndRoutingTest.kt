package com.lithub.android.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SearchScope
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchResultsStateAndRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun activeSearchResultsPane_preservesCachedResultsDuringReload() {
        val uiState =
            SearchUiState(
                hasQuery = true,
                lastExecutedQuery = "lithub",
                activeScope = SearchScope.REPOSITORIES,
                isLoading = true,
                hasSearched = true,
                repos =
                    persistentListOf(
                        sampleSearchRepo(id = "1", owner = "xihale", name = "lithub"),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                ActiveSearchResultsPane(
                    uiState = uiState,
                    onRetry = {},
                    onClearQuery = {},
                    onSwitchScope = {},
                    onLoadMore = {},
                    onOpenRepo = { _, _ -> },
                    onUserClick = {},
                    onIssueClick = {},
                    onOpenPr = { _, _ -> },
                    onOpenCommit = {},
                    onOpenCodeMatch = {},
                )
            }
        }

        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
    }

    @Test
    fun activeSearchResultsPane_showsInlineStatusPillAndPreservesResultsOnRefreshError() {
        var retryClicks = 0
        val uiState =
            SearchUiState(
                hasQuery = true,
                lastExecutedQuery = "lithub",
                activeScope = SearchScope.REPOSITORIES,
                isLoading = false,
                hasSearched = true,
                error = GitHubError.CustomMessage("Search refresh failed"),
                repos =
                    persistentListOf(
                        sampleSearchRepo(id = "1", owner = "xihale", name = "lithub"),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                ActiveSearchResultsPane(
                    uiState = uiState,
                    onRetry = { retryClicks++ },
                    onClearQuery = {},
                    onSwitchScope = {},
                    onLoadMore = {},
                    onOpenRepo = { _, _ -> },
                    onUserClick = {},
                    onIssueClick = {},
                    onOpenPr = { _, _ -> },
                    onOpenCommit = {},
                    onOpenCodeMatch = {},
                )
            }
        }

        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
        composeRule.onNodeWithText("Search refresh failed").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun activeSearchResultsPane_codeMatchClick_routesToCodeViewerWithPathAndPositiveLineNumber() {
        val openedCodeFiles = mutableListOf<OpenedCodeFile>()
        val openedRepos = mutableListOf<Pair<String, String>>()
        val uiState =
            SearchUiState(
                hasQuery = true,
                lastExecutedQuery = "LitHubInlineStatusPill",
                activeScope = SearchScope.CODE,
                isLoading = false,
                hasSearched = true,
                codeMatches =
                    persistentListOf(
                        CodeSearchMatch(
                            id = "match-1",
                            repoFullName = "xihale/lithub",
                            filePath = "src/main/App.kt",
                            lineNumber = 42,
                            matchedLine = "LitHubInlineStatusPill()",
                            matchToken = "LitHubInlineStatusPill",
                            language = "Kotlin",
                        ),
                        CodeSearchMatch(
                            id = "match-2",
                            repoFullName = "xihale/lithub",
                            filePath = "README.md",
                            lineNumber = 0,
                            matchedLine = "Status pill docs",
                            matchToken = "Status",
                            language = "Markdown",
                        ),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                ActiveSearchResultsPane(
                    uiState = uiState,
                    onRetry = {},
                    onClearQuery = {},
                    onSwitchScope = {},
                    onLoadMore = {},
                    onOpenRepo = { owner, name -> openedRepos += owner to name },
                    onUserClick = {},
                    onIssueClick = {},
                    onOpenPr = { _, _ -> },
                    onOpenCodeFile = { owner, repo, path, lineNumber ->
                        openedCodeFiles += OpenedCodeFile(owner, repo, path, lineNumber)
                    },
                    onOpenCommit = {},
                    onOpenCodeMatch = { match ->
                        val parts = match.repoFullName.split("/")
                        openedCodeFiles +=
                            OpenedCodeFile(
                                parts[0],
                                parts[1],
                                match.filePath,
                                match.lineNumber.takeIf { it > 0 },
                            )
                    },
                )
            }
        }

        composeRule.onNodeWithText("src/main/App.kt").performClick()
        composeRule.onNodeWithText("README.md").performClick()

        assertTrue(openedRepos.isEmpty())
        assertEquals(
            listOf(
                OpenedCodeFile("xihale", "lithub", "src/main/App.kt", 42),
                OpenedCodeFile("xihale", "lithub", "README.md", null),
            ),
            openedCodeFiles,
        )
    }

    @Test
    fun activeSearchResultsPane_usersEmptyResult_parsesLastExecutedQueryForRepoScopeSuggestion() {
        val switchedScopes = mutableListOf<SearchScope>()
        val uiState =
            SearchUiState(
                hasQuery = true,
                lastExecutedQuery = "compose user:xihale",
                activeScope = SearchScope.USERS,
                isLoading = false,
                hasSearched = true,
            )

        composeRule.setContent {
            LitHubTheme {
                ActiveSearchResultsPane(
                    uiState = uiState,
                    onRetry = {},
                    onClearQuery = {},
                    onSwitchScope = { switchedScopes += it },
                    onLoadMore = {},
                    onOpenRepo = { _, _ -> },
                    onUserClick = {},
                    onIssueClick = {},
                    onOpenPr = { _, _ -> },
                    onOpenCommit = {},
                    onOpenCodeMatch = {},
                )
            }
        }

        composeRule
            .onNodeWithText("Looking for \"compose\" under xihale? Try searching Repositories instead.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Search in Repos").assertIsDisplayed().performClick()
        assertEquals(listOf(SearchScope.REPOSITORIES), switchedScopes)
    }

    private fun sampleSearchRepo(
        id: String,
        owner: String,
        name: String,
    ): RepoSummary =
        RepoSummary(
            id = id,
            owner = owner,
            name = name,
            description = "GitHub Android client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = 42,
            forksCount = 7,
            openIssuesCount = 3,
            openPrsCount = 1,
        )

    private data class OpenedCodeFile(
        val owner: String,
        val repo: String,
        val path: String,
        val lineNumber: Int?,
    )
}
