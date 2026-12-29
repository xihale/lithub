package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.WorkflowRunItem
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class RepoViewModelErrorAndPaginationTest {
    private class TestHarness(
        var fileHandler: (path: String, ref: String?) -> Result<CodeFile> = { path, ref ->
            Result.success(
                CodeFile(
                    repoFullName = "xihale/lithub",
                    path = path,
                    branch = ref ?: "main",
                    language = "Markdown",
                    lines = listOf("# README on ${ref ?: "main"}"),
                ),
            )
        },
        var issuesPagedHandler: (state: String, page: Int) -> Result<PagedResult<IssueSummary>> = { _, page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleIssue(page)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
        var searchIssuesPagedHandler: (isPr: Boolean, page: Int) -> Result<PagedResult<IssueSummary>> = { _, page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleIssue(page + 100)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
        var prsPagedHandler: (state: String, page: Int) -> Result<PagedResult<PullRequestDetail>> = { _, page ->
            Result.success(
                PagedResult(
                    items = listOf(samplePr(page)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
        var commitsPagedHandler: (branch: String?, page: Int) -> Result<PagedResult<CommitSummary>> = { branch, page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleCommit(branch, page)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
        var forksPagedHandler: (sort: String, page: Int) -> Result<PagedResult<RepoSummary>> = { sort, page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleFork(sort, page)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
        var workflowRunsPagedHandler: (page: Int) -> Result<PagedResult<WorkflowRunItem>> = { page ->
            Result.success(
                PagedResult(
                    items = listOf(sampleWorkflowRun(page)),
                    page = page,
                    hasNextPage = page == 1,
                ),
            )
        },
    ) {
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
                openPrsCount = 0,
                defaultBranch = "main",
                readmePreview = "# Main README",
                viewerCanPush = true,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = ""),
                ),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        var readmeHandler: (ref: String?) -> Result<String?> = { ref ->
            Result.success("# README on ${ref ?: "main"}")
        }
        val fileCalls = mutableListOf<Pair<String, String?>>()
        val readmeCalls = mutableListOf<String?>()
        var repoOverviewCalls = 0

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
                    name == "getRepoOverview" -> {
                        repoOverviewCalls += 1
                        sampleRepo
                    }
                    name.startsWith("getRepoReadme") -> {
                        val ref = args[2] as String?
                        readmeCalls += ref
                        unboxResult(readmeHandler(ref))
                    }
                    name.startsWith("getRepoFileContent") -> {
                        val path = args[2] as String
                        val ref = args[3] as String?
                        fileCalls += path to ref
                        unboxResult(fileHandler(path, ref))
                    }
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
                    name.startsWith("getRepoForksPaged") -> {
                        val sort = args[2] as String
                        val page = args[3] as Int
                        unboxResult(forksPagedHandler(sort, page))
                    }
                    name.startsWith("getRepoWorkflowRunsPaged") -> {
                        val page = args[2] as Int
                        unboxResult(workflowRunsPagedHandler(page))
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

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )
        private val collector = scope.launch { viewModel.uiState.collect {} }

        suspend fun awaitState(predicate: (RepoUiState) -> Boolean) {
            repeat(50) {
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
    fun `selectBranch clears stale README on non-404 failure and retryBranchReadme recovers`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null && it.effectiveReadme == "# Main README" }

                // First switch succeeds and sets readmeOverride
                harness.viewModel.selectBranch("feat-a")
                harness.awaitState { it.activeBranch == "feat-a" && it.effectiveReadme == "# README on feat-a" }

                // Second switch fails with network error: stale readmeOverride must be cleared and readmeError set
                harness.readmeHandler = { _ -> Result.failure(IOException("network dropped")) }
                harness.viewModel.selectBranch("feat-b")
                harness.awaitState {
                    it.activeBranch == "feat-b" && !it.isLoadingReadme && it.repo?.readmeError != null
                }

                assertNull(harness.viewModel.uiState.value.readmeOverride)
                assertEquals("", harness.viewModel.uiState.value.effectiveReadme)
                assertEquals(
                    GitHubError.NetworkError,
                    harness.viewModel.uiState.value.repo
                        ?.readmeError,
                )

                // retryBranchReadme reloads only active branch README without calling getRepoOverview
                val overviewBeforeRetry = harness.repoOverviewCalls
                harness.readmeCalls.clear()
                harness.fileCalls.clear()
                harness.readmeHandler = { _ -> Result.success("# Recovered feat-b") }
                harness.viewModel.retryBranchReadme()
                harness.awaitState {
                    !it.isLoadingReadme && it.effectiveReadme == "# Recovered feat-b" && it.repo?.readmeError == null
                }

                assertEquals(overviewBeforeRetry, harness.repoOverviewCalls)
                assertEquals(listOf("feat-b"), harness.readmeCalls)
                assertTrue(harness.fileCalls.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `selectBranch treats HTTP 404 README as empty state rather than error`() =
        runBlocking {
            val harness =
                TestHarness().apply {
                    readmeHandler = { _ -> Result.success(null) }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.selectBranch("no-readme-branch")
                harness.awaitState { it.activeBranch == "no-readme-branch" && !it.isLoadingReadme }

                assertNull(harness.viewModel.uiState.value.readmeOverride)
                assertNull(
                    harness.viewModel.uiState.value.repo
                        ?.readmeError,
                )
                assertEquals("", harness.viewModel.uiState.value.effectiveReadme)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMoreIssues sets loadMoreError, clears on filter change, and recovers on retry`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openIssuesSheet()
                harness.awaitState { it.issuesSheet.issues.size == 1 && it.issuesSheet.hasMore }

                // Page 2 fails
                harness.issuesPagedHandler = { _, page ->
                    if (page ==
                        2
                    ) {
                        Result.failure(IOException("offline"))
                    } else {
                        Result.success(PagedResult(listOf(sampleIssue(page)), page, true))
                    }
                }
                harness.viewModel.loadMoreIssues()
                harness.awaitState { !it.issuesSheet.isLoadingMore && it.issuesSheet.loadMoreError != null }

                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.issuesSheet.loadMoreError)
                assertEquals(1, harness.viewModel.uiState.value.issuesSheet.issues.size)

                // Retry recovers
                harness.issuesPagedHandler = { _, page ->
                    Result.success(PagedResult(listOf(sampleIssue(page)), page, false))
                }
                harness.viewModel.loadMoreIssues()
                harness.awaitState { !it.issuesSheet.isLoadingMore && it.issuesSheet.issues.size == 2 }
                assertNull(harness.viewModel.uiState.value.issuesSheet.loadMoreError)

                // Filter change clears loadMoreError
                harness.issuesPagedHandler = { _, page ->
                    if (page == 1) {
                        Result.success(PagedResult(listOf(sampleIssue(10)), 1, true))
                    } else {
                        Result.failure(IOException("fail"))
                    }
                }
                harness.viewModel.loadIssues(state = "closed")
                harness.awaitState {
                    it.issuesSheet.filterState == "closed" &&
                        it.issuesSheet.issues
                            .firstOrNull()
                            ?.number == 10
                }
                harness.viewModel.loadMoreIssues()
                harness.awaitState { it.issuesSheet.loadMoreError != null }
                harness.viewModel.setIssuesFilter("open")
                harness.awaitState { it.issuesSheet.filterState == "open" && it.issuesSheet.loadMoreError == null }
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMorePullRequests records and recovers loadMoreError in unfiltered and filtered modes`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // Unfiltered mode
                harness.viewModel.openPullRequestsSheet()
                harness.awaitState { it.pullRequestsSheet.pullRequests.size == 1 && it.pullRequestsSheet.hasMore }

                harness.prsPagedHandler = { _, page ->
                    if (page == 2) {
                        Result.failure(IOException("pr page 2 failed"))
                    } else {
                        Result.success(PagedResult(listOf(samplePr(page)), page, true))
                    }
                }
                harness.viewModel.loadMorePullRequests()
                harness.awaitState { !it.pullRequestsSheet.isLoadingMore && it.pullRequestsSheet.loadMoreError != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.pullRequestsSheet.loadMoreError)
                assertEquals(1, harness.viewModel.uiState.value.pullRequestsSheet.pullRequests.size)

                harness.prsPagedHandler = { _, page ->
                    Result.success(PagedResult(listOf(samplePr(page)), page, false))
                }
                harness.viewModel.loadMorePullRequests()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoadingMore && it.pullRequestsSheet.pullRequests.size == 2
                }
                assertNull(harness.viewModel.uiState.value.pullRequestsSheet.loadMoreError)

                // Filtered mode
                harness.viewModel.setPullRequestsLabelFilter("bug")
                harness.awaitState {
                    it.pullRequestsSheet.labelFilter == "bug" &&
                        it.pullRequestsSheet.pullRequests.size == 1 &&
                        it.pullRequestsSheet.hasMore
                }
                harness.searchIssuesPagedHandler = { _, page ->
                    if (page == 2) {
                        Result.failure(IOException("search page 2 failed"))
                    } else {
                        Result.success(PagedResult(listOf(sampleIssue(page + 100)), page, true))
                    }
                }
                harness.viewModel.loadMorePullRequests()
                harness.awaitState { !it.pullRequestsSheet.isLoadingMore && it.pullRequestsSheet.loadMoreError != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.pullRequestsSheet.loadMoreError)

                harness.searchIssuesPagedHandler = { _, page ->
                    Result.success(PagedResult(listOf(sampleIssue(page + 100)), page, false))
                }
                harness.viewModel.loadMorePullRequests()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoadingMore && it.pullRequestsSheet.pullRequests.size == 2
                }
                assertNull(harness.viewModel.uiState.value.pullRequestsSheet.loadMoreError)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMoreCommits and loadMoreForks record loadMoreError and recover on retry`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // Commits pagination error + retry
                harness.viewModel.openCommitsSheet()
                harness.awaitState { it.commitsSheet.commits.size == 1 && it.commitsSheet.hasMore }

                harness.commitsPagedHandler = { _, page ->
                    if (page == 2) {
                        Result.failure(IOException("commits page 2 failed"))
                    } else {
                        Result.success(PagedResult(listOf(sampleCommit("main", page)), page, true))
                    }
                }
                harness.viewModel.loadMoreCommits()
                harness.awaitState { !it.commitsSheet.isLoadingMore && it.commitsSheet.loadMoreError != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.commitsSheet.loadMoreError)
                assertEquals(1, harness.viewModel.uiState.value.commitsSheet.commits.size)

                harness.commitsPagedHandler = { branch, page ->
                    Result.success(PagedResult(listOf(sampleCommit(branch, page)), page, false))
                }
                harness.viewModel.loadMoreCommits()
                harness.awaitState { !it.commitsSheet.isLoadingMore && it.commitsSheet.commits.size == 2 }
                assertNull(harness.viewModel.uiState.value.commitsSheet.loadMoreError)

                // Forks pagination error + retry
                harness.viewModel.openForksSheet()
                harness.awaitState { it.forksSheet.forks.size == 1 && it.forksSheet.hasMore }

                harness.forksPagedHandler = { _, page ->
                    if (page == 2) {
                        Result.failure(IOException("forks page 2 failed"))
                    } else {
                        Result.success(PagedResult(listOf(sampleFork("newest", page)), page, true))
                    }
                }
                harness.viewModel.loadMoreForks()
                harness.awaitState { !it.forksSheet.isLoadingMore && it.forksSheet.loadMoreError != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.forksSheet.loadMoreError)
                assertEquals(1, harness.viewModel.uiState.value.forksSheet.forks.size)

                harness.forksPagedHandler = { sort, page ->
                    Result.success(PagedResult(listOf(sampleFork(sort, page)), page, false))
                }
                harness.viewModel.loadMoreForks()
                harness.awaitState { !it.forksSheet.isLoadingMore && it.forksSheet.forks.size == 2 }
                assertNull(harness.viewModel.uiState.value.forksSheet.loadMoreError)
                assertNotNull(
                    harness.viewModel.uiState.value.forksSheet.forks
                        .lastOrNull(),
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadMoreWorkflowRuns records loadMoreError, recovers on retry, and clears on filter reset`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openActionsSheet()
                harness.awaitState { it.actionsSheet.runs.size == 1 && it.actionsSheet.hasMore }

                // Page 2 fails -> sets loadMoreError and preserves page 1 runs
                harness.workflowRunsPagedHandler = { page ->
                    if (page == 2) {
                        Result.failure(IOException("actions page 2 failed"))
                    } else {
                        Result.success(PagedResult(listOf(sampleWorkflowRun(page)), page, true))
                    }
                }
                harness.viewModel.loadMoreWorkflowRuns()
                harness.awaitState { !it.actionsSheet.isLoadingMore && it.actionsSheet.loadMoreError != null }
                assertEquals(GitHubError.NetworkError, harness.viewModel.uiState.value.actionsSheet.loadMoreError)
                assertEquals(1, harness.viewModel.uiState.value.actionsSheet.runs.size)

                // Retry recovers
                harness.workflowRunsPagedHandler = { page ->
                    Result.success(PagedResult(listOf(sampleWorkflowRun(page)), page, false))
                }
                harness.viewModel.loadMoreWorkflowRuns()
                harness.awaitState { !it.actionsSheet.isLoadingMore && it.actionsSheet.runs.size == 2 }
                assertNull(harness.viewModel.uiState.value.actionsSheet.loadMoreError)

                // Reload clears loadMoreError
                harness.workflowRunsPagedHandler = { page ->
                    if (page == 1) {
                        Result.success(PagedResult(listOf(sampleWorkflowRun(10)), 1, true))
                    } else {
                        Result.failure(IOException("fail again"))
                    }
                }
                harness.viewModel.loadWorkflowRuns(isRefresh = true)
                harness.awaitState {
                    it.actionsSheet.runs
                        .firstOrNull()
                        ?.id == "run-10"
                }
                harness.viewModel.loadMoreWorkflowRuns()
                harness.awaitState { it.actionsSheet.loadMoreError != null }

                harness.viewModel.updateActionsStatusFilter("completed")
                harness.awaitState {
                    it.actionsSheet.statusFilter == "completed" &&
                        it.actionsSheet.loadMoreError == null
                }
            } finally {
                harness.close()
            }
        }

    private companion object {
        fun sampleIssue(number: Int): IssueSummary =
            IssueSummary(
                id = "issue-$number",
                owner = "xihale",
                repo = "lithub",
                number = number,
                title = "Issue #$number",
                state = "open",
                author = "alice",
                updatedAt = "1d ago",
                commentsCount = 0,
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

        fun sampleFork(
            sort: String,
            page: Int,
        ): RepoSummary =
            RepoSummary(
                id = "fork-$sort-$page",
                owner = "forker$page",
                name = "lithub",
                description = "Fork $page",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = page,
                forksCount = 0,
                openIssuesCount = 0,
                openPrsCount = 0,
            )

        fun sampleWorkflowRun(page: Int): WorkflowRunItem =
            WorkflowRunItem(
                id = "run-$page",
                name = "CI #$page",
                displayTitle = "Build $page",
                runNumber = page,
                branch = "main",
                event = "push",
                status = CheckStatus.PASSING,
            )
    }

    @Test
    fun `invalid workflow run and release IDs fail with typed ValidationFailed error`() =
        runBlocking {
            val harness = TestHarness()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                var runFailure: Throwable? = null
                harness.viewModel.rerunWorkflowFailedJobs(
                    run = sampleWorkflowRun(1).copy(id = "non-numeric-run-id"),
                ) { result ->
                    runFailure = result.exceptionOrNull()
                }
                assertTrue(runFailure is GitHubErrorException)
                assertEquals(GitHubError.ValidationFailed, GitHubErrorFormatter.classify(runFailure))

                val invalidRelease =
                    ReleaseItem(
                        id = "bad-release-id",
                        tagName = "v1.0.0",
                        name = "Release 1.0",
                        body = "",
                        authorLogin = "alice",
                        publishedAt = "2026-01-01T00:00:00Z",
                    )
                var updateFailure: Throwable? = null
                harness.viewModel.updateRelease(
                    release = invalidRelease,
                    tagName = "v1.0.0",
                    name = "Release 1.0",
                    body = "",
                    draft = false,
                    prerelease = false,
                ) { result ->
                    updateFailure = result.exceptionOrNull()
                }
                assertTrue(updateFailure is GitHubErrorException)
                assertEquals(GitHubError.ValidationFailed, GitHubErrorFormatter.classify(updateFailure))

                var deleteFailure: Throwable? = null
                harness.viewModel.deleteRelease(release = invalidRelease) { result ->
                    deleteFailure = result.exceptionOrNull()
                }
                assertTrue(deleteFailure is GitHubErrorException)
                assertEquals(GitHubError.ValidationFailed, GitHubErrorFormatter.classify(deleteFailure))
            } finally {
                harness.close()
            }
        }
}
