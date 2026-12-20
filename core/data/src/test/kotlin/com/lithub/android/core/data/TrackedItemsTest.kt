package com.lithub.android.core.data

import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.buildTrackedRepoSearchQueries
import com.lithub.android.core.model.buildTrackedSearchQuery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackedItemsTest {

    @Test
    fun buildTrackedSearchQuery_assignedAll() {
        assertEquals(
            "is:open assignee:@me",
            buildTrackedSearchQuery(TrackedFilter.ASSIGNED, TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedSearchQuery_assignedIssuesOnly() {
        assertEquals(
            "is:open is:issue assignee:@me",
            buildTrackedSearchQuery(TrackedFilter.ASSIGNED, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedSearchQuery_reviewRequestedAlwaysForcesPr() {
        assertEquals(
            "is:open is:pr review-requested:@me",
            buildTrackedSearchQuery(TrackedFilter.REVIEW_REQUESTED, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedSearchQuery_authoredIncludeClosed() {
        assertEquals(
            "is:pr author:@me",
            buildTrackedSearchQuery(TrackedFilter.AUTHORED, TrackedItemKind.PR, includeClosed = true),
        )
    }

    @Test
    fun buildTrackedSearchQuery_mentioned() {
        assertEquals(
            "is:open mentions:@me",
            buildTrackedSearchQuery(TrackedFilter.MENTIONED, TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedSearchQuery_pinnedReturnsNull() {
        assertNull(buildTrackedSearchQuery(TrackedFilter.PINNED, TrackedItemKind.ALL))
    }

    @Test
    fun trackedItemKey_buildsStableKeyAndUrl() {
        val prKey = TrackedItemKey("XiHale", "LitHub", 42, isPullRequest = true)
        assertEquals("xihale/lithub#42", prKey.stableKey)
        assertEquals("https://github.com/XiHale/LitHub/pull/42", prKey.githubUrl)

        val issueKey = TrackedItemKey("XiHale", "LitHub", 7, isPullRequest = false)
        assertEquals("xihale/lithub#7", issueKey.stableKey)
        assertEquals("https://github.com/XiHale/LitHub/issues/7", issueKey.githubUrl)
    }

    @Test
    fun fromStorageKey_fallsBackSafely() {
        assertEquals(TrackedFilter.ASSIGNED, TrackedFilter.fromStorageKey("unknown"))
        assertEquals(TrackedFilter.REVIEW_REQUESTED, TrackedFilter.fromStorageKey("review_requested"))
        assertEquals(TrackedFilter.MAINTAINED, TrackedFilter.fromStorageKey("maintained"))
        assertEquals(TrackedItemKind.ALL, TrackedItemKind.fromStorageKey(null))
        assertEquals(TrackedItemKind.PR, TrackedItemKind.fromStorageKey("PR"))
    }

    @Test
    fun maintainedFilter_hasExpectedLabelAndNullSearchQuery() {
        assertEquals("Maintained", TrackedFilter.MAINTAINED.label)
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.ALL))
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.PR))
        assertNull(buildTrackedSearchQuery(TrackedFilter.MAINTAINED, TrackedItemKind.ISSUE))
    }

    @Test
    fun buildTrackedRepoSearchQueries_supportsKindQualifiers() {
        val repos = listOf("XiHale/LitHub", "google/gson")
        assertEquals(
            listOf("is:open repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL),
        )
        assertEquals(
            listOf("is:open is:pr repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.PR),
        )
        assertEquals(
            listOf("is:open is:issue repo:XiHale/LitHub repo:google/gson"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ISSUE),
        )
    }

    @Test
    fun buildTrackedRepoSearchQueries_trimsDeduplicatesAndFiltersInvalid() {
        val repos = listOf(
            "  XiHale/LitHub  ",
            "xihale/lithub",
            "",
            "missing-slash",
            "a/b/c",
            "/no-owner",
            "no-repo/",
            "bad owner/repo",
            "valid.org/my_repo-1",
        )
        assertEquals(
            listOf("is:open repo:XiHale/LitHub repo:valid.org/my_repo-1"),
            buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL),
        )
        assertEquals(
            emptyList<String>(),
            buildTrackedRepoSearchQueries(listOf("", "invalid", "a/b/c"), TrackedItemKind.ALL),
        )
    }

    @Test
    fun buildTrackedRepoSearchQueries_chunksWithinMaxLengthAndGitHubCap() {
        val repos = (1..20).map { "organization/repository-name-$it" }
        val chunked = buildTrackedRepoSearchQueries(repos, TrackedItemKind.PR, maxQueryLength = 80)
        assertTrue(chunked.size > 1)
        assertTrue(chunked.all { it.startsWith("is:open is:pr repo:") && it.length <= 80 })
        assertEquals(
            repos.map { "repo:$it" }.toSet(),
            chunked.flatMap { q -> q.split(" ").filter { it.startsWith("repo:") } }.toSet(),
        )

        val capped = buildTrackedRepoSearchQueries(repos, TrackedItemKind.ALL, maxQueryLength = 500)
        assertTrue(capped.all { it.length <= 256 })

        assertEquals(
            emptyList<String>(),
            buildTrackedRepoSearchQueries(listOf("owner/very-long-repository-name"), TrackedItemKind.ISSUE, maxQueryLength = 20),
        )
    }
}
