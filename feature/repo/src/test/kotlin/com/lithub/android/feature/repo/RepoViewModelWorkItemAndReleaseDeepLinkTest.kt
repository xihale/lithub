package com.lithub.android.feature.repo

import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.ReleaseItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoViewModelWorkItemAndReleaseDeepLinkTest {
    @Test
    fun `new issue deep link opens composer with prefilled fields and chooser preference`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.Issues(
                            openComposer = true,
                            preferChooser = false,
                            initialTitle = "Bug report",
                            initialBody = "Steps to reproduce",
                            initialLabels = listOf("bug", "triage", "bug"),
                            initialTemplate = " bug_report.yml ",
                            initialAssignees = listOf("@alice", "bob", "alice"),
                            initialMilestone = " v2.0 ",
                        ),
                )

                harness.awaitIssues { it.isComposerOpen }

                val state = harness.viewModel.issuesState.value
                assertEquals(RepoActiveSubpage.ISSUES, harness.viewModel.activeSubpage.value)
                assertTrue(state.isComposerOpen)
                assertFalse(state.composerPreferChooser)
                assertEquals("Bug report", state.composerInitialTitle)
                assertEquals("Steps to reproduce", state.composerInitialBody)
                assertEquals(listOf("bug", "triage"), state.composerInitialLabels)
                assertEquals("bug_report.yml", state.composerInitialTemplate)
                assertEquals(listOf("alice", "bob"), state.composerInitialAssignees)
                assertEquals("v2.0", state.composerInitialMilestone)

                harness.viewModel.dismissIssueComposer()
                val dismissed = harness.viewModel.issuesState.value
                assertFalse(dismissed.isComposerOpen)
                assertNull(dismissed.composerInitialTitle)
                assertNull(dismissed.composerInitialBody)
                assertTrue(dismissed.composerInitialLabels.isEmpty())
                assertNull(dismissed.composerInitialTemplate)
                assertTrue(dismissed.composerInitialAssignees.isEmpty())
                assertNull(dismissed.composerInitialMilestone)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `non-overview deep link defers README until subpage is dismissed back to overview`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Issues(),
                )

                repeat(80) {
                    if (harness.overviewIncludeReadmeCalls.isNotEmpty()) return@repeat
                    delay(15)
                }

                assertEquals(RepoActiveSubpage.ISSUES, harness.viewModel.activeSubpage.value)
                assertEquals(listOf(false), harness.overviewIncludeReadmeCalls)
                assertTrue(harness.readmeCalls.isEmpty())

                harness.viewModel.dismissIssuesSheet()
                repeat(80) {
                    if (harness.readmeCalls.isNotEmpty()) return@repeat
                    delay(15)
                }

                assertEquals(RepoActiveSubpage.NONE, harness.viewModel.activeSubpage.value)
                assertEquals(listOf("main"), harness.readmeCalls)

                harness.viewModel.openIssuesSheet()
                harness.viewModel.dismissIssuesSheet()
                delay(50)
                assertEquals(listOf("main"), harness.readmeCalls)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `choose issue deep link opens composer with preferChooser enabled`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.Issues(
                            openComposer = true,
                            preferChooser = true,
                        ),
                )

                harness.awaitIssues { it.isComposerOpen }

                val state = harness.viewModel.issuesState.value
                assertTrue(state.isComposerOpen)
                assertTrue(state.composerPreferChooser)
                assertNull(state.composerInitialTitle)
                assertNull(state.composerInitialBody)
                assertTrue(state.composerInitialLabels.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `filtered issues deep link hydrates native filters and calls searchRepoIssuesPaged`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.Issues(
                            initialQuery = "is:closed label:bug author:octocat sort:comments-desc crash",
                        ),
                )

                repeat(80) {
                    if (harness.searchRepoIssuesCalls.isNotEmpty()) return@repeat
                    delay(15)
                }

                val state = harness.viewModel.issuesState.value
                assertEquals(RepoActiveSubpage.ISSUES, harness.viewModel.activeSubpage.value)
                assertEquals("closed", state.filterState)
                assertEquals("bug", state.labelFilter)
                assertEquals("octocat", state.authorFilter)
                assertEquals(RepoIssueSort.COMMENTS, state.sortOption)
                assertEquals("crash", harness.viewModel.issuesSearchQuery.value)
                assertTrue(harness.getRepoIssuesStates.isEmpty())
                assertEquals(
                    listOf(
                        RepoDeepLinkTestHarness.RecordedSearchCall(
                            owner = "xihale",
                            repo = "lithub",
                            isPullRequest = false,
                            state = "closed",
                            query = "crash",
                            label = "bug",
                            author = "octocat",
                            sort = "comments",
                            page = 1,
                        ),
                    ),
                    harness.searchRepoIssuesCalls.toList(),
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `filtered pull requests deep link with is merged avoids conflicting open state`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.PullRequests(
                            initialQuery = """is:merged assignee:octocat label:"release blocker"""",
                        ),
                )

                repeat(80) {
                    if (harness.searchRepoIssuesCalls.isNotEmpty()) return@repeat
                    delay(15)
                }

                val state = harness.viewModel.pullRequestsState.value
                assertEquals(RepoActiveSubpage.PULL_REQUESTS, harness.viewModel.activeSubpage.value)
                assertEquals("closed", state.filterState)
                assertTrue(state.omitStateInSearch)
                assertEquals("release blocker", state.labelFilter)
                assertEquals("is:merged assignee:octocat", harness.viewModel.pullRequestsSearchQuery.value)
                assertTrue(harness.getRepoPullRequestsStates.isEmpty())
                assertEquals(
                    listOf(
                        RepoDeepLinkTestHarness.RecordedSearchCall(
                            owner = "xihale",
                            repo = "lithub",
                            isPullRequest = true,
                            state = null,
                            query = "is:merged assignee:octocat",
                            label = "release blocker",
                            author = null,
                            sort = "updated",
                            page = 1,
                        ),
                    ),
                    harness.searchRepoIssuesCalls.toList(),
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `default is open issues deep link uses standard list endpoint without active filters`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Issues(initialQuery = "is:open"),
                )

                repeat(80) {
                    if (harness.getRepoIssuesStates.isNotEmpty()) return@repeat
                    delay(15)
                }

                val state = harness.viewModel.issuesState.value
                assertEquals("open", state.filterState)
                assertFalse(state.hasActiveFilters)
                assertEquals("", harness.viewModel.issuesSearchQuery.value)
                assertEquals(listOf("open"), harness.getRepoIssuesStates.toList())
                assertTrue(harness.searchRepoIssuesCalls.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `release tag deep link fetches older release and preserves it when warming page 1`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                val olderRelease =
                    ReleaseItem(
                        id = "100",
                        tagName = "v1.0.0",
                        name = "Release 1.0.0",
                        body = "Old release notes",
                    )
                val page1Releases =
                    listOf(
                        ReleaseItem(id = "202", tagName = "v2.2.0", name = "Release 2.2.0"),
                        ReleaseItem(id = "201", tagName = "v2.1.0", name = "Release 2.1.0"),
                    )
                harness.releaseByTagHandler = { tag ->
                    if (tag == "v1.0.0") Result.success(olderRelease) else Result.failure(IllegalStateException("404"))
                }
                harness.releasesPagedResult =
                    Result.success(PagedResult(items = page1Releases, page = 1, hasNextPage = true))

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Releases(tag = "v1.0.0"),
                )

                harness.awaitReleases { state ->
                    !state.isLoading &&
                        state.selectedRelease?.id == "100" &&
                        state.releases.size == 3
                }

                val state = harness.viewModel.releasesState.value
                assertEquals(RepoActiveSubpage.RELEASES, harness.viewModel.activeSubpage.value)
                assertEquals(listOf("v1.0.0"), harness.requestedReleaseTags)
                assertEquals(listOf(1), harness.requestedReleasesPages)
                assertEquals("100", state.selectedRelease?.id)
                assertEquals("100", state.autoSelectedTagReleaseId)
                assertEquals("v1.0.0", state.highlightedTag)
                assertEquals(listOf("100", "202", "201"), state.releases.map { it.id })
            } finally {
                harness.close()
            }
        }

    @Test
    fun `release tag deep link supports slash-delimited tags and already-loaded lookup`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                val slashRelease =
                    ReleaseItem(
                        id = "300",
                        tagName = "releases/v1.2.3",
                        name = "Slash Release",
                    )
                harness.releaseByTagHandler = { tag ->
                    if (tag == "releases/v1.2.3") {
                        Result.success(slashRelease)
                    } else {
                        Result.failure(IllegalStateException("404"))
                    }
                }
                harness.releasesPagedResult =
                    Result.success(PagedResult(items = listOf(slashRelease), page = 1, hasNextPage = false))

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Releases(tag = "releases/v1.2.3"),
                )

                harness.awaitReleases { state ->
                    !state.isLoading && state.selectedRelease?.id == "300"
                }

                assertEquals(listOf("releases/v1.2.3"), harness.requestedReleaseTags)
                assertEquals("300", harness.viewModel.releasesState.value.autoSelectedTagReleaseId)

                harness.viewModel.dismissReleaseDetail()
                assertNull(harness.viewModel.releasesState.value.selectedRelease)

                // Re-opening with the already loaded tag selects it from memory without a second tag lookup
                harness.viewModel.openReleasesSheet(highlightTag = "releases/v1.2.3")
                assertEquals(
                    "300",
                    harness.viewModel.releasesState.value.selectedRelease
                        ?.id,
                )
                assertEquals("300", harness.viewModel.releasesState.value.autoSelectedTagReleaseId)
                assertEquals(listOf("releases/v1.2.3"), harness.requestedReleaseTags)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `release tag deep link falls back to releases list on 404 without stale selection`() =
        runBlocking {
            val harness = RepoDeepLinkTestHarness()
            try {
                val page1Releases =
                    listOf(
                        ReleaseItem(id = "401", tagName = "v2.0.0", name = "Release 2.0.0"),
                    )
                harness.releaseByTagHandler = { Result.failure(IllegalStateException("HTTP 404 Not Found")) }
                harness.releasesPagedResult =
                    Result.success(PagedResult(items = page1Releases, page = 1, hasNextPage = false))

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Releases(tag = "tag-without-release"),
                )

                harness.awaitReleases { state ->
                    !state.isLoading && state.releases.size == 1
                }

                val state = harness.viewModel.releasesState.value
                assertEquals(RepoActiveSubpage.RELEASES, harness.viewModel.activeSubpage.value)
                assertEquals(listOf("tag-without-release"), harness.requestedReleaseTags)
                assertEquals(listOf(1), harness.requestedReleasesPages)
                assertFalse(state.isLoading)
                assertNull(state.selectedRelease)
                assertNull(state.autoSelectedTagReleaseId)
                assertEquals(listOf("401"), state.releases.map { it.id })
            } finally {
                harness.close()
            }
        }

    @Test
    fun `isAtReleasesDirectExit exits immediately for auto-selected tag releases and respects overrides`() {
        val tagDestination = RepoInitialDestination.Releases(tag = "releases/v1.0.0")
        val autoTagBackState = RepoSubpageBackState(selectedReleaseId = "100", autoSelectedTagReleaseId = "100")

        assertTrue(isAtReleasesDirectExit(tagDestination, autoTagBackState))
        assertTrue(isAtReleasesDirectExit(tagDestination, RepoSubpageBackState(selectedReleaseId = null)))
        assertFalse(isAtReleasesDirectExit(tagDestination, autoTagBackState.copy(isReleaseComposerOpen = true)))
        assertFalse(isAtReleasesDirectExit(tagDestination, autoTagBackState.copy(selectedReleaseId = "202")))
        assertTrue(
            isAtReleasesDirectExit(
                RepoInitialDestination.Releases(releaseId = 55L),
                RepoSubpageBackState(selectedReleaseId = "55"),
            ),
        )
        assertTrue(
            isAtReleasesDirectExit(
                RepoInitialDestination.Releases(selectLatest = true),
                RepoSubpageBackState(selectedReleaseId = "77", autoSelectedLatestReleaseId = "77"),
            ),
        )
        assertFalse(isAtReleasesDirectExit(null, autoTagBackState))
    }
}
