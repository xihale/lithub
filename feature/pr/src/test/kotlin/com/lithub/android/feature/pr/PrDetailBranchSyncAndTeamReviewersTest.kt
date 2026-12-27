package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.lang.reflect.Proxy

class PrDetailBranchSyncAndTeamReviewersTest {
    private data class UpdateBranchCall(
        val owner: String,
        val repo: String,
        val pullNumber: Int,
        val expectedHeadSha: String?,
    )

    private data class ReviewerMutationCall(
        val owner: String,
        val repo: String,
        val pullNumber: Int,
        val reviewers: List<String>,
        val teamReviewers: List<String>,
    )

    @Test
    fun `canUpdateBranch is true only for open behind PRs when viewer can write or is author`() =
        runBlocking {
            val authorizedPr =
                samplePr(
                    state = PrState.OPEN,
                    mergeableState = "behind",
                    viewerCanWrite = true,
                    isViewerAuthor = false,
                )
            val harness1 = createHarness(pr = authorizedPr)
            try {
                harness1.vm.bind(authorizedPr.repoFullName, authorizedPr.number)
                harness1.awaitState { it.pr != null }
                assertTrue(harness1.vm.uiState.value.canUpdateBranch)
            } finally {
                harness1.close()
            }

            val readOnlyPr =
                samplePr(
                    state = PrState.OPEN,
                    mergeableState = "behind",
                    viewerCanWrite = false,
                    isViewerAuthor = false,
                )
            val harness2 = createHarness(pr = readOnlyPr)
            try {
                harness2.vm.bind(readOnlyPr.repoFullName, readOnlyPr.number)
                harness2.awaitState { it.pr != null }
                assertFalse(harness2.vm.uiState.value.canUpdateBranch)
            } finally {
                harness2.close()
            }

            val closedPr =
                samplePr(
                    state = PrState.CLOSED,
                    mergeableState = "behind",
                    viewerCanWrite = true,
                    isViewerAuthor = true,
                )
            val harness3 = createHarness(pr = closedPr)
            try {
                harness3.vm.bind(closedPr.repoFullName, closedPr.number)
                harness3.awaitState { it.pr != null }
                assertFalse(harness3.vm.uiState.value.canUpdateBranch)
            } finally {
                harness3.close()
            }
        }

    @Test
    fun `updatePullRequestBranch sends expectedHeadSha and refreshes PR details on success`() =
        runBlocking {
            val pr =
                samplePr(
                    state = PrState.OPEN,
                    mergeableState = "behind",
                    headSha = "head-sha-418",
                    viewerCanWrite = true,
                )
            val refreshedPr = pr.copy(mergeableState = "clean", headSha = "head-sha-419")
            val harness = createHarness(pr = pr, refreshedPr = refreshedPr)
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitState { it.pr != null }

                harness.vm.updatePullRequestBranch()
                harness.awaitState {
                    !it.isUpdatingBranch && !it.isRefreshing && it.pr?.mergeableState == "clean"
                }

                assertEquals(
                    listOf(UpdateBranchCall("acme", "mobile-app", 418, "head-sha-418")),
                    harness.updateBranchCalls,
                )
                assertEquals(
                    "head-sha-419",
                    harness.vm.uiState.value.pr
                        ?.headSha,
                )
                assertFalse(harness.vm.uiState.value.canUpdateBranch)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `updatePullRequestBranch surfaces classified GitHubError snackbar on 422 failure`() =
        runBlocking {
            val pr =
                samplePr(
                    state = PrState.OPEN,
                    mergeableState = "behind",
                    headSha = "stale-sha",
                    viewerCanWrite = true,
                )
            val staleError =
                HttpException(
                    Response.error<Any>(
                        422,
                        """{"message":"expected head sha didn't match"}"""
                            .toResponseBody("application/json".toMediaType()),
                    ),
                )
            val harness = createHarness(pr = pr, updateBranchResult = Result.failure(staleError))
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitState { it.pr != null }

                harness.vm.updatePullRequestBranch()
                harness.awaitState { !it.isUpdatingBranch && it.snackbarError != null }

                assertNotNull(harness.vm.uiState.value.snackbarError)
                assertEquals(1, harness.updateBranchCalls.size)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `reviewer picker loads org teams and saves added and removed users and team slugs together`() =
        runBlocking {
            val pr =
                samplePr(
                    state = PrState.OPEN,
                    viewerCanWrite = true,
                    requestedReviewers = listOf("maya"),
                    requestedTeamReviewers = listOf("android-core"),
                )
            val teams =
                listOf(
                    OrgTeamSummary(id = 1L, name = "Android Core", slug = "android-core"),
                    OrgTeamSummary(id = 2L, name = "Security Review", slug = "security-review"),
                )
            val users =
                listOf(
                    SimpleUser(login = "maya"),
                    SimpleUser(login = "jordan"),
                )
            val harness =
                createHarness(
                    pr = pr,
                    assigneesResult = Result.success(users),
                    orgTeamsResult = Result.success(teams),
                )
            try {
                harness.vm.bind(pr.repoFullName, pr.number)
                harness.awaitState { it.pr != null }

                harness.vm.openTriagePicker(TriagePickerKind.REVIEWERS)
                harness.awaitState {
                    it.activeTriagePicker == TriagePickerKind.REVIEWERS &&
                        it.repoOrgTeams.isNotEmpty() &&
                        !it.isLoadingTriageOptions
                }

                assertEquals(teams, harness.vm.uiState.value.repoOrgTeams)
                assertEquals(setOf("android-core"), harness.vm.uiState.value.triageSelectedTeams)
                assertEquals(setOf("maya"), harness.vm.uiState.value.triageSelectedUsers)

                harness.vm.toggleTriageTeam("android-core")
                harness.vm.toggleTriageTeam("security-review")
                harness.vm.toggleTriageUser("maya")
                harness.vm.toggleTriageUser("jordan")
                harness.vm.saveTriageSelection()

                harness.awaitState { it.activeTriagePicker == null && !it.isSavingTriage }

                assertEquals(
                    listOf(
                        ReviewerMutationCall("acme", "mobile-app", 418, listOf("jordan"), listOf("security-review")),
                    ),
                    harness.addReviewerCalls,
                )
                assertEquals(
                    listOf(
                        ReviewerMutationCall("acme", "mobile-app", 418, listOf("maya"), listOf("android-core")),
                    ),
                    harness.removeReviewerCalls,
                )
                assertEquals(
                    listOf("jordan"),
                    harness.vm.uiState.value.pr
                        ?.requestedReviewers,
                )
                assertEquals(
                    listOf("security-review"),
                    harness.vm.uiState.value.pr
                        ?.requestedTeamReviewers,
                )
            } finally {
                harness.close()
            }
        }

    private class Harness(
        val vm: PrDetailViewModel,
        val scope: CoroutineScope,
        val updateBranchCalls: MutableList<UpdateBranchCall>,
        val addReviewerCalls: MutableList<ReviewerMutationCall>,
        val removeReviewerCalls: MutableList<ReviewerMutationCall>,
    ) {
        suspend fun awaitState(predicate: (PrDetailUiState) -> Boolean) {
            withTimeout(2_000L) {
                while (!predicate(vm.uiState.value)) {
                    delay(10L)
                }
            }
        }

        fun close() {
            scope.cancel()
        }
    }

    private fun createHarness(
        pr: PullRequestDetail,
        refreshedPr: PullRequestDetail = pr,
        updateBranchResult: Result<Unit> = Result.success(Unit),
        assigneesResult: Result<List<SimpleUser>> = Result.success(emptyList()),
        orgTeamsResult: Result<List<OrgTeamSummary>> = Result.success(emptyList()),
    ): Harness {
        val updateBranchCalls = mutableListOf<UpdateBranchCall>()
        val addReviewerCalls = mutableListOf<ReviewerMutationCall>()
        val removeReviewerCalls = mutableListOf<ReviewerMutationCall>()
        val observedPrFlow = MutableStateFlow<PullRequestDetail?>(pr)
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
                    "observeSavedReplies" -> flowOf(emptyList<com.lithub.android.core.model.SavedReply>())
                    "observePendingPullRequestReview" -> flowOf(null)
                    else -> flowOf<Any>()
                }
            } as LitHubRepository

        val repo =
            object : LitHubRepository by unusedRepo {
                override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

                override fun observePullRequest(
                    repoFullName: String,
                    number: Int,
                ) = observedPrFlow

                override fun observeManualTrackedItems() = trackedFlow

                override suspend fun getPullRequestDetail(
                    repoFullName: String,
                    number: Int,
                ): PullRequestDetail {
                    observedPrFlow.value = pr
                    return pr
                }

                override suspend fun getPullRequestDetailResult(
                    repoFullName: String,
                    number: Int,
                ): Result<PullRequestDetail> {
                    observedPrFlow.value = refreshedPr
                    return Result.success(refreshedPr)
                }

                override suspend fun getIssueTimelinePaged(
                    owner: String,
                    repo: String,
                    number: Int,
                    page: Int,
                ): Result<PagedResult<PrTimelineEvent>> =
                    Result.success(
                        PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = page),
                    )

                override suspend fun getPullRequestReviews(
                    owner: String,
                    repo: String,
                    number: Int,
                ): Result<List<PrReviewSummary>> = Result.success(emptyList())

                override suspend fun getPendingPullRequestReview(
                    owner: String,
                    repo: String,
                    number: Int,
                ) = Result.success(null)

                override suspend fun getIssueReactions(
                    owner: String,
                    repo: String,
                    number: Int,
                ) = Result.success(emptyList<com.lithub.android.core.model.CommentReaction>())

                override suspend fun getRepoSettings(
                    owner: String,
                    repo: String,
                ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

                override suspend fun getRepoAssignees(
                    owner: String,
                    repo: String,
                ): Result<List<SimpleUser>> = assigneesResult

                override suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> = orgTeamsResult

                override suspend fun updatePullRequestBranch(
                    owner: String,
                    repo: String,
                    pullNumber: Int,
                    expectedHeadSha: String?,
                ): Result<Unit> {
                    updateBranchCalls += UpdateBranchCall(owner, repo, pullNumber, expectedHeadSha)
                    return updateBranchResult
                }

                override suspend fun requestPullRequestReviewers(
                    owner: String,
                    repo: String,
                    pullNumber: Int,
                    reviewers: List<String>,
                    teamReviewers: List<String>,
                ): Result<Unit> {
                    addReviewerCalls += ReviewerMutationCall(owner, repo, pullNumber, reviewers, teamReviewers)
                    return Result.success(Unit)
                }

                override suspend fun removePullRequestReviewers(
                    owner: String,
                    repo: String,
                    pullNumber: Int,
                    reviewers: List<String>,
                    teamReviewers: List<String>,
                ): Result<Unit> {
                    removeReviewerCalls += ReviewerMutationCall(owner, repo, pullNumber, reviewers, teamReviewers)
                    return Result.success(Unit)
                }
            }

        val authStateFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "maintainer", name = "Maintainer", avatarUrl = "", bio = ""),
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
        val vm = PrDetailViewModel(repository = repo, authRepository = authRepo, externalScope = testScope)
        return Harness(vm, testScope, updateBranchCalls, addReviewerCalls, removeReviewerCalls)
    }

    private fun samplePr(
        state: PrState = PrState.OPEN,
        mergeableState: String? = null,
        headSha: String? = "sha-1",
        viewerCanWrite: Boolean = false,
        isViewerAuthor: Boolean = false,
        requestedReviewers: List<String> = emptyList(),
        requestedTeamReviewers: List<String> = emptyList(),
    ): PullRequestDetail =
        PullRequestDetail(
            id = "418",
            repoFullName = "acme/mobile-app",
            number = 418,
            title = "Add OAuth token refresh interceptor",
            body = "Description",
            authorLogin = "alex",
            state = state,
            sourceBranch = "feat/token-refresh",
            targetBranch = "main",
            createdAtRelative = "2h ago",
            additions = 12,
            deletions = 4,
            changedFilesCount = 2,
            checks = PrCheckSummary(passed = 4, total = 4, status = CheckStatus.PASSING),
            viewerCanMerge = viewerCanWrite && state == PrState.OPEN,
            viewerCanClose = viewerCanWrite || isViewerAuthor,
            viewerCanWrite = viewerCanWrite,
            isViewerAuthor = isViewerAuthor,
            requestedReviewers = requestedReviewers,
            requestedTeamReviewers = requestedTeamReviewers,
            mergeableState = mergeableState,
            headSha = headSha,
        )
}
