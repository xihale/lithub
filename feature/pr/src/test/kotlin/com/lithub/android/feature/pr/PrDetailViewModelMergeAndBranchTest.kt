package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class PrDetailViewModelMergeAndBranchTest {
    private data class MergeCall(
        val repoFullName: String,
        val prNumber: Int,
        val mergeMethod: String,
        val commitTitle: String?,
        val commitMessage: String?,
    )

    private data class DeleteBranchCall(
        val owner: String,
        val repo: String,
        val branchName: String,
    )

    @Test
    fun `openMergeSheet filters disallowed merge methods, auto-selects first allowed, and pre-fills title`() =
        runBlocking {
            val pr = samplePr(state = PrState.OPEN, viewerCanMerge = true, viewerCanWrite = true)
            val settings =
                sampleRepoSettings(
                    allowMergeCommit = false,
                    allowSquashMerge = false,
                    allowRebaseMerge = true,
                )
            val harness = createHarness(pr = pr, repoSettingsResult = Result.success(settings))
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitBoundWithRepoSettings()

                harness.vm.openMergeSheet()
                harness.awaitState { it.isMergeSheetOpen && !it.isLoadingMergeSettings }

                val state = harness.vm.uiState.value
                assertEquals(listOf(PrMergeMethod.REBASE), state.allowedMergeMethods)
                assertEquals(PrMergeMethod.REBASE, state.selectedMergeMethod)
                assertEquals("Add merge fields (#42)", harness.vm.mergeCommitTitle.value)
                assertEquals("", harness.vm.mergeCommitMessage.value)
                assertEquals(
                    "openMergeSheet should reuse fresh repo settings loaded by bind instead of calling getRepoSettings again",
                    1,
                    harness.repoSettingsCalls.get(),
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `openMergeSheet shares in-flight repo settings request without triggering a duplicate call`() =
        runBlocking {
            val pr = samplePr(state = PrState.OPEN, viewerCanMerge = true, viewerCanWrite = true)
            val settings =
                sampleRepoSettings(
                    allowMergeCommit = false,
                    allowSquashMerge = true,
                    allowRebaseMerge = false,
                )
            val settingsStarted = CompletableDeferred<Unit>()
            val releaseSettings = CompletableDeferred<Unit>()
            val harness =
                createHarness(
                    pr = pr,
                    repoSettingsResult = Result.success(settings),
                    repoSettingsStarted = settingsStarted,
                    repoSettingsGate = releaseSettings,
                )
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitState { it.pr != null && it.isLoadingRepoSettings }
                withTimeout(2_000L) { settingsStarted.await() }

                harness.vm.openMergeSheet()
                harness.awaitState { it.isMergeSheetOpen && it.isLoadingMergeSettings }
                assertEquals(1, harness.repoSettingsCalls.get())

                releaseSettings.complete(Unit)
                harness.awaitState { it.isMergeSheetOpen && !it.isLoadingMergeSettings }

                val state = harness.vm.uiState.value
                assertEquals(listOf(PrMergeMethod.SQUASH), state.allowedMergeMethods)
                assertEquals(PrMergeMethod.SQUASH, state.selectedMergeMethod)
                assertEquals(1, harness.repoSettingsCalls.get())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `openMergeSheet falls back to all three merge methods when getRepoSettings fails`() =
        runBlocking {
            val pr = samplePr(state = PrState.OPEN, viewerCanMerge = true, viewerCanWrite = true)
            val harness =
                createHarness(
                    pr = pr,
                    repoSettingsResult = Result.failure(RuntimeException("Transient network error")),
                )
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitBoundWithRepoSettings()

                harness.vm.openMergeSheet()
                harness.awaitState { it.isMergeSheetOpen && !it.isLoadingMergeSettings }

                val state = harness.vm.uiState.value
                assertEquals(PrMergeMethod.entries, state.allowedMergeMethods)
                assertEquals(PrMergeMethod.SQUASH, state.selectedMergeMethod)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `confirmMerge sends custom commitTitle and commitMessage on squash merge`() =
        runBlocking {
            val pr = samplePr(state = PrState.OPEN, viewerCanMerge = true, viewerCanWrite = true)
            val settings =
                sampleRepoSettings(
                    allowMergeCommit = true,
                    allowSquashMerge = true,
                    allowRebaseMerge = true,
                    deleteBranchOnMerge = false,
                )
            val harness = createHarness(pr = pr, repoSettingsResult = Result.success(settings))
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitBoundWithRepoSettings()

                harness.vm.openMergeSheet()
                harness.awaitState { it.isMergeSheetOpen && !it.isLoadingMergeSettings }
                harness.vm.selectMergeMethod(PrMergeMethod.SQUASH)
                harness.vm.updateMergeCommitTitle("feat: squash commit (#42)")
                harness.vm.updateMergeCommitMessage("Changelog body line 1")
                assertEquals("feat: squash commit (#42)", harness.vm.mergeCommitTitle.value)
                assertEquals("Changelog body line 1", harness.vm.mergeCommitMessage.value)

                harness.vm.confirmMerge()
                harness.awaitState { it.effectivePrState == PrState.MERGED && !it.isMerging }

                assertEquals(1, harness.mergeCalls.size)
                val call = harness.mergeCalls.single()
                assertEquals("squash", call.mergeMethod)
                assertEquals("feat: squash commit (#42)", call.commitTitle)
                assertEquals("Changelog body line 1", call.commitMessage)
                assertTrue(harness.vm.uiState.value.canDeleteHeadBranch)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `confirmMerge omits commitTitle and commitMessage when rebase method is selected`() =
        runBlocking {
            val pr = samplePr(state = PrState.OPEN, viewerCanMerge = true, viewerCanWrite = true)
            val settings =
                sampleRepoSettings(
                    allowMergeCommit = false,
                    allowSquashMerge = true,
                    allowRebaseMerge = true,
                )
            val harness = createHarness(pr = pr, repoSettingsResult = Result.success(settings))
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitBoundWithRepoSettings()

                harness.vm.openMergeSheet()
                harness.awaitState { it.isMergeSheetOpen && !it.isLoadingMergeSettings }
                harness.vm.updateMergeCommitTitle("Custom title that should be ignored")
                harness.vm.updateMergeCommitMessage("Custom body that should be ignored")
                harness.vm.selectMergeMethod(PrMergeMethod.REBASE)
                harness.awaitState { it.selectedMergeMethod == PrMergeMethod.REBASE }

                harness.vm.confirmMerge()
                harness.awaitState { it.effectivePrState == PrState.MERGED && !it.isMerging }

                assertEquals(1, harness.mergeCalls.size)
                val call = harness.mergeCalls.single()
                assertEquals("rebase", call.mergeMethod)
                assertNull(call.commitTitle)
                assertNull(call.commitMessage)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `delete head branch succeeds for eligible merged same-repo PR and updates UI state`() =
        runBlocking {
            val pr =
                samplePr(
                    state = PrState.MERGED,
                    viewerCanMerge = false,
                    viewerCanWrite = true,
                    headRepoFullName = "xihale/lithub",
                    sourceBranch = "feat/merge-fields",
                    targetBranch = "main",
                )
            val settings = sampleRepoSettings(deleteBranchOnMerge = false)
            val harness = createHarness(pr = pr, repoSettingsResult = Result.success(settings))
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitBoundWithRepoSettings()

                assertTrue(harness.vm.uiState.value.canDeleteHeadBranch)
                harness.vm.requestDeleteHeadBranch()
                harness.awaitState { it.isDeleteBranchDialogOpen }

                harness.vm.confirmDeleteHeadBranch()
                harness.awaitState { it.isHeadBranchDeleted && !it.isDeletingHeadBranch }

                assertEquals(
                    listOf(DeleteBranchCall("xihale", "lithub", "feat/merge-fields")),
                    harness.deleteBranchCalls,
                )
                assertFalse(harness.vm.uiState.value.canDeleteHeadBranch)
                assertFalse(harness.vm.uiState.value.isDeleteBranchDialogOpen)
                assertEquals(
                    UiText.StringResource(R.string.pr_branch_deleted_name, "feat/merge-fields"),
                    harness.vm.uiState.value.snackbarMessage,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `delete head branch treats HTTP 404 and 422 gracefully as already deleted`() =
        runBlocking {
            val pr =
                samplePr(
                    state = PrState.MERGED,
                    viewerCanMerge = false,
                    viewerCanWrite = true,
                    headRepoFullName = "xihale/lithub",
                    sourceBranch = "feat/already-gone",
                    targetBranch = "main",
                )
            val settings = sampleRepoSettings(deleteBranchOnMerge = false)

            for (code in listOf(404, 422)) {
                val httpError =
                    HttpException(
                        Response.error<Unit>(
                            code,
                            """{"message":"Reference does not exist"}""".toResponseBody(
                                "application/json".toMediaType(),
                            ),
                        ),
                    )
                val harness =
                    createHarness(
                        pr = pr,
                        repoSettingsResult = Result.success(settings),
                        deleteBranchResult = Result.failure(httpError),
                    )
                try {
                    harness.vm.bind(pr.repoFullName, pr.number)
                    harness.awaitBoundWithRepoSettings()

                    harness.vm.requestDeleteHeadBranch()
                    harness.awaitState { it.isDeleteBranchDialogOpen }

                    harness.vm.confirmDeleteHeadBranch()
                    harness.awaitState { it.isHeadBranchDeleted && !it.isDeletingHeadBranch }

                    assertEquals(
                        "Expected already-deleted snackbar for HTTP $code",
                        UiText.StringResource(R.string.pr_branch_already_deleted, "feat/already-gone"),
                        harness.vm.uiState.value.snackbarMessage,
                    )
                } finally {
                    harness.close()
                }
            }
        }

    @Test
    fun `canDeletePullRequestHeadBranch rejects forks, deleteBranchOnMerge, same branch, and read-only viewers`() {
        val eligible =
            samplePr(
                state = PrState.MERGED,
                viewerCanMerge = false,
                viewerCanWrite = true,
                headRepoFullName = "xihale/lithub",
                sourceBranch = "feat/x",
                targetBranch = "main",
            )
        assertTrue(
            canDeletePullRequestHeadBranch(
                pr = eligible,
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = false,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
        // Fork PR
        assertFalse(
            canDeletePullRequestHeadBranch(
                pr = eligible.copy(headRepoFullName = "someone-else/lithub"),
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = false,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
        // Missing head repo
        assertFalse(
            canDeletePullRequestHeadBranch(
                pr = eligible.copy(headRepoFullName = null),
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = false,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
        // deleteBranchOnMerge enabled
        assertFalse(
            canDeletePullRequestHeadBranch(
                pr = eligible,
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = true,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
        // Source branch equals base branch
        assertFalse(
            canDeletePullRequestHeadBranch(
                pr = eligible.copy(sourceBranch = "main", targetBranch = "main"),
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = false,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
        // Read-only viewer
        assertFalse(
            canDeletePullRequestHeadBranch(
                pr = eligible.copy(viewerCanMerge = false, viewerCanWrite = false),
                effectiveState = PrState.MERGED,
                deleteBranchOnMerge = false,
                isLoadingRepoSettings = false,
                isHeadBranchDeleted = false,
            ),
        )
    }

    private class Harness(
        val vm: PrDetailViewModel,
        private val scope: CoroutineScope,
        val mergeCalls: MutableList<MergeCall>,
        val deleteBranchCalls: MutableList<DeleteBranchCall>,
        val repoSettingsCalls: AtomicInteger,
        private val repoSettingsCompleted: CompletableDeferred<Unit>,
    ) {
        private val collectorJob =
            scope.launch {
                vm.uiState.collect { }
            }

        suspend fun awaitBoundWithRepoSettings(timeoutMs: Long = 2_000L) {
            withTimeout(timeoutMs) { repoSettingsCompleted.await() }
            awaitState(timeoutMs) { it.pr != null && !it.isLoadingRepoSettings }
        }

        suspend fun awaitState(
            timeoutMs: Long = 2_000L,
            predicate: (PrDetailUiState) -> Boolean,
        ) {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!predicate(vm.uiState.value)) {
                if (System.currentTimeMillis() >= deadline) {
                    throw AssertionError("Timed out waiting for state; last state=${vm.uiState.value}")
                }
                delay(10)
            }
        }

        fun close() {
            collectorJob.cancel()
            scope.cancel()
        }
    }

    private fun createHarness(
        pr: PullRequestDetail,
        repoSettingsResult: Result<RepoSettings>,
        mergeResult: Result<Unit> = Result.success(Unit),
        deleteBranchResult: Result<Unit> = Result.success(Unit),
        repoSettingsStarted: CompletableDeferred<Unit>? = null,
        repoSettingsGate: CompletableDeferred<Unit>? = null,
    ): Harness {
        val mergeCalls = mutableListOf<MergeCall>()
        val deleteBranchCalls = mutableListOf<DeleteBranchCall>()
        val repoSettingsCalls = AtomicInteger(0)
        val repoSettingsCompleted = CompletableDeferred<Unit>()
        val prFlow = MutableStateFlow<PullRequestDetail?>(pr)
        val trackedFlow = MutableStateFlow<List<TrackedItemKey>>(emptyList())

        val unusedRepo =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "toString" -> "UnusedLitHubRepository"
                    "hashCode" -> 0
                    "equals" -> false
                    else -> throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                }
            } as LitHubRepository

        val repo =
            object : LitHubRepository by unusedRepo {
                override fun observePullRequest(
                    repoFullName: String,
                    number: Int,
                ) = prFlow

                override fun observeManualTrackedItems() = trackedFlow

                override suspend fun getPullRequestDetail(
                    repoFullName: String,
                    number: Int,
                ) = pr

                override suspend fun getIssueTimelinePaged(
                    owner: String,
                    repo: String,
                    number: Int,
                    page: Int,
                ): Result<PagedResult<com.lithub.android.core.model.PrTimelineEvent>> =
                    Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

                override suspend fun getPullRequestReviews(
                    owner: String,
                    repo: String,
                    number: Int,
                ) = Result.success(emptyList<com.lithub.android.core.model.PrReviewSummary>())

                override suspend fun getRepoSettings(
                    owner: String,
                    repo: String,
                ): Result<RepoSettings> {
                    repoSettingsCalls.incrementAndGet()
                    repoSettingsStarted?.complete(Unit)
                    repoSettingsGate?.await()
                    repoSettingsCompleted.complete(Unit)
                    return repoSettingsResult
                }

                override suspend fun mergePullRequest(
                    repoFullName: String,
                    prNumber: Int,
                    mergeMethod: String,
                    commitTitle: String?,
                    commitMessage: String?,
                ): Result<Unit> {
                    mergeCalls +=
                        MergeCall(
                            repoFullName = repoFullName,
                            prNumber = prNumber,
                            mergeMethod = mergeMethod,
                            commitTitle = commitTitle,
                            commitMessage = commitMessage,
                        )
                    return mergeResult
                }

                override suspend fun deleteBranch(
                    owner: String,
                    repo: String,
                    branchName: String,
                ): Result<Unit> {
                    deleteBranchCalls +=
                        DeleteBranchCall(
                            owner = owner,
                            repo = repo,
                            branchName = branchName,
                        )
                    return deleteBranchResult
                }
            }

        val authStateFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user =
                        GitHubUser(
                            login = "maintainer",
                            name = "Maintainer",
                            avatarUrl = "",
                            bio = "",
                        ),
                ),
            )
        val unusedAuth =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "toString" -> "UnusedAuthRepository"
                    "hashCode" -> 0
                    "equals" -> false
                    else -> flowOf<Any>()
                }
            } as AuthRepository
        val authRepo =
            object : AuthRepository by unusedAuth {
                override val authState = authStateFlow
            }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = authRepo,
                externalScope = testScope,
            )
        return Harness(vm, testScope, mergeCalls, deleteBranchCalls, repoSettingsCalls, repoSettingsCompleted)
    }

    private fun samplePr(
        state: PrState,
        viewerCanMerge: Boolean,
        viewerCanWrite: Boolean,
        headRepoFullName: String? = "xihale/lithub",
        sourceBranch: String = "feat/merge-fields",
        targetBranch: String = "main",
    ): PullRequestDetail =
        PullRequestDetail(
            id = "101",
            repoFullName = "xihale/lithub",
            number = 42,
            title = "Add merge fields",
            body = "Description",
            authorLogin = "alice",
            state = state,
            sourceBranch = sourceBranch,
            targetBranch = targetBranch,
            createdAtRelative = "2h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 3,
            checks = PrCheckSummary(passed = 2, total = 2, status = CheckStatus.PASSING),
            viewerCanMerge = viewerCanMerge,
            viewerCanWrite = viewerCanWrite,
            headRepoFullName = headRepoFullName,
        )

    private fun sampleRepoSettings(
        allowMergeCommit: Boolean = true,
        allowSquashMerge: Boolean = true,
        allowRebaseMerge: Boolean = true,
        deleteBranchOnMerge: Boolean = false,
    ): RepoSettings =
        RepoSettings(
            owner = "xihale",
            name = "lithub",
            allowMergeCommit = allowMergeCommit,
            allowSquashMerge = allowSquashMerge,
            allowRebaseMerge = allowRebaseMerge,
            deleteBranchOnMerge = deleteBranchOnMerge,
        )
}
