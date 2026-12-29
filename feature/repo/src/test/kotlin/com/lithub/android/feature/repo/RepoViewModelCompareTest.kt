package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoComparison
import com.lithub.android.core.model.RepoSummary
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class RepoViewModelCompareTest {
    private class TestHarness(
        defaultBranch: String = "main",
        val compareHandler: (repoFullName: String, base: String, head: String) -> Result<RepoComparison> =
            { _, base, head ->
                Result.success(
                    RepoComparison(
                        baseRef = base,
                        headRef = head,
                        status = if (base == head) "identical" else "ahead",
                        aheadBy = if (base == head) 0 else 2,
                        behindBy = 0,
                        totalCommits = if (base == head) 0 else 2,
                        commits =
                            if (base == head) {
                                emptyList()
                            } else {
                                listOf(
                                    CommitSummary(
                                        sha = "abc1234567890",
                                        shortSha = "abc1234",
                                        messageHeadline = "Compare $base...$head",
                                        authorName = "Alice",
                                        authorLogin = "alice",
                                        authoredAt = "2026-01-01T00:00:00Z",
                                    ),
                                )
                            },
                        files =
                            if (base == head) {
                                emptyList()
                            } else {
                                listOf(
                                    DiffFile(
                                        fileName = "Main.kt",
                                        path = "app/Main.kt",
                                        status = "modified",
                                        additions = 10,
                                        deletions = 2,
                                    ),
                                )
                            },
                    ),
                )
            },
        val branches: List<RepoBranchItem> =
            listOf(
                RepoBranchItem(name = defaultBranch, sha = "1111111"),
                RepoBranchItem(name = "feature/auth", sha = "2222222"),
            ),
        val tags: List<RepoBranchItem> =
            listOf(
                RepoBranchItem(name = "v1.0.0", sha = "3333333"),
                RepoBranchItem(name = "v1.1.0", sha = "4444444"),
            ),
        val branchesHandler: () -> Result<List<RepoBranchItem>> = { Result.success(branches) },
        val tagsHandler: () -> Result<List<RepoBranchItem>> = { Result.success(tags) },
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
                defaultBranch = defaultBranch,
                readmePreview = "# LitHub",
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
        val compareCalls = CopyOnWriteArrayList<Triple<String, String, String>>()
        val branchesCallCount = AtomicInteger(0)
        val tagsCallCount = AtomicInteger(0)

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
                    name == "withForceRefresh" -> {
                        @Suppress("UNCHECKED_CAST")
                        val block = args[0] as Function1<Any?, Any?>
                        block.invoke(args[1])
                    }
                    name.startsWith("compareRefs") -> {
                        val repoFullName = args[0] as String
                        val base = args[1] as String
                        val head = args[2] as String
                        compareCalls += Triple(repoFullName, base, head)
                        unboxResult(compareHandler(repoFullName, base, head))
                    }
                    name.startsWith("getRepoBranches") -> {
                        branchesCallCount.incrementAndGet()
                        unboxResult(branchesHandler())
                    }
                    name.startsWith("getRepoTags") -> {
                        tagsCallCount.incrementAndGet()
                        unboxResult(tagsHandler())
                    }
                    name.startsWith("getCommitDetail") -> {
                        val sha = args[2] as String
                        unboxResult(
                            Result.success(
                                CommitDetail(
                                    summary =
                                        CommitSummary(
                                            sha = sha,
                                            shortSha = sha.take(7),
                                            messageHeadline = "Detail for $sha",
                                            authorName = "Alice",
                                            authorLogin = "alice",
                                            authoredAt = "2026-01-01T00:00:00Z",
                                        ),
                                    additions = 10,
                                    deletions = 2,
                                    files = emptyList(),
                                ),
                            ),
                        )
                    }
                    else ->
                        when (method.returnType) {
                            Flow::class.java -> flowOf<Any>()
                            Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            Long::class.javaPrimitiveType -> 0L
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

        fun startCollecting() =
            scope.launch {
                viewModel.uiState.collect {}
            }

        suspend fun awaitState(
            timeoutMs: Long = 2_000L,
            predicate: (RepoUiState) -> Boolean,
        ): RepoUiState {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val current = viewModel.uiState.value
                if (predicate(current)) return current
                delay(10)
            }
            return viewModel.uiState.value
        }

        fun close() {
            scope.cancel()
        }
    }

    @Test
    fun `initial destination compare loads refs and supports changing and swapping refs`() =
        runBlocking {
            val harness = TestHarness()
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Compare(base = "v1.0.0", head = "v1.1.0"),
                )

                val loaded =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.COMPARE &&
                            state.compareSheet.comparison != null &&
                            state.compareSheet.branches.isNotEmpty()
                    }
                assertEquals("v1.0.0", loaded.compareSheet.baseRef)
                assertEquals("v1.1.0", loaded.compareSheet.headRef)
                assertEquals("ahead", loaded.compareSheet.comparison?.status)
                assertEquals(2, loaded.compareSheet.comparison?.aheadBy)
                assertEquals(
                    1,
                    loaded.compareSheet.comparison
                        ?.commits
                        ?.size,
                )
                assertEquals(
                    1,
                    loaded.compareSheet.comparison
                        ?.files
                        ?.size,
                )

                harness.viewModel.setCompareBase("main")
                val updatedBase =
                    harness.awaitState { state ->
                        state.compareSheet.baseRef == "main" &&
                            state.compareSheet.comparison?.baseRef == "main"
                    }
                assertEquals("v1.1.0", updatedBase.compareSheet.headRef)

                harness.viewModel.setCompareHead("feature/auth")
                val updatedHead =
                    harness.awaitState { state ->
                        state.compareSheet.headRef == "feature/auth" &&
                            state.compareSheet.comparison?.headRef == "feature/auth"
                    }
                assertEquals("main", updatedHead.compareSheet.baseRef)

                harness.viewModel.swapCompareRefs()
                val swapped =
                    harness.awaitState { state ->
                        state.compareSheet.baseRef == "feature/auth" &&
                            state.compareSheet.headRef == "main" &&
                            state.compareSheet.comparison?.baseRef == "feature/auth"
                    }
                assertEquals("main", swapped.compareSheet.comparison?.headRef)

                harness.viewModel.selectCompareTab(1)
                val filesTab = harness.awaitState { state -> state.compareSheet.selectedTab == 1 }
                assertEquals(1, filesTab.compareSheet.selectedTab)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `implicit base ref resolves to repository default branch`() =
        runBlocking {
            val harness = TestHarness(defaultBranch = "develop")
            harness.repoFlow.value = null
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo(
                    owner = "xihale",
                    name = "lithub",
                    initialDestination = RepoInitialDestination.Compare(base = null, head = "feature/auth"),
                )

                val resolved =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.COMPARE &&
                            state.compareSheet.baseRef == "develop" &&
                            state.compareSheet.comparison?.baseRef == "develop"
                    }
                assertEquals("develop", resolved.compareSheet.baseRef)
                assertEquals("feature/auth", resolved.compareSheet.headRef)
                assertTrue(harness.compareCalls.any { it.second == "develop" && it.third == "feature/auth" })
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `opening commit detail and pr composer from compare returns to compare on close`() =
        runBlocking {
            val harness = TestHarness()
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                harness.awaitState { state ->
                    state.activeSubpage == RepoActiveSubpage.COMPARE && state.compareSheet.comparison != null
                }

                // Open commit detail from compare
                harness.viewModel.openCommitDetail("abc1234567890", returnSubpage = RepoActiveSubpage.COMPARE)
                val commitDetailState =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.COMMITS &&
                            state.commitsSheet.selectedCommitSha == "abc1234567890"
                    }
                assertEquals(RepoActiveSubpage.COMPARE, commitDetailState.commitsSheet.returnSubpage)

                // Closing commit detail returns to compare
                harness.viewModel.closeCommitDetail()
                val backToCompare =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.COMPARE &&
                            state.commitsSheet.selectedCommitSha == null
                    }
                assertEquals(RepoActiveSubpage.COMPARE, backToCompare.activeSubpage)

                // Open PR composer with pre-filled base and head
                harness.viewModel.openPrComposer(
                    initialBase = "main",
                    initialHead = "feature/auth",
                    returnSubpage = RepoActiveSubpage.COMPARE,
                )
                val composerState =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.PULL_REQUESTS &&
                            state.pullRequestsSheet.isComposerOpen
                    }
                assertEquals("main", composerState.pullRequestsSheet.initialBaseBranch)
                assertEquals("feature/auth", composerState.pullRequestsSheet.initialHeadBranch)
                assertEquals(RepoActiveSubpage.COMPARE, composerState.pullRequestsSheet.composerReturnSubpage)

                // Dismissing PR composer returns to compare and clears pre-fill
                harness.viewModel.dismissPrComposer()
                val restoredCompare =
                    harness.awaitState { state ->
                        state.activeSubpage == RepoActiveSubpage.COMPARE &&
                            !state.pullRequestsSheet.isComposerOpen
                    }
                assertNull(restoredCompare.pullRequestsSheet.initialBaseBranch)
                assertNull(restoredCompare.pullRequestsSheet.initialHeadBranch)
                assertFalse(restoredCompare.pullRequestsSheet.isComposerOpen)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `compare failure surfaces error state and retry recovers`() =
        runBlocking {
            var shouldFail = true
            val harness =
                TestHarness(
                    compareHandler = { _, base, head ->
                        if (shouldFail) {
                            Result.failure(IllegalStateException("404 Not Found"))
                        } else {
                            Result.success(
                                RepoComparison(
                                    baseRef = base,
                                    headRef = head,
                                    status = "ahead",
                                    aheadBy = 1,
                                    totalCommits = 1,
                                ),
                            )
                        }
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openCompare(baseRef = "main", headRef = "missing-ref")
                val failed =
                    harness.awaitState { state ->
                        state.compareSheet.errorMessage != null && !state.compareSheet.isLoading
                    }
                assertNotNull(failed.compareSheet.errorMessage)
                assertNull(failed.compareSheet.comparison)

                shouldFail = false
                harness.viewModel.retryCompare()
                val recovered =
                    harness.awaitState { state ->
                        state.compareSheet.comparison != null && state.compareSheet.errorMessage == null
                    }
                assertEquals("ahead", recovered.compareSheet.comparison?.status)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    private fun sampleComparison(
        base: String,
        head: String,
    ): RepoComparison =
        RepoComparison(
            baseRef = base,
            headRef = head,
            status = if (base == head) "identical" else "ahead",
            aheadBy = if (base == head) 0 else 1,
            totalCommits = if (base == head) 0 else 1,
        )

    @Test
    fun `setCompareBase and setCompareHead clear stale comparison on ref change and keep it for same ref`() =
        runBlocking {
            val releaseGate = AtomicReference<CountDownLatch?>(null)
            val enteredGate = AtomicReference<CountDownLatch?>(null)
            val harness =
                TestHarness(
                    compareHandler = { _, base, head ->
                        enteredGate.get()?.countDown()
                        releaseGate.get()?.await(2, TimeUnit.SECONDS)
                        Result.success(sampleComparison(base, head))
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                harness.awaitState { it.compareSheet.comparison?.baseRef == "main" && !it.compareSheet.isLoading }

                val callsBeforeSameRef = harness.compareCalls.size
                harness.viewModel.setCompareBase("main")
                harness.viewModel.setCompareHead("feature/auth")
                assertNotNull(harness.viewModel.compareState.value.comparison)
                assertEquals(callsBeforeSameRef, harness.compareCalls.size)

                val baseEntered = CountDownLatch(1)
                val baseRelease = CountDownLatch(1)
                enteredGate.set(baseEntered)
                releaseGate.set(baseRelease)
                harness.viewModel.setCompareBase("v1.0.0")
                assertTrue(baseEntered.await(2, TimeUnit.SECONDS))
                assertNull(harness.viewModel.compareState.value.comparison)
                assertTrue(harness.viewModel.compareState.value.isLoading)
                baseRelease.countDown()
                harness.awaitState { it.compareSheet.comparison?.baseRef == "v1.0.0" && !it.compareSheet.isLoading }

                val headEntered = CountDownLatch(1)
                val headRelease = CountDownLatch(1)
                enteredGate.set(headEntered)
                releaseGate.set(headRelease)
                harness.viewModel.setCompareHead("v1.1.0")
                assertTrue(headEntered.await(2, TimeUnit.SECONDS))
                assertNull(harness.viewModel.compareState.value.comparison)
                assertTrue(harness.viewModel.compareState.value.isLoading)
                headRelease.countDown()
                val loaded =
                    harness.awaitState {
                        it.compareSheet.comparison?.headRef == "v1.1.0" && !it.compareSheet.isLoading
                    }
                assertEquals("v1.0.0", loaded.compareSheet.comparison?.baseRef)
            } finally {
                releaseGate.get()?.countDown()
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `swapCompareRefs clears stale comparison and sets loading while in flight`() =
        runBlocking {
            val releaseGate = AtomicReference<CountDownLatch?>(null)
            val enteredGate = AtomicReference<CountDownLatch?>(null)
            val harness =
                TestHarness(
                    compareHandler = { _, base, head ->
                        enteredGate.get()?.countDown()
                        releaseGate.get()?.await(2, TimeUnit.SECONDS)
                        Result.success(sampleComparison(base, head))
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "v1.0.0", headRef = "v1.1.0")
                harness.awaitState { it.compareSheet.comparison?.baseRef == "v1.0.0" && !it.compareSheet.isLoading }

                val swapEntered = CountDownLatch(1)
                val swapRelease = CountDownLatch(1)
                enteredGate.set(swapEntered)
                releaseGate.set(swapRelease)
                harness.viewModel.swapCompareRefs()
                assertTrue(swapEntered.await(2, TimeUnit.SECONDS))
                val swapLoading = harness.viewModel.compareState.value
                assertEquals("v1.1.0", swapLoading.baseRef)
                assertEquals("v1.0.0", swapLoading.headRef)
                assertNull(swapLoading.comparison)
                assertTrue(swapLoading.isLoading)
                swapRelease.countDown()

                val swapped =
                    harness.awaitState { state ->
                        state.compareSheet.comparison?.baseRef == "v1.1.0" &&
                            state.compareSheet.comparison.headRef == "v1.0.0" &&
                            !state.compareSheet.isLoading
                    }
                assertNotNull(swapped.compareSheet.comparison)
            } finally {
                releaseGate.get()?.countDown()
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `openCompare clears stale comparison on ref change and keeps it for same ref pair`() =
        runBlocking {
            val releaseGate = AtomicReference<CountDownLatch?>(null)
            val enteredGate = AtomicReference<CountDownLatch?>(null)
            val harness =
                TestHarness(
                    compareHandler = { _, base, head ->
                        enteredGate.get()?.countDown()
                        releaseGate.get()?.await(2, TimeUnit.SECONDS)
                        Result.success(sampleComparison(base, head))
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                harness.awaitState { it.compareSheet.comparison?.baseRef == "main" && !it.compareSheet.isLoading }

                val sameEntered = CountDownLatch(1)
                val sameRelease = CountDownLatch(1)
                enteredGate.set(sameEntered)
                releaseGate.set(sameRelease)
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                assertTrue(sameEntered.await(2, TimeUnit.SECONDS))
                assertNotNull(harness.viewModel.compareState.value.comparison)
                sameRelease.countDown()
                harness.awaitState { !it.compareSheet.isLoading }

                val diffEntered = CountDownLatch(1)
                val diffRelease = CountDownLatch(1)
                enteredGate.set(diffEntered)
                releaseGate.set(diffRelease)
                harness.viewModel.openCompare(baseRef = "v1.0.0", headRef = "v1.1.0")
                assertTrue(diffEntered.await(2, TimeUnit.SECONDS))
                assertNull(harness.viewModel.compareState.value.comparison)
                assertTrue(harness.viewModel.compareState.value.isLoading)
                diffRelease.countDown()
                val loaded =
                    harness.awaitState {
                        it.compareSheet.comparison?.baseRef == "v1.0.0" && !it.compareSheet.isLoading
                    }
                assertEquals("v1.1.0", loaded.compareSheet.comparison?.headRef)
            } finally {
                releaseGate.get()?.countDown()
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `refreshCompare preserves cached comparison on failure and clears error on recovery`() =
        runBlocking {
            val shouldFail = AtomicBoolean(false)
            val harness =
                TestHarness(
                    compareHandler = { _, base, head ->
                        if (shouldFail.get()) {
                            Result.failure(IllegalStateException("503 Service Unavailable"))
                        } else {
                            Result.success(sampleComparison(base, head))
                        }
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                harness.awaitState { it.compareSheet.comparison != null && !it.compareSheet.isLoading }

                shouldFail.set(true)
                harness.viewModel.refreshCompare()
                val failed =
                    harness.awaitState { it.compareSheet.errorMessage != null && !it.compareSheet.isRefreshing }
                assertNotNull(failed.compareSheet.comparison)
                assertEquals("main", failed.compareSheet.comparison?.baseRef)
                assertEquals("feature/auth", failed.compareSheet.comparison?.headRef)
                assertFalse(failed.compareSheet.isLoading)

                shouldFail.set(false)
                harness.viewModel.refreshCompare()
                val recovered =
                    harness.awaitState { it.compareSheet.errorMessage == null && !it.compareSheet.isRefreshing }
                assertNotNull(recovered.compareSheet.comparison)
                assertNull(recovered.compareSheet.errorMessage)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `branch failure populates branchesError independently of tags and retryCompareRefs recovers`() =
        runBlocking {
            val failBranches = AtomicBoolean(true)
            val releaseGate = AtomicReference<CountDownLatch?>(null)
            val enteredGate = AtomicReference<CountDownLatch?>(null)
            val expectedBranches =
                listOf(
                    RepoBranchItem(name = "main", sha = "1111111"),
                    RepoBranchItem(name = "feature/auth", sha = "2222222"),
                )
            val harness =
                TestHarness(
                    branchesHandler = {
                        enteredGate.get()?.countDown()
                        releaseGate.get()?.await(2, TimeUnit.SECONDS)
                        if (failBranches.get()) {
                            Result.failure(IllegalStateException("503 Service Unavailable"))
                        } else {
                            Result.success(expectedBranches)
                        }
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                val partial =
                    harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.branchesError != null }
                assertNotNull(partial.compareSheet.branchesError)
                assertNull(partial.compareSheet.tagsError)
                assertTrue(partial.compareSheet.branches.isEmpty())
                assertEquals(2, partial.compareSheet.tags.size)

                failBranches.set(false)
                val retryEntered = CountDownLatch(1)
                val retryRelease = CountDownLatch(1)
                enteredGate.set(retryEntered)
                releaseGate.set(retryRelease)
                harness.viewModel.retryCompareRefs()
                assertTrue(retryEntered.await(2, TimeUnit.SECONDS))
                val retrying = harness.awaitState { it.compareSheet.isLoadingRefs }
                assertTrue(retrying.compareSheet.isLoadingRefs)
                assertNull(retrying.compareSheet.branchesError)
                retryRelease.countDown()

                val recovered =
                    harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.branches.isNotEmpty() }
                assertNull(recovered.compareSheet.branchesError)
                assertNull(recovered.compareSheet.tagsError)
                assertEquals(2, recovered.compareSheet.branches.size)
            } finally {
                releaseGate.get()?.countDown()
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `retryCompareRefs failure over cached refs preserves existing items and sets error`() =
        runBlocking {
            val failBranches = AtomicBoolean(false)
            val expectedBranches =
                listOf(
                    RepoBranchItem(name = "main", sha = "1111111"),
                    RepoBranchItem(name = "feature/auth", sha = "2222222"),
                )
            val harness =
                TestHarness(
                    branchesHandler = {
                        if (failBranches.get()) {
                            Result.failure(IllegalStateException("503 Service Unavailable"))
                        } else {
                            Result.success(expectedBranches)
                        }
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.branches.size == 2 }

                failBranches.set(true)
                harness.viewModel.retryCompareRefs()
                val failedOverCache =
                    harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.branchesError != null }
                assertNotNull(failedOverCache.compareSheet.branchesError)
                assertNull(failedOverCache.compareSheet.tagsError)
                assertEquals(2, failedOverCache.compareSheet.branches.size)
            } finally {
                collector.cancel()
                harness.close()
            }
        }

    @Test
    fun `tag failure populates tagsError independently of branches and screen recovery reloads refs`() =
        runBlocking {
            val failTags = AtomicBoolean(true)
            val expectedTags =
                listOf(
                    RepoBranchItem(name = "v1.0.0", sha = "3333333"),
                    RepoBranchItem(name = "v1.1.0", sha = "4444444"),
                )
            val harness =
                TestHarness(
                    tagsHandler = {
                        if (failTags.get()) {
                            Result.failure(IllegalStateException("503 Service Unavailable"))
                        } else {
                            Result.success(expectedTags)
                        }
                    },
                )
            val collector = harness.startCollecting()
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }
                harness.viewModel.openCompare(baseRef = "main", headRef = "feature/auth")
                val partial =
                    harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.tagsError != null }
                assertNull(partial.compareSheet.branchesError)
                assertNotNull(partial.compareSheet.tagsError)
                assertEquals(2, partial.compareSheet.branches.size)
                assertTrue(partial.compareSheet.tags.isEmpty())

                failTags.set(false)
                harness.viewModel.refreshCompare()
                val healedByRefresh =
                    harness.awaitState {
                        !it.compareSheet.isLoadingRefs &&
                            it.compareSheet.tagsError == null &&
                            it.compareSheet.tags.isNotEmpty()
                    }
                assertEquals(2, healedByRefresh.compareSheet.tags.size)

                failTags.set(true)
                harness.viewModel.retryCompareRefs()
                harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.tagsError != null }
                failTags.set(false)
                harness.viewModel.retryCompare()
                val healedByRetry =
                    harness.awaitState { !it.compareSheet.isLoadingRefs && it.compareSheet.tagsError == null }
                assertEquals(2, healedByRetry.compareSheet.tags.size)
            } finally {
                collector.cancel()
                harness.close()
            }
        }
}
