package com.lithub.android.feature.repo

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoBranchItem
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RepoWorkItemSearchRecompositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun issuesRootAndListContainer_recordZeroRecompositionsAcrossTenTypedCharactersDuringDebounceWindow() {
        val harness = WorkItemSearchRecompHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var rootRecompositions = 0
        var listItemRecompositions = 0

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(owner = "xihale", name = "lithub")
            vm.openIssuesSheet()

            composeRule.setContent {
                LitHubTheme {
                    val issuesState by vm.issuesState.collectAsStateWithLifecycle()
                    SideEffect { rootRecompositions++ }
                    RepoWorkItemListScaffold(
                        title = "Issues",
                        subtitle = "xihale/lithub",
                        filterState = issuesState.filterState,
                        searchQueryFlow = vm.issuesSearchQuery,
                        searchPlaceholder = "Search issues",
                        labelFilter = issuesState.labelFilter,
                        authorFilter = issuesState.authorFilter,
                        sortOption = issuesState.sortOption,
                        availableLabels = issuesState.availableLabels,
                        isLoadingLabels = issuesState.isLoadingLabels,
                        hasActiveFilters = issuesState.hasActiveFilters,
                        items = issuesState.issues,
                        isLoading = issuesState.isLoading,
                        isRefreshing = issuesState.isRefreshing,
                        errorMessage = issuesState.errorMessage,
                        hasMore = issuesState.hasMore,
                        isLoadingMore = issuesState.isLoadingMore,
                        loadMoreError = issuesState.loadMoreError,
                        isComposerOpen = issuesState.isComposerOpen,
                        onSelectFilter = vm::setIssuesFilter,
                        onSearchQueryChange = vm::setIssuesSearchQuery,
                        onSearchSubmit = { vm.loadIssues() },
                        onLabelFilterChange = vm::setIssuesLabelFilter,
                        onAuthorFilterChange = vm::setIssuesAuthorFilter,
                        onSortOptionChange = vm::setIssuesSortOption,
                        onClearFilters = vm::clearIssuesFilters,
                        onRetry = { vm.loadIssues() },
                        onRefresh = vm::refreshIssues,
                        onLoadMore = vm::loadMoreIssues,
                        onDismiss = {},
                        itemKey = { it.number },
                        itemContentType = { "repo_issue" },
                        primaryAction = {},
                        emptyContent = {},
                        composerContent = {},
                        itemContent = { issue ->
                            SideEffect { listItemRecompositions++ }
                            Text(issue.title)
                        },
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription("Show filters").performClick()
            composeRule.waitForIdle()

            val baselineRoot = rootRecompositions
            val baselineListItems = listItemRecompositions
            val query = "recompose!"
            for (len in 1..query.length) {
                composeRule.runOnIdle {
                    vm.setIssuesSearchQuery(query.substring(0, len))
                }
                composeRule.waitForIdle()
            }

            val rootDelta = rootRecompositions - baselineRoot
            val listDelta = listItemRecompositions - baselineListItems
            println("RECOMP_BENCHMARK_ISSUES rootRecompositionsDelta=$rootDelta listItemRecompositionsDelta=$listDelta")
            assertEquals(0, rootDelta)
            assertEquals(0, listDelta)
            composeRule.onNodeWithText(query).assertIsDisplayed()
            composeRule.onNodeWithText("Clear").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pullRequestsRootAndListContainer_recordZeroRecompositionsAcrossTenTypedCharactersDuringDebounceWindow() {
        val harness = WorkItemSearchRecompHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var rootRecompositions = 0
        var listItemRecompositions = 0

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(owner = "xihale", name = "lithub")
            vm.openPullRequestsSheet()

            composeRule.setContent {
                LitHubTheme {
                    val prState by vm.pullRequestsState.collectAsStateWithLifecycle()
                    SideEffect { rootRecompositions++ }
                    RepoWorkItemListScaffold(
                        title = "Pull requests",
                        subtitle = "xihale/lithub",
                        filterState = prState.filterState,
                        searchQueryFlow = vm.pullRequestsSearchQuery,
                        searchPlaceholder = "Search pull requests",
                        labelFilter = prState.labelFilter,
                        authorFilter = prState.authorFilter,
                        sortOption = prState.sortOption,
                        availableLabels = prState.availableLabels,
                        isLoadingLabels = prState.isLoadingLabels,
                        hasActiveFilters = prState.hasActiveFilters,
                        items = prState.pullRequests,
                        isLoading = prState.isLoading,
                        isRefreshing = prState.isRefreshing,
                        errorMessage = prState.errorMessage,
                        hasMore = prState.hasMore,
                        isLoadingMore = prState.isLoadingMore,
                        loadMoreError = prState.loadMoreError,
                        isComposerOpen = prState.isComposerOpen,
                        onSelectFilter = vm::setPullRequestsFilter,
                        onSearchQueryChange = vm::setPullRequestsSearchQuery,
                        onSearchSubmit = { vm.loadPullRequests() },
                        onLabelFilterChange = vm::setPullRequestsLabelFilter,
                        onAuthorFilterChange = vm::setPullRequestsAuthorFilter,
                        onSortOptionChange = vm::setPullRequestsSortOption,
                        onClearFilters = vm::clearPullRequestsFilters,
                        onRetry = { vm.loadPullRequests() },
                        onRefresh = vm::refreshPullRequests,
                        onLoadMore = vm::loadMorePullRequests,
                        onDismiss = {},
                        itemKey = { it.number },
                        itemContentType = { "repo_pr" },
                        primaryAction = {},
                        emptyContent = {},
                        composerContent = {},
                        itemContent = { pr ->
                            SideEffect { listItemRecompositions++ }
                            Text(pr.title)
                        },
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription("Show filters").performClick()
            composeRule.waitForIdle()

            val baselineRoot = rootRecompositions
            val baselineListItems = listItemRecompositions
            val query = "stateflow!"
            for (len in 1..query.length) {
                composeRule.runOnIdle {
                    vm.setPullRequestsSearchQuery(query.substring(0, len))
                }
                composeRule.waitForIdle()
            }

            val rootDelta = rootRecompositions - baselineRoot
            val listDelta = listItemRecompositions - baselineListItems
            println("RECOMP_BENCHMARK_PRS rootRecompositionsDelta=$rootDelta listItemRecompositionsDelta=$listDelta")
            assertEquals(0, rootDelta)
            assertEquals(0, listDelta)
            composeRule.onNodeWithText(query).assertIsDisplayed()
            composeRule.onNodeWithText("Clear").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issuesSubpageHost_imeSubmitAndClearFiltersPreserveSearchAndResetBehavior() {
        val harness = WorkItemSearchRecompHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(owner = "xihale", name = "lithub")
            vm.openIssuesSheet()

            composeRule.setContent {
                LitHubTheme {
                    RepoIssuesSubpageHost(
                        viewModel = vm,
                        resolvedOwner = "xihale",
                        resolvedName = "lithub",
                        canTriageIssues = false,
                        isDirectIssues = false,
                        onIssueClick = { _, _, _ -> },
                        onUserClick = {},
                        onBack = {},
                        openUrl = {},
                        openExternalUrl = {},
                        onOpenSavedReplies = null,
                        snackbarHostState = remember { SnackbarHostState() },
                        coroutineScope = rememberCoroutineScope(),
                    )
                }
            }

            composeRule.waitForIdle()
            composeRule.onNodeWithContentDescription("Show filters").performClick()
            composeRule.waitForIdle()

            composeRule.runOnIdle { vm.setIssuesSearchQuery("crash") }
            composeRule.waitForIdle()

            composeRule.onNodeWithText("crash").performImeAction()
            composeRule.waitForIdle()
            assertEquals(listOf("crash"), harness.searchQueries)

            val unfilteredLoadsBeforeClear = harness.unfilteredIssueLoads
            composeRule.onNodeWithText("Clear").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            assertEquals("", vm.issuesSearchQuery.value)
            assertEquals(unfilteredLoadsBeforeClear + 1, harness.unfilteredIssueLoads)
            composeRule.onNodeWithText("Clear").assertDoesNotExist()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun debouncedSearchExecutesAfter300msAndLoadMoreDiscardsStaleQueryResponses() =
        runBlocking {
            val harness = WorkItemSearchRecompHarness()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

            try {
                val vm = harness.createViewModel(scope)
                vm.loadRepo(owner = "xihale", name = "lithub")
                harness.awaitUntil { vm.repoIdentity.value == RepoIdentity("xihale", "lithub") }

                // 300ms debounce executes searchRepoIssuesPaged with latest query
                vm.setIssuesSearchQuery("abc")
                delay(100)
                assertTrue(harness.searchQueries.isEmpty())
                vm.setIssuesSearchQuery("abcdef")
                harness.awaitUntil { harness.searchQueries.contains("abcdef") }
                assertEquals(listOf("abcdef"), harness.searchQueries)

                // Staleness guard: mutate dedicated query flow while page 2 is in flight
                val page2Started = CountDownLatch(1)
                val releasePage2 = CountDownLatch(1)
                val page2Done = CountDownLatch(1)
                harness.issuesPageHandler = { page ->
                    if (page == 1) {
                        Result.success(
                            PagedResult(
                                items = listOf(harness.sampleIssue.copy(id = "issue-1", number = 1)),
                                page = 1,
                                hasNextPage = true,
                            ),
                        )
                    } else {
                        page2Started.countDown()
                        releasePage2.await(5, TimeUnit.SECONDS)
                        page2Done.countDown()
                        Result.success(
                            PagedResult(
                                items = listOf(harness.sampleIssue.copy(id = "issue-999", number = 999)),
                                page = 2,
                                hasNextPage = false,
                            ),
                        )
                    }
                }
                vm.clearIssuesFilters()
                harness.awaitUntil {
                    !vm.issuesState.value.isLoading &&
                        vm.issuesState.value.hasMore &&
                        vm.issuesState.value.issues
                            .map { it.number } == listOf(1)
                }

                vm.loadMoreIssues()
                assertTrue(page2Started.await(5, TimeUnit.SECONDS))

                // Change query via dedicated flow before page 2 completes
                vm.setIssuesSearchQuery("newer-query")
                releasePage2.countDown()
                assertTrue(page2Done.await(5, TimeUnit.SECONDS))
                delay(50)

                // Stale page 2 (#999) must be discarded
                assertEquals(
                    listOf(1),
                    vm.issuesState.value.issues
                        .map { it.number },
                )
            } finally {
                scope.cancel()
            }
        }
}

private class WorkItemSearchRecompHarness {
    val searchQueries = mutableListOf<String>()
    var unfilteredIssueLoads = 0
    var issuesPageHandler: ((Int) -> Result<PagedResult<IssueSummary>>)? = null

    private val repoSummary =
        RepoSummary(
            id = "1",
            owner = "xihale",
            name = "lithub",
            description = "LitHub Android client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFF,
            starsCount = 100,
            forksCount = 12,
            openIssuesCount = 4,
            openPrsCount = 1,
            defaultBranch = "main",
            readmePreview = "# LitHub",
            viewerCanPush = true,
            isStarred = false,
        )

    val sampleIssue =
        IssueSummary(
            id = "issue-1",
            owner = "xihale",
            repo = "lithub",
            number = 1,
            title = "Keep typing responsive",
            state = "open",
            author = "octocat",
            commentsCount = 1,
            updatedAt = "1h ago",
            isPullRequest = false,
        )

    private val samplePr =
        PullRequestDetail(
            id = "42",
            repoFullName = "xihale/lithub",
            number = 42,
            title = "Split search query StateFlow",
            body = "Isolate search query updates",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat/search-flow",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 4,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        )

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
            ): Flow<RepoSummary?> = MutableStateFlow(repoSummary)

            override suspend fun getRepoOverview(
                owner: String,
                name: String,
            ): RepoSummary = repoSummary

            override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

            override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

            override suspend fun getRepoLabels(
                owner: String,
                repo: String,
            ): Result<List<RepoLabel>> = Result.success(emptyList())

            override suspend fun getRepoBranches(
                owner: String,
                repo: String,
            ): Result<List<RepoBranchItem>> = Result.success(emptyList())

            override suspend fun getRepoIssuesPaged(
                owner: String,
                repo: String,
                state: String,
                includePullRequests: Boolean,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<IssueSummary>> {
                unfilteredIssueLoads++
                return issuesPageHandler?.invoke(page)
                    ?: Result.success(PagedResult(items = listOf(sampleIssue), page = page, hasNextPage = false))
            }

            override suspend fun getRepoPullRequestsPaged(
                owner: String,
                repo: String,
                state: String,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<PullRequestDetail>> =
                Result.success(PagedResult(items = listOf(samplePr), page = page, hasNextPage = false))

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
                searchQueries += query
                return Result.success(
                    PagedResult(
                        items = listOf(sampleIssue.copy(isPullRequest = isPullRequest == true)),
                        page = page,
                        hasNextPage = false,
                    ),
                )
            }
        }

    private val authRepository: AuthRepository =
        Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getAuthState" ->
                    MutableStateFlow<AuthState>(
                        AuthState.SignedIn(GitHubUser(login = "viewer", name = "Viewer", avatarUrl = "")),
                    )
                else -> null
            }
        } as AuthRepository

    private val downloadController: FileDownloadController =
        Proxy.newProxyInstance(
            FileDownloadController::class.java.classLoader,
            arrayOf(FileDownloadController::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "observeDownloads" -> MutableStateFlow<List<DownloadTask>>(emptyList())
                else -> null
            }
        } as FileDownloadController

    fun createViewModel(scope: CoroutineScope): RepoViewModel =
        RepoViewModel(
            repository = repository,
            authRepository = authRepository,
            downloadController = downloadController,
            viewModelScope = scope,
        )

    suspend fun awaitUntil(
        timeoutMs: Long = 3_000L,
        predicate: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            delay(10)
        }
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", predicate())
    }
}
