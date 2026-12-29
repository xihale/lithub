package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.PullRequestDetailExtras
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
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

class ThreadSubscriptionViewModelTest {
    @Test
    fun issueDetail_loadsSubscriptionAndOptimisticallyTogglesIncludingIgnored() {
        val gate = CompletableDeferred<Result<ThreadSubscriptionState>>()
        val repo =
            FakeSubscriptionRepo(
                subscriptionResult =
                    Result.success(
                        ThreadSubscriptionStatus(state = ThreadSubscriptionState.IGNORED, viewerCanSubscribe = true),
                    ),
                updateHandler = { _, _ -> gate.await() },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepo("octocat"), scope)

        try {
            vm.bind("xihale", "lithub", 248)
            assertTrue(vm.uiState.value.canToggleSubscription)
            assertFalse(vm.uiState.value.isSubscribed)
            assertEquals(ThreadSubscriptionState.IGNORED, vm.uiState.value.subscriptionState)

            // IGNORED transitions to SUBSCRIBED optimistically; duplicate tap while in-flight is ignored.
            vm.toggleSubscription()
            assertTrue(vm.uiState.value.isSubscribed)
            assertTrue(vm.uiState.value.isUpdatingSubscription)
            vm.toggleSubscription()
            assertEquals(1, repo.updateCalls.size)
            assertEquals("I_kwDO248" to ThreadSubscriptionState.SUBSCRIBED, repo.updateCalls.single())

            gate.complete(Result.success(ThreadSubscriptionState.SUBSCRIBED))
            assertFalse(vm.uiState.value.isUpdatingSubscription)
            assertTrue(vm.uiState.value.isSubscribed)
            assertEquals(
                UiText.StringResource(R.string.pr_subscribed_notifications),
                vm.uiState.value.snackbarMessage,
            )
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetail_rollsBackAndShowsSnackbarErrorWhenMutationFails() {
        val repo =
            FakeSubscriptionRepo(
                subscriptionResult =
                    Result.success(
                        ThreadSubscriptionStatus(state = ThreadSubscriptionState.SUBSCRIBED, viewerCanSubscribe = true),
                    ),
                updateHandler = { _, _ -> Result.failure(IOException("Network unavailable")) },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, FakeAuthRepo("octocat"), scope)

        try {
            vm.bind("xihale", "lithub", 248)
            assertTrue(vm.uiState.value.isSubscribed)

            vm.toggleSubscription()

            assertEquals(ThreadSubscriptionState.SUBSCRIBED, vm.uiState.value.subscriptionState)
            assertFalse(vm.uiState.value.isUpdatingSubscription)
            assertNotNull(vm.uiState.value.snackbarError)
            assertNull(vm.uiState.value.snackbarMessage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetail_hidesToggleWhenSignedOutOrViewerCannotSubscribe() {
        val repo =
            FakeSubscriptionRepo(
                subscriptionResult =
                    Result.success(
                        ThreadSubscriptionStatus(
                            state = ThreadSubscriptionState.UNSUBSCRIBED,
                            viewerCanSubscribe = false,
                        ),
                    ),
            )
        val auth = FakeAuthRepo(signedInLogin = null)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = IssueDetailViewModel.createForTest(repo, auth, scope)

        try {
            vm.bind("xihale", "lithub", 248)
            assertFalse(vm.uiState.value.canToggleSubscription)
            assertEquals(0, repo.getSubscriptionCalls)

            auth.setSignedIn("octocat")
            assertEquals(1, repo.getSubscriptionCalls)
            assertFalse(vm.uiState.value.canToggleSubscription)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun prDetail_togglesSubscriptionAndKeepsLocalTrackingIndependent() {
        val repo =
            FakeSubscriptionRepo(
                subscriptionResult =
                    Result.success(
                        ThreadSubscriptionStatus(state = ThreadSubscriptionState.SUBSCRIBED, viewerCanSubscribe = true),
                    ),
                updateHandler = { _, state -> Result.success(state) },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepo("octocat"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            vm.bind("xihale/lithub", 42)
            assertTrue(vm.uiState.value.canToggleSubscription)
            assertTrue(vm.uiState.value.isSubscribed)

            // Local PushPin toggle must NOT invoke remote updateThreadSubscription.
            vm.toggleTracked()
            assertEquals(1, repo.toggleTrackedCalls)
            assertTrue(repo.updateCalls.isEmpty())

            // Bell toggle invokes remote updateSubscription with PR nodeId.
            vm.toggleSubscription()
            assertEquals(1, repo.updateCalls.size)
            assertEquals("PR_kwDO42" to ThreadSubscriptionState.UNSUBSCRIBED, repo.updateCalls.single())
            assertFalse(vm.uiState.value.isSubscribed)
            assertEquals(
                UiText.StringResource(R.string.pr_unsubscribed_notifications),
                vm.uiState.value.snackbarMessage,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun prDetail_rollsBackOnFailureAndHidesWhenSignedOut() {
        val repo =
            FakeSubscriptionRepo(
                subscriptionResult =
                    Result.success(
                        ThreadSubscriptionStatus(
                            state = ThreadSubscriptionState.UNSUBSCRIBED,
                            viewerCanSubscribe = true,
                        ),
                    ),
                updateHandler = { _, _ -> Result.failure(IOException("Timeout")) },
            )
        val auth = FakeAuthRepo("octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = auth,
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            vm.bind("xihale/lithub", 42)
            assertTrue(vm.uiState.value.canToggleSubscription)

            vm.toggleSubscription()
            assertEquals(ThreadSubscriptionState.UNSUBSCRIBED, vm.uiState.value.subscriptionState)
            assertNotNull(vm.uiState.value.snackbarError)

            auth.signOutSync()
            assertFalse(vm.uiState.value.canToggleSubscription)
            assertNull(vm.uiState.value.subscriptionState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun prDetail_bindAndRefreshIssueSingleCombinedExtrasRequestAndSkipWhenSignedOut() {
        val repo =
            FakeCombinedPrDetailRepo(
                subscription =
                    ThreadSubscriptionStatus(
                        state = ThreadSubscriptionState.SUBSCRIBED,
                        viewerCanSubscribe = true,
                    ),
                pendingReview =
                    PendingPullRequestReview(
                        reviewId = "PRR_1",
                        body = "Draft summary",
                        commentCount = 2,
                    ),
            )
        val auth = FakeAuthRepo(signedInLogin = null)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = auth,
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        try {
            // Signed-out bind issues 0 combined or individual PR GraphQL metadata calls
            vm.bind("xihale/lithub", 42)
            assertEquals(0, repo.combinedExtrasCalls)
            assertEquals(0, repo.separateSubscriptionCalls)
            assertEquals(0, repo.separatePendingReviewCalls)

            // Signing in issues 1 combined call (not 2 separate calls)
            auth.setSignedIn("octocat")
            assertEquals(1, repo.combinedExtrasCalls)
            assertEquals(0, repo.separateSubscriptionCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
            assertEquals(ThreadSubscriptionState.SUBSCRIBED, vm.uiState.value.subscriptionState)
            assertEquals(
                "PRR_1",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )

            // Pull-to-refresh wraps the single combined call in withForceRefresh
            vm.refresh()
            assertEquals(2, repo.combinedExtrasCalls)
            assertEquals(1, repo.forceRefreshExtrasCalls)
            assertEquals(0, repo.separateSubscriptionCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
        } finally {
            scope.cancel()
        }
    }

    private class FakeCombinedPrDetailRepo(
        private val subscription: ThreadSubscriptionStatus,
        private val pendingReview: PendingPullRequestReview?,
    ) : LitHubRepository by FakeSubscriptionRepo.unimplementedRepo {
        var combinedExtrasCalls: Int = 0
        var forceRefreshExtrasCalls: Int = 0
        var separateSubscriptionCalls: Int = 0
        var separatePendingReviewCalls: Int = 0
        private var forceRefreshActive: Boolean = false

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
            val previous = forceRefreshActive
            forceRefreshActive = true
            return try {
                block()
            } finally {
                forceRefreshActive = previous
            }
        }

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(samplePr(repoFullName, number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = samplePr(repoFullName, number)

        override suspend fun getPullRequestDetailResult(
            repoFullName: String,
            number: Int,
        ): Result<PullRequestDetail> = Result.success(samplePr(repoFullName, number))

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> = Result.success(PagedResult(emptyList(), page, false, 1))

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

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(pendingReview)

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun getPullRequestDetailExtras(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PullRequestDetailExtras> {
            combinedExtrasCalls++
            if (forceRefreshActive) forceRefreshExtrasCalls++
            return Result.success(
                PullRequestDetailExtras(
                    subscription = subscription,
                    pendingReview = pendingReview,
                ),
            )
        }

        override suspend fun getThreadSubscription(
            owner: String,
            repo: String,
            number: Int,
            isPullRequest: Boolean,
        ): Result<ThreadSubscriptionStatus> {
            separateSubscriptionCalls++
            return Result.success(subscription)
        }

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> {
            separatePendingReviewCalls++
            return Result.success(pendingReview)
        }

        private fun samplePr(
            repoFullName: String,
            number: Int,
        ) = PullRequestDetail(
            id = "pr-$number",
            repoFullName = repoFullName,
            number = number,
            title = "PR #$number",
            body = "Body",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PASSING),
            nodeId = "PR_kwDO$number",
        )
    }

    private class FakeAuthRepo(
        signedInLogin: String?,
    ) : AuthRepository {
        private val state =
            MutableStateFlow<AuthState>(
                if (signedInLogin != null) {
                    AuthState.SignedIn(GitHubUser(login = signedInLogin, name = signedInLogin, avatarUrl = ""))
                } else {
                    AuthState.SignedOut
                },
            )
        override val authState: StateFlow<AuthState> = state
        override val configuredClientId: Flow<String> = flowOf("")

        fun setSignedIn(login: String) {
            state.value = AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = ""))
        }

        fun signOutSync() {
            state.value = AuthState.SignedOut
        }

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

        override fun cancelDeviceFlow() = Unit

        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException("unused"))

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun signOut() {
            state.value = AuthState.SignedOut
        }
    }

    private class FakeSubscriptionRepo(
        private val subscriptionResult: Result<ThreadSubscriptionStatus>,
        private val updateHandler:
            suspend (String, ThreadSubscriptionState) -> Result<ThreadSubscriptionState> =
            { _, state -> Result.success(state) },
    ) : LitHubRepository by unimplementedRepo {
        var getSubscriptionCalls: Int = 0
        var toggleTrackedCalls: Int = 0
        val updateCalls = mutableListOf<Pair<String, ThreadSubscriptionState>>()
        private val trackedItems = MutableStateFlow<List<TrackedItemKey>>(emptyList())

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = trackedItems

        override suspend fun toggleManualTrackedItem(item: TrackedItemKey): Boolean {
            toggleTrackedCalls++
            trackedItems.value = listOf(item)
            return true
        }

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
                    body = "Body",
                    state = "OPEN",
                    author = "octocat",
                    nodeId = "I_kwDO$number",
                ),
            )

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> = Result.success(PagedResult(emptyList(), page, false, 1))

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(samplePr(repoFullName, number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = samplePr(repoFullName, number)

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(null)

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun getThreadSubscription(
            owner: String,
            repo: String,
            number: Int,
            isPullRequest: Boolean,
        ): Result<ThreadSubscriptionStatus> {
            getSubscriptionCalls++
            return subscriptionResult
        }

        override suspend fun updateThreadSubscription(
            subscribableId: String,
            state: ThreadSubscriptionState,
        ): Result<ThreadSubscriptionState> {
            updateCalls += subscribableId to state
            return updateHandler(subscribableId, state)
        }

        private fun samplePr(
            repoFullName: String,
            number: Int,
        ) = PullRequestDetail(
            id = "pr-$number",
            repoFullName = repoFullName,
            number = number,
            title = "PR #$number",
            body = "Body",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PASSING),
            nodeId = "PR_kwDO$number",
        )

        companion object {
            internal val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }
}
