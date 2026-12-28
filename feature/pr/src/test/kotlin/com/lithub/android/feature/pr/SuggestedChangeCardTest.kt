package com.lithub.android.feature.pr

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SuggestedChangeCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun readOnlyCard_rendersSuggestedLines() {
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(lines = listOf("val x = 42"))
            }
        }

        composeRule.onNodeWithText("Suggested change").assertIsDisplayed()
        composeRule.onNodeWithText("val x = 42").assertIsDisplayed()
    }

    @Test
    fun readOnlyCard_emptyLines_showsDeleteSelectedLinesNotice() {
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(lines = emptyList())
            }
        }

        composeRule.onNodeWithText("Suggested change").assertIsDisplayed()
        composeRule.onNodeWithText("Delete selected line(s)").assertIsDisplayed()
    }
}
