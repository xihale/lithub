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

        assertEquals(
            listOf(
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
                "repo:octocat/hello-world",
            ),
            routed,
        )
    }

    @Test
    fun `ignores malformed repoFullName without crashing`() {
        val routed = mutableListOf<String>()
        listOf("", "noslash", "/onlyrepo", "onlyowner/", " / ").forEach { badRepo ->
            assertNull(eventWith(EventTarget.Repository, repoFullName = badRepo).repoOwnerAndName())
            eventWith(EventTarget.PullRequest(number = 1), repoFullName = badRepo).dispatchTarget(
                onOpenRepo = { o, r -> routed += "repo:$o/$r" },
                onOpenPr = { full, num, _ -> routed += "pr:$full#$num" },
            )
        }
        assertEquals(emptyList<String>(), routed)
    }
}
