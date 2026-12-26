package com.lithub.android.feature.pr

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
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
class SuggestedChangeCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun readOnlyCard_hidesCommitButton() {
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(
                    lines = listOf("val x = 42"),
                    actionState = SuggestionCardActionState.ReadOnly,
                )
            }
        }

        composeRule.onNodeWithText("Suggested change").assertIsDisplayed()
        composeRule.onNodeWithText("Commit suggestion").assertDoesNotExist()
        composeRule.onNodeWithText("Committed").assertDoesNotExist()
    }

    @Test
    fun availableCard_renders48dpCommitButtonAndTriggersCallback() {
        var clicks = 0
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(
                    lines = listOf("val x = 42"),
                    actionState = SuggestionCardActionState.Available(onCommitClick = { clicks++ }),
                )
            }
        }

        composeRule
            .onNodeWithText("Commit suggestion")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun disabledCard_showsReasonAndHidesCommitButton() {
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(
                    lines = emptyList(),
                    actionState = SuggestionCardActionState.Disabled("Outdated"),
                )
            }
        }

        composeRule.onNodeWithText("Outdated").assertIsDisplayed()
        composeRule.onNodeWithText("Delete selected line(s)").assertIsDisplayed()
        composeRule.onNodeWithText("Commit suggestion").assertDoesNotExist()
    }

    @Test
    fun committedCard_showsCommittedBadgeAndHidesCommitButton() {
        composeRule.setContent {
            LitHubTheme {
                SuggestedChangeCard(
                    lines = listOf("val x = 42"),
                    actionState = SuggestionCardActionState.Committed,
                )
            }
        }

        composeRule.onNodeWithText("Committed").assertIsDisplayed()
        composeRule.onNodeWithText("Commit suggestion").assertDoesNotExist()
    }
}
