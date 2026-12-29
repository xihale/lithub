package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList

class RepoViewModelDeepLinkTest {
    private data class RecordedSearchCall(
        val owner: String,
        val repo: String,
        val isPullRequest: Boolean?,
        val state: String?,
        val query: String,
        val label: String?,
        val author: String?,
        val sort: String?,
        val page: Int,
    )

    private class DeepLinkHarness {
        val repoSummary =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 100,
                forksCount = 12,
                openIssuesCount = 24,
                openPrsCount = 5,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                viewerCanPush = true,
                isStarred = false,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(repoSummary)
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(GitHubUser(login = "viewer", name = "Viewer", avatarUrl = "")),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())

        var workflowsResult: Result<List<WorkflowSummary>> = Result.success(emptyList())
        var workflowJobsResult: Result<List<WorkflowJobItem>> = Result.success(emptyList())
        var workflowAttemptJobsResult: Result<List<WorkflowJobItem>> = Result.success(emptyList())
        var jobLogsResult: Result<String> = Result.success("Step 1: passed")
        var readmeResult: Result<String?> = Result.success("# Hydrated README")
        val requestedWorkflowFilterIds = CopyOnWriteArrayList<Long?>()
        val requestedLatestJobRunIds = CopyOnWriteArrayList<Long>()
        val requestedAttemptJobsCalls = CopyOnWriteArrayList<Pair<Long, Int>>()
        val requestedJobLogIds = CopyOnWriteArrayList<Long>()
        val overviewIncludeReadmeCalls = CopyOnWriteArrayList<Boolean>()
        val readmeCalls = CopyOnWriteArrayList<String?>()
        val searchRepoIssuesCalls = CopyOnWriteArrayList<RecordedSearchCall>()
        val getRepoIssuesStates = CopyOnWriteArrayList<String>()
        val getRepoPullRequestsStates = CopyOnWriteArrayList<String>()

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        private val baseRepoProxy: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                when (method.returnType) {
                    Flow::class.java -> flowOf<Any>()
                    Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    else -> null
                }
            } as LitHubRepository

        val repository: LitHubRepository =
            object : LitHubRepository by baseRepoProxy {
                override fun observeRepo(
                    owner: String,
                    name: String,
                ): Flow<RepoSummary?> = repoFlow

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                ): RepoSummary {
                    overviewIncludeReadmeCalls += true
                    return repoSummary
                }

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                    includeReadme: Boolean,
                ): RepoSummary {
                    overviewIncludeReadmeCalls += includeReadme
                    return if (includeReadme) repoSummary else repoSummary.copy(readmePreview = "")
                }

                override suspend fun getRepoReadme(
                    owner: String,
                    name: String,
                    ref: String?,
                ): Result<String?> {
                    readmeCalls += ref
                    return readmeResult
                }

                override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

                override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

                override suspend fun getRepoWorkflows(
                    owner: String,
                    repo: String,
                ): Result<List<WorkflowSummary>> = workflowsResult

                override suspend fun getRepoWorkflowRunsPaged(
                    owner: String,
                    repo: String,
                    page: Int,
                    perPage: Int,
                    workflowId: Long?,
                    branch: String?,
                    status: String?,
                    event: String?,
                    actor: String?,
                ): Result<PagedResult<WorkflowRunItem>> {
                    requestedWorkflowFilterIds.add(workflowId)
                    return Result.success(PagedResult(items = emptyList(), page = 1, hasNextPage = false))
                }

                override suspend fun getWorkflowRunJobs(
                    owner: String,
                    name: String,
                    runId: Long,
                ): Result<List<WorkflowJobItem>> {
                    requestedLatestJobRunIds.add(runId)
                    return workflowJobsResult
                }

                override suspend fun getWorkflowRunAttemptJobs(
                    owner: String,
                    name: String,
                    runId: Long,
                    attemptNumber: Int,
                ): Result<List<WorkflowJobItem>> {
                    requestedAttemptJobsCalls.add(runId to attemptNumber)
                    return workflowAttemptJobsResult
                }

                override suspend fun getWorkflowRunArtifacts(
                    owner: String,
                    repo: String,
                    runId: Long,
                ): Result<List<WorkflowArtifact>> = Result.success(emptyList())

                override suspend fun getRepoBranches(
                    owner: String,
                    repo: String,
                ): Result<List<RepoBranchItem>> = Result.success(emptyList())

                override suspend fun getRepoLabels(
                    owner: String,
                    repo: String,
                ): Result<List<RepoLabel>> = Result.success(emptyList())

                override suspend fun getWorkflowJobLogs(
                    owner: String,
                    name: String,
                    jobId: Long,
                ): Result<String> {
                    requestedJobLogIds.add(jobId)
                    return jobLogsResult
                }

                override suspend fun getIssueTemplates(
                    owner: String,
                    repo: String,
                    ref: String?,
                ): Result<IssueTemplateDiscoveryResult> = Result.success(IssueTemplateDiscoveryResult())

                override suspend fun getRepoIssuesPaged(
                    owner: String,
                    repo: String,
                    state: String,
                    includePullRequests: Boolean,
                    page: Int,
                    perPage: Int,
                ): Result<PagedResult<IssueSummary>> {
                    getRepoIssuesStates += state
                    return Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
                }

                override suspend fun getRepoPullRequestsPaged(
                    owner: String,
                    repo: String,
                    state: String,
                    page: Int,
                    perPage: Int,
                ): Result<PagedResult<PullRequestDetail>> {
                    getRepoPullRequestsStates += state
                    return Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
                }

                override suspend fun searchRepoIssuesPaged(
                    owner: String,
                    repo: String,
                    isPullRequest: Boolean?,
                    state: String?,
                    query: String,
                    label: String?,
                    author: String?,
                    sort: String?,
                    page: Int,
                    perPage: Int,
                ): Result<PagedResult<IssueSummary>> {
                    searchRepoIssuesCalls +=
                        RecordedSearchCall(
                            owner = owner,
                            repo = repo,
                            isPullRequest = isPullRequest,
                            state = state,
                            query = query,
                            label = label,
                            author = author,
                            sort = sort,
                            page = page,
                        )
                    return Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
                }
            }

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

        suspend fun awaitActions(predicate: (RepoActionsSheetState) -> Boolean) {
            repeat(80) {
                if (predicate(viewModel.actionsState.value)) return
                delay(15)
            }
            assertTrue(
                "Timed out waiting for RepoActionsSheetState condition: ${viewModel.actionsState.value}",
                predicate(viewModel.actionsState.value),
            )
        }

        suspend fun awaitIssues(predicate: (RepoIssuesSheetState) -> Boolean) {
            repeat(80) {
                if (predicate(viewModel.issuesState.value)) return
                delay(15)
            }
            assertTrue(
                "Timed out waiting for RepoIssuesSheetState condition: ${viewModel.issuesState.value}",
                predicate(viewModel.issuesState.value),
            )
        }

        fun close() {
            scope.cancel()
        }
    }

    @Test
    fun `workflowFile deep link matches workflow path and applies workflow filter`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                harness.workflowsResult =
                    Result.success(
                        listOf(
                            WorkflowSummary(
                                id = 101L,
                                name = "CI",
                                path = ".github/workflows/ci.yml",
                            ),
                            WorkflowSummary(
                                id = 202L,
                                name = "Release",
                                path = ".github/workflows/release.yml",
                            ),
                        ),
                    )

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(workflowFile = "ci.yml"),
                )

                harness.awaitActions {
                    !it.isLoadingWorkflows &&
                        it.workflowIdFilter == 101L &&
                        !it.isLoading &&
                        101L in harness.requestedWorkflowFilterIds
                }

                assertEquals(RepoActiveSubpage.ACTIONS, harness.viewModel.activeSubpage.value)
                assertEquals(101L, harness.viewModel.actionsState.value.workflowIdFilter)
                assertTrue(101L in harness.requestedWorkflowFilterIds)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `missing workflowFile deep link stays gracefully on RepoActions without filter`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                harness.workflowsResult =
                    Result.success(
                        listOf(
                            WorkflowSummary(
                                id = 101L,
                                name = "CI",
                                path = ".github/workflows/ci.yml",
                            ),
                        ),
                    )

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(workflowFile = "does-not-exist.yml"),
                )

                harness.awaitActions { !it.isLoadingWorkflows && it.workflows.isNotEmpty() }

                assertEquals(RepoActiveSubpage.ACTIONS, harness.viewModel.activeSubpage.value)
                assertNull(harness.viewModel.actionsState.value.workflowIdFilter)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `jobId deep link auto-opens matching workflow job logs`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                val targetJob =
                    WorkflowJobItem(
                        id = 67890L,
                        name = "Unit Tests",
                        status = "completed",
                        conclusion = "failure",
                    )
                harness.workflowJobsResult =
                    Result.success(
                        listOf(
                            WorkflowJobItem(id = 11111L, name = "Lint", status = "completed", conclusion = "success"),
                            targetJob,
                        ),
                    )
                harness.jobLogsResult = Result.success("Failure in test suite")

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(runId = 12345L, jobId = 67890L),
                )

                harness.awaitActions {
                    it.selectedJob?.id == 67890L && !it.isLoadingLogs && it.jobLogs == "Failure in test suite"
                }

                assertEquals(
                    "12345",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.id,
                )
                assertEquals(
                    67890L,
                    harness.viewModel.actionsState.value.selectedJob
                        ?.id,
                )
                assertEquals(listOf(67890L), harness.requestedJobLogIds)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `missing jobId deep link stays gracefully on WorkflowRunDetail`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                harness.workflowJobsResult =
                    Result.success(
                        listOf(
                            WorkflowJobItem(id = 11111L, name = "Lint", status = "completed", conclusion = "success"),
                        ),
                    )

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Actions(runId = 12345L, jobId = 99999L),
                )

                harness.awaitActions { !it.isLoadingJobs && it.jobs.size == 1 }

                assertEquals(
                    "12345",
                    harness.viewModel.actionsState.value.selectedRun
                        ?.id,
                )
                assertNull(harness.viewModel.actionsState.value.selectedJob)
                assertTrue(harness.requestedJobLogIds.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `attemptNumber deep link fetches attempt-specific jobs and opens matching job logs`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                val attemptJob =
                    WorkflowJobItem(
                        id = 77777L,
                        name = "Attempt 2 Tests",
                        status = "completed",
                        conclusion = "success",
                    )
                harness.workflowAttemptJobsResult = Result.success(listOf(attemptJob))
                harness.jobLogsResult = Result.success("Attempt 2 log output")

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.Actions(
                            runId = 9876543210L,
                            jobId = 77777L,
                            attemptNumber = 2,
                        ),
                )

                harness.awaitActions {
                    it.selectedJob?.id == 77777L && !it.isLoadingLogs && it.jobLogs == "Attempt 2 log output"
                }

                assertEquals(listOf(9876543210L to 2), harness.requestedAttemptJobsCalls)
                assertTrue(harness.requestedLatestJobRunIds.isEmpty())
                assertEquals(2, harness.viewModel.actionsState.value.selectedAttemptNumber)
                assertEquals(listOf(77777L), harness.requestedJobLogIds)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `attemptNumber 404 surfaces jobsError state and retryJobs preserves attemptNumber`() =
        runBlocking {
            val harness = DeepLinkHarness()
            try {
                harness.workflowAttemptJobsResult = Result.failure(IllegalStateException("HTTP 404 Not Found"))

                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination =
                        RepoInitialDestination.Actions(
                            runId = 9876543210L,
                            attemptNumber = 99,
                        ),
                )

                harness.awaitActions { !it.isLoadingJobs && it.jobsError != null }

                assertEquals(GitHubError.NotFound, harness.viewModel.actionsState.value.jobsError)
                assertEquals(listOf(9876543210L to 99), harness.requestedAttemptJobsCalls)
                assertTrue(harness.requestedLatestJobRunIds.isEmpty())

                harness.workflowAttemptJobsResult =
                    Result.success(
                        listOf(
                            WorkflowJobItem(id = 42L, name = "Recovered", status = "completed", conclusion = "success"),
                        ),
                    )
                harness.viewModel.retryJobs()
                harness.awaitActions { !it.isLoadingJobs && it.jobs.size == 1 && it.jobsError == null }

                assertEquals(
                    listOf(9876543210L to 99, 9876543210L to 99),
                    harness.requestedAttemptJobsCalls,
                )
                assertTrue(harness.requestedLatestJobRunIds.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `new issue deep link opens composer with prefilled fields and chooser preference`() =
        runBlocking {
            val harness = DeepLinkHarness()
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

                harness.viewModel.dismissIssueComposer()
                val dismissed = harness.viewModel.issuesState.value
                assertFalse(dismissed.isComposerOpen)
                assertNull(dismissed.composerInitialTitle)
                assertNull(dismissed.composerInitialBody)
                assertTrue(dismissed.composerInitialLabels.isEmpty())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `non-overview deep link defers README until subpage is dismissed back to overview`() =
        runBlocking {
            val harness = DeepLinkHarness()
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
            val harness = DeepLinkHarness()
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
}
