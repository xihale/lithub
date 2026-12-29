package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class RepoViewModelStateIsolationTest {
    private class CountingList<T>(
        private val delegate: List<T>,
        private val onIterate: () -> Unit,
    ) : AbstractList<T>() {
        override val size: Int get() = delegate.size

        override fun get(index: Int): T = delegate[index]

        override fun iterator(): MutableIterator<T> {
            onIterate()
            return delegate.toMutableList().iterator()
        }
    }

    private class TestHarness(
        initialStarred: Boolean = false,
        activePrCount: Int = 100,
    ) {
        val activePrFilterCalls = AtomicInteger(0)

        val primaryRepo =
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
                openPrsCount = activePrCount,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                viewerCanPush = true,
                isStarred = initialStarred,
            )

        val secondaryRepo =
            primaryRepo.copy(
                id = "2",
                owner = "other-owner",
                name = "other-repo",
                readmePreview = "# Other Repo",
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(primaryRepo)
        val prsFlow =
            MutableStateFlow<List<PullRequestDetail>>(
                CountingList(
                    delegate = (1..activePrCount).map { samplePr(it) },
                    onIterate = { activePrFilterCalls.incrementAndGet() },
                ),
            )
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = ""),
                ),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        var workflowRunsResult: Result<List<WorkflowRunItem>> = Result.success(emptyList())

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
                    name == "observeRepo" -> {
                        val owner = args?.getOrNull(0) as? String
                        val repo = args?.getOrNull(1) as? String
                        if (owner == secondaryRepo.owner && repo == secondaryRepo.name) {
                            MutableStateFlow<RepoSummary?>(secondaryRepo)
                        } else {
                            repoFlow
                        }
                    }
                    name == "observeActivePullRequests" -> prsFlow
                    name == "getRepoOverview" -> {
                        val owner = args?.getOrNull(0) as? String
                        if (owner == secondaryRepo.owner) secondaryRepo else primaryRepo
                    }
                    name.startsWith("getRepoIssuesPaged") ->
                        unboxResult(
                            Result.success(
                                PagedResult(
                                    items = listOf(sampleIssue(1)),
                                    page = 1,
                                    hasNextPage = false,
                                ),
                            ),
                        )
                    name.startsWith("searchRepoIssuesPaged") ->
                        unboxResult(
                            Result.success(
                                PagedResult(
                                    items = listOf(sampleIssue(2)),
                                    page = 1,
                                    hasNextPage = false,
                                ),
                            ),
                        )
                    name.startsWith("getRepoPullRequestsPaged") ->
                        unboxResult(
                            Result.success(
                                PagedResult(
                                    items = listOf(samplePr(1)),
                                    page = 1,
                                    hasNextPage = false,
                                ),
                            ),
                        )
                    name.startsWith("getRepoWorkflowRunsPaged") ->
                        unboxResult(
                            workflowRunsResult.map { runs ->
                                PagedResult(
                                    items = runs,
                                    page = 1,
                                    hasNextPage = false,
                                )
                            },
                        )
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

        suspend fun awaitOverview(predicate: (RepoOverviewUiState) -> Boolean) {
            repeat(50) {
                if (predicate(viewModel.overviewState.value)) return
                delay(20)
            }
            assertTrue(
                "Timed out waiting for RepoOverviewUiState condition",
                predicate(viewModel.overviewState.value),
            )
        }

        fun close() {
            scope.cancel()
        }
    }

    @Test
    fun `typing 20 chars in issues and pull requests search emits zero overview updates and zero active PR filters`() =
        runBlocking {
            val harness = TestHarness(activePrCount = 100)
            val overviewEmissions = AtomicInteger(0)
            val backStateEmissions = AtomicInteger(0)
            val collectors =
                listOf(
                    harness.scope.launch {
                        harness.viewModel.overviewState.drop(1).collect {
                            overviewEmissions.incrementAndGet()
                        }
                    },
                    harness.scope.launch {
                        harness.viewModel.subpageBackState.drop(1).collect {
                            backStateEmissions.incrementAndGet()
                        }
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo != null && it.activePullRequests.size == 100 }
                delay(50)

                overviewEmissions.set(0)
                backStateEmissions.set(0)
                harness.activePrFilterCalls.set(0)

                val query20 = "performance-recomp20"
                for (i in 1..query20.length) {
                    harness.viewModel.setIssuesSearchQuery(query20.substring(0, i))
                }
                for (i in 1..query20.length) {
                    harness.viewModel.setPullRequestsSearchQuery(query20.substring(0, i))
                }
                delay(50)

                assertEquals(query20, harness.viewModel.issuesSearchQuery.value)
                assertEquals(query20, harness.viewModel.pullRequestsSearchQuery.value)
                assertEquals(0, overviewEmissions.get())
                assertEquals(0, harness.activePrFilterCalls.get())
                assertEquals(0, backStateEmissions.get())
            } finally {
                collectors.forEach { it.cancel() }
                harness.close()
            }
        }

    @Test
    fun `updating issuesState emits zero updates on sibling subpage and overview flows`() =
        runBlocking {
            val harness = TestHarness(activePrCount = 20)
            val overviewEmissions = AtomicInteger(0)
            val issuesEmissions = AtomicInteger(0)
            val prEmissions = AtomicInteger(0)
            val codeEmissions = AtomicInteger(0)
            val commitsEmissions = AtomicInteger(0)

            val collectors =
                listOf(
                    harness.scope.launch {
                        harness.viewModel.overviewState
                            .drop(1)
                            .collect { overviewEmissions.incrementAndGet() }
                    },
                    harness.scope.launch {
                        harness.viewModel.issuesState
                            .drop(1)
                            .collect { issuesEmissions.incrementAndGet() }
                    },
                    harness.scope.launch {
                        harness.viewModel.pullRequestsState
                            .drop(1)
                            .collect { prEmissions.incrementAndGet() }
                    },
                    harness.scope.launch {
                        harness.viewModel.codeBrowserState
                            .drop(1)
                            .collect { codeEmissions.incrementAndGet() }
                    },
                    harness.scope.launch {
                        harness.viewModel.commitsState
                            .drop(1)
                            .collect { commitsEmissions.incrementAndGet() }
                    },
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo != null }
                harness.viewModel.openIssuesSheet()
                delay(50)

                overviewEmissions.set(0)
                issuesEmissions.set(0)
                prEmissions.set(0)
                codeEmissions.set(0)
                commitsEmissions.set(0)

                harness.viewModel.setIssuesSearchQuery("crash")
                harness.viewModel.setIssuesLabelFilter("bug")
                harness.viewModel.setIssuesSortOption(RepoIssueSort.COMMENTS)
                harness.viewModel.setIssuesFilter("closed")
                delay(50)

                assertTrue("Expected issuesState to emit updates", issuesEmissions.get() > 0)
                assertEquals(0, overviewEmissions.get())
                assertEquals(0, prEmissions.get())
                assertEquals(0, codeEmissions.get())
                assertEquals(0, commitsEmissions.get())
            } finally {
                collectors.forEach { it.cancel() }
                harness.close()
            }
        }

    @Test
    fun `modal sheet toggles emit zero overview updates`() =
        runBlocking {
            val harness = TestHarness(initialStarred = true, activePrCount = 20)
            val overviewEmissions = AtomicInteger(0)
            val collector =
                harness.scope.launch {
                    harness.viewModel.overviewState
                        .drop(1)
                        .collect { overviewEmissions.incrementAndGet() }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo != null && it.repo.isStarred }
                delay(50)

                overviewEmissions.set(0)
                harness.activePrFilterCalls.set(0)

                harness.viewModel.openBranchSheet()
                assertTrue(harness.viewModel.branchSheetState.value.isOpen)
                harness.viewModel.dismissBranchSheet()

                harness.viewModel.onStarActionClick()
                assertTrue(harness.viewModel.starSheetState.value.isOpen)
                harness.viewModel.toggleStarListSelection("list-1")
                harness.viewModel.dismissStarSheet()
                delay(50)

                assertEquals(0, overviewEmissions.get())
                assertEquals(0, harness.activePrFilterCalls.get())
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `actions filter updates emit zero overview updates while workflow runs updates propagate`() =
        runBlocking {
            val harness = TestHarness(activePrCount = 10)
            val overviewEmissions = AtomicInteger(0)
            val collector =
                harness.scope.launch {
                    harness.viewModel.overviewState
                        .drop(1)
                        .collect { overviewEmissions.incrementAndGet() }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo != null }
                delay(50)

                overviewEmissions.set(0)

                // Updating filters with empty runs result should not emit to overviewState
                harness.viewModel.updateActionsStatusFilter("failure")
                harness.viewModel.updateActionsBranchFilter("main")
                delay(50)
                assertEquals(0, overviewEmissions.get())

                // Returning non-empty workflow runs should propagate to overviewState.workflowRuns
                val sampleRun =
                    WorkflowRunItem(
                        id = "42",
                        name = "CI",
                        displayTitle = "Android CI",
                        status = CheckStatus.PASSING,
                        conclusion = "success",
                        branch = "main",
                        event = "push",
                        actorLogin = "viewer",
                        runNumber = 1,
                        htmlUrl = "https://github.com/xihale/lithub/actions/runs/42",
                        updatedAt = "2026-01-01T00:01:00Z",
                    )
                harness.workflowRunsResult = Result.success(listOf(sampleRun))
                harness.viewModel.openActionsSheet()
                harness.awaitOverview { it.workflowRuns.size == 1 && it.workflowRuns.first().id == "42" }
                assertEquals(1, overviewEmissions.get())
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `loadRepo resets all separated subpage flows atomically when switching repository`() =
        runBlocking {
            val harness = TestHarness(activePrCount = 10)
            val collector = harness.scope.launch { harness.viewModel.overviewState.collect {} }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo?.fullName == "xihale/lithub" }
                assertEquals(RepoIdentity("xihale", "lithub"), harness.viewModel.repoIdentity.value)

                harness.viewModel.openIssuesSheet()
                harness.viewModel.setIssuesSearchQuery("memory-leak")
                harness.viewModel.setPullRequestsSearchQuery("split-flows")
                harness.viewModel.openBranchSheet()
                assertEquals(RepoActiveSubpage.ISSUES, harness.viewModel.activeSubpage.value)
                assertEquals("memory-leak", harness.viewModel.issuesSearchQuery.value)
                assertEquals("split-flows", harness.viewModel.pullRequestsSearchQuery.value)
                assertTrue(harness.viewModel.branchSheetState.value.isOpen)

                harness.viewModel.loadRepo("other-owner", "other-repo")
                harness.awaitOverview { it.repo?.fullName == "other-owner/other-repo" }

                assertEquals(RepoIdentity("other-owner", "other-repo"), harness.viewModel.repoIdentity.value)
                assertEquals(RepoActiveSubpage.NONE, harness.viewModel.activeSubpage.value)
                assertEquals(RepoStarListsSheetState(), harness.viewModel.starSheetState.value)
                assertEquals(RepoCodeBrowserState(), harness.viewModel.codeBrowserState.value)
                assertEquals(RepoBranchSheetState(), harness.viewModel.branchSheetState.value)
                assertEquals(RepoIssuesSheetState(), harness.viewModel.issuesState.value)
                assertEquals("", harness.viewModel.issuesSearchQuery.value)
                assertEquals(RepoPullRequestsSheetState(), harness.viewModel.pullRequestsState.value)
                assertEquals("", harness.viewModel.pullRequestsSearchQuery.value)
                assertEquals(RepoCommitsSheetState(), harness.viewModel.commitsState.value)
                assertEquals(RepoCompareSheetState(), harness.viewModel.compareState.value)
                assertEquals(RepoActionsSheetState(), harness.viewModel.actionsState.value)
                assertEquals(RepoReleasesSheetState(), harness.viewModel.releasesState.value)
                assertEquals(RepoPeopleSheetState(), harness.viewModel.peopleState.value)
                assertEquals(RepoForksSheetState(), harness.viewModel.forksState.value)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `benchmark 50 sequential search keystrokes with 100 active PRs emits zero overview updates`() =
        runBlocking {
            val harness = TestHarness(activePrCount = 100)
            val overviewEmissions = AtomicInteger(0)
            val collector =
                harness.scope.launch {
                    harness.viewModel.overviewState.drop(1).collect {
                        overviewEmissions.incrementAndGet()
                    }
                }
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitOverview { it.repo != null && it.activePullRequests.size == 100 }
                delay(50)

                overviewEmissions.set(0)
                harness.activePrFilterCalls.set(0)

                val startNs = System.nanoTime()
                val query = StringBuilder()
                repeat(50) { idx ->
                    query.append(('a' + (idx % 26)))
                    harness.viewModel.setIssuesSearchQuery(query.toString())
                    delay(5)
                }
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                println(
                    "POST_FIX_BENCHMARK emissions=${overviewEmissions.get()} " +
                        "activePrFilterCalls=${harness.activePrFilterCalls.get()} " +
                        "elapsedMs=$elapsedMs",
                )

                assertEquals(50, harness.viewModel.issuesSearchQuery.value.length)
                assertEquals(0, overviewEmissions.get())
                assertEquals(0, harness.activePrFilterCalls.get())
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    private companion object {
        fun sampleIssue(number: Int) =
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

        fun samplePr(number: Int) =
            PullRequestDetail(
                id = "pr-$number",
                repoFullName = "xihale/lithub",
                number = number,
                title = "PR #$number",
                authorLogin = "bob",
                state = PrState.OPEN,
                sourceBranch = "feat-$number",
                targetBranch = "main",
                body = "",
                additions = 10,
                deletions = 2,
                changedFilesCount = 1,
                checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
                createdAtRelative = "1d ago",
            )
    }
}
