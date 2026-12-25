package com.lithub.android.feature.today

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.ActivityTargetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayActivityRoutingTest {

    private fun sampleEvent(
        targetKind: ActivityTargetKind,
        repoFullName: String = "octocat/hello-world",
        targetRef: String = "#42",
    ) = ActivityEvent(
        id = "evt-1",
        actorLogin = "octocat",
        actionSummary = "updated",
        repoFullName = repoFullName,
        targetRef = targetRef,
        timestampRelative = "5m ago",
        targetKind = targetKind,
    )

    @Test
    fun `routes ISSUE activity event to onOpenIssue`() {
        val openedIssues = mutableListOf<Triple<String, String, Int>>()
        val openedPrs = mutableListOf<Pair<String, Int>>()
        val openedRepos = mutableListOf<Pair<String, String>>()

        dispatchActivityEventClick(
            event = sampleEvent(targetKind = ActivityTargetKind.ISSUE, targetRef = "#42"),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )

        assertEquals(listOf(Triple("octocat", "hello-world", 42)), openedIssues)
        assertTrue(openedPrs.isEmpty())
        assertTrue(openedRepos.isEmpty())
    }

    @Test
    fun `routes PULL_REQUEST activity event to onOpenPr`() {
        val openedIssues = mutableListOf<Triple<String, String, Int>>()
        val openedPrs = mutableListOf<Pair<String, Int>>()
        val openedRepos = mutableListOf<Pair<String, String>>()

        dispatchActivityEventClick(
            event = sampleEvent(targetKind = ActivityTargetKind.PULL_REQUEST, targetRef = "#99"),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )

        assertEquals(listOf("octocat/hello-world" to 99), openedPrs)
        assertTrue(openedIssues.isEmpty())
        assertTrue(openedRepos.isEmpty())
    }

    @Test
    fun `routes REPOSITORY activity event to onOpenRepo even when targetRef is numeric`() {
        val openedIssues = mutableListOf<Triple<String, String, Int>>()
        val openedPrs = mutableListOf<Pair<String, Int>>()
        val openedRepos = mutableListOf<Pair<String, String>>()

        dispatchActivityEventClick(
            event = sampleEvent(targetKind = ActivityTargetKind.REPOSITORY, targetRef = "main"),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )
        dispatchActivityEventClick(
            event = sampleEvent(targetKind = ActivityTargetKind.REPOSITORY, targetRef = "#42"),
            onOpenPr = { repo, num -> openedPrs += repo to num },
            onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
            onOpenRepo = { owner, name -> openedRepos += owner to name },
        )

        assertEquals(
            listOf("octocat" to "hello-world", "octocat" to "hello-world"),
            openedRepos,
        )
        assertTrue(openedIssues.isEmpty())
        assertTrue(openedPrs.isEmpty())
    }

    @Test
    fun `falls back to onOpenRepo when ISSUE or PULL_REQUEST targetRef is malformed`() {
        val malformedRefs = listOf("", "main", "#abc", "#0", "#-5")

        for (kind in listOf(ActivityTargetKind.ISSUE, ActivityTargetKind.PULL_REQUEST)) {
            for (ref in malformedRefs) {
                val openedIssues = mutableListOf<Triple<String, String, Int>>()
                val openedPrs = mutableListOf<Pair<String, Int>>()
                val openedRepos = mutableListOf<Pair<String, String>>()

                dispatchActivityEventClick(
                    event = sampleEvent(targetKind = kind, targetRef = ref),
                    onOpenPr = { repo, num -> openedPrs += repo to num },
                    onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
                    onOpenRepo = { owner, name -> openedRepos += owner to name },
                )

                assertEquals(
                    "Expected repo fallback for kind=$kind ref=$ref",
                    listOf("octocat" to "hello-world"),
                    openedRepos,
                )
                assertTrue(openedIssues.isEmpty())
                assertTrue(openedPrs.isEmpty())
            }
        }
    }

    @Test
    fun `no-ops safely when repoFullName is malformed`() {
        val malformedRepos = listOf("", "octocat", "a/b/c", "/hello-world", "octocat/")

        for (kind in ActivityTargetKind.entries) {
            for (repoFullName in malformedRepos) {
                val openedIssues = mutableListOf<Triple<String, String, Int>>()
                val openedPrs = mutableListOf<Pair<String, Int>>()
                val openedRepos = mutableListOf<Pair<String, String>>()

                dispatchActivityEventClick(
                    event = sampleEvent(targetKind = kind, repoFullName = repoFullName, targetRef = "#42"),
                    onOpenPr = { repo, num -> openedPrs += repo to num },
                    onOpenIssue = { owner, repo, num -> openedIssues += Triple(owner, repo, num) },
                    onOpenRepo = { owner, name -> openedRepos += owner to name },
                )

                assertTrue("Expected no issue navigation for $repoFullName", openedIssues.isEmpty())
                assertTrue("Expected no PR navigation for $repoFullName", openedPrs.isEmpty())
                assertTrue("Expected no repo navigation for $repoFullName", openedRepos.isEmpty())
            }
        }
    }
}
