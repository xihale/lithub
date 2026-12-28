package com.lithub.android.feature.pr

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.LoadState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiffTopStatusPillTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleFiles =
        persistentListOf(
            DiffFile(
                path = "src/Main.kt",
                fileName = "Main.kt",
                status = "modified",
                additions = 2,
                deletions = 1,
            ),
        )

    @Test
    fun metadataErrorPill_summarizesFailedCategoriesAndTriggersTargetedRetry() {
        var diffRetries = 0
        var metadataRetries = 0

        composeRule.setContent {
            LitHubTheme {
                DiffTopStatusPill(
                    loadState = LoadState.Content(sampleFiles),
                    hasVisibleDiffContent = true,
                    metadataErrors =
                        DiffMetadataErrors(
                            reviewThreadsError = GitHubError.Timeout,
                            commitsError = GitHubError.NoInternet,
                        ),
                    onRetryDiff = { diffRetries++ },
                    onRetryMetadata = { metadataRetries++ },
                )
            }
        }

        composeRule
            .onNodeWithText("review comments, commits", substring = true)
            .assertIsDisplayed()

        val retryButton = composeRule.onNodeWithText("Retry")
        retryButton.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        retryButton.performClick()

        assertEquals(0, diffRetries)
        assertEquals(1, metadataRetries)
    }

    @Test
    fun staleDiffState_takesPrecedenceOverMetadataErrors_showingSinglePill() {
        var diffRetries = 0
        var metadataRetries = 0

        composeRule.setContent {
            LitHubTheme {
                DiffTopStatusPill(
                    loadState =
                        LoadState.StaleContent(
                            data = sampleFiles,
                            errorMessage = "Network error",
                            error = GitHubError.NoInternet,
                        ),
                    hasVisibleDiffContent = true,
                    metadataErrors =
                        DiffMetadataErrors(
                            reviewThreadsError = GitHubError.Timeout,
                        ),
                    onRetryDiff = { diffRetries++ },
                    onRetryMetadata = { metadataRetries++ },
                )
            }
        }

        composeRule
            .onNodeWithText("Showing cached diff", substring = true)
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("Couldn't load", substring = true)
            .assertDoesNotExist()

        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(1, diffRetries)
        assertEquals(0, metadataRetries)
    }

    @Test
    fun metadataErrorPill_hiddenWhenPrimaryDiffContentIsNotVisible() {
        composeRule.setContent {
            LitHubTheme {
                DiffTopStatusPill(
                    loadState = LoadState.Error("Failed", GitHubError.NoInternet),
                    hasVisibleDiffContent = false,
                    metadataErrors =
                        DiffMetadataErrors(
                            reviewThreadsError = GitHubError.Timeout,
                        ),
                    onRetryDiff = {},
                    onRetryMetadata = {},
                )
            }
        }

        composeRule
            .onNodeWithText("Couldn't load", substring = true)
            .assertDoesNotExist()
        composeRule
            .onNodeWithText("Retry")
            .assertDoesNotExist()
    }
}
