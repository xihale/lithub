package com.lithub.android.feature.repo

import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoViewModelDeepLinkFiltersAndReleasesTest {
    @Test
    fun `filtered issues deep link hydrates native filters and calls searchRepoIssuesPaged`() =
        runBlocking {
            val harness = DeepLinkHarness()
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
                        RecordedSearchCall(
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
            val harness = DeepLinkHarness()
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
                        RecordedSearchCall(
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
            val harness = DeepLinkHarness()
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
    fun `uncached workflow run deep link populates fallback url and hydrates metadata`() =
        runBlocking {
            val ghesEndpoint =
                object : GitHubEndpointProvider {
                    override val apiBaseUrl: String = "https://git.corp.example/api/v3/"
                    override val webBaseUrl: String = "https://git.corp.example/"
                }
            val harness = DeepLinkHarness(endpointProvider = ghesEndpoint)
            val releaseHydration = CompletableDeferred<Unit>()
            try {
                harness.workflowRunByIdHandler = { _, _, runId ->
                    releaseHydration.await()
                    Result.success(
                        WorkflowRunItem(
                            id = runId.toString(),
                            name = "Android CI",
                            displayTitle = "Release build #412",
                            runNumber = 412,
                            branch = "release/2.0",
                            event = "push",
                            status = CheckStatus.PASSING,
                            conclusion = "success",
                            actorLogin = "octocat",
                            updatedAt = "2026-06-01T10:15:00Z",
                            htmlUrl = "https://git.corp.example/xihale/lithub/actions/runs/$runId",
                        ),
                    )
                }

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(runId = 555123L, attemptNumber = 2),
                )

                // Fallback URL is available immediately before getWorkflowRunById completes.
                harness.awaitActions { it.selectedRun?.id == "555123" }
                assertEquals(
                    "https://git.corp.example/xihale/lithub/actions/runs/555123/attempts/2",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.htmlUrl,
                )

                releaseHydration.complete(Unit)

                harness.awaitActions { it.selectedRun?.displayTitle == "Release build #412" }
                val hydrated = harness.viewModel.actionsState.value.selectedRun!!
                assertEquals("Android CI", hydrated.name)
                assertEquals("Release build #412", hydrated.displayTitle)
                assertEquals(412, hydrated.runNumber)
                assertEquals("release/2.0", hydrated.branch)
                assertEquals("push", hydrated.event)
                assertEquals(CheckStatus.PASSING, hydrated.status)
                assertEquals("success", hydrated.conclusion)
                assertEquals("octocat", hydrated.actorLogin)
                assertEquals("2026-06-01T10:15:00Z", hydrated.updatedAt)
                assertEquals("https://git.corp.example/xihale/lithub/actions/runs/555123", hydrated.htmlUrl)
                assertEquals(listOf(Triple("xihale", "lithub", 555123L)), harness.requestedWorkflowRunByIds)
            } finally {
                releaseHydration.complete(Unit)
                harness.close()
            }
        }

    @Test
    fun `uncached workflow run deep link retains fallback url on hydration error or blank url`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                harness.workflowRunByIdHandler = { _, _, _ ->
                    Result.failure(IllegalStateException("HTTP 404 Not Found"))
                }

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(runId = 777001L),
                )

                harness.awaitActions {
                    it.selectedRun?.id == "777001" &&
                        !it.isLoadingJobs &&
                        harness.requestedWorkflowRunByIds.isNotEmpty()
                }

                assertEquals(
                    "https://github.com/xihale/lithub/actions/runs/777001",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.htmlUrl,
                )

                // Now test API returning blank htmlUrl preserves fallback URL.
                harness.workflowRunByIdHandler = { _, _, runId ->
                    Result.success(
                        WorkflowRunItem(
                            id = runId.toString(),
                            name = "Nightly",
                            displayTitle = "Nightly checks",
                            runNumber = 88,
                            branch = "main",
                            event = "schedule",
                            status = CheckStatus.PASSING,
                            conclusion = "success",
                            actorLogin = "bot",
                            updatedAt = "2026-06-02T00:00:00Z",
                            htmlUrl = "",
                        ),
                    )
                }
                harness.viewModel.retryJobs()

                harness.awaitActions { it.selectedRun?.displayTitle == "Nightly checks" }
                assertEquals(
                    "https://github.com/xihale/lithub/actions/runs/777001",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.htmlUrl,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `stale getWorkflowRunById response is ignored after switching runs or repos`() =
        runBlocking {
            val harness = DeepLinkHarness()
            val run1Gate = CompletableDeferred<Unit>()
            val run2Gate = CompletableDeferred<Unit>()
            try {
                harness.workflowRunByIdHandler = { owner, _, runId ->
                    if (runId == 1001L) run1Gate.await() else run2Gate.await()
                    Result.success(
                        WorkflowRunItem(
                            id = runId.toString(),
                            name = "Run $runId",
                            displayTitle = "Hydrated Run $runId",
                            updatedAt = "2026-06-01T00:00:00Z",
                            htmlUrl = "https://github.com/$owner/lithub/actions/runs/$runId",
                        ),
                    )
                }

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(runId = 1001L),
                )
                harness.awaitActions { it.selectedRun?.id == "1001" }

                harness.viewModel.openWorkflowRun(WorkflowRunItem(id = "2002", name = "Workflow Run #2002"))
                harness.awaitActions { it.selectedRun?.id == "2002" }

                run1Gate.complete(Unit)
                delay(50)
                assertEquals(
                    "2002",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.id,
                )

                harness.viewModel.loadRepo(owner = "other-org", name = "other-repo")
                run2Gate.complete(Unit)
                delay(50)
                assertNull(harness.viewModel.actionsState.value.selectedRun)
            } finally {
                run1Gate.complete(Unit)
                run2Gate.complete(Unit)
                harness.close()
            }
        }

    @Test
    fun `release tag deep link fetches older release and preserves it when warming page 1`() =
        runBlocking {
            val harness = DeepLinkHarness()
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
            val harness = DeepLinkHarness()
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
            val harness = DeepLinkHarness()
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
