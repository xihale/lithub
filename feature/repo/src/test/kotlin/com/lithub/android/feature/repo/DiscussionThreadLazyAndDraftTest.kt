package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiscussionThreadLazyAndDraftTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun flattenDiscussionThreadRows_preservesOrderFlagsAndSkipsEmptyReplies() {
        assertTrue(flattenDiscussionThreadRows(emptyList()).isEmpty())

        val unansweredNoReplies =
            DiscussionComment(
                id = "c1",
                authorLogin = "alice",
                body = "No replies here",
            )
        val answeredWithReplies =
            DiscussionComment(
                id = "c2",
                authorLogin = "bob",
                body = "Accepted answer",
                isAnswer = true,
                replies =
                    listOf(
                        DiscussionComment(id = "r1", authorLogin = "carol", body = "First"),
                        DiscussionComment(id = "r2", authorLogin = "dave", body = "Middle"),
                        DiscussionComment(id = "r3", authorLogin = "erin", body = "Last"),
                    ),
            )

        val rows = flattenDiscussionThreadRows(listOf(unansweredNoReplies, answeredWithReplies))

        assertEquals(7, rows.size)

        val firstComment = rows[0] as DiscussionThreadRow.Comment
        assertEquals("c1", firstComment.comment.id)
        assertFalse(firstComment.hasReplies)
        assertEquals("comment_c1", firstComment.key)
        assertEquals("discussion_comment", firstComment.contentType)

        val firstDivider = rows[1] as DiscussionThreadRow.Divider
        assertEquals("c1", firstDivider.afterCommentId)
        assertEquals("divider_c1", firstDivider.key)
        assertEquals("discussion_divider", firstDivider.contentType)

        val secondComment = rows[2] as DiscussionThreadRow.Comment
        assertEquals("c2", secondComment.comment.id)
        assertTrue(secondComment.hasReplies)

        val reply1 = rows[3] as DiscussionThreadRow.Reply
        assertEquals("c2", reply1.parentCommentId)
        assertEquals("r1", reply1.reply.id)
        assertTrue(reply1.isParentAnswer)
        assertTrue(reply1.isFirstReply)
        assertFalse(reply1.isLastReply)
        assertEquals("reply_c2_r1", reply1.key)
        assertEquals("discussion_reply", reply1.contentType)

        val reply2 = rows[4] as DiscussionThreadRow.Reply
        assertFalse(reply2.isFirstReply)
        assertFalse(reply2.isLastReply)

        val reply3 = rows[5] as DiscussionThreadRow.Reply
        assertFalse(reply3.isFirstReply)
        assertTrue(reply3.isLastReply)

        val secondDivider = rows[6] as DiscussionThreadRow.Divider
        assertEquals("c2", secondDivider.afterCommentId)
    }

    @Test
    fun flattenDiscussionThreadRows_prefixesKeysSoIdenticalCommentAndReplyIdsDoNotCollide() {
        val comment =
            DiscussionComment(
                id = "shared-id",
                authorLogin = "alice",
                body = "Parent",
                replies =
                    listOf(
                        DiscussionComment(
                            id = "shared-id",
                            authorLogin = "bob",
                            body = "Reply with same raw id",
                        ),
                    ),
            )

        val rows = flattenDiscussionThreadRows(listOf(comment))
        val keys = rows.map { it.key }

        assertEquals(listOf("comment_shared-id", "reply_shared-id_shared-id", "divider_shared-id"), keys)
        assertEquals(keys.size, keys.toSet().size)
    }

    private fun sampleDiscussionState(
        comments: List<DiscussionComment>,
        number: Int = 10,
        title: String = "Discussion $number",
        body: String = "Opening body",
    ): RepoDiscussionsUiState {
        val detail =
            DiscussionDetail(
                summary =
                    DiscussionSummary(
                        id = "d$number",
                        number = number,
                        title = title,
                        authorLogin = "alice",
                        createdAt = "2026-12-24T08:00:00Z",
                    ),
                body = body,
                comments = comments,
            )
        return RepoDiscussionsUiState(
            owner = "xihale",
            repo = "lithub",
            activeDiscussionNumber = number,
            activeDetail = detail,
        )
    }

    private fun setObservedDiscussionContent(
        uiState: RepoDiscussionsUiState,
        composedCounts: MutableMap<String, Int>,
        containerModifier: Modifier = Modifier.fillMaxSize(),
    ) {
        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(
                    LocalDiscussionItemCompositionObserver provides { key ->
                        composedCounts[key] = (composedCounts[key] ?: 0) + 1
                    },
                ) {
                    Box(modifier = containerModifier) {
                        DiscussionDetailBody(
                            owner = "xihale",
                            repo = "lithub",
                            uiState = uiState,
                            onRetry = {},
                            onReplyTo = {},
                            onToggleMarkAsAnswer = {},
                            onSubmitComment = { _, _ -> },
                            onUserClick = {},
                            onLinkClick = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun discussionDetailBody_lazyColumnDoesNotComposeOffscreenRepliesUpfront() {
        val composedCounts = mutableMapOf<String, Int>()
        val replies =
            List(25) { index ->
                DiscussionComment(
                    id = "r$index",
                    authorLogin = "user$index",
                    body = "Reply body number $index with enough content to take vertical space in the viewport.",
                    createdAt = "2026-12-24T09:00:00Z",
                )
            }
        val uiState =
            sampleDiscussionState(
                title = "Long thread performance",
                comments =
                    listOf(
                        DiscussionComment(
                            id = "c1",
                            authorLogin = "bob",
                            body = "Parent comment",
                            createdAt = "2026-12-24T08:30:00Z",
                            replies = replies,
                        ),
                    ),
            )

        setObservedDiscussionContent(
            uiState = uiState,
            composedCounts = composedCounts,
            containerModifier = Modifier.size(width = 360.dp, height = 360.dp),
        )
        composeRule.waitForIdle()

        val composedReplyKeys = composedCounts.keys.filter { it.startsWith("reply_") }
        assertTrue("Expected parent comment to be composed", composedCounts.containsKey("comment_c1"))
        assertTrue(
            "Expected far off-screen replies to stay uncomposed upfront, but composed: $composedReplyKeys",
            composedReplyKeys.size < replies.size,
        )
        assertFalse(
            "Expected last reply r24 not to be composed in initial viewport",
            composedCounts.containsKey("reply_r24"),
        )
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h915dp")
    fun discussionDetailBody_typingInComposerDoesNotRecomposeVisibleCommentsOrReplies() {
        val composedCounts = mutableMapOf<String, Int>()
        val uiState =
            sampleDiscussionState(
                title = "Draft isolation test",
                body = "Short body",
                comments =
                    listOf(
                        DiscussionComment(
                            id = "c1",
                            authorLogin = "bob",
                            body = "Visible comment",
                            createdAt = "2026-12-24T08:30:00Z",
                            replies =
                                listOf(
                                    DiscussionComment(
                                        id = "r1",
                                        authorLogin = "carol",
                                        body = "Visible reply",
                                        createdAt = "2026-12-24T08:45:00Z",
                                    ),
                                ),
                        ),
                    ),
            )

        setObservedDiscussionContent(
            uiState = uiState,
            composedCounts = composedCounts,
            containerModifier = Modifier.size(width = 360.dp, height = 900.dp),
        )
        composeRule.waitForIdle()
        val initialCommentCompositions = composedCounts["comment_c1"] ?: 0
        val initialReplyCompositions = composedCounts["reply_r1"] ?: 0
        assertTrue("Expected visible comment to compose initially", initialCommentCompositions > 0)
        assertTrue("Expected visible reply to compose initially", initialReplyCompositions > 0)

        val composerField = composeRule.onNode(hasSetTextAction())
        listOf("H", "e", "l", "l", "o").forEach { char ->
            composerField.performTextInput(char)
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithText("Hello").assertIsDisplayed()
        assertEquals(initialCommentCompositions, composedCounts["comment_c1"])
        assertEquals(initialReplyCompositions, composedCounts["reply_r1"])
    }

    @Test
    fun discussionDetailBody_resetsDraftWhenDiscussionChangesAndClearsOnSubmit() {
        var activeNumber by mutableIntStateOf(10)
        val submittedDrafts = mutableListOf<String>()

        composeRule.setContent {
            val detail =
                DiscussionDetail(
                    summary =
                        DiscussionSummary(
                            id = "d$activeNumber",
                            number = activeNumber,
                            title = "Discussion $activeNumber",
                            authorLogin = "alice",
                            createdAt = "2026-12-24T08:00:00Z",
                        ),
                    body = "Body $activeNumber",
                )
            val uiState =
                RepoDiscussionsUiState(
                    owner = "xihale",
                    repo = "lithub",
                    activeDiscussionNumber = activeNumber,
                    activeDetail = detail,
                )
            LitHubTheme {
                DiscussionDetailBody(
                    owner = "xihale",
                    repo = "lithub",
                    uiState = uiState,
                    onRetry = {},
                    onReplyTo = {},
                    onToggleMarkAsAnswer = {},
                    onSubmitComment = { draft, clearDraft ->
                        submittedDrafts += draft
                        clearDraft()
                    },
                    onUserClick = {},
                    onLinkClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("Draft for 10")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Draft for 10").assertIsDisplayed()

        composeRule.runOnIdle { activeNumber = 11 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Draft for 10").assertDoesNotExist()

        composeRule.onNode(hasSetTextAction()).performTextInput("Reply for 11")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Send").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Reply for 11"), submittedDrafts)
        composeRule.onNodeWithText("Reply for 11").assertDoesNotExist()
    }
}
