package com.lithub.android.feature.user

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ZenModeConfig
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserProfileRepoAndTabHelpersTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun starredTabItems_contentWithError_showsOwnerInlineStatusPillAndRetries() {
        var retryClicks = 0
        val clickedRepos = mutableListOf<Pair<String, String>>()
        val starredRepos =
            persistentListOf(
                RepoSummary(
                    id = "42",
                    owner = "square",
                    name = "okhttp",
                    description = "Square HTTP client",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFFL,
                    starsCount = 45000,
                    forksCount = 9100,
                    openIssuesCount = 120,
                    openPrsCount = 15,
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    starredTabItems(
                        starredRepos = starredRepos,
                        isLoading = false,
                        errorMessage = GitHubError.CustomMessage("Could not refresh starred repositories"),
                        onRetry = { retryClicks++ },
                        onRepoClick = { owner, repo -> clickedRepos += owner to repo },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Could not refresh starred repositories").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)

        composeRule.onNodeWithText("square/okhttp").assertIsDisplayed().performClick()
        assertEquals(listOf("square" to "okhttp"), clickedRepos)
    }

    @Test
    fun starredTabItems_empty_showsEmptyStateCopy() {
        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    starredTabItems(
                        starredRepos = persistentListOf(),
                        isLoading = false,
                        errorMessage = null,
                        onRetry = {},
                        onRepoClick = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithText("No starred repositories").assertIsDisplayed()
        composeRule.onNodeWithText("Repositories starred by this user will appear here.").assertIsDisplayed()
    }

    @Test
    fun userProfileTabStrip_displaysRepoCountAndInvokesTabSelection() {
        val selectedTabs = mutableListOf<UserProfileTab>()

        composeRule.setContent {
            LitHubTheme {
                UserProfileTabStrip(
                    selectedTab = UserProfileTab.OVERVIEW,
                    publicRepos = 1250,
                    onSelectTab = { selectedTabs += it },
                )
            }
        }

        composeRule.onNodeWithText("1.2k").assertIsDisplayed()
        composeRule.onNodeWithText(UserProfileTab.STARRED.label).assertIsDisplayed().performClick()
        assertEquals(listOf(UserProfileTab.STARRED), selectedTabs)
    }

    @Test
    fun userProfileTabStrip_hidesZeroRepoCountBadge() {
        composeRule.setContent {
            LitHubTheme {
                UserProfileTabStrip(
                    selectedTab = UserProfileTab.OVERVIEW,
                    publicRepos = 0,
                    onSelectTab = {},
                )
            }
        }

        composeRule.onNodeWithText(UserProfileTab.REPOSITORIES.label).assertIsDisplayed()
        composeRule.onNodeWithText("0").assertDoesNotExist()
    }

    @Test
    fun socialTabContent_switchesSegmentsAndPreservesSegmentToggleTag() {
        val selectedSegments = mutableListOf<UserSocialSegment>()

        composeRule.setContent {
            LitHubTheme(zenMode = ZenModeConfig(enabled = false)) {
                SocialTabContent(
                    segment = UserSocialSegment.FOLLOWERS,
                    followersCount = 12,
                    followingCount = 34,
                    followers = persistentListOf(),
                    isLoadingFollowers = false,
                    followersError = null,
                    following = persistentListOf(),
                    isLoadingFollowing = false,
                    followingError = null,
                    onSelectSegment = { selectedSegments += it },
                    onRetry = {},
                    onUserClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("social_segment_toggle").assertIsDisplayed()
        composeRule.onNodeWithText("12").assertIsDisplayed()
        composeRule.onNodeWithText("34").assertIsDisplayed()
        composeRule.onNodeWithText(UserSocialSegment.FOLLOWING.label).assertIsDisplayed().performClick()
        assertEquals(listOf(UserSocialSegment.FOLLOWING), selectedSegments)
    }

    @Test
    fun socialTabContent_hideSocialMetrics_hidesCounts() {
        composeRule.setContent {
            LitHubTheme(zenMode = ZenModeConfig(enabled = true, hideSocialMetrics = true)) {
                SocialTabContent(
                    segment = UserSocialSegment.FOLLOWERS,
                    followersCount = 12,
                    followingCount = 34,
                    followers = persistentListOf(),
                    isLoadingFollowers = false,
                    followersError = null,
                    following = persistentListOf(),
                    isLoadingFollowing = false,
                    followingError = null,
                    onSelectSegment = {},
                    onRetry = {},
                    onUserClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("social_segment_toggle").assertIsDisplayed()
        composeRule.onNodeWithText("12").assertDoesNotExist()
        composeRule.onNodeWithText("34").assertDoesNotExist()
    }
}
