package com.lithub.android.core.designsystem.component

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
class LitHubErrorStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun singleActionCaller_preservesRetryOnlyBehavior() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubErrorState(
                    message = "Request failed",
                    onRetry = { retryClicks++ },
                )
            }
        }

        val retryButton = composeRule.onNodeWithText("Try again")
        retryButton.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        retryButton.performClick()

        composeRule.onNodeWithText("Open in browser").assertDoesNotExist()
        assertEquals(1, retryClicks)
    }

    @Test
    fun secondaryAction_rendersAlongsideRetryWithMinimumTouchTargets_andInvokesCallback() {
        var retryClicks = 0
        var secondaryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubErrorState(
                    error = GitHubError.NoInternet,
                    onRetry = { retryClicks++ },
                    secondaryActionLabel = "Open in browser",
                    onSecondaryAction = { secondaryClicks++ },
                )
            }
        }

        val retryButton = composeRule.onNodeWithText("Try again")
        val secondaryButton = composeRule.onNodeWithText("Open in browser")

        retryButton.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        secondaryButton.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        retryButton.performClick()
        secondaryButton.performClick()

        assertEquals(1, retryClicks)
        assertEquals(1, secondaryClicks)
    }

    @Test
    fun blankSecondaryLabel_omitsSecondaryButton() {
        composeRule.setContent {
            LitHubTheme {
                LitHubErrorState(
                    message = "Failed to load",
                    onRetry = {},
                    secondaryActionLabel = "   ",
                    onSecondaryAction = {},
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        composeRule.onNodeWithText("   ").assertDoesNotExist()
    }
}
