package com.lithub.android.feature.pr

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CommitSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrCommitsBottomSheetNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tappingCommitRowAndShaBadge_dismissesAndInvokesOnCommitClick() {
        val clickedShas = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var dismissCount = 0

        val commit =
            CommitSummary(
                sha = "abcdef1234567890",
                shortSha = "abcdef1",
                messageHeadline = "Wire native routes",
                authorName = "Octocat",
                authorLogin = "octocat",
                authoredAt = "2026-12-24T10:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                PrCommitsBottomSheet(
                    commits = listOf(commit),
                    isLoading = false,
                    errorMessage = null,
                    onCommitClick = { clickedShas += it },
                    onUserClick = { clickedUsers += it },
                    onRetry = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Wire native routes").performClick()
        assertEquals(listOf("abcdef1234567890"), clickedShas)
        assertEquals(1, dismissCount)
        assertTrue(clickedUsers.isEmpty())

        composeRule.onNodeWithText("abcdef1").performClick()
        assertEquals(listOf("abcdef1234567890", "abcdef1234567890"), clickedShas)
        assertEquals(2, dismissCount)
        assertTrue(clickedUsers.isEmpty())
    }

    @Test
    fun tappingAuthorAvatar_dismissesAndInvokesOnUserClickWithoutOpeningCommit() {
        val clickedShas = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var dismissCount = 0

        val commit =
            CommitSummary(
                sha = "1234567890abcdef",
                shortSha = "1234567",
                messageHeadline = "Fix avatar tap",
                authorName = "Alice",
                authorLogin = "alice",
                authoredAt = "2026-12-24T10:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                PrCommitsBottomSheet(
                    commits = listOf(commit),
                    isLoading = false,
                    errorMessage = null,
                    onCommitClick = { clickedShas += it },
                    onUserClick = { clickedUsers += it },
                    onRetry = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("A").performClick()
        assertEquals(listOf("alice"), clickedUsers)
        assertEquals(1, dismissCount)
        assertTrue(clickedShas.isEmpty())
    }

    @Test
    fun blankShaAndGhostAuthor_doNotInvokeCallbacks() {
        val clickedShas = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var dismissCount = 0

        val commit =
            CommitSummary(
                sha = "   ",
                shortSha = "0000000",
                messageHeadline = "Orphan commit",
                authorName = "Ghost",
                authorLogin = "ghost",
                authoredAt = "2026-12-24T10:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                PrCommitsBottomSheet(
                    commits = listOf(commit),
                    isLoading = false,
                    errorMessage = null,
                    onCommitClick = { clickedShas += it },
                    onUserClick = { clickedUsers += it },
                    onRetry = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Orphan commit").performClick()
        composeRule.onNodeWithText("0000000").performClick()
        composeRule.onNodeWithText("G").performClick()

        assertTrue(clickedShas.isEmpty())
        assertTrue(clickedUsers.isEmpty())
        assertEquals(0, dismissCount)
    }
}
