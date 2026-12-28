package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EventTargetDispatchTest {
    private fun eventWith(
        target: EventTarget,
        repoFullName: String = "octocat/hello-world",
    ): GitHubEventItem =
        GitHubEventItem(
            id = "evt-1",
            type = "TestEvent",
            actorLogin = "octocat",
            repoFullName = repoFullName,
            summary = "summary",
            target = target,
        )

    private fun activityWith(
        target: EventTarget,
        repoFullName: String = "octocat/hello-world",
    ): ActivityEvent =
        ActivityEvent(
            id = "act-1",
            actorLogin = "octocat",
            actionSummary = "summary",
            repoFullName = repoFullName,
            targetRef = "main",
            timestampRelative = "5m",
            target = target,
        )

    @Test
    fun `dispatches each typed EventTarget to matching callback`() {
        val routed = mutableListOf<String>()
        val dispatch: (GitHubEventItem) -> Unit = { event ->
            event.dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
                onOpenIssue = { o, r, num, cId -> routed += "issue:$o/$r#$num:$cId" },
                onOpenRelease = { o, r, tag, id -> routed += "release:$o/$r:$tag:$id" },
                onOpenCommit = { o, r, sha -> routed += "commit:$o/$r@$sha" },
                onOpenDiscussions = { o, r, num -> routed += "discussions:$o/$r:$num" },
                onOpenCodeBrowser = { o, r, ref -> routed += "code:$o/$r@$ref" },
            )
        }

        dispatch(eventWith(EventTarget.PullRequest(number = 42, commentId = 99L)))
        dispatch(eventWith(EventTarget.Issue(number = 7, commentId = 12L)))
        dispatch(eventWith(EventTarget.Release(releaseId = 55L, tagName = "v1.2.3")))
        dispatch(eventWith(EventTarget.Commit(sha = "abc1234")))
        dispatch(eventWith(EventTarget.Discussion(number = 3)))
        dispatch(eventWith(EventTarget.Discussion(number = null)))
        dispatch(eventWith(EventTarget.Discussion(number = 0)))
        dispatch(eventWith(EventTarget.Discussion(number = -5)))
        dispatch(eventWith(EventTarget.CodeBrowser(ref = "feature/unified-routing")))
        dispatch(eventWith(EventTarget.Repository))

        assertEquals(
            listOf(
                "pr:octocat/hello-world#42:99",
                "issue:octocat/hello-world#7:12",
                "release:octocat/hello-world:v1.2.3:55",
                "commit:octocat/hello-world@abc1234",
                "discussions:octocat/hello-world:3",
                "discussions:octocat/hello-world:null",
                "discussions:octocat/hello-world:null",
                "discussions:octocat/hello-world:null",
                "code:octocat/hello-world@feature/unified-routing",
                "repo:octocat/hello-world",
            ),
            routed,
        )
    }

    @Test
    fun `ActivityEvent dispatchTarget shares EventTarget routing with GitHubEventItem`() {
        val routed = mutableListOf<String>()
        val dispatch: (ActivityEvent) -> Unit = { event ->
            event.dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
                onOpenIssue = { o, r, num, cId -> routed += "issue:$o/$r#$num:$cId" },
                onOpenRelease = { o, r, tag, id -> routed += "release:$o/$r:$tag:$id" },
                onOpenCommit = { o, r, sha -> routed += "commit:$o/$r@$sha" },
                onOpenDiscussions = { o, r, num -> routed += "discussions:$o/$r:$num" },
                onOpenCodeBrowser = { o, r, ref -> routed += "code:$o/$r@$ref" },
            )
        }

        dispatch(activityWith(EventTarget.PullRequest(number = 10, commentId = 500L)))
        dispatch(activityWith(EventTarget.Issue(number = 11, commentId = 600L)))
        dispatch(activityWith(EventTarget.Release(releaseId = 77L, tagName = "v2.0.0")))
        dispatch(activityWith(EventTarget.Commit(sha = "deadbeef")))
        dispatch(activityWith(EventTarget.Discussion(number = 8)))
        dispatch(activityWith(EventTarget.CodeBrowser(ref = "v2.0.0")))
        dispatch(activityWith(EventTarget.Repository))

        assertEquals(
            listOf(
                "pr:octocat/hello-world#10:500",
                "issue:octocat/hello-world#11:600",
                "release:octocat/hello-world:v2.0.0:77",
                "commit:octocat/hello-world@deadbeef",
                "discussions:octocat/hello-world:8",
                "code:octocat/hello-world@v2.0.0",
                "repo:octocat/hello-world",
            ),
            routed,
        )
    }

    @Test
    fun `falls back to repository when callbacks or identifiers are missing`() {
        val routed = mutableListOf<String>()

        eventWith(EventTarget.Commit(sha = "   ")).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenCommit = { o, r, sha -> routed += "commit:$o/$r@$sha" },
        )
        eventWith(EventTarget.Release(releaseId = null, tagName = "")).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenRelease = { o, r, _, _ -> routed += "release:$o/$r" },
        )
        eventWith(EventTarget.Discussion(number = 9)).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
        )
        eventWith(EventTarget.CodeBrowser(ref = "feature/new-branch")).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
        )
        eventWith(EventTarget.CodeBrowser(ref = "   ")).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenCodeBrowser = { o, r, ref -> routed += "code:$o/$r@$ref" },
        )

        assertEquals(
            listOf(
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
            ),
            routed,
        )
    }

    @Test
    fun `dispatches inline PR review comments to review callback and falls back cleanly`() {
        val routed = mutableListOf<String>()
        val reviewTarget =
            EventTarget.PullRequest(
                number = 42,
                commentId = 9001L,
                commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
            )
        val conversationTarget =
            EventTarget.PullRequest(
                number = 42,
                commentId = 9002L,
                commentKind = NotificationCommentKind.ISSUE_COMMENT,
            )
        val legacyTarget = EventTarget.PullRequest(number = 42, commentId = 9003L)

        listOf(reviewTarget, conversationTarget, legacyTarget).forEach { target ->
            eventWith(target).dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
                onOpenPrReviewComment = { full, num, rId -> routed += "pr-review:$full#$num:$rId" },
            )
        }
        activityWith(reviewTarget).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
            onOpenPrReviewComment = { full, num, rId -> routed += "pr-review:$full#$num:$rId" },
        )
        // Missing review callback falls back to PR conversation screen
        eventWith(reviewTarget).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
        )
        // Review kind with non-positive comment ID falls back to PR conversation screen
        eventWith(
            EventTarget.PullRequest(
                number = 42,
                commentId = 0L,
                commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
            ),
        ).dispatchTarget(
            onOpenRepo = { o, r -> routed += "repo:$o/$r" },
            onOpenPr = { full, num, cId -> routed += "pr:$full#$num:$cId" },
            onOpenPrReviewComment = { full, num, rId -> routed += "pr-review:$full#$num:$rId" },
        )

        assertEquals(
            listOf(
                "pr-review:octocat/hello-world#42:9001",
                "pr:octocat/hello-world#42:9002",
                "pr:octocat/hello-world#42:9003",
                "pr-review:octocat/hello-world#42:9001",
                "pr:octocat/hello-world#42:9001",
                "pr:octocat/hello-world#42:0",
            ),
            routed,
        )
    }

    @Test
    fun `ignores malformed repoFullName without crashing`() {
        val routed = mutableListOf<String>()
        listOf("", "noslash", "/onlyrepo", "onlyowner/", " / ", "a/b/c").forEach { badRepo ->
            assertNull(eventWith(EventTarget.Repository, repoFullName = badRepo).repoOwnerAndName())
            assertNull(activityWith(EventTarget.Repository, repoFullName = badRepo).repoOwnerAndName())
            eventWith(EventTarget.PullRequest(number = 1), repoFullName = badRepo).dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenPr = { full, num, _ -> routed += "pr:$full#$num" },
            )
            activityWith(EventTarget.CodeBrowser(ref = "main"), repoFullName = badRepo).dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenCodeBrowser = { o, r, ref -> routed += "code:$o/$r@$ref" },
            )
        }
        assertEquals(emptyList<String>(), routed)
    }
}
