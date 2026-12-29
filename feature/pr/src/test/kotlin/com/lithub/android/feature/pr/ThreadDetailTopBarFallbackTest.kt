package com.lithub.android.feature.pr

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThreadDetailTopBarFallbackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun threadDetailTopBar_withoutEntity_keepsOverflowUrlActionsAndHidesEntityActions() {
        var shareClicks = 0
        var copyClicks = 0
        var openBrowserClicks = 0

        composeRule.setContent {
            LitHubTheme {
                ThreadDetailTopBar(
                    repoFullName = "xihale/lithub",
                    number = 42,
                    hasEntity = false,
                    entityLabel = "pull request",
                    showSubscriptionToggle = true,
                    onBack = {},
                    onRepoClick = {},
                    onShare = { shareClicks++ },
                    onCopyUrl = { copyClicks++ },
                    onOpenInBrowser = { openBrowserClicks++ },
                ) {
                    Text("Merge pull request")
                }
            }
        }

        composeRule.onNodeWithContentDescription("Subscribe to GitHub notifications").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Track pull request").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Share").assertIsDisplayed().performClick()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Copy URL").assertIsDisplayed().performClick()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed()
        composeRule.onNodeWithText("Merge pull request").assertDoesNotExist()
        composeRule.onNodeWithText("Open in browser").performClick()

        assertEquals(1, shareClicks)
        assertEquals(1, copyClicks)
        assertEquals(1, openBrowserClicks)
    }

    @Test
    fun threadDetailTopBar_withoutEntityAndWithoutUrlActions_hidesOverflowMenu() {
        composeRule.setContent {
            LitHubTheme {
                ThreadDetailTopBar(
                    repoFullName = "xihale/lithub",
                    number = 42,
                    hasEntity = false,
                    entityLabel = "issue",
                    onBack = {},
                    onRepoClick = {},
                ) {
                    Text("Close issue")
                }
            }
        }

        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Track issue").assertDoesNotExist()
    }
}
