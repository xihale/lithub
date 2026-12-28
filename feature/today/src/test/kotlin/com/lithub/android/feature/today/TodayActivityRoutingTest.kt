package com.lithub.android.feature.today

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.EventTarget
import com.lithub.android.core.model.NotificationCommentKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayActivityRoutingTest {
    private fun sampleEvent(
        target: EventTarget,
        repoFullName: String = "octocat/hello-world",
        targetRef: String = "#42",
    ) = ActivityEvent(
        id = "evt-1",
        actorLogin = "octocat",
        actionSummary = "updated",
        repoFullName = repoFullName,
        targetRef = targetRef,
        timestampRelative = "5m ago",
        target = target,
    )

    @Test
    fun `routes all typed ActivityEvent targets to matching callbacks`() {
        val routed = mutableListOf<String>()

        val dispatch: (ActivityEvent) -> Unit = { event ->
            dispatchActivityEventClick(
                event = event,
                onOpenPr = { repo, num -> routed += "pr-plain:$repo#$num" },
                onOpenIssue = { owner, repo, num -> routed += "issue-plain:$owner/$repo#$num" },
                onOpenRepo = { owner, name -> routed += "repo:$owner/$name" },
                onOpenPrComment = { repo, num, commentId -> routed += "pr:$repo#$num:$commentId" },
                onOpenIssueComment = { owner, repo, num, commentId ->
                    routed += "issue:$owner/$repo#$num:$commentId"
                },
                onOpenRelease = { owner, repo, tag, id -> routed += "release:$owner/$repo:$tag:$id" },
                onOpenCommit = { owner, repo, sha -> routed += "commit:$owner/$repo@$sha" },
                onOpenDiscussions = { owner, repo, num -> routed += "discussion:$owner/$repo:$num" },
                onOpenCodeBrowser = { owner, repo, ref -> routed += "code:$owner/$repo@$ref" },
            )
        }

        dispatch(sampleEvent(EventTarget.PullRequest(number = 99, commentId = 501L)))
        dispatch(sampleEvent(EventTarget.Issue(number = 42, commentId = 602L)))
        dispatch(sampleEvent(EventTarget.Release(releaseId = 77L, tagName = "v1.2.3")))
        dispatch(sampleEvent(EventTarget.Commit(sha = "abc1234")))
        dispatch(sampleEvent(EventTarget.Discussion(number = 12)))
        dispatch(sampleEvent(EventTarget.CodeBrowser(ref = "feature/events")))
        dispatch(sampleEvent(EventTarget.Repository, targetRef = "#42"))

        assertEquals(
            listOf(
                "pr:octocat/hello-world#99:501",
                "issue:octocat/hello-world#42:602",
                "release:octocat/hello-world:v1.2.3:77",
                "commit:octocat/hello-world@abc1234",
                "discussion:octocat/hello-world:12",
                "code:octocat/hello-world@feature/events",
                "repo:octocat/hello-world",
            ),
            routed,
        )
    }

    @Test
    fun `routes inline PR review comments to review callback and falls back when absent`() {
        val routed = mutableListOf<String>()
        val reviewEvent =
            sampleEvent(
                EventTarget.PullRequest(
                    number = 99,
                    commentId = 701L,
                    commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
                ),
            )
        val conversationEvent =
            sampleEvent(
                EventTarget.PullRequest(
                    number = 99,
                    commentId = 702L,
                    commentKind = NotificationCommentKind.ISSUE_COMMENT,
                ),
            )

        dispatchActivityEventClick(
            event = reviewEvent,
            onOpenPr = { repo, num -> routed += "pr-plain:$repo#$num" },
            onOpenIssue = { _, _, _ -> error("Unexpected issue navigation") },
            onOpenRepo = { _, _ -> error("Unexpected repo navigation") },
            onOpenPrComment = { repo, num, commentId -> routed += "pr:$repo#$num:$commentId" },
            onOpenPrReviewComment = { repo, num, reviewId -> routed += "pr-review:$repo#$num:$reviewId" },
        )
        dispatchActivityEventClick(
            event = conversationEvent,
            onOpenPr = { repo, num -> routed += "pr-plain:$repo#$num" },
            onOpenIssue = { _, _, _ -> error("Unexpected issue navigation") },
            onOpenRepo = { _, _ -> error("Unexpected repo navigation") },
            onOpenPrComment = { repo, num, commentId -> routed += "pr:$repo#$num:$commentId" },
            onOpenPrReviewComment = { repo, num, reviewId -> routed += "pr-review:$repo#$num:$reviewId" },
        )
        dispatchActivityEventClick(
            event = reviewEvent,
            onOpenPr = { repo, num -> routed += "pr-plain:$repo#$num" },
            onOpenIssue = { _, _, _ -> error("Unexpected issue navigation") },
            onOpenRepo = { _, _ -> error("Unexpected repo navigation") },
            onOpenPrComment = { repo, num, commentId -> routed += "pr:$repo#$num:$commentId" },
        )

        assertEquals(
            listOf(
                "pr-review:octocat/hello-world#99:701",
                "pr:octocat/hello-world#99:702",
                "pr:octocat/hello-world#99:701",
            ),
            routed,
        )
    }

    @Test
    fun `falls back to plain PR and Issue callbacks when comment callbacks are null`() {
        val openedIssues = mutableListOf<Triple<String, String, Int>>()
        val openedPrs = mutableListOf<Pair<String, Int>>()
        val openedRepos = mutableListOf<Pair<String, String>>()

        dispatchActivityEventClick(
            event = sampleEvent(EventTarget.Issue(number = 42, commentId = 100L)),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )
        dispatchActivityEventClick(
            event = sampleEvent(EventTarget.PullRequest(number = 99, commentId = 200L)),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )

        assertEquals(listOf(Triple("octocat", "hello-world", 42)), openedIssues)
        assertEquals(listOf("octocat/hello-world" to 99), openedPrs)
        assertTrue(openedRepos.isEmpty())
    }

    @Test
    fun `falls back to onOpenRepo when optional typed callbacks are omitted`() {
        val openedRepos = mutableListOf<Pair<String, String>>()

        listOf(
            EventTarget.Commit(sha = "abc1234"),
            EventTarget.Release(releaseId = 1L, tagName = "v1.0.0"),
            EventTarget.Discussion(number = 5),
            EventTarget.CodeBrowser(ref = "main"),
            EventTarget.PullRequest(number = 0),
            EventTarget.Issue(number = -1),
        ).forEach { target ->
            dispatchActivityEventClick(
                event = sampleEvent(target = target),
                onOpenPr = { _, _ -> error("Unexpected PR navigation for $target") },
                onOpenIssue = { _, _, _ -> error("Unexpected Issue navigation for $target") },
                onOpenRepo = { owner, name -> openedRepos += owner to name },
            )
        }

        assertEquals(List(6) { "octocat" to "hello-world" }, openedRepos)
    }

    @Test
    fun `no-ops safely when repoFullName is malformed`() {
        val malformedRepos = listOf("", "octocat", "a/b/c", "/hello-world", "octocat/")
        val targets =
            listOf(
                EventTarget.PullRequest(number = 42, commentId = 1L),
                EventTarget.Issue(number = 42, commentId = 2L),
                EventTarget.Commit(sha = "abc1234"),
                EventTarget.CodeBrowser(ref = "main"),
                EventTarget.Repository,
            )

        for (target in targets) {
            for (repoFullName in malformedRepos) {
                val routed = mutableListOf<String>()

                dispatchActivityEventClick(
                    event = sampleEvent(target = target, repoFullName = repoFullName),
                    onOpenPr = { repo, num -> routed += "pr:$repo#$num" },
                    onOpenIssue = { owner, repo, num -> routed += "issue:$owner/$repo#$num" },
                    onOpenRepo = { owner, name -> routed += "repo:$owner/$name" },
                    onOpenCommit = { owner, repo, sha -> routed += "commit:$owner/$repo@$sha" },
                    onOpenCodeBrowser = { owner, repo, ref -> routed += "code:$owner/$repo@$ref" },
                )

                assertTrue("Expected no navigation for $repoFullName and $target", routed.isEmpty())
            }
        }
    }
}
