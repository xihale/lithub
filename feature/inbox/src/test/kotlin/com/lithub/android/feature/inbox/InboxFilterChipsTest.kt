package com.lithub.android.feature.inbox

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InboxFilterChipsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoryFilterChip_selectsRepoAndResetsToAllRepositories() {
        var selectedRepo by mutableStateOf<String?>(null)

        composeRule.setContent {
            LitHubTheme {
                InboxRepositoryFilterChip(
                    availableRepos = persistentListOf("xihale/lithub", "octocat/hello-world"),
                    selectedRepo = selectedRepo,
                    onSelectRepo = { selectedRepo = it },
                    maxLabelWidth = 160.dp,
                )
            }
        }

        composeRule.onNodeWithText("Repository").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("All repositories").assertIsDisplayed()
        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("xihale/lithub", selectedRepo)
        composeRule.onNodeWithText("lithub").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("All repositories").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertNull(selectedRepo)
        composeRule.onNodeWithText("Repository").assertIsDisplayed()
    }

    @Test
    fun reasonFilterChip_selectsReasonAndResetsToAllReasons() {
        var selectedReason by mutableStateOf<NotificationReason?>(null)

        composeRule.setContent {
            LitHubTheme {
                InboxReasonFilterChip(
                    selectedReason = selectedReason,
                    onSelectReason = { selectedReason = it },
                    maxLabelWidth = 120.dp,
                )
            }
        }

        composeRule.onNodeWithText("Reason").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("All reasons").assertIsDisplayed()
        composeRule.onNodeWithText("Mentioned you").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(NotificationReason.MENTION, selectedReason)
        composeRule.onNodeWithText("Mentioned you").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("All reasons").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertNull(selectedReason)
        composeRule.onNodeWithText("Reason").assertIsDisplayed()
    }

    @Test
    fun saveInboxFilterDialog_preservesSelectedRepoMissingFromAvailableRepos() {
        composeRule.setContent {
            LitHubTheme {
                SaveInboxFilterDialog(
                    draft =
                        InboxFilterEditorDraft(
                            editingId = 1L,
                            initialName = "Archived repo",
                            baseFilter = InboxFilter.ALL,
                            repoFullName = "org/legacy-repo",
                            reason = NotificationReason.REVIEW_REQUESTED,
                        ),
                    availableRepos = persistentListOf("xihale/lithub"),
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("legacy-repo").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("All repositories").assertIsDisplayed()
        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
        composeRule.onNodeWithText("org/legacy-repo").assertIsDisplayed()
    }

    @Test
    fun inboxSearchBar_clearsQueryWith48dpButton() {
        val queryFlow = MutableStateFlow("deploy")

        composeRule.setContent {
            LitHubTheme {
                InboxSearchBar(
                    queryFlow = queryFlow,
                    onQueryChange = { queryFlow.value = it },
                    onClear = { queryFlow.value = "" },
                )
            }
        }

        composeRule
            .onNodeWithContentDescription("Clear search")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals("", queryFlow.value)
    }

    @Test
    fun inboxSearchBar_updatesQueryInLeafScope_withoutRecomposingParent() {
        val queryFlow = MutableStateFlow("")
        var parentRecompositionCount = 0

        composeRule.setContent {
            LitHubTheme {
                SideEffect {
                    parentRecompositionCount++
                }
                InboxSearchBar(
                    queryFlow = queryFlow,
                    onQueryChange = { queryFlow.value = it },
                    onClear = { queryFlow.value = "" },
                )
            }
        }

        composeRule.waitForIdle()
        val initialParentRecompositions = parentRecompositionCount

        queryFlow.value = "r"
        composeRule.waitForIdle()
        queryFlow.value = "re"
        composeRule.waitForIdle()
        queryFlow.value = "review"
        composeRule.waitForIdle()

        composeRule.onNodeWithText("review").assertIsDisplayed()
        assertEquals(initialParentRecompositions, parentRecompositionCount)
    }

    @Test
    fun inboxAllClearState_invokesClearFiltersAndLoadOlderActions() {
        var clearClicks = 0
        var loadMoreClicks = 0

        composeRule.setContent {
            LitHubTheme {
                InboxAllClearState(
                    selectedFilter = InboxFilter.UNREAD,
                    searchQuery = "kotlin",
                    hasSecondaryFilters = false,
                    hasActiveFilters = true,
                    hasOtherNotifications = true,
                    hasMorePages = true,
                    isLoadingMore = false,
                    onClearAllFilters = { clearClicks++ },
                    onLoadMore = { loadMoreClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Clear search & filters").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Load older notifications").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, clearClicks)
        assertEquals(1, loadMoreClicks)
    }
}
