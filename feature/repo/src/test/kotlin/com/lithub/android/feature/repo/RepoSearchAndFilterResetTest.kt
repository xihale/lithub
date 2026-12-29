package com.lithub.android.feature.repo

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiscussionCategory
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoSearchAndFilterResetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repoListFilterBar_submitsSearchAndClearsFiltersViaFilterChip() {
        var searchSubmitted = 0
        var clearFiltersClicks = 0
        val searchQueryFlow = MutableStateFlow("crash")

        composeRule.setContent {
            LitHubTheme {
                RepoListFilterBar(
                    searchQueryFlow = searchQueryFlow,
                    searchPlaceholder = "Search issues",
                    labelFilter = "bug",
                    authorFilter = null,
                    sortOption = RepoIssueSort.UPDATED,
                    availableLabels = persistentListOf(),
                    isLoadingLabels = false,
                    hasActiveFilters = true,
                    onSearchQueryChange = { searchQueryFlow.value = it },
                    onSearchSubmit = { searchSubmitted++ },
                    onLabelFilterChange = {},
                    onAuthorFilterChange = {},
                    onSortOptionChange = {},
                    onClearFilters = { clearFiltersClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("crash").performImeAction()
        composeRule.waitForIdle()
        assertEquals(1, searchSubmitted)

        composeRule
            .onNodeWithContentDescription("Clear search")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("", searchQueryFlow.value)

        val clearChip = composeRule.onNodeWithText("Clear").assertIsDisplayed()
        val clearTouchBounds = clearChip.fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) {
            assertTrue(clearTouchBounds.width.toDp() >= 48.dp)
            assertTrue(clearTouchBounds.height.toDp() >= 48.dp)
        }
        clearChip.performClick()
        composeRule.waitForIdle()
        assertEquals(1, clearFiltersClicks)
    }

    @Test
    fun codeFinderSheet_filteredEmptyFiles_showsClearSearchAction() {
        var latestFileQuery = "missing.kt"
        val fileQueryFlow = MutableStateFlow(latestFileQuery)

        composeRule.setContent {
            LitHubTheme {
                CodeFinderSheet(
                    owner = "xihale",
                    repoName = "lithub",
                    branch = "main",
                    state =
                        RepoCodePowerUiState(
                            finderMode = CodeFinderMode.FILES,
                            indexedFilePaths =
                                persistentListOf(
                                    IndexedFilePath(
                                        path = "README.md",
                                        pathLower = "readme.md",
                                        fileNameLower = "readme.md",
                                    ),
                                    IndexedFilePath(
                                        path = "build.gradle.kts",
                                        pathLower = "build.gradle.kts",
                                        fileNameLower = "build.gradle.kts",
                                    ),
                                ),
                        ),
                    fileQueryFlow = fileQueryFlow,
                    codeQueryFlow = MutableStateFlow(""),
                    onSelectMode = {},
                    onFileQueryChange = { latestFileQuery = it },
                    onCodeQueryChange = {},
                    onSubmitCodeSearch = {},
                    onRetryTree = {},
                    onOpenFilePath = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No matching files").assertIsDisplayed()
        composeRule
            .onNodeWithText("Clear search")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("", latestFileQuery)
    }

    @Test
    fun discussionsListBody_filteredEmptyCategory_resetsCategoryInsteadOfNewDiscussion() {
        var selectedCategory: String? = "cat-1"
        var categoryResetCalled = false

        composeRule.setContent {
            LitHubTheme {
                DiscussionsListBody(
                    uiState =
                        RepoDiscussionsUiState(
                            owner = "xihale",
                            repo = "lithub",
                            categories = persistentListOf(DiscussionCategory(id = "cat-1", name = "Q&A")),
                            selectedCategoryId = "cat-1",
                            discussions = persistentListOf(),
                            isLoadingList = false,
                        ),
                    onSelectCategory = {
                        selectedCategory = it
                        categoryResetCalled = true
                    },
                    onOpenDiscussion = {},
                    onUserClick = {},
                    onRetry = {},
                    onLoadMore = {},
                    onNewDiscussion = {},
                )
            }
        }

        composeRule.onNodeWithText("New discussion").assertDoesNotExist()
        composeRule.onNodeWithText("Clear filters").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(categoryResetCalled)
        assertNull(selectedCategory)
    }

    @Test
    fun repoIssuesScreen_filteredEmptyState_invokesClearFilters() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                RepoIssuesScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    state =
                        RepoIssuesSheetState(
                            labelFilter = "bug",
                        ),
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onLabelFilterChange = {},
                    onAuthorFilterChange = {},
                    onSortOptionChange = {},
                    onClearFilters = { clearClicks++ },
                    onRetry = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onOpenIssue = {},
                    onOpenComposer = {},
                    onDismissComposer = {},
                    onCreateIssue = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Clear filters").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, clearClicks)
    }

    @Test
    fun codeFinderSheet_emptyCodeSearchMatches_showsClearSearchAction() {
        var latestCodeQuery = "nonexistentSymbol"
        val codeQueryFlow = MutableStateFlow(latestCodeQuery)

        composeRule.setContent {
            LitHubTheme {
                CodeFinderSheet(
                    owner = "xihale",
                    repoName = "lithub",
                    branch = "main",
                    state =
                        RepoCodePowerUiState(
                            finderMode = CodeFinderMode.CODE_SEARCH,
                            hasSearchedCode = true,
                            codeMatches = persistentListOf(),
                        ),
                    fileQueryFlow = MutableStateFlow(""),
                    codeQueryFlow = codeQueryFlow,
                    onSelectMode = {},
                    onFileQueryChange = {},
                    onCodeQueryChange = { latestCodeQuery = it },
                    onSubmitCodeSearch = {},
                    onRetryTree = {},
                    onOpenFilePath = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No code matches").assertIsDisplayed()
        composeRule
            .onNodeWithText("Clear search")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("", latestCodeQuery)
    }

    @Test
    fun commitsEmptyState_withActivePathFilter_invokesClearPathFilter() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                CommitsEmptyState(
                    activePathFilter = "feature/repo/Missing.kt",
                    displayBranch = "main",
                    onClearPathFilter = { clearClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("No commits found").assertIsDisplayed()
        composeRule.onNodeWithText("Clear path filter").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, clearClicks)
    }
}
