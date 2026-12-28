package com.lithub.android.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SearchScope
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parsedQualifiersStrip_removeButtonsAreAtLeast48dpAndNonOverlapping() {
        val removed = mutableListOf<String>()
        val qualifiers =
            listOf(
                ParsedSearchQualifier(
                    key = "language",
                    value = "kotlin",
                    rawText = "language:kotlin",
                    startIndex = 0,
                    endIndex = 15,
                ),
                ParsedSearchQualifier(
                    key = "is",
                    value = "open",
                    rawText = "is:open",
                    startIndex = 16,
                    endIndex = 23,
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                ParsedQualifiersStrip(
                    qualifiers = qualifiers,
                    onRemoveQualifier = { removed += it.canonicalToken },
                )
            }
        }

        val firstRemove = composeRule.onNodeWithContentDescription("Remove language:kotlin")
        val secondRemove = composeRule.onNodeWithContentDescription("Remove is:open")

        firstRemove.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        secondRemove.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Adjacent qualifier remove buttons must not overlap",
            firstRemove
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(secondRemove.fetchSemanticsNode().touchBoundsInRoot),
        )

        firstRemove.performClick()
        secondRemove.performClick()
        assertEquals(listOf("language:kotlin", "is:open"), removed)
    }

    @Test
    fun filterChips_areAtLeast48dpAndNonOverlapping() {
        val clicked = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LitHubFilterChip(
                        selected = true,
                        onClick = { clicked += "Kotlin" },
                        label = { Text("Kotlin") },
                    )
                    LitHubFilterChip(
                        selected = false,
                        onClick = { clicked += "Rust" },
                        label = { Text("Rust") },
                    )
                }
            }
        }

        val kotlinPill = composeRule.onNodeWithText("Kotlin")
        val rustPill = composeRule.onNodeWithText("Rust")

        val kotlinTouchBounds = kotlinPill.fetchSemanticsNode().touchBoundsInRoot
        val rustTouchBounds = rustPill.fetchSemanticsNode().touchBoundsInRoot

        with(composeRule.density) {
            org.junit.Assert.assertTrue(
                "Kotlin chip touch width (${kotlinTouchBounds.width.toDp()}) must be >= 48dp",
                kotlinTouchBounds.width.toDp() >= 48.dp,
            )
            org.junit.Assert.assertTrue(
                "Kotlin chip touch height (${kotlinTouchBounds.height.toDp()}) must be >= 48dp",
                kotlinTouchBounds.height.toDp() >= 48.dp,
            )
            org.junit.Assert.assertTrue(
                "Rust chip touch width (${rustTouchBounds.width.toDp()}) must be >= 48dp",
                rustTouchBounds.width.toDp() >= 48.dp,
            )
            org.junit.Assert.assertTrue(
                "Rust chip touch height (${rustTouchBounds.height.toDp()}) must be >= 48dp",
                rustTouchBounds.height.toDp() >= 48.dp,
            )
        }

        assertFalse(
            "Adjacent LitHubFilterChips must not overlap",
            kotlinTouchBounds.overlaps(rustTouchBounds),
        )

        kotlinPill.performClick()
        rustPill.performClick()
        assertEquals(listOf("Kotlin", "Rust"), clicked)
    }

    @Test
    fun topicPickerClearIcon_isAtLeast48dpAndClearsQuery() {
        var latestQuery = "kotlin"

        composeRule.setContent {
            LitHubTheme {
                ExploreTopicPickerSheet(
                    selectedTopic = null,
                    searchQuery = latestQuery,
                    topics = persistentListOf(),
                    isLoading = false,
                    isLoadingMore = false,
                    hasMore = false,
                    error = null,
                    onSearchQueryChange = { latestQuery = it },
                    onSelectTopic = {},
                    onSelectCustomSlug = {},
                    onLoadMore = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        val clearButton = composeRule.onNodeWithContentDescription("Clear topic search")
        clearButton
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals("", latestQuery)
    }

    @Test
    fun searchCancelAction_isAtLeast48dpAndInvokesClick() {
        var cancelClicks = 0

        composeRule.setContent {
            LitHubTheme {
                SearchCancelAction(onClick = { cancelClicks++ })
            }
        }

        composeRule
            .onNodeWithText("Cancel")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, cancelClicks)
    }

    @Test
    fun searchFocusPane_clearAllActionIsAtLeast48dpAndInvokesClick() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                SearchFocusPane(
                    searchHistory =
                        persistentListOf(
                            SearchHistoryEntry(
                                id = 1L,
                                query = "compose",
                                scope = SearchScope.REPOSITORIES.name,
                                updatedAtMs = 1_000L,
                            ),
                        ),
                    activeScope = SearchScope.REPOSITORIES,
                    onSelectHistory = {},
                    onRemoveHistory = {},
                    onClearHistory = { clearClicks++ },
                    onSelectQualifier = {},
                )
            }
        }

        composeRule
            .onNodeWithText("Clear all")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        // Clearing search history requires explicit confirmation
        assertEquals(0, clearClicks)
        composeRule.onNodeWithText("Clear search history?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear search history?").assertDoesNotExist()
        assertEquals(0, clearClicks)

        // Confirming invokes onClearHistory and dismisses the dialog
        composeRule.onNodeWithText("Clear all").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Clear all")[1].performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear search history?").assertDoesNotExist()
        assertEquals(1, clearClicks)
    }

    @Test
    fun paginationFooterItem_retryButtonIsAtLeast48dpAndInvokesClick() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    paginationFooterItem(
                        pagination =
                            ScopePaginationState(
                                currentPage = 1,
                                hasNextPage = true,
                                isLoadingMore = false,
                                loadMoreError = GitHubError.NoInternet,
                            ),
                        onLoadMore = { retryClicks++ },
                    )
                }
            }
        }

        composeRule
            .onNodeWithText("Retry")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, retryClicks)
    }

    @Test
    fun savedSearchFocusRow_rendersPersistentReorderControlsAndGuardsDelete() {
        val deletedIds = mutableListOf<Long>()
        val first =
            SavedSearch(
                id = 1L,
                name = "Bug triage",
                query = "is:open label:bug",
                scope = SearchScope.ISSUES,
                pinnedToHome = true,
            )
        val second =
            SavedSearch(
                id = 2L,
                name = "Kotlin repos",
                query = "language:kotlin",
                scope = SearchScope.REPOSITORIES,
                pinnedToHome = false,
            )

        composeRule.setContent {
            LitHubTheme {
                SearchFocusPane(
                    savedSearches = persistentListOf(first, second),
                    searchHistory = persistentListOf(),
                    activeScope = SearchScope.ISSUES,
                    onDeleteSavedSearch = { deletedIds += it },
                    onSelectHistory = {},
                    onRemoveHistory = {},
                    onClearHistory = {},
                    onSelectQualifier = {},
                )
            }
        }

        val firstMoveUp = composeRule.onNodeWithContentDescription("Move Bug triage up")
        val firstMoveDown = composeRule.onNodeWithContentDescription("Move Bug triage down")
        val firstEdit = composeRule.onNodeWithContentDescription("Edit Bug triage")
        val firstDelete = composeRule.onNodeWithContentDescription("Delete Bug triage")

        firstMoveUp.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        firstMoveDown.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        firstEdit.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        firstDelete.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        // Move Up on row 1 and row 2 stay aligned in the same X column
        val secondMoveUp = composeRule.onNodeWithContentDescription("Move Kotlin repos up")
        assertEquals(
            firstMoveUp.fetchSemanticsNode().boundsInRoot.left,
            secondMoveUp.fetchSemanticsNode().boundsInRoot.left,
            1f,
        )

        // Delete requires confirmation
        firstDelete.performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Long>(), deletedIds)
        composeRule.onNodeWithText("Delete saved search?").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Long>(), deletedIds)

        firstDelete.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(1L), deletedIds)
    }

    @Test
    fun saveSearchSheet_preservesDraftAcrossRecreationExposesSwitchRoleAndGuardsDelete() {
        val restorationTester = StateRestorationTester(composeRule)
        var deleteCount = 0
        val draft =
            SaveSearchDraft(
                id = 9L,
                initialName = "Open Bugs",
                query = "is:open label:bug",
                scope = SearchScope.ISSUES,
                issuePrStateFilter = IssuePrStateFilter.OPEN,
                issuePrSort = IssuePrSortOption.RECENTLY_UPDATED,
                initialPinnedToHome = false,
            )

        restorationTester.setContent {
            LitHubTheme {
                SaveSearchSheet(
                    draft = draft,
                    onDismiss = {},
                    onSave = { _, _ -> },
                    onDelete = { deleteCount++ },
                )
            }
        }

        val pinRow = composeRule.onNodeWithText("Pin to Today Shortcuts")
        pinRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        composeRule.onNodeWithText("Open Bugs").performTextReplacement("Critical Bugs")
        pinRow.performClick()
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Critical Bugs").assertIsDisplayed()
        composeRule.onNodeWithText("Pin to Today Shortcuts").assertIsOn()

        // Guarded delete in SaveSearchSheet
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(0, deleteCount)
        composeRule.onNodeWithText("Delete saved search?").assertIsDisplayed()

        composeRule.onAllNodesWithText("Delete")[1].performClick()
        composeRule.waitForIdle()
        assertEquals(1, deleteCount)
    }

    @Test
    fun searchInputBar_submitsSavesAndClearsWith48dpButtons() {
        var submitCount = 0
        var saveCount = 0
        var clearCount = 0

        composeRule.setContent {
            LitHubTheme {
                SearchInputBar(
                    query = "language:kotlin",
                    parsedQuery = SearchQueryParser.parse("language:kotlin"),
                    isFocused = true,
                    placeholder = "Search GitHub",
                    onQueryChange = {},
                    onFocusChanged = {},
                    onSearchSubmit = { submitCount++ },
                    onClear = { clearCount++ },
                    onSaveSearch = { saveCount++ },
                )
            }
        }

        composeRule.onNodeWithText("language:kotlin").performImeAction()
        composeRule.waitForIdle()
        assertEquals(1, submitCount)

        composeRule
            .onNodeWithContentDescription("Save search")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule
            .onNodeWithContentDescription("Clear search")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(1, saveCount)
        assertEquals(1, clearCount)
    }
}
