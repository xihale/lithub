package com.lithub.android.core.data

import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.FollowingFeedProcessor
import com.lithub.android.core.model.GitHubEventItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class FollowingFeedFilterTest {
    private fun event(
        id: String,
        type: String,
        actor: String,
        repo: String,
        summary: String,
        createdAt: String,
    ) = GitHubEventItem(
        id = id,
        type = type,
        actorLogin = actor,
        repoFullName = repo,
        summary = summary,
        createdAt = createdAt,
    )

    @Test
    fun `filters muted orgs repos and actors case-insensitively`() {
        val events =
            listOf(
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
                event(
                    "4",
                    "PushEvent",
                    "langyo",
                    "langyo/wowsp",
                    "pushed to main in langyo/wowsp",
                    "2026-12-18T09:00:00Z",
                ),
            )
        val prefs =
            FollowingFeedPreferences(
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
        val events =
            listOf(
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
        val events =
            listOf(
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
        val events =
            listOf(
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

    @Test
    fun `filterAndSort preserves tie-breaking for numeric ids, non-numeric ids, bad timestamps, and duplicates`() {
        val events =
            listOf(
                event("alpha", "PushEvent", "a", "org/repo", "pushed to main in org/repo", "2026-12-18T12:00:00Z"),
                event("zeta", "PushEvent", "a", "org/repo", "pushed to main in org/repo", "2026-12-18T12:00:00Z"),
                event("100", "PushEvent", "a", "org/repo", "pushed to main in org/repo", "2026-12-18T12:00:00Z"),
                event("20", "PushEvent", "a", "org/repo", "pushed to main in org/repo", "2026-12-18T12:00:00Z"),
                event("100", "PushEvent", "a", "org/repo", "duplicate id should be ignored", "2026-12-19T12:00:00Z"),
                event("50", "PushEvent", "a", "org/repo", "invalid timestamp", "not-a-timestamp"),
                event("bad-b", "PushEvent", "a", "org/repo", "blank timestamp", "   "),
                event("bad-a", "PushEvent", "a", "org/repo", "blank timestamp", ""),
                event("999", "PushEvent", "a", "org/repo", "newest", "2026-12-18T13:00:00Z"),
            )
        val prefs = FollowingFeedPreferences(hideStarForkNoise = false, collapseRepeatedEvents = false)

        val actual = FollowingFeedProcessor.filterAndSort(events, prefs)
        val expected = legacySort(events)

        assertEquals(expected.map { it.id }, actual.map { it.id })
        assertEquals(
            listOf("999", "100", "20", "zeta", "alpha", "50", "bad-b", "bad-a"),
            actual.map { it.id },
        )
    }

    @Test
    fun `precomputed filterAndSort matches legacy ordering and reduces sort runtime on 100-event feed`() {
        val events =
            List(100) { index ->
                // Pseudo-shuffled timestamps so sorting performs real comparisons
                val shuffled = (index * 37 + 13) % 100
                val hour = 10 + (shuffled / 60)
                val minute = shuffled % 60
                val second = (index * 19) % 60
                event(
                    id = (30_000_000_000L + ((index * 53) % 100)).toString(),
                    type = if (index % 2 == 0) "IssueCommentEvent" else "PushEvent",
                    actor = "actor${index % 15}",
                    repo = "org/repo${index % 10}",
                    summary =
                        if (index % 2 == 0) {
                            "commented on #${index + 1} in org/repo${index % 10}"
                        } else {
                            "pushed to main in org/repo${index % 10}"
                        },
                    createdAt = "2026-12-18T%02d:%02d:%02dZ".format(hour, minute, second),
                )
            }
        val prefs = FollowingFeedPreferences(hideStarForkNoise = false, collapseRepeatedEvents = false)

        // Verify exact ordering equivalence first
        val precomputedOrder = FollowingFeedProcessor.filterAndSort(events, prefs)
        val legacyOrder = legacySort(events)
        assertEquals(legacyOrder.map { it.id }, precomputedOrder.map { it.id })

        // Warm up JIT for both paths
        repeat(100) {
            FollowingFeedProcessor.filterAndSort(events, prefs)
            legacySort(events)
        }

        val iterations = 500
        val legacyStart = System.nanoTime()
        repeat(iterations) {
            legacySort(events)
        }
        val legacyDurationNs = System.nanoTime() - legacyStart

        val precomputedStart = System.nanoTime()
        repeat(iterations) {
            FollowingFeedProcessor.filterAndSort(events, prefs)
        }
        val precomputedDurationNs = System.nanoTime() - precomputedStart

        assertTrue(
            "Expected precomputed filterAndSort (${precomputedDurationNs / 1_000_000}ms) to be faster than " +
                "per-comparison Instant.parse sort (${legacyDurationNs / 1_000_000}ms) over $iterations runs",
            precomputedDurationNs < legacyDurationNs,
        )
    }

    private fun legacySort(events: List<GitHubEventItem>): List<GitHubEventItem> {
        val seen = HashSet<String>(events.size)
        return events
            .filter { seen.add(it.id) }
            .sortedWith(
                compareByDescending<GitHubEventItem> { item ->
                    val trimmed = item.createdAt.trim()
                    if (trimmed.isEmpty()) {
                        Long.MIN_VALUE
                    } else {
                        runCatching { Instant.parse(trimmed).toEpochMilli() }.getOrDefault(Long.MIN_VALUE)
                    }
                }.thenByDescending { it.id.toLongOrNull() ?: Long.MIN_VALUE }
                    .thenByDescending { it.id },
            )
    }
}
