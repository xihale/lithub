package com.lithub.android.feature.repo

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RepoPullRequestsBackStackTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun openingPrFromPullRequestsSubpage_preservesActiveSubpageAndFilters() {
        val harness = PullRequestsTestHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val openedPrs = mutableListOf<Pair<String, Int>>()

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(owner = "xihale", name = "lithub")
            vm.openPullRequestsSheet()
            vm.setPullRequestsFilter("closed")
            vm.setPullRequestsSearchQuery("routing")
            vm.setPullRequestsLabelFilter("bug")
            vm.loadPullRequests()

            composeRule.setContent {
                LitHubTheme {
                    RepoPullRequestsSubpageHost(
                        viewModel = vm,
                        resolvedOwner = "xihale",
                        resolvedName = "lithub",
                        defaultBranch = "main",
                        activeBranch = "main",
                        isDirectPullRequests = false,
                        onOpenPr = { repoFullName, number -> openedPrs += repoFullName to number },
                        onUserClick = {},
                        onBack = {},
                        openUrl = {},
                        onOpenSavedReplies = null,
                        snackbarHostState = remember { SnackbarHostState() },
                        coroutineScope = rememberCoroutineScope(),
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Fix PR back stack").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("xihale/lithub" to 42), openedPrs)
            assertEquals(RepoActiveSubpage.PULL_REQUESTS, vm.activeSubpage.value)
            assertEquals("closed", vm.pullRequestsState.value.filterState)
            assertEquals("routing", vm.pullRequestsSearchQuery.value)
            assertEquals("bug", vm.pullRequestsState.value.labelFilter)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun directPullRequestsDestination_dismissCallsOnBack() {
        val harness = PullRequestsTestHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var backCalls = 0

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(
                owner = "xihale",
                name = "lithub",
                initialDestination = RepoInitialDestination.PullRequests(),
            )
            composeRule.setContent {
                LitHubTheme {
                    RepoPullRequestsSubpageHost(
                        viewModel = vm,
                        resolvedOwner = "xihale",
                        resolvedName = "lithub",
                        defaultBranch = "main",
                        activeBranch = "main",
                        isDirectPullRequests = true,
                        onOpenPr = { _, _ -> },
                        onUserClick = {},
                        onBack = { backCalls++ },
                        openUrl = {},
                        onOpenSavedReplies = null,
                        snackbarHostState = remember { SnackbarHostState() },
                        coroutineScope = rememberCoroutineScope(),
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            assertEquals(1, backCalls)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun directPullRequestsDestination_withInitialQueryAutoExpandsFilterBar() {
        val harness = PullRequestsTestHarness()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        try {
            val vm = harness.createViewModel(scope)
            vm.loadRepo(
                owner = "xihale",
                name = "lithub",
                initialDestination =
                    RepoInitialDestination.PullRequests(
                        initialQuery = """is:merged assignee:octocat label:"release blocker"""",
                    ),
            )
            composeRule.setContent {
                LitHubTheme {
                    RepoPullRequestsSubpageHost(
                        viewModel = vm,
                        resolvedOwner = "xihale",
                        resolvedName = "lithub",
                        defaultBranch = "main",
                        activeBranch = "main",
                        isDirectPullRequests = true,
                        onOpenPr = { _, _ -> },
                        onUserClick = {},
                        onBack = {},
                        openUrl = {},
                        onOpenSavedReplies = null,
                        snackbarHostState = remember { SnackbarHostState() },
                        coroutineScope = rememberCoroutineScope(),
                    )
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithContentDescription("Hide filters").assertIsDisplayed()
            composeRule.onNodeWithText("is:merged assignee:octocat").assertIsDisplayed()
            composeRule.onNodeWithText("Clear").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }
}

private class PullRequestsTestHarness {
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
            openIssuesCount = 4,
            openPrsCount = 1,
            defaultBranch = "main",
            readmePreview = "# LitHub",
            viewerCanPush = true,
            isStarred = false,
        )

    private val samplePr =
        PullRequestDetail(
            id = "42",
            repoFullName = "xihale/lithub",
            number = 42,
            title = "Fix PR back stack",
            body = "Preserve PR subpage and filters",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "fix-pr",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 4,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        )

    private val sampleFilteredPr =
        IssueSummary(
            id = "42",
            owner = "xihale",
            repo = "lithub",
            number = 42,
            title = "Fix PR back stack",
            state = "CLOSED",
            author = "octocat",
            commentsCount = 2,
            updatedAt = "1h ago",
            isPullRequest = true,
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

            override suspend fun getRepoPullRequestsPaged(
                owner: String,
                repo: String,
                state: String,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<PullRequestDetail>> =
                Result.success(
                    PagedResult(
                        items = listOf(samplePr),
                        page = page,
                        hasNextPage = false,
                    ),
                )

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
            ): Result<PagedResult<IssueSummary>> =
                Result.success(
                    PagedResult(
                        items = listOf(sampleFilteredPr),
                        page = page,
                        hasNextPage = false,
                    ),
                )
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
}
