package com.lithub.android.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubPaginationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun paginationEffect_triggersNearBottom_pausesOnError_andResumesWhenCleared() {
        var loadMoreCount = 0
        var paginationState by mutableStateOf(
            LitHubPaginationState(
                hasMore = true,
                isLoading = false,
                isLoadingMore = false,
                loadMoreError = null,
            ),
        )
        var enabled by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                val listState = rememberLazyListState()
                LitHubPaginationEffect(
                    listState = listState,
                    itemCount = 3,
                    state = paginationState,
                    onLoadMore = { loadMoreCount++ },
                    prefetchDistance = 4,
                    enabled = enabled,
                )
                LazyColumn(
                    state = listState,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                ) {
                    items(listOf("Item 1", "Item 2", "Item 3")) { item ->
                        Box(modifier = Modifier.height(40.dp)) {
                            Text(item)
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, loadMoreCount)

        // Setting loadMoreError pauses auto-triggering even while still near bottom
        composeRule.runOnIdle {
            paginationState = paginationState.copy(loadMoreError = GitHubError.NetworkError)
        }
        composeRule.waitForIdle()
        assertEquals(1, loadMoreCount)

        // Clearing loadMoreError while enabled=false must NOT trigger
        composeRule.runOnIdle {
            enabled = false
            paginationState = paginationState.copy(loadMoreError = null)
        }
        composeRule.waitForIdle()
        assertEquals(1, loadMoreCount)

        // Re-enabling resumes auto-triggering
        composeRule.runOnIdle {
            enabled = true
        }
        composeRule.waitForIdle()
        assertEquals(2, loadMoreCount)
    }

    @Test
    fun paginationFooter_rendersLoadingErrorAndEndOfListMutuallyExclusively() {
        var retryClicks = 0
        var paginationState by mutableStateOf(
            LitHubPaginationState(
                hasMore = true,
                isLoadingMore = true,
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                LitHubPaginationFooter(
                    state = paginationState,
                    onRetry = { retryClicks++ },
                    loadingLabel = "Loading more…",
                    retryLabel = "Retry",
                    endOfListLabel = "All caught up",
                )
            }
        }

        // Loading state
        composeRule.onNodeWithText("Loading more…").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        composeRule.onNodeWithText("All caught up").assertDoesNotExist()

        // Error state with 48dp minimum touch target Retry button
        composeRule.runOnIdle {
            paginationState =
                LitHubPaginationState(
                    hasMore = true,
                    isLoadingMore = false,
                    loadMoreError = GitHubError.CustomMessage("Page 2 failed"),
                )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()
        composeRule.onNodeWithText("Page 2 failed").assertIsDisplayed()
        composeRule
            .onNodeWithText("Retry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)

        // End of list state
        composeRule.runOnIdle {
            paginationState =
                LitHubPaginationState(
                    hasMore = false,
                    isLoadingMore = false,
                    loadMoreError = null,
                    hasLoadedAdditionalPage = true,
                )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("All caught up").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()
    }

    @Test
    fun paginationLoadingFooter_defaultLabel_rendersEnglishLoadingMore() {
        composeRule.setContent {
            LitHubTheme {
                LitHubPaginationLoadingFooter()
            }
        }

        composeRule.onNodeWithText("Loading more…").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "zh")
    fun paginationLoadingFooter_defaultLabel_rendersLocalizedChineseLoadingMore() {
        composeRule.setContent {
            LitHubTheme {
                LitHubPaginationLoadingFooter()
            }
        }

        composeRule.onNodeWithText("正在加载更多…").assertIsDisplayed()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()
    }
}
