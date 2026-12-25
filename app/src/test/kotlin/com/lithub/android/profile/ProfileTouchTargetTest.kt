package com.lithub.android.profile

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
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
}
