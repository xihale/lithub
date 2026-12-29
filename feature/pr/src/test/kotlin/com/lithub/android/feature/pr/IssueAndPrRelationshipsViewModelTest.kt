package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.LinkedPullRequestSummary
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestRelationships
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SubIssuesSummary
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class IssueAndPrRelationshipsViewModelTest {
    @Test
    fun issueDetailViewModel_loadsRelationshipsAsyncWithoutBlockingRestDetail_andRetriesAfterError() {
        val relationshipsGate = CompletableDeferred<Result<IssueRelationships>>()
        var retryResult: Result<IssueRelationships>? = null
        var callCount = 0
        val repo =
            FakeRelationshipsTestRepository(
                onGetIssueRelationships = {
                    callCount++
                    retryResult ?: relationshipsGate.await()
                },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeRelationshipsAuthRepository(signedInLogin = "xihale"),
                scope = scope,
            )

        try {
            vm.bind("xihale", "lithub", 418)

            // Primary REST detail renders immediately while GraphQL relationships are still in flight.
            assertNotNull(vm.uiState.value.issue)
            assertFalse(vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.isLoadingRelationships)
            assertNull(vm.uiState.value.relationships)

            // GraphQL failure does not break primary issue screen.
            relationshipsGate.complete(Result.failure(IOException("GraphQL unavailable")))
            assertNotNull(vm.uiState.value.issue)
            assertFalse(vm.uiState.value.isLoadingRelationships)
            assertEquals(GitHubError.NetworkError, vm.uiState.value.relationshipsError)

            // Single-tap retry loads parent, sub-issues, and linked PRs.
            retryResult = Result.success(sampleIssueRelationships())
            vm.retryRelationships()

            assertEquals(2, callCount)
            assertNull(vm.uiState.value.relationshipsError)
            assertEquals(
                412,
                vm.uiState.value.relationships
                    ?.parent
                    ?.number,
            )
            assertEquals(
                1,
                vm.uiState.value.relationships
                    ?.subIssues
                    ?.size,
            )
            assertEquals(
                1,
                vm.uiState.value.relationships
                    ?.linkedPullRequests
                    ?.size,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetailViewModel_loadMoreSubIssuesAppendsNextPage() {
        val nextPage =
            CursorPagedResult(
                items =
                    listOf(
                        LinkedIssueSummary(
                            repoFullName = "xihale/lithub",
                            number = 421,
                            title = "Wire native issue navigation",
                            state = "OPEN",
                        ),
                    ),
                hasNextPage = false,
                endCursor = null,
            )
        val repo =
            FakeRelationshipsTestRepository(
                onGetIssueRelationships = { Result.success(sampleIssueRelationships()) },
                onGetMoreIssueSubIssues = { Result.success(nextPage) },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeRelationshipsAuthRepository(signedInLogin = "xihale"),
                scope = scope,
            )

        try {
            vm.bind("xihale", "lithub", 418)
            vm.loadMoreSubIssues()

            assertEquals(
                2,
                vm.uiState.value.relationships
                    ?.subIssues
                    ?.size,
            )
            assertEquals(
                421,
                vm.uiState.value.relationships
                    ?.subIssues
                    ?.get(1)
                    ?.number,
            )
            assertFalse(
                vm.uiState.value.relationships
                    ?.subIssuesHasNextPage ?: true,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetailViewModel_skipsRelationshipsWhenSignedOut() {
        var calls = 0
        val repo =
            FakeRelationshipsTestRepository(
                onGetIssueRelationships = {
                    calls++
                    Result.success(IssueRelationships())
                },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeRelationshipsAuthRepository(signedInLogin = null),
                scope = scope,
            )

        try {
            vm.bind("xihale", "lithub", 418)
            assertEquals(0, calls)
            assertNotNull(vm.uiState.value.issue)
            assertNull(vm.uiState.value.relationships)
            assertNull(vm.uiState.value.relationshipsError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun prDetailViewModel_loadsClosingIssuesAsync_supportsRetryAndClearsOnSignOut() {
        val gate = CompletableDeferred<Result<PullRequestRelationships>>()
        var retryResult: Result<PullRequestRelationships>? = null
        var calls = 0
        val repo =
            FakeRelationshipsTestRepository(
                onGetPrRelationships = {
                    calls++
                    retryResult ?: gate.await()
                },
            )
        val auth = FakeRelationshipsAuthRepository(signedInLogin = "xihale")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = auth,
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            vm.bind("xihale/lithub", 425)
            assertNotNull(vm.uiState.value.pr)
            assertTrue(vm.uiState.value.isLoadingRelationships)

            gate.complete(Result.failure(IOException("Timeout")))
            assertEquals(GitHubError.NetworkError, vm.uiState.value.relationshipsError)

            retryResult = Result.success(samplePrRelationships())
            vm.retryRelationships()

            assertEquals(2, calls)
            assertNull(vm.uiState.value.relationshipsError)
            assertEquals(
                418,
                vm.uiState.value.relationships
                    ?.closingIssues
                    ?.first()
                    ?.number,
            )

            auth.setSignedOut()
            assertNull(vm.uiState.value.relationships)
            assertNull(vm.uiState.value.relationshipsError)
        } finally {
            scope.cancel()
        }
    }

    private fun sampleIssueRelationships(): IssueRelationships =
        IssueRelationships(
            parent =
                LinkedIssueSummary(
                    repoFullName = "xihale/lithub",
                    number = 412,
                    title = "Mobile parity roadmap",
                    state = "OPEN",
                ),
            subIssuesSummary = SubIssuesSummary(total = 2, completed = 1, percentCompleted = 50),
            subIssues =
                listOf(
                    LinkedIssueSummary(
                        repoFullName = "xihale/lithub",
                        number = 419,
                        title = "Parse fields",
                        state = "CLOSED",
                        stateReason = "COMPLETED",
                    ),
                ),
            subIssuesHasNextPage = true,
            subIssuesEndCursor = "cursor_1",
            linkedPullRequests =
                listOf(
                    LinkedPullRequestSummary(
                        repoFullName = "xihale/lithub",
                        number = 425,
                        title = "feat: load links",
                        state = PrState.OPEN,
                    ),
                ),
        )

    private fun samplePrRelationships(): PullRequestRelationships =
        PullRequestRelationships(
            closingIssues =
                listOf(
                    LinkedIssueSummary(
                        repoFullName = "xihale/lithub",
                        number = 418,
                        title = "Support GraphQL relationship queries",
                        state = "OPEN",
                    ),
                ),
        )

    @Test
    fun formatLinkedReference_prefixesCrossRepoItemsOnly() {
        assertEquals("#418", formatLinkedReference("xihale/lithub", 418, "xihale/lithub"))
        assertEquals("#418", formatLinkedReference("XIHALE/LITHUB", 418, "xihale/lithub"))
        assertEquals("other/repo#99", formatLinkedReference("other/repo", 99, "xihale/lithub"))
    }
}

private class FakeRelationshipsTestRepository(
    private val onGetIssueRelationships: suspend () -> Result<IssueRelationships> = {
        Result.success(IssueRelationships())
    },
    private val onGetMoreIssueSubIssues: suspend () -> Result<CursorPagedResult<LinkedIssueSummary>> = {
        Result.success(CursorPagedResult(emptyList(), hasNextPage = false))
    },
    private val onGetPrRelationships: suspend () -> Result<PullRequestRelationships> = {
        Result.success(PullRequestRelationships())
    },
) : PrTestRepositoryBase() {
    override fun observePendingActions(): Flow<List<OfflinePendingAction>> = flowOf(emptyList())

    override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

    override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

    override fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?> = flowOf(null)

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> =
        Result.success(
            IssueDetail(
                owner = owner,
                repo = repo,
                number = number,
                title = "Issue #$number",
                state = "OPEN",
                author = "xihale",
            ),
        )

    override suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail =
        PullRequestDetail(
            id = "pr-$number",
            repoFullName = repoFullName,
            number = number,
            title = "PR #$number",
            body = "Body",
            authorLogin = "xihale",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PASSING),
        )

    override suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<PagedResult<PrTimelineEvent>> =
        Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = 1))

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>> = Result.success(emptyList())

    override suspend fun getPullRequestReviews(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PrReviewSummary>> = Result.success(emptyList())

    override suspend fun getRepoSettings(
        owner: String,
        repo: String,
    ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

    override suspend fun getIssueRelationships(
        owner: String,
        repo: String,
        number: Int,
        first: Int,
    ): Result<IssueRelationships> = onGetIssueRelationships()

    override suspend fun getMoreIssueSubIssues(
        owner: String,
        repo: String,
        number: Int,
        after: String,
        first: Int,
    ): Result<CursorPagedResult<LinkedIssueSummary>> = onGetMoreIssueSubIssues()

    override suspend fun getPullRequestRelationships(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestRelationships> = onGetPrRelationships()
}

private class FakeRelationshipsAuthRepository(
    signedInLogin: String?,
) : AuthRepository by noopRelationshipsAuthProxy() {
    private val mutableAuthState =
        MutableStateFlow<AuthState>(
            if (signedInLogin != null) {
                AuthState.SignedIn(
                    user = GitHubUser(login = signedInLogin, name = signedInLogin, avatarUrl = ""),
                )
            } else {
                AuthState.SignedOut
            },
        )

    override val authState: StateFlow<AuthState> = mutableAuthState

    fun setSignedOut() {
        mutableAuthState.value = AuthState.SignedOut
    }
}

private fun noopRelationshipsAuthProxy(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, _, _ -> null } as AuthRepository
