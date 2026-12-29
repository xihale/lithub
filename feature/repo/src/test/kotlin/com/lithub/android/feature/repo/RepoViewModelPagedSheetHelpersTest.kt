package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RepoViewModelPagedSheetHelpersTest {
    private class TestHarness {
        var issuesPagedHandler: (state: String, page: Int) -> Result<PagedResult<IssueSummary>> = { _, page ->
            Result.success(PagedResult(items = listOf(sampleIssue(page)), page = page, hasNextPage = page == 1))
        }
        var searchIssuesPagedHandler: (isPr: Boolean, page: Int) -> Result<PagedResult<IssueSummary>> = { _, page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleIssue(page + 100, commentsCount = 7)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        }
        var prsPagedHandler: (state: String, page: Int) -> Result<PagedResult<PullRequestDetail>> = { _, page ->
            Result.success(PagedResult(items = listOf(samplePr(page)), page = page, hasNextPage = page == 1))
        }
        var commitsPagedHandler: (branch: String?, page: Int) -> Result<PagedResult<CommitSummary>> = { branch, page ->
            Result.success(
                PagedResult(items = listOf(sampleCommit(branch, page)), page = page, hasNextPage = page == 1),
            )
        }
        var workflowRunsPagedHandler: (
            page: Int,
            workflowId: Long?,
            branch: String?,
            status: String?,
            event: String?,
            actor: String?,
        ) -> Result<PagedResult<WorkflowRunItem>> = { page, _, _, _, _, actor ->
            Result.success(
                PagedResult(
                    items = listOf(sampleWorkflowRun(id = "${actor ?: "all"}-$page")),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        }
        var releasesPagedHandler: (page: Int) -> Result<PagedResult<ReleaseItem>> = { page ->
            Result.success(PagedResult(items = listOf(sampleRelease(page)), page = page, hasNextPage = page == 1))
        }

        val sampleRepo =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 10,
                forksCount = 2,
                openIssuesCount = 1,
                openPrsCount = 1,
                defaultBranch = "main",
                readmePreview = "# Main README",
                viewerCanPush = true,
            )

        private val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        private val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        private val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = "")),
            )
        private val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        val repository: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, args ->
                val name = method.name
                when {
                    name == "observeRepo" -> repoFlow
                    name == "observeActivePullRequests" -> prsFlow
                    name == "getRepoOverview" -> sampleRepo
                    name.startsWith("getRepoIssuesPaged") -> {
                        val state = args[2] as String
                        val page = args[4] as Int
                        unboxResult(issuesPagedHandler(state, page))
                    }
                    name.startsWith("searchRepoIssuesPaged") -> {
                        val isPr = args[2] as Boolean
                        val page = args[8] as Int
                        unboxResult(searchIssuesPagedHandler(isPr, page))
                    }
                    name.startsWith("getRepoPullRequestsPaged") -> {
                        val state = args[2] as String
                        val page = args[3] as Int
                        unboxResult(prsPagedHandler(state, page))
                    }
                    name.startsWith("getRepoCommitsPaged") -> {
                        val branch = args[2] as String?
                        val page = args[3] as Int
                        unboxResult(commitsPagedHandler(branch, page))
                    }
                    name.startsWith("getRepoWorkflowRunsPaged") -> {
                        val page = args[2] as Int
                        val workflowId = args[4] as Long?
                        val branch = args[5] as String?
                        val status = args[6] as String?
                        val event = args[7] as String?
                        val actor = args[8] as String?
                        unboxResult(workflowRunsPagedHandler(page, workflowId, branch, status, event, actor))
                    }
                    name.startsWith("getRepoReleasesPaged") -> {
                        val page = args[2] as Int
                        unboxResult(releasesPagedHandler(page))
                    }
                    else ->
                        when (method.returnType) {
                            Flow::class.java -> flowOf<Any>()
                            Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            else -> null
                        }
                }
            } as LitHubRepository

        val authRepository: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAuthState" -> authFlow
                    else -> null
                }
            } as AuthRepository

        val downloadController: FileDownloadController =
            Proxy.newProxyInstance(
                FileDownloadController::class.java.classLoader,
                arrayOf(FileDownloadController::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "observeDownloads" -> downloadsFlow
                    else -> null
                }
            } as FileDownloadController

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )
        private val collector = scope.launch { viewModel.uiState.collect {} }

        suspend fun awaitState(predicate: (RepoUiState) -> Boolean) {
            repeat(100) {
                if (predicate(viewModel.uiState.value)) return
                delay(20)
            }
            assertTrue("Timed out waiting for RepoUiState condition", predicate(viewModel.uiState.value))
        }

        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `RepoActionsSheetState matchesFilters compares all five filter fields and ignores non-filter state`() {
        val base =
            RepoActionsSheetState(
                workflowIdFilter = 42L,
                branchFilter = "main",
                statusFilter = "completed",
                eventFilter = "push",
                actorFilter = "octocat",
            )
        val sameFiltersDifferentState =
            base.copy(
                runs = persistentListOf(sampleWorkflowRun("1")),
                isLoading = true,
                isLoadingMore = true,
                hasLoaded = true,
                page = 3,
            )

        assertTrue(base.matchesFilters(sameFiltersDifferentState))
        assertTrue(RepoActionsSheetState().matchesFilters(RepoActionsSheetState()))
        assertFalse(base.matchesFilters(base.copy(workflowIdFilter = 99L)))
        assertFalse(base.matchesFilters(base.copy(branchFilter = "develop")))
        assertFalse(base.matchesFilters(base.copy(statusFilter = "in_progress")))
        assertFalse(base.matchesFilters(base.copy(eventFilter = "pull_request")))
        assertFalse(base.matchesFilters(base.copy(actorFilter = "hubot")))
    }

    @Test
    fun `loadPullRequests handles unfiltered and filtered success and failure via shared path`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // Unfiltered fetch clears commentCounts and populates pullRequests
                harness.viewModel.loadPullRequests()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading && it.pullRequestsSheet.pullRequests.size == 1
                }
                val unfiltered = harness.viewModel.uiState.value.pullRequestsSheet
                assertEquals(1, unfiltered.pullRequests.first().number)
                assertTrue(unfiltered.commentCounts.isEmpty())
                assertTrue(unfiltered.hasMore)
                assertNull(unfiltered.errorMessage)

                // Filtered fetch uses searchRepoIssuesPaged and populates commentCounts
                harness.viewModel.setPullRequestsLabelFilter("bug")
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading &&
                        it.pullRequestsSheet.labelFilter == "bug" &&
                        it.pullRequestsSheet.pullRequests
                            .firstOrNull()
                            ?.number == 101
                }
                val filtered = harness.viewModel.uiState.value.pullRequestsSheet
                assertEquals(mapOf(101 to 7), filtered.commentCounts)
                assertTrue(filtered.hasMore)
                assertNull(filtered.errorMessage)

                // Non-refresh filtered failure clears hasMore and sets errorMessage
                harness.searchIssuesPagedHandler = { _, _ -> Result.failure(IOException("search failed")) }
                harness.viewModel.loadPullRequests(isRefresh = false)
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading && it.pullRequestsSheet.errorMessage == GitHubError.NetworkError
                }
                assertFalse(harness.viewModel.uiState.value.pullRequestsSheet.hasMore)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `issues prs and commits refresh failures emit classified error preserve hasMore and clear on recovery`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // 1. Issues
                harness.viewModel.loadIssues()
                harness.awaitState { !it.issuesSheet.isLoading && it.issuesSheet.issues.size == 1 }
                harness.issuesPagedHandler = { _, _ -> Result.failure(IOException("issues refresh failed")) }
                harness.viewModel.refreshIssues()
                harness.awaitState { !it.issuesSheet.isRefreshing && it.issuesSheet.errorMessage != null }
                assertTrue(harness.viewModel.uiState.value.issuesSheet.hasMore)
                assertEquals(1, harness.viewModel.uiState.value.issuesSheet.issues.size)
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.issuesSheet.errorMessage)
                harness.issuesPagedHandler = { _, page ->
                    Result.success(PagedResult(items = listOf(sampleIssue(page)), page = page, hasNextPage = page == 1))
                }
                harness.viewModel.refreshIssues()
                harness.awaitState { !it.issuesSheet.isRefreshing && it.issuesSheet.errorMessage == null }
                assertNull(harness.viewModel.uiState.value.issuesSheet.errorMessage)

                // 2. Pull requests
                harness.viewModel.loadPullRequests()
                harness.awaitState { !it.pullRequestsSheet.isLoading && it.pullRequestsSheet.pullRequests.size == 1 }
                harness.prsPagedHandler = { _, _ -> Result.failure(IOException("prs refresh failed")) }
                harness.viewModel.refreshPullRequests()
                harness.awaitState { !it.pullRequestsSheet.isRefreshing && it.pullRequestsSheet.errorMessage != null }
                assertTrue(harness.viewModel.uiState.value.pullRequestsSheet.hasMore)
                assertEquals(1, harness.viewModel.uiState.value.pullRequestsSheet.pullRequests.size)
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.pullRequestsSheet.errorMessage)
                harness.prsPagedHandler = { _, page ->
                    Result.success(PagedResult(items = listOf(samplePr(page)), page = page, hasNextPage = page == 1))
                }
                harness.viewModel.refreshPullRequests()
                harness.awaitState { !it.pullRequestsSheet.isRefreshing && it.pullRequestsSheet.errorMessage == null }
                assertNull(harness.viewModel.uiState.value.pullRequestsSheet.errorMessage)

                // 3. Commits
                harness.viewModel.loadCommits()
                harness.awaitState { !it.commitsSheet.isLoading && it.commitsSheet.commits.size == 1 }
                harness.commitsPagedHandler = { _, _ -> Result.failure(IOException("commits refresh failed")) }
                harness.viewModel.refreshCommits()
                harness.awaitState { !it.commitsSheet.isRefreshing && it.commitsSheet.errorMessage != null }
                assertTrue(harness.viewModel.uiState.value.commitsSheet.hasMore)
                assertEquals(1, harness.viewModel.uiState.value.commitsSheet.commits.size)
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.commitsSheet.errorMessage)
                harness.commitsPagedHandler = { branch, page ->
                    Result.success(
                        PagedResult(items = listOf(sampleCommit(branch, page)), page = page, hasNextPage = page == 1),
                    )
                }
                harness.viewModel.refreshCommits()
                harness.awaitState { !it.commitsSheet.isRefreshing && it.commitsSheet.errorMessage == null }
                assertNull(harness.viewModel.uiState.value.commitsSheet.errorMessage)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `actions and releases refresh failures emit classified error preserve hasMore and clear on recovery`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // 4. Workflow runs
                harness.viewModel.loadWorkflowRuns()
                harness.awaitState { !it.actionsSheet.isLoading && it.actionsSheet.runs.size == 1 }
                harness.workflowRunsPagedHandler = { _, _, _, _, _, _ ->
                    Result.failure(IOException("runs refresh failed"))
                }
                harness.viewModel.loadWorkflowRuns(isRefresh = true)
                harness.awaitState { !it.actionsSheet.isRefreshing && it.actionsSheet.errorMessage != null }
                assertTrue(harness.viewModel.uiState.value.actionsSheet.hasMore)
                assertEquals(1, harness.viewModel.uiState.value.actionsSheet.runs.size)
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.actionsSheet.errorMessage)
                harness.workflowRunsPagedHandler = { page, _, _, _, _, actor ->
                    Result.success(
                        PagedResult(
                            items = listOf(sampleWorkflowRun(id = "${actor ?: "all"}-$page")),
                            page = page,
                            hasNextPage = page == 1,
                        ),
                    )
                }
                harness.viewModel.loadWorkflowRuns(isRefresh = true)
                harness.awaitState { !it.actionsSheet.isRefreshing && it.actionsSheet.errorMessage == null }
                assertNull(harness.viewModel.uiState.value.actionsSheet.errorMessage)

                // 5. Releases
                harness.viewModel.loadReleases()
                harness.awaitState { !it.releasesSheet.isLoading && it.releasesSheet.releases.size == 1 }
                harness.releasesPagedHandler = { _ -> Result.failure(IOException("releases refresh failed")) }
                harness.viewModel.refreshReleases()
                harness.awaitState { !it.releasesSheet.isRefreshing && it.releasesSheet.errorMessage != null }
                assertTrue(harness.viewModel.uiState.value.releasesSheet.hasMore)
                assertEquals(1, harness.viewModel.uiState.value.releasesSheet.releases.size)
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.releasesSheet.errorMessage)
                harness.releasesPagedHandler = { page ->
                    Result.success(
                        PagedResult(items = listOf(sampleRelease(page)), page = page, hasNextPage = page == 1),
                    )
                }
                harness.viewModel.refreshReleases()
                harness.awaitState { !it.releasesSheet.isRefreshing && it.releasesSheet.errorMessage == null }
                assertNull(harness.viewModel.uiState.value.releasesSheet.errorMessage)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `refresh failure on empty sheet classifies errorMessage`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.issuesPagedHandler = { _, _ -> Result.failure(IOException("offline")) }
                harness.viewModel.refreshIssues()
                harness.awaitState { !it.issuesSheet.isRefreshing && it.issuesSheet.errorMessage != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.issuesSheet.errorMessage)
                assertFalse(harness.viewModel.uiState.value.issuesSheet.hasMore)

                harness.releasesPagedHandler = { _ -> Result.failure(IOException("offline")) }
                harness.viewModel.refreshReleases()
                harness.awaitState { !it.releasesSheet.isRefreshing && it.releasesSheet.errorMessage != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.releasesSheet.errorMessage)
                assertFalse(harness.viewModel.uiState.value.releasesSheet.hasMore)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMoreWorkflowRuns discards stale failure after filter changes`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.loadWorkflowRuns()
                harness.awaitState {
                    !it.actionsSheet.isLoading && it.actionsSheet.runs.size == 1 && it.actionsSheet.hasMore
                }

                val page2Started = CountDownLatch(1)
                val releasePage2 = CountDownLatch(1)
                val page2Returned = CountDownLatch(1)
                harness.workflowRunsPagedHandler = { page, _, _, _, _, actor ->
                    if (page == 2 && actor == null) {
                        page2Started.countDown()
                        releasePage2.await(5, TimeUnit.SECONDS)
                        page2Returned.countDown()
                        Result.failure(IOException("stale page 2 failed"))
                    } else {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleWorkflowRun(id = "${actor ?: "all"}-$page")),
                                page = page,
                                hasNextPage = page == 1,
                            ),
                        )
                    }
                }

                harness.viewModel.loadMoreWorkflowRuns()
                assertTrue(page2Started.await(5, TimeUnit.SECONDS))

                // Switch filter while page 2 is still in flight
                harness.viewModel.updateActionsActorFilter("octocat")
                harness.awaitState {
                    !it.actionsSheet.isLoading &&
                        it.actionsSheet.actorFilter == "octocat" &&
                        it.actionsSheet.runs
                            .firstOrNull()
                            ?.id == "octocat-1"
                }

                // Release the stale page 2 failure and verify state remains intact
                releasePage2.countDown()
                assertTrue(page2Returned.await(5, TimeUnit.SECONDS))
                delay(50)

                val actions = harness.viewModel.uiState.value.actionsSheet
                assertEquals("octocat", actions.actorFilter)
                assertEquals(listOf("octocat-1"), actions.runs.map { it.id })
                assertNull(actions.errorMessage)
                assertFalse(actions.isLoadingMore)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `issues and pull requests filter setters normalize inputs and clear filters identically`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // Issues filter normalization
                harness.viewModel.setIssuesLabelFilter("  bug  ")
                harness.viewModel.setIssuesAuthorFilter("  @octocat  ")
                harness.viewModel.setIssuesSortOption(RepoIssueSort.COMMENTS)
                harness.awaitState {
                    !it.issuesSheet.isLoading &&
                        it.issuesSheet.labelFilter == "bug" &&
                        it.issuesSheet.authorFilter == "octocat" &&
                        it.issuesSheet.sortOption == RepoIssueSort.COMMENTS
                }
                assertTrue(harness.viewModel.issuesState.value.hasActiveFilters)

                // Blank/at-only inputs normalize to null
                harness.viewModel.setIssuesLabelFilter("   ")
                harness.viewModel.setIssuesAuthorFilter(" @ ")
                harness.awaitState {
                    !it.issuesSheet.isLoading &&
                        it.issuesSheet.labelFilter == null &&
                        it.issuesSheet.authorFilter == null
                }

                // Clear resets sort back to UPDATED
                harness.viewModel.clearIssuesFilters()
                harness.awaitState { !it.issuesSheet.isLoading && !it.issuesSheet.hasActiveFilters }
                assertEquals(RepoIssueSort.UPDATED, harness.viewModel.issuesState.value.sortOption)

                // Pull Requests filter normalization
                harness.viewModel.setPullRequestsLabelFilter("  enhancement  ")
                harness.viewModel.setPullRequestsAuthorFilter(" @hubot ")
                harness.viewModel.setPullRequestsSortOption(RepoIssueSort.CREATED)
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading &&
                        it.pullRequestsSheet.labelFilter == "enhancement" &&
                        it.pullRequestsSheet.authorFilter == "hubot" &&
                        it.pullRequestsSheet.sortOption == RepoIssueSort.CREATED
                }
                assertTrue(harness.viewModel.pullRequestsState.value.hasActiveFilters)

                harness.viewModel.clearPullRequestsFilters()
                harness.awaitState { !it.pullRequestsSheet.isLoading && !it.pullRequestsSheet.hasActiveFilters }
                assertNull(harness.viewModel.pullRequestsState.value.labelFilter)
                assertNull(harness.viewModel.pullRequestsState.value.authorFilter)
                assertEquals(RepoIssueSort.UPDATED, harness.viewModel.pullRequestsState.value.sortOption)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMorePullRequests deduplicates items merges commentCounts and discards stale responses`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // Filtered mode: page 1 returns #101 (comments=7), page 2 returns duplicate #101 + new #102 (comments=12)
                harness.searchIssuesPagedHandler = { _, page ->
                    if (page == 1) {
                        Result.success(
                            PagedResult(
                                items = listOf(sampleIssue(101, commentsCount = 7)),
                                page = 1,
                                hasNextPage = true,
                            ),
                        )
                    } else {
                        Result.success(
                            PagedResult(
                                items =
                                    listOf(
                                        sampleIssue(101, commentsCount = 7),
                                        sampleIssue(102, commentsCount = 12),
                                    ),
                                page = 2,
                                hasNextPage = false,
                            ),
                        )
                    }
                }
                harness.viewModel.setPullRequestsLabelFilter("bug")
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading &&
                        it.pullRequestsSheet.pullRequests.map { pr -> pr.number } == listOf(101)
                }

                harness.viewModel.loadMorePullRequests()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoadingMore &&
                        it.pullRequestsSheet.pullRequests.size == 2
                }
                val filteredMerged = harness.viewModel.pullRequestsState.value
                assertEquals(listOf(101, 102), filteredMerged.pullRequests.map { it.number })
                assertEquals(mapOf(101 to 7, 102 to 12), filteredMerged.commentCounts)
                assertFalse(filteredMerged.hasMore)

                // Unfiltered stale-response guard: change searchQuery while page 2 is in flight
                harness.viewModel.clearPullRequestsFilters()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading &&
                        !it.pullRequestsSheet.hasActiveFilters &&
                        it.pullRequestsSheet.pullRequests.map { pr -> pr.number } == listOf(1) &&
                        it.pullRequestsSheet.hasMore
                }

                val page2Started = CountDownLatch(1)
                val releasePage2 = CountDownLatch(1)
                val page2Returned = CountDownLatch(1)
                harness.prsPagedHandler = { _, page ->
                    if (page == 2) {
                        page2Started.countDown()
                        releasePage2.await(5, TimeUnit.SECONDS)
                        page2Returned.countDown()
                        Result.success(PagedResult(items = listOf(samplePr(999)), page = 2, hasNextPage = false))
                    } else {
                        Result.success(PagedResult(items = listOf(samplePr(page)), page = page, hasNextPage = true))
                    }
                }

                harness.viewModel.loadMorePullRequests()
                assertTrue(page2Started.await(5, TimeUnit.SECONDS))

                // Change filter while unfiltered page 2 is still in flight
                harness.viewModel.setPullRequestsAuthorFilter("octocat")
                harness.awaitState {
                    !it.pullRequestsSheet.isLoading &&
                        it.pullRequestsSheet.authorFilter == "octocat" &&
                        it.pullRequestsSheet.pullRequests.map { pr -> pr.number } == listOf(101)
                }

                releasePage2.countDown()
                assertTrue(page2Returned.await(5, TimeUnit.SECONDS))
                delay(50)

                val afterStale = harness.viewModel.pullRequestsState.value
                assertEquals("octocat", afterStale.authorFilter)
                assertEquals(listOf(101), afterStale.pullRequests.map { it.number })
                assertFalse(afterStale.isLoadingMore)
                assertNull(afterStale.loadMoreError)
            } finally {
                harness.close()
            }
        }

    private companion object {
        fun sampleIssue(
            number: Int,
            commentsCount: Int = 0,
        ): IssueSummary =
            IssueSummary(
                id = "issue-$number",
                owner = "xihale",
                repo = "lithub",
                number = number,
                title = "Issue #$number",
                state = "open",
                author = "alice",
                updatedAt = "1d ago",
                commentsCount = commentsCount,
            )

        fun samplePr(number: Int): PullRequestDetail =
            PullRequestDetail(
                id = "pr-$number",
                repoFullName = "xihale/lithub",
                number = number,
                title = "PR #$number",
                authorLogin = "alice",
                state = PrState.OPEN,
                sourceBranch = "feat-$number",
                targetBranch = "main",
                body = "",
                additions = 1,
                deletions = 0,
                changedFilesCount = 1,
                checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
                createdAtRelative = "1d ago",
            )

        fun sampleCommit(
            branch: String?,
            page: Int,
        ): CommitSummary =
            CommitSummary(
                sha = "sha_${branch.orEmpty()}_$page",
                shortSha = "sha$page",
                messageHeadline = "Commit $page on ${branch.orEmpty()}",
                authorName = "Alice",
                authorLogin = "alice",
                authoredAt = "2026-01-01T00:00:00Z",
            )

        fun sampleWorkflowRun(id: String): WorkflowRunItem =
            WorkflowRunItem(
                id = id,
                name = "CI",
                displayTitle = "Run $id",
                runNumber = 1,
                branch = "main",
                event = "push",
                status = CheckStatus.PASSING,
                actorLogin = "octocat",
            )

        fun sampleRelease(page: Int): ReleaseItem =
            ReleaseItem(
                id = "release-$page",
                tagName = "v1.0.$page",
                name = "Release 1.0.$page",
            )
    }
}
