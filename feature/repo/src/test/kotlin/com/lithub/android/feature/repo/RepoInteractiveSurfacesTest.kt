package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.ZenModeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoInteractiveSurfacesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun discussionListRow_authorClickOpensProfileWhileCardClickOpensDiscussion() {
        val clickedUsers = mutableListOf<String>()
        var cardClicks = 0

        val validDiscussion =
            DiscussionSummary(
                id = "d1",
                number = 42,
                title = "Roadmap Q4",
                authorLogin = "octocat",
                createdAt = "2026-12-24T09:00:00Z",
            )
        val ghostDiscussion =
            DiscussionSummary(
                id = "d2",
                number = 43,
                title = "Deleted Author Thread",
                authorLogin = "ghost",
                createdAt = "2026-12-24T09:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                Column {
                    DiscussionListRow(
                        discussion = validDiscussion,
                        onClick = { cardClicks++ },
                        onUserClick = { clickedUsers += it },
                    )
                    DiscussionListRow(
                        discussion = ghostDiscussion,
                        onClick = { cardClicks++ },
                        onUserClick = { clickedUsers += it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("octocat").performClick()
        assertEquals(listOf("octocat"), clickedUsers)
        assertEquals(0, cardClicks)

        composeRule.onNodeWithText("Roadmap Q4").performClick()
        assertEquals(1, cardClicks)

        composeRule.onNodeWithText("ghost").performClick()
        assertEquals(listOf("octocat"), clickedUsers)
    }

    @Test
    fun discussionDetailHeaderCommentAndReply_authorClicksOpenProfileAndGuardGhost() {
        val clickedUsers = mutableListOf<String>()

        val detail =
            DiscussionDetail(
                summary =
                    DiscussionSummary(
                        id = "d1",
                        number = 10,
                        title = "Compose Architecture",
                        authorLogin = "alice",
                        createdAt = "2026-12-24T08:00:00Z",
                    ),
                body = "Details",
            )
        val comment =
            DiscussionComment(
                id = "c1",
                authorLogin = "bob",
                body = "Looks good",
                createdAt = "2026-12-24T09:00:00Z",
                replies =
                    listOf(
                        DiscussionComment(
                            id = "r1",
                            authorLogin = "carol",
                            body = "Agreed",
                            createdAt = "2026-12-24T09:30:00Z",
                        ),
                        DiscussionComment(
                            id = "r2",
                            authorLogin = "",
                            body = "Anonymous reply",
                            createdAt = "2026-12-24T09:45:00Z",
                        ),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                Column {
                    DiscussionDetailHeader(
                        detail = detail,
                        onUserClick = { clickedUsers += it },
                    )
                    DiscussionCommentItem(
                        owner = "xihale",
                        repo = "lithub",
                        comment = comment,
                        canToggleAnswer = false,
                        isMarkingAnswer = false,
                        onReply = {},
                        onToggleAnswer = {},
                        onUserClick = { clickedUsers += it },
                        onLinkClick = {},
                    )
                    comment.replies.forEach { reply ->
                        DiscussionReplyItem(
                            owner = "xihale",
                            repo = "lithub",
                            reply = reply,
                            onUserClick = { clickedUsers += it },
                            onLinkClick = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("alice").performClick()
        composeRule.onNodeWithText("bob").performClick()
        composeRule.onNodeWithText("carol").performClick()
        composeRule.onNodeWithText("ghost").performClick()

        assertEquals(listOf("alice", "bob", "carol"), clickedUsers)
    }

    @Test
    fun repoHeroCard_topicChipClicksInvokeCallbackAndIgnoreBlankTopics() {
        val clickedTopics = mutableListOf<String>()

        val repo =
            RepoSummary(
                id = "r1",
                owner = "xihale",
                name = "lithub",
                description = "Native Android GitHub client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 100,
                forksCount = 10,
                openIssuesCount = 5,
                openPrsCount = 2,
            )

        composeRule.setContent {
            LitHubTheme(zenMode = ZenModeConfig.Off) {
                RepoHeroCard(
                    repo = repo,
                    activeBranch = "main",
                    licenseName = "MIT",
                    topics = listOf("kotlin", "   ", "jetpack-compose"),
                    watchState = RepoWatchState.NOT_WATCHING,
                    watchersCount = 12,
                    isTogglingWatch = false,
                    isForking = false,
                    hasForked = false,
                    effectiveForksCount = 10,
                    onUserClick = {},
                    onOpenHomepage = {},
                    onTopicClick = { clickedTopics += it },
                    onOpenBranchSwitcher = {},
                    onToggleStar = {},
                    onWatchClick = {},
                    onForkClick = {},
                )
            }
        }

        composeRule.onNodeWithText("kotlin").performClick()
        composeRule.onNodeWithText("   ").performClick()
        composeRule.onNodeWithText("jetpack-compose").performClick()

        assertEquals(listOf("kotlin", "jetpack-compose"), clickedTopics)
    }

    @Test
    fun releaseCard_wiresAuthorTagBadgeBrowserButtonAndCardClickIndependently() {
        val clickedUsers = mutableListOf<String>()
        val clickedTags = mutableListOf<String>()
        val openedExternalUrls = mutableListOf<String>()
        var cardClicks = 0

        val release =
            ReleaseItem(
                id = "rel-1",
                tagName = "v1.4.0",
                name = "Spring Release",
                body = "Release notes",
                authorLogin = "octocat",
                publishedAt = "2026-12-24T08:00:00Z",
                htmlUrl = "https://github.com/xihale/lithub/releases/tag/v1.4.0",
            )

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalExternalUrlOpener provides { openedExternalUrls += it }) {
                    ReleaseCard(
                        release = release,
                        isLatest = true,
                        baseRawImageUrl = null,
                        baseWebUrl = null,
                        onDownloadAsset = {},
                        onOpenUrl = {},
                        onTagClick = { clickedTags += it },
                        onUserClick = { clickedUsers += it },
                        onClick = { cardClicks++ },
                    )
                }
            }
        }

        composeRule.onNodeWithText("v1.4.0").performClick()
        assertEquals(listOf("v1.4.0"), clickedTags)
        assertEquals(0, cardClicks)

        composeRule.onNodeWithText("octocat").performClick()
        assertEquals(listOf("octocat"), clickedUsers)
        assertEquals(0, cardClicks)

        composeRule.onNodeWithContentDescription("Open release in browser").performClick()
        assertEquals(listOf("https://github.com/xihale/lithub/releases/tag/v1.4.0"), openedExternalUrls)
        assertEquals(0, cardClicks)

        composeRule.onNodeWithText("Spring Release").performClick()
        assertEquals(1, cardClicks)
    }

    @Test
    fun releaseTagBadgesRowAndDetailSheet_guardDraftReleaseAndGhostAuthor() {
        val clickedTags = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        val draftRelease =
            ReleaseItem(
                id = "rel-draft",
                tagName = "v2.0.0-draft",
                name = "Draft Release",
                authorLogin = "ghost",
                isDraft = true,
                publishedAt = "2026-12-24T08:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                ReleaseDetailSheet(
                    release = draftRelease,
                    isLatest = false,
                    canManageReleases = false,
                    isDeleting = false,
                    baseRawImageUrl = null,
                    baseWebUrl = null,
                    onDownloadAsset = {},
                    onOpenUrl = {},
                    onTagClick = { clickedTags += it },
                    onUserClick = { clickedUsers += it },
                    onEdit = {},
                    onDelete = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onAllNodesWithText("v2.0.0-draft").filter(hasClickAction()).assertCountEquals(0)
        composeRule.onAllNodesWithText("v2.0.0-draft").onFirst().performClick()
        composeRule.onNodeWithText("ghost").performClick()

        assertTrue(clickedTags.isEmpty())
        assertTrue(clickedUsers.isEmpty())
    }

    @Test
    fun releaseDetailSheet_nonDraftTagAndValidAuthorInvokeCallbacks() {
        val clickedTags = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        val release =
            ReleaseItem(
                id = "rel-2",
                tagName = "v1.5.0",
                name = "Summer Release",
                authorLogin = "octocat",
                isDraft = false,
                publishedAt = "2026-12-24T08:00:00Z",
            )

        composeRule.setContent {
            LitHubTheme {
                ReleaseDetailSheet(
                    release = release,
                    isLatest = true,
                    canManageReleases = false,
                    isDeleting = false,
                    baseRawImageUrl = null,
                    baseWebUrl = null,
                    onDownloadAsset = {},
                    onOpenUrl = {},
                    onTagClick = { clickedTags += it },
                    onUserClick = { clickedUsers += it },
                    onEdit = {},
                    onDelete = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onAllNodesWithText("v1.5.0").filterToOne(hasClickAction()).performClick()
        composeRule.onNodeWithText("octocat").performClick()

        assertEquals(listOf("v1.5.0"), clickedTags)
        assertEquals(listOf("octocat"), clickedUsers)
    }
}
