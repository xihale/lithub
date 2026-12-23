package com.lithub.android.feature.user

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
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
class UserProfileTouchTargetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun followActionButton_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                FollowActionButton(
                    isFollowing = false,
                    isPending = false,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Follow")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun repositorySortChips_areAtLeast48dpAndNonOverlapping() {
        val selectedSorts = mutableListOf<UserRepoSort>()

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    repositoriesTabItems(
                        ownerLogin = "octocat",
                        repos = persistentListOf(),
                        selectedSort = UserRepoSort.UPDATED,
                        isLoading = false,
                        errorMessage = null,
                        onSelectSort = { selectedSorts += it },
                        onRetry = {},
                        onRepoClick = { _, _ -> },
                    )
                }
            }
        }

        val entries = UserRepoSort.entries
        val nodes = entries.map { composeRule.onNodeWithText(it.label) }
        nodes.forEach { node ->
            node.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        for (i in 0 until nodes.lastIndex) {
            assertFalse(
                "Adjacent repo sort chips must not overlap",
                nodes[i].fetchSemanticsNode().touchBoundsInRoot
                    .overlaps(nodes[i + 1].fetchSemanticsNode().touchBoundsInRoot),
            )
        }

        nodes.last().performClick()
        assertEquals(listOf(entries.last()), selectedSorts)
    }
}
