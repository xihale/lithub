package com.lithub.android.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.profile.settings.WorkingHoursDayChip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun accountSwitcherTrigger_isAtLeast48dpAndInvokesClick() {
        var switcherClicks = 0

        composeRule.setContent {
            LitHubTheme {
                AccountSwitcherTrigger(
                    accountCount = 1,
                    onClick = { switcherClicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("Switch")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, switcherClicks)
    }

    @Test
    fun profileRepositoriesSeeAllAction_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                ProfileRepositoriesSeeAllAction(
                    publicRepos = 12,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("All 12")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun starredReposRow_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                StarredReposRow(onClick = { clicks++ })
            }
        }

        composeRule
            .onNodeWithText("Starred repositories")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun workingHoursDayChips_areAtLeast48dpTallAndFitSevenInNarrowRow() {
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val toggled = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                Row(
                    modifier = Modifier.width(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    labels.forEachIndexed { index, label ->
                        WorkingHoursDayChip(
                            label = label,
                            selected = index < 5,
                            onClick = { toggled += label },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        val maxWidthPx = with(composeRule.density) { 320.dp.toPx() }
        val firstBounds = composeRule.onNodeWithText("Mon").fetchSemanticsNode().boundsInRoot
        labels.forEach { label ->
            val node = composeRule.onNodeWithText(label)
            node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertEquals("All 7 day chips must stay on a single row", firstBounds.top, bounds.top, 1f)
            assertTrue("Chip $label must not overflow 320dp row", bounds.right <= maxWidthPx + 1f)
        }

        composeRule.onNodeWithText("Sat").performClick()
        assertEquals(listOf("Sat"), toggled)
    }
}
