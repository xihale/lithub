package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList

class RepoViewModelWorkItemQueryDeepLinkTest {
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

    private class QueryDeepLinkHarness {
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

        private val repository: LitHubRepository =
            object : LitHubRepository by baseRepoProxy {
                override fun observeRepo(
                    owner: String,
                    name: String,
                ): Flow<RepoSummary?> = repoFlow

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                ): RepoSummary = repoSummary

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                    includeReadme: Boolean,
                ): RepoSummary = if (includeReadme) repoSummary else repoSummary.copy(readmePreview = "")

                override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

                override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

                override suspend fun getRepoLabels(
                    owner: String,
                    repo: String,
                ): Result<List<RepoLabel>> = Result.success(emptyList())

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

        private val authRepository: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAuthState" -> authFlow
                    else -> null
                }
            } as AuthRepository

        private val downloadController: FileDownloadController =
            Proxy.newProxyInstance(
                FileDownloadController::class.java.classLoader,
                arrayOf(FileDownloadController::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "observeDownloads" -> downloadsFlow
                    else -> null
                }
            } as FileDownloadController

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
                endpointProvider = GitHubEndpointProvider.Default,
            )

        fun close() {
            scope.cancel()
        }
    }

    @Test
    fun `filtered issues deep link hydrates native filters and calls searchRepoIssuesPaged`() =
        runBlocking {
            val harness = QueryDeepLinkHarness()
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
            val harness = QueryDeepLinkHarness()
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
            val harness = QueryDeepLinkHarness()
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
