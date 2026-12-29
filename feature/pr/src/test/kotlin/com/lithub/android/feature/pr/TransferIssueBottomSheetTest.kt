package com.lithub.android.feature.pr

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.TransferableRepo
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TransferIssueBottomSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun transferIssueBottomSheet_emptySearchShowsOneTapResetAndRestoresRepos() {
        composeRule.setContent {
            LitHubTheme {
                TransferIssueBottomSheet(
                    owner = "xihale",
                    issueNumber = 42,
                    repos =
                        persistentListOf(
                            TransferableRepo(
                                id = "repo-1",
                                name = "lithub",
                                owner = "xihale",
                                description = "Android GitHub client",
                            ),
                        ),
                    isLoading = false,
                    errorMessage = null,
                    selectedRepoId = null,
                    createMissingLabels = true,
                    isTransferring = false,
                    onSelectRepo = {},
                    onCreateMissingLabelsChange = {},
                    onRetry = {},
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()

        composeRule.onNodeWithText("Search repositories…").performTextInput("missing")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No matching repositories").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Clear search").assertIsDisplayed()
        composeRule.onNodeWithText("Clear search").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
    }

    @Test
    fun transferIssueBottomSheet_disablesSearchFieldWhileTransferring() {
        composeRule.setContent {
            LitHubTheme {
                TransferIssueBottomSheet(
                    owner = "xihale",
                    issueNumber = 42,
                    repos = persistentListOf(),
                    isLoading = false,
                    errorMessage = null,
                    selectedRepoId = "repo-1",
                    createMissingLabels = true,
                    isTransferring = true,
                    onSelectRepo = {},
                    onCreateMissingLabelsChange = {},
                    onRetry = {},
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Search repositories…").assertIsNotEnabled()
    }
}
