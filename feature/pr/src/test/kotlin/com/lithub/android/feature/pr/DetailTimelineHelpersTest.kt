package com.lithub.android.feature.pr

import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.TimelineComment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTimelineHelpersTest {
    private fun comment(
        id: String,
        databaseId: Long = id.toLongOrNull() ?: 0L,
        authorLogin: String = "alice",
        body: String = "comment $id",
    ) = TimelineComment(
        id = id,
        authorLogin = authorLogin,
        body = body,
        createdAtRelative = "1h",
        databaseId = databaseId,
    )

    private fun event(
        id: String,
        type: String,
        body: String = "",
    ) = PrTimelineEvent(
        id = id,
        eventType = type,
        actorLogin = "alice",
        createdAt = "1h",
        body = body,
    )

    @Test
    fun partitionDetailTimeline_emptyInputs_returnsEmptyCollections() {
        val partition =
            partitionDetailTimeline(
                timelineEvents = emptyList(),
                comments = emptyList(),
                collapseLowSignal = false,
                dedupeClosedAfterMerged = false,
            )

        assertTrue(partition.commentsById.isEmpty())
        assertTrue(partition.commentsByDbId.isEmpty())
        assertTrue(partition.displayEvents.isEmpty())
        assertTrue(partition.primaryEvents.isEmpty())
        assertTrue(partition.lowSignalEvents.isEmpty())
        assertTrue(partition.commentedEventIds.isEmpty())
        assertTrue(partition.unmatchedComments.isEmpty())
    }

    @Test
    fun partitionDetailTimeline_dedupeClosedAfterMerged_filtersOnlyWhenEnabled() {
        val events =
            listOf(
                event("1", "closed"),
                event("2", "reopened"),
                event("3", "merged"),
                event("4", "closed"),
                event("5", "unsupported_custom_event"),
            )

        val prPartition =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = emptyList(),
                collapseLowSignal = false,
                dedupeClosedAfterMerged = true,
            )
        assertEquals(listOf("1", "2", "3"), prPartition.displayEvents.map { it.id })

        val issuePartition =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = emptyList(),
                collapseLowSignal = false,
                dedupeClosedAfterMerged = false,
            )
        assertEquals(listOf("1", "2", "3", "4"), issuePartition.displayEvents.map { it.id })
    }

    @Test
    fun partitionDetailTimeline_lowSignalAndUnmatchedComments_partitionedCorrectly() {
        val comments =
            listOf(
                comment(id = "node-1", databaseId = 101L),
                comment(id = "node-2", databaseId = 202L),
                comment(id = "node-3", databaseId = 303L),
            )
        val events =
            listOf(
                event("node-1", "commented"),
                event("ev-label", "labeled"),
                event("202", "commented"),
                event("ev-assign", "assigned"),
            )

        val collapsed =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = comments,
                collapseLowSignal = true,
                dedupeClosedAfterMerged = true,
            )
        assertEquals(listOf("node-1", "202"), collapsed.primaryEvents.map { it.id })
        assertEquals(listOf("ev-label", "ev-assign"), collapsed.lowSignalEvents.map { it.id })
        assertEquals(setOf("node-1", "202"), collapsed.commentedEventIds)
        assertEquals(listOf("node-3"), collapsed.unmatchedComments.map { it.id })

        val expanded =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = comments,
                collapseLowSignal = false,
                dedupeClosedAfterMerged = false,
            )
        assertEquals(4, expanded.primaryEvents.size)
        assertTrue(expanded.lowSignalEvents.isEmpty())
        assertEquals(listOf("node-3"), expanded.unmatchedComments.map { it.id })
    }

    @Test
    fun calculateTargetCommentOffsetFromEnd_invalidTarget_returnsNull() {
        val comments = listOf(comment("100", 100L))
        val partition =
            partitionDetailTimeline(emptyList(), comments, collapseLowSignal = false, dedupeClosedAfterMerged = false)

        assertNull(
            calculateTargetCommentOffsetFromEnd(
                null,
                partition,
                comments,
                useTimelineBranch = false,
                timelineEventsExpanded = false,
            ),
        )
        assertNull(
            calculateTargetCommentOffsetFromEnd(
                0L,
                partition,
                comments,
                useTimelineBranch = false,
                timelineEventsExpanded = false,
            ),
        )
        assertNull(
            calculateTargetCommentOffsetFromEnd(
                -5L,
                partition,
                comments,
                useTimelineBranch = false,
                timelineEventsExpanded = false,
            ),
        )
    }

    @Test
    fun calculateTargetCommentOffsetFromEnd_timelineBranch_accountsForLowSignalAndUnmatched() {
        val comments =
            listOf(
                comment(id = "node-1", databaseId = 101L),
                comment(id = "node-2", databaseId = 202L),
                comment(id = "node-3", databaseId = 303L),
            )
        val events =
            listOf(
                event("ev-commit", "committed"),
                event("node-1", "commented"),
                event("ev-label", "labeled"),
                event("ev-assign", "assigned"),
                event("202", "commented"),
            )
        val partition =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = comments,
                collapseLowSignal = true,
                dedupeClosedAfterMerged = true,
            )
        // primaryEvents = [ev-commit (0), node-1 (1), 202 (2)] (size 3)
        // lowSignalEvents = [ev-label, ev-assign] (size 2)
        // unmatchedComments = [node-3 (0)] (size 1)

        // When lowSignal is collapsed: lowSignalTrailingCount = 1
        // For node-1 (dbId 101, primaryIdx = 1): (3 - 1) + 1 + 1 = 4
        assertEquals(
            4,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 101L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )

        // When lowSignal is expanded: lowSignalTrailingCount = 1 + 2 = 3
        // For node-1 (dbId 101, primaryIdx = 1): (3 - 1) + 3 + 1 = 6
        assertEquals(
            6,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 101L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = true,
            ),
        )

        // For unmatched comment node-3 (dbId 303, unmatchedIdx = 0): 1 - 0 = 1
        assertEquals(
            1,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 303L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )

        // For missing target comment
        assertNull(
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 999L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )
    }

    @Test
    fun calculateTargetCommentOffsetFromEnd_matchesReviewedEventsAndRejectsInvalidIds() {
        val comments = listOf(comment(id = "node-1", databaseId = 101L))
        val events =
            listOf(
                event("node-1", "commented"),
                event("ev-label", "labeled"),
                event("555001", "reviewed"),
                event("reviewed-fallback", "reviewed"),
                event("0", "reviewed"),
                event("555002", "REVIEWED"),
            )
        val partition =
            partitionDetailTimeline(
                timelineEvents = events,
                comments = comments,
                collapseLowSignal = true,
                dedupeClosedAfterMerged = true,
            )
        // primaryEvents = [node-1 (0), 555001 (1), reviewed-fallback (2), 0 (3), 555002 (4)] (size 5)
        // lowSignalEvents = [ev-label] (size 1) -> collapsed trailing = 1, expanded trailing = 2

        assertEquals(
            5,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 555001L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )
        assertEquals(
            6,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 555001L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = true,
            ),
        )
        assertEquals(
            2,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 555002L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )
        assertNull(
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 0L,
                partition = partition,
                comments = comments,
                useTimelineBranch = true,
                timelineEventsExpanded = false,
            ),
        )
    }

    @Test
    fun matchesReviewedTarget_matchesOnlyPositiveNumericReviewedEvents() {
        assertTrue(event("555001", "reviewed").matchesReviewedTarget(555001L))
        assertTrue(!event("555001", "commented").matchesReviewedTarget(555001L))
        assertTrue(!event("reviewed-fallback", "reviewed").matchesReviewedTarget(555001L))
        assertTrue(!event("0", "reviewed").matchesReviewedTarget(0L))
    }

    @Test
    fun calculateTargetCommentOffsetFromEnd_useTimelineBranchDivergence_preserved() {
        // Timeline contains only an unsupported event:
        // raw timelineEvents.isNotEmpty() == true (PR branch), while displayEvents.isNotEmpty() == false (Issue
        // branch).
        val rawEvents = listOf(event("u1", "unsupported_event"))
        val comments =
            listOf(
                comment(id = "10", databaseId = 10L),
                comment(id = "20", databaseId = 20L),
            )
        val partition =
            partitionDetailTimeline(
                timelineEvents = rawEvents,
                comments = comments,
                collapseLowSignal = false,
                dedupeClosedAfterMerged = true,
            )
        assertTrue(partition.displayEvents.isEmpty())
        assertEquals(2, partition.unmatchedComments.size)

        // PR branch (useTimelineBranch = true) looks up in unmatchedComments -> 2 - 0 = 2
        assertEquals(
            2,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 10L,
                partition = partition,
                comments = comments,
                useTimelineBranch = rawEvents.isNotEmpty(),
                timelineEventsExpanded = false,
            ),
        )

        // Issue branch (useTimelineBranch = false) looks up in comments -> 2 - 1 = 1
        assertEquals(
            1,
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = 20L,
                partition = partition,
                comments = comments,
                useTimelineBranch = partition.displayEvents.isNotEmpty(),
                timelineEventsExpanded = false,
            ),
        )
    }

    @Test
    fun partitionDetailTimeline_totalCommentCount_countsTimelineAndUnmatchedCommentsWithoutDoubleCounting() {
        val timelineOnly =
            partitionDetailTimeline(
                timelineEvents =
                    listOf(
                        event("101", "commented", body = "First"),
                        event("ev-label", "labeled"),
                        event("102", "commented", body = "Second"),
                    ),
                comments = emptyList(),
                collapseLowSignal = true,
                dedupeClosedAfterMerged = true,
            )
        assertEquals(2, timelineOnly.totalCommentCount)
        assertTrue(timelineOnly.unmatchedComments.isEmpty())

        val withNewlyPostedLocalComment =
            partitionDetailTimeline(
                timelineEvents =
                    listOf(
                        event("101", "commented", body = "First"),
                        event("102", "commented", body = "Second"),
                    ),
                comments =
                    listOf(
                        comment(id = "102", databaseId = 102L, body = "Second"),
                        comment(id = "103", databaseId = 103L, body = "Just posted"),
                    ),
                collapseLowSignal = false,
                dedupeClosedAfterMerged = false,
            )
        assertEquals(3, withNewlyPostedLocalComment.totalCommentCount)
        assertEquals(listOf("103"), withNewlyPostedLocalComment.unmatchedComments.map { it.id })

        val activityOnly =
            partitionDetailTimeline(
                timelineEvents = listOf(event("ev-1", "labeled"), event("ev-2", "assigned")),
                comments = emptyList(),
                collapseLowSignal = false,
                dedupeClosedAfterMerged = false,
            )
        assertEquals(0, activityOnly.totalCommentCount)
    }

    @Test
    fun prTimelineEvent_toTimelineComment_preservesRoleReactionsAndViewerReactions() {
        val timelineEvent =
            PrTimelineEvent(
                id = "505",
                eventType = "commented",
                actorLogin = "octocat",
                actorAvatarUrl = "https://avatars.example/octocat.png",
                createdAt = "2026-04-01T10:00:00Z",
                body = "Ship it!",
                authorRole = "Maintainer",
                reactions = mapOf("+1" to 4, "rocket" to 2),
                viewerReactions = setOf("+1"),
            )

        val mapped = timelineEvent.toTimelineComment()
        assertEquals("505", mapped.id)
        assertEquals(505L, mapped.databaseId)
        assertEquals("octocat", mapped.authorLogin)
        assertEquals("https://avatars.example/octocat.png", mapped.authorAvatarUrl)
        assertEquals("Maintainer", mapped.authorRole)
        assertEquals("Ship it!", mapped.body)
        assertEquals("2026-04-01T10:00:00Z", mapped.createdAtRelative)
        assertEquals(mapOf("+1" to 4, "rocket" to 2), mapped.reactions)
        assertEquals(setOf("+1"), mapped.viewerReactions)
    }
}
