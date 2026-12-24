package com.lithub.android.core.data

import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.FollowingFeedProcessor
import com.lithub.android.core.model.GitHubEventItem
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowingFeedFilterTest {

    private fun event(id: String, type: String, actor: String, repo: String, summary: String, createdAt: String) =
        GitHubEventItem(
            id = id,
            type = type,
            actorLogin = actor,
            repoFullName = repo,
            summary = summary,
            createdAt = createdAt,
        )

    @Test
    fun `filters muted orgs repos and actors case-insensitively`() {
        val events = listOf(
            event(
                "1",
                "IssueCommentEvent",
                "alice",
                "KDE/krita",
                "commented on #10 in KDE/krita",
                "2026-12-18T12:00:00Z",
            ),
            event(
                "2",
                "IssueCommentEvent",
                "bob",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/" +
                    "qwen-code",
                "2026-12-18T11:00:00Z",
            ),
            event(
                "3",
                "IssueCommentEvent",
                "qwen-code-review-bot",
                "other/repo",
                "commented on PR #1 in other/repo",
                "2026-12-18T10:00:00Z",
            ),
            event("4", "PushEvent", "langyo", "langyo/wowsp", "pushed to main in langyo/wowsp", "2026-12-18T09:00:00Z"),
        )
        val prefs = FollowingFeedPreferences(
            mutedOrgs = setOf("kde"),
            mutedRepos = setOf("qwenlm/qwen-code"),
            mutedActors = setOf("QWEN-CODE-REVIEW-BOT"),
            hideStarForkNoise = false,
            collapseRepeatedEvents = false,
        )

        val result = FollowingFeedProcessor.process(events, prefs)
        assertEquals(listOf("4"), result.map { it.event.id })
    }

    @Test
    fun `hides WatchEvent and ForkEvent when noise filter is enabled`() {
        val events = listOf(
            event(
                "1",
                "WatchEvent",
                "rynizx",
                "KDE/kirigami-gallery",
                "starred KDE/kirigami-gallery",
                "2026-12-18T16:56:10Z",
            ),
            event("2", "ForkEvent", "sm", "KDE/elisa", "forked KDE/elisa", "2026-12-18T15:11:48Z"),
            event(
                "3",
                "PullRequestEvent",
                "langyo",
                "celestia-island/hikari",
                "merged PR #2006 in " +
                    "celestia-island/hikari",
                "2026-12-18T16:38:05Z",
            ),
        )

        val filtered = FollowingFeedProcessor.process(events, FollowingFeedPreferences(hideStarForkNoise = true))
        assertEquals(listOf("3"), filtered.map { it.event.id })

        val unfiltered = FollowingFeedProcessor.process(events, FollowingFeedPreferences(hideStarForkNoise = false))
        assertEquals(listOf("1", "3", "2"), unfiltered.map { it.event.id })
    }

    @Test
    fun `sorts strictly by createdAt descending even when event IDs are out of order`() {
        val events = listOf(
            event(
                "30550256638",
                "PushEvent",
                "langyo",
                "langyo/wowsp",
                "pushed to fix-docs-drift in langyo/wowsp",
                "2026-12-17T16:53:22Z",
            ),
            event(
                "23993862121",
                "PullRequestReviewCommentEvent",
                "bot",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/qwen-code",
                "2026-12-18T03:47:24Z",
            ),
            event(
                "23994303849",
                "IssueCommentEvent",
                "bot",
                "QwenLM/qwen-code",
                "commented on #21316 in QwenLM/qwen-code",
                "2026-12-18T16:41:24Z",
            ),
        )

        val result = FollowingFeedProcessor.process(events, FollowingFeedPreferences(collapseRepeatedEvents = false))
        assertEquals(
            listOf("23994303849", "23993862121", "30550256638"),
            result.map { it.event.id },
        )
    }

    @Test
    fun `collapses repeated comment events on same PR into single summary item`() {
        val events = listOf(
            event(
                "23993862121",
                "PullRequestReviewCommentEvent",
                "qwen-code-review-bot",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/qwen-code",
                "2026-12-18T03:47:24Z",
            ),
            event(
                "23993861601",
                "PullRequestReviewCommentEvent",
                "qwen-code-review-bot",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/qwen-code",
                "2026-12-18T03:47:24Z",
            ),
            event(
                "23993861049",
                "PullRequestReviewCommentEvent",
                "qwen-code-review-bot",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/qwen-code",
                "2026-12-18T03:47:24Z",
            ),
            event(
                "23993860247",
                "PullRequestReviewCommentEvent",
                "qwen-code-review-bot",
                "QwenLM/qwen-code",
                "commented on PR #21154 in QwenLM/qwen-code",
                "2026-12-18T03:47:24Z",
            ),
            event(
                "23994248453",
                "IssueCommentEvent",
                "wenshao",
                "QwenLM/qwen-code",
                "commented on PR #21165 in " +
                    "QwenLM/qwen-code",
                "2026-12-18T16:40:55Z",
            ),
        )

        val result = FollowingFeedProcessor.process(events, FollowingFeedPreferences(collapseRepeatedEvents = true))
        assertEquals(2, result.size)
        assertEquals("23994248453", result[0].event.id)
        assertEquals(1, result[0].count)

        assertEquals("23993862121", result[1].event.id)
        assertEquals(4, result[1].count)
        assertEquals("commented 4 times on PR #21154 in QwenLM/qwen-code", result[1].summaryText)
    }
}
