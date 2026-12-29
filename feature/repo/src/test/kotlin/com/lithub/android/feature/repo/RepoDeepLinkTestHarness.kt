package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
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
import org.junit.Assert.assertTrue
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList

internal class RepoDeepLinkTestHarness(
    endpointProvider: GitHubEndpointProvider = GitHubEndpointProvider.Default,
) {
    data class RecordedSearchCall(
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
    var workflowRunByIdHandler: suspend (owner: String, repo: String, runId: Long) -> Result<WorkflowRunItem> =
        { _, _, _ -> Result.failure(UnsupportedOperationException("Not configured")) }
    var workflowJobsResult: Result<List<WorkflowJobItem>> = Result.success(emptyList())
    var workflowAttemptJobsResult: Result<List<WorkflowJobItem>> = Result.success(emptyList())
    var jobLogsResult: Result<String> = Result.success("Step 1: passed")
    var readmeResult: Result<String?> = Result.success("# Hydrated README")
    var releasesPagedResult: Result<PagedResult<ReleaseItem>> =
        Result.success(PagedResult(items = emptyList(), page = 1, hasNextPage = false))
    var releaseByTagHandler: (String) -> Result<ReleaseItem> = {
        Result.failure(IllegalStateException("Release not found"))
    }
    val requestedWorkflowFilterIds = CopyOnWriteArrayList<Long?>()
    val requestedWorkflowRunByIds = CopyOnWriteArrayList<Triple<String, String, Long>>()
    val requestedLatestJobRunIds = CopyOnWriteArrayList<Long>()
    val requestedAttemptJobsCalls = CopyOnWriteArrayList<Pair<Long, Int>>()
    val requestedJobLogIds = CopyOnWriteArrayList<Long>()
    val requestedReleaseTags = CopyOnWriteArrayList<String>()
    val requestedReleasesPages = CopyOnWriteArrayList<Int>()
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

            override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = flowOf(emptyList())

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

            override suspend fun getWorkflowRunById(
                owner: String,
                repo: String,
                runId: Long,
            ): Result<WorkflowRunItem> {
                requestedWorkflowRunByIds.add(Triple(owner, repo, runId))
                return workflowRunByIdHandler(owner, repo, runId)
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

            override suspend fun getRepoReleasesPaged(
                owner: String,
                repo: String,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<ReleaseItem>> {
                requestedReleasesPages.add(page)
                return releasesPagedResult
            }

            override suspend fun getRepoReleaseByTag(
                owner: String,
                repo: String,
                tag: String,
            ): Result<ReleaseItem> {
                requestedReleaseTags.add(tag)
                return releaseByTagHandler(tag)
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
            endpointProvider = endpointProvider,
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

    suspend fun awaitReleases(predicate: (RepoReleasesSheetState) -> Boolean) {
        repeat(80) {
            if (predicate(viewModel.releasesState.value)) return
            delay(15)
        }
        assertTrue(
            "Timed out waiting for RepoReleasesSheetState condition: ${viewModel.releasesState.value}",
            predicate(viewModel.releasesState.value),
        )
    }

    fun close() {
        scope.cancel()
    }
}
