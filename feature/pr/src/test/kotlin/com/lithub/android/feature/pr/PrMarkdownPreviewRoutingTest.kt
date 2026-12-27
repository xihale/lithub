package com.lithub.android.feature.pr

import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
class PrMarkdownPreviewRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun issueFloatingCommentBarPreview_routesLinksAndMentionsInApp() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                IssueFloatingCommentBar(
                    draft = "[Issue 11](https://github.com/xihale/lithub/issues/11)\n\n@octocat",
                    isPosting = false,
                    focusRequester = remember { FocusRequester() },
                    cursorToStartRequestId = 0,
                    onDraftChange = {},
                    onExpand = {},
                    onSend = {},
                    onOpenUrl = { openedUrls += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Issue 11").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@octocat").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/issues/11"), openedUrls)
        assertEquals(listOf("octocat"), clickedUsers)
    }

    @Test
    fun prActionFloatingDockPreview_routesLinksAndMentionsInApp() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                PrActionFloatingDock(
                    draft = "[PR 22](https://github.com/xihale/lithub/pull/22)\n\n@hubot",
                    isPosting = false,
                    focusRequester = remember { FocusRequester() },
                    cursorToStartRequestId = 0,
                    additions = 10,
                    deletions = 3,
                    changedFilesCount = 2,
                    viewerCanMerge = false,
                    viewerCanReview = false,
                    isViewerAuthor = true,
                    reviewDecision = null,
                    hasPendingReview = false,
                    pendingCommentCount = 0,
                    onDraftChange = {},
                    onExpand = {},
                    onSend = {},
                    onFilesClick = {},
                    onOpenReviewSheet = {},
                    onOpenMergeSheet = {},
                    onOpenUrl = { openedUrls += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PR 22").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@hubot").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/pull/22"), openedUrls)
        assertEquals(listOf("hubot"), clickedUsers)
    }

    @Test
    fun commentFullscreenComposerPreview_routesLinksAndMentionsInApp() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                CommentFullscreenComposer(
                    subtitle = "xihale/lithub #42",
                    draft = "[Issue 42](https://github.com/xihale/lithub/issues/42)\n\n@monalisa",
                    isPosting = false,
                    onDraftChange = {},
                    onCollapse = {},
                    onSend = {},
                    onOpenUrl = { openedUrls += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Issue 42").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@monalisa").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/issues/42"), openedUrls)
        assertEquals(listOf("monalisa"), clickedUsers)
    }

    @Test
    fun editCommentBottomSheetPreview_routesLinksAndMentionsInApp() {
        val openedUrls = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                EditCommentBottomSheet(
                    bodyDraft = "[Commit abc](https://github.com/xihale/lithub/commit/abcdef1)\n\n@defunkt",
                    isSaving = false,
                    hasUnsavedChanges = false,
                    showDiscardDialog = false,
                    onBodyChange = {},
                    onDismiss = {},
                    onKeepEditing = {},
                    onConfirmDiscard = {},
                    onSave = {},
                    onOpenUrl = { openedUrls += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Commit abc").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@defunkt").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/commit/abcdef1"), openedUrls)
        assertEquals(listOf("defunkt"), clickedUsers)
    }
}
