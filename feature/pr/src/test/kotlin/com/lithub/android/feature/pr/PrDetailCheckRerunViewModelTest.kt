package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckRun
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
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
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class PrDetailCheckRerunViewModelTest {
    private data class RerunCall(
        val owner: String,
        val repo: String,
        val runId: Long,
        val failedJobsOnly: Boolean,
    )

    @Test
    fun `rerunCheckWorkflow failedJobsOnly calls rerunWorkflowFailedJobs and refreshes PR`() =
        runBlocking {
            val harness = createHarness()
            try {
                harness.vm.bind("xihale/lithub", 42)
                harness.awaitState { it.pr != null && it.checkRuns.isNotEmpty() }
                val detailCallsBefore = harness.detailCalls.get()

                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = true)
                harness.awaitState {
                    it.rerunningWorkflowRunId == null &&
                        it.snackbarMessage == UiText.StringResource(R.string.pr_rerun_failed_jobs_requested) &&
                        harness.detailCalls.get() > detailCallsBefore
                }

                assertEquals(
                    listOf(RerunCall("xihale", "lithub", 777001L, failedJobsOnly = true)),
                    harness.rerunCalls,
                )
                assertNull(harness.vm.uiState.value.snackbarError)
                assertEquals(
                    777001L,
                    harness.vm.uiState.value.checkRuns
                        .first()
                        .workflowRunId,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `rerunCheckWorkflow all jobs calls rerunWorkflowRun, shows snackbar, and refreshes PR`() =
        runBlocking {
            val harness = createHarness()
            try {
                harness.vm.bind("xihale/lithub", 42)
                harness.awaitState { it.pr != null && it.checkRuns.isNotEmpty() }
                val detailCallsBefore = harness.detailCalls.get()

                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = false)
                harness.awaitState {
                    it.rerunningWorkflowRunId == null &&
                        it.snackbarMessage == UiText.StringResource(R.string.pr_rerun_requested) &&
                        harness.detailCalls.get() > detailCallsBefore
                }

                assertEquals(
                    listOf(RerunCall("xihale", "lithub", 777001L, failedJobsOnly = false)),
                    harness.rerunCalls,
                )
                assertNull(harness.vm.uiState.value.snackbarError)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `rerunCheckWorkflow ignores duplicate taps while a re-run request is in flight`() =
        runBlocking {
            val gate = CompletableDeferred<Unit>()
            val harness = createHarness(rerunGate = gate)
            try {
                harness.vm.bind("xihale/lithub", 42)
                harness.awaitState { it.pr != null }

                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = true)
                harness.awaitState { it.rerunningWorkflowRunId == 777001L }

                // Duplicate taps while in flight should be ignored
                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = true)
                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = false)

                gate.complete(Unit)
                harness.awaitState { it.rerunningWorkflowRunId == null && it.snackbarMessage != null }

                assertEquals(1, harness.rerunCalls.size)
                assertTrue(harness.rerunCalls.single().failedJobsOnly)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `rerunCheckWorkflow HTTP 403 clears loading, sets snackbarError, and keeps sheet open`() =
        runBlocking {
            val forbidden =
                HttpException(
                    Response.error<Unit>(
                        403,
                        """{"message":"Must have admin or write rights to Repository."}"""
                            .toResponseBody("application/json".toMediaType()),
                    ),
                )
            val harness = createHarness(rerunResult = Result.failure(forbidden))
            try {
                harness.vm.bind("xihale/lithub", 42)
                harness.awaitState { it.pr != null && it.checkRuns.isNotEmpty() }

                val failingCheck =
                    harness.vm.uiState.value.checkRuns
                        .first()
                harness.vm.openCheckRunDetail(failingCheck)
                harness.awaitState { it.selectedCheckRun != null }
                val detailCallsBefore = harness.detailCalls.get()

                harness.vm.rerunCheckWorkflow(runId = 777001L, failedJobsOnly = true)
                harness.awaitState {
                    it.rerunningWorkflowRunId == null && it.snackbarError != null
                }

                val state = harness.vm.uiState.value
                assertNull(state.rerunningWorkflowRunId)
                assertNull(state.snackbarMessage)
                assertEquals(GitHubError.Forbidden, state.snackbarError)
                assertNotNull(
                    "CheckRunDetailSheet should remain open on HTTP 403 failure",
                    state.selectedCheckRun,
                )
                assertEquals(detailCallsBefore, harness.detailCalls.get())
            } finally {
                harness.close()
            }
        }

    @Test
    fun `canRerunWorkflow hides controls for non-Actions, missing runId, and active checks`() {
        val failingActions =
            PrCheckRunItem(
                id = "1",
                name = "CI",
                status = CheckStatus.FAILING,
                duration = "1m",
                checkRunId = 1L,
                appSlug = "github-actions",
                workflowRunId = 777001L,
            )
        val passingActions = failingActions.copy(status = CheckStatus.PASSING)
        val runningActions = failingActions.copy(status = CheckStatus.RUNNING)
        val pendingActions = failingActions.copy(status = CheckStatus.PENDING)
        val missingRunId = failingActions.copy(workflowRunId = null)
        val nonActions = failingActions.copy(appSlug = "circleci")

        assertTrue(failingActions.canRerunWorkflow())
        assertTrue(passingActions.canRerunWorkflow())
        assertFalse(runningActions.canRerunWorkflow())
        assertFalse(pendingActions.canRerunWorkflow())
        assertFalse(missingRunId.canRerunWorkflow())
        assertFalse(nonActions.canRerunWorkflow())
    }

    private class Harness(
        val vm: PrDetailViewModel,
        val scope: CoroutineScope,
        val rerunCalls: MutableList<RerunCall>,
        val detailCalls: AtomicInteger,
    ) {
        suspend fun awaitState(
            timeoutMs: Long = 3_000,
            predicate: (PrDetailUiState) -> Boolean,
        ) {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!predicate(vm.uiState.value)) {
                if (System.currentTimeMillis() > deadline) {
                    throw AssertionError("Timed out waiting for PrDetailUiState; current=${vm.uiState.value}")
                }
                delay(10)
            }
        }

        fun close() {
            scope.cancel()
        }
    }

    private fun createHarness(
        rerunResult: Result<Unit> = Result.success(Unit),
        rerunGate: CompletableDeferred<Unit>? = null,
    ): Harness {
        val pr = samplePrWithChecks()
        val prFlow = MutableStateFlow<PullRequestDetail?>(pr)
        val trackedFlow = MutableStateFlow<List<TrackedItemKey>>(emptyList())
        val rerunCalls = mutableListOf<RerunCall>()
        val detailCalls = AtomicInteger(0)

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

                override fun observePendingPullRequestReview(
                    repoFullName: String,
                    prNumber: Int,
                ) = flowOf(null)

                override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

                override suspend fun getPullRequestDetail(
                    repoFullName: String,
                    number: Int,
                ): PullRequestDetail {
                    detailCalls.incrementAndGet()
                    return pr
                }

                override suspend fun getPullRequestDetailResult(
                    repoFullName: String,
                    number: Int,
                ): Result<PullRequestDetail> {
                    detailCalls.incrementAndGet()
                    return Result.success(pr)
                }

                override suspend fun getIssueTimelinePaged(
                    owner: String,
                    repo: String,
                    number: Int,
                    page: Int,
                ): Result<PagedResult<PrTimelineEvent>> =
                    Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

                override suspend fun getPullRequestReviews(
                    owner: String,
                    repo: String,
                    number: Int,
                ) = Result.success(emptyList<PrReviewSummary>())

                override suspend fun getRepoSettings(
                    owner: String,
                    repo: String,
                ) = Result.success(RepoSettings(owner = owner, name = repo))

                override suspend fun getCheckRunAnnotations(
                    owner: String,
                    repo: String,
                    checkRunId: Long,
                ) = Result.success(emptyList<CheckRunAnnotation>())

                override suspend fun getWorkflowJobLogs(
                    owner: String,
                    name: String,
                    jobId: Long,
                ) = Result.success("Build failed")

                override suspend fun rerunWorkflowFailedJobs(
                    owner: String,
                    repo: String,
                    runId: Long,
                ): Result<Unit> {
                    rerunCalls += RerunCall(owner, repo, runId, failedJobsOnly = true)
                    rerunGate?.await()
                    return rerunResult
                }

                override suspend fun rerunWorkflowRun(
                    owner: String,
                    repo: String,
                    runId: Long,
                ): Result<Unit> {
                    rerunCalls += RerunCall(owner, repo, runId, failedJobsOnly = false)
                    rerunGate?.await()
                    return rerunResult
                }
            }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = fakeAuthRepository(),
                externalScope = testScope,
            )
        return Harness(vm, testScope, rerunCalls, detailCalls)
    }

    private fun samplePrWithChecks(): PullRequestDetail =
        PullRequestDetail(
            id = "101",
            repoFullName = "xihale/lithub",
            number = 42,
            title = "Add check rerun controls",
            body = "Description",
            authorLogin = "alice",
            state = PrState.OPEN,
            sourceBranch = "feat/pr-check-rerun",
            targetBranch = "main",
            createdAtRelative = "2h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 3,
            checks =
                PrCheckSummary(
                    passed = 1,
                    total = 2,
                    status = CheckStatus.FAILING,
                    runs =
                        listOf(
                            PrCheckRun(
                                id = "901",
                                name = "Unit Tests",
                                status = CheckStatus.FAILING,
                                duration = "2m 10s",
                                checkRunId = 901L,
                                appSlug = "github-actions",
                                workflowRunId = 777001L,
                            ),
                            PrCheckRun(
                                id = "902",
                                name = "Lint",
                                status = CheckStatus.PASSING,
                                duration = "45s",
                                checkRunId = 902L,
                                appSlug = "github-actions",
                                workflowRunId = 777001L,
                            ),
                        ),
                ),
        )

    private fun fakeAuthRepository(): AuthRepository {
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
        return object : AuthRepository by unusedAuth {
            override val authState = authStateFlow
        }
    }
}
