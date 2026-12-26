package com.lithub.android.feature.today

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todaySectionHeaderActions_areAtLeast48dpAndInvokeCallbacks() {
        var cycleClicks = 0
        var pinClicks = 0

        composeRule.setContent {
            LitHubTheme {
                Column {
                    LitHubSectionHeader(
                        title = "TRACKED",
                        trailing = {
                            TrackedKindHeaderAction(
                                trackedFilter = TrackedFilter.ASSIGNED,
                                trackedKind = TrackedItemKind.ALL,
                                onCycleTrackedKind = { cycleClicks++ },
                            )
                        },
                    )
                    LitHubSectionHeader(
                        title = "RECENT REPOSITORIES",
                        trailing = {
                            PinnedReposHeaderAction(
                                isUsingPinnedRepos = false,
                                onClick = { pinClicks++ },
                            )
                        },
                    )
                }
            }
        }

        composeRule
            .onNodeWithText(TrackedItemKind.ALL.label)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule
            .onNodeWithText("Pin")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, cycleClicks)
        assertEquals(1, pinClicks)
    }

    @Test
    fun followingFeedHeaderActions_areAtLeast48dpAndNonOverlapping() {
        var filterClicks = 0
        var seeAllClicks = 0

        composeRule.setContent {
            LitHubTheme {
                FollowingFeedHeaderActions(
                    muteCount = 2,
                    hideStarForkNoise = false,
                    hideSocialMetrics = false,
                    onOpenFilter = { filterClicks++ },
                    onSeeAll = { seeAllClicks++ },
                )
            }
        }

        val filterNode = composeRule.onNodeWithContentDescription("Filter activity")
        val seeAllNode = composeRule.onNodeWithText("See all")

        filterNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        seeAllNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Following-feed filter trigger and See all trigger must not overlap",
            filterNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(seeAllNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        filterNode.performClick()
        seeAllNode.performClick()

        assertEquals(1, filterClicks)
        assertEquals(1, seeAllClicks)
    }

    @Test
    fun pinnedReposClearAllAction_isAtLeast48dpAndInvokesClick() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                PinnedReposClearAllAction(onClick = { clearClicks++ })
            }
        }

        composeRule
            .onNodeWithText("Clear all")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clearClicks)
    }
}
