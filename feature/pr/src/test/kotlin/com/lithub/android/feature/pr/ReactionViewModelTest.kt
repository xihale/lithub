package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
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
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ReactionViewModelTest {
    @Test
    fun collabQuickReactionOptions_containsAllEightGitHubReactions() {
        val expectedApiContents = listOf("+1", "-1", "laugh", "hooray", "confused", "heart", "rocket", "eyes")
        assertEquals(expectedApiContents, CollabQuickReactionOptions.map { it.apiContent })
        CollabQuickReactionOptions.forEach { option ->
            assertEquals(option.emoji, reactionApiContentToEmoji(option.apiContent))
            assertEquals(option.apiContent, reactionKeyToApiContent(option.emoji))
            assertEquals(option.apiContent, reactionKeyToApiContent(option.apiContent))
        }
    }

    @Test
    fun prDetailViewModel_hydratesAndTogglesDescriptionReactionsOptimisticallyWithRollback() {
        val repo =
            FakeReactionRepository(
                prDetail = samplePr(),
                issueReactions =
                    listOf(
                        CommentReaction(id = 1L, content = "+1", userLogin = "octocat"),
                        CommentReaction(id = 2L, content = "+1", userLogin = "alice"),
                        CommentReaction(id = 3L, content = "laugh", userLogin = "bob"),
                    ),
            )
        val auth = FakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = auth,
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("square/okhttp", 42)

            // Hydrated counts and viewer selection
            assertEquals(mapOf("+1" to 2, "laugh" to 1), vm.uiState.value.descriptionReactions)
            assertEquals(setOf("+1"), vm.uiState.value.descriptionViewerReactions)

            // Toggle remove (+1) -> optimistically decrements before server responds
            val removeGate = CompletableDeferred<Result<Boolean>>()
            repo.nextToggleDeferred = removeGate
            vm.toggleDescriptionReaction("+1")
            assertEquals(mapOf("+1" to 1, "laugh" to 1), vm.uiState.value.descriptionReactions)
            assertFalse("+1" in vm.uiState.value.descriptionViewerReactions)

            // Complete remove successfully
            removeGate.complete(Result.success(false))
            assertEquals(mapOf("+1" to 1, "laugh" to 1), vm.uiState.value.descriptionReactions)
            assertFalse("+1" in vm.uiState.value.descriptionViewerReactions)
            assertNull(vm.uiState.value.snackbarMessage)

            // Toggle add (confused) with failure -> optimistic add then rollback + snackbar
            val addFailureGate = CompletableDeferred<Result<Boolean>>()
            repo.nextToggleDeferred = addFailureGate
            vm.toggleDescriptionReaction("confused")
            assertEquals(mapOf("+1" to 1, "laugh" to 1, "confused" to 1), vm.uiState.value.descriptionReactions)
            assertTrue("confused" in vm.uiState.value.descriptionViewerReactions)

            addFailureGate.complete(Result.failure(IllegalStateException("HTTP 500")))
            assertEquals(mapOf("+1" to 1, "laugh" to 1), vm.uiState.value.descriptionReactions)
            assertFalse("confused" in vm.uiState.value.descriptionViewerReactions)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun issueDetailViewModel_hydratesPreservingLargeRollupCountsAndTogglesWithRollback() {
        val repo =
            FakeReactionRepository(
                issueDetail =
                    sampleIssue(
                        reactions = mapOf("+1" to 150, "heart" to 3),
                    ),
                issueReactions =
                    listOf(
                        CommentReaction(id = 10L, content = "+1", userLogin = "octocat"),
                        CommentReaction(id = 11L, content = "heart", userLogin = "alice"),
                        CommentReaction(id = 12L, content = "heart", userLogin = "bob"),
                        CommentReaction(id = 13L, content = "heart", userLogin = "carol"),
                    ),
            )
        val auth = FakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = auth,
                externalScope = scope,
            )

        try {
            vm.bind("square", "okhttp", 99)

            // Preserves 150 server rollup count while hydrating viewer reaction (+1)
            assertEquals(mapOf("+1" to 150, "heart" to 3), vm.uiState.value.reactionCounts)
            assertEquals(setOf("+1"), vm.uiState.value.userReactedContents)

            // Toggle remove (+1) succeeds
            val removeGate = CompletableDeferred<Result<Boolean>>()
            repo.nextToggleDeferred = removeGate
            vm.addReaction("+1")
            assertEquals(mapOf("+1" to 149, "heart" to 3), vm.uiState.value.reactionCounts)
            assertFalse("+1" in vm.uiState.value.userReactedContents)
            removeGate.complete(Result.success(false))
            assertEquals(mapOf("+1" to 149, "heart" to 3), vm.uiState.value.reactionCounts)
            assertFalse("+1" in vm.uiState.value.userReactedContents)

            // Toggle add (-1) succeeds
            val addGate = CompletableDeferred<Result<Boolean>>()
            repo.nextToggleDeferred = addGate
            vm.addReaction("-1")
            assertEquals(mapOf("+1" to 149, "heart" to 3, "-1" to 1), vm.uiState.value.reactionCounts)
            assertTrue("-1" in vm.uiState.value.userReactedContents)
            addGate.complete(Result.success(true))
            assertEquals(mapOf("+1" to 149, "heart" to 3, "-1" to 1), vm.uiState.value.reactionCounts)
            assertTrue("-1" in vm.uiState.value.userReactedContents)

            // Toggle remove (-1) fails -> rolls back to count 1 and viewer selected
            val failRemoveGate = CompletableDeferred<Result<Boolean>>()
            repo.nextToggleDeferred = failRemoveGate
            vm.addReaction("-1")
            assertEquals(mapOf("+1" to 149, "heart" to 3), vm.uiState.value.reactionCounts)
            assertFalse("-1" in vm.uiState.value.userReactedContents)
            failRemoveGate.complete(Result.failure(IllegalStateException("Network error")))
            assertEquals(mapOf("+1" to 149, "heart" to 3, "-1" to 1), vm.uiState.value.reactionCounts)
            assertTrue("-1" in vm.uiState.value.userReactedContents)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    private fun samplePr(): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "square/okhttp",
            number = 42,
            title = "Wire reaction bars",
            body = "Description body",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat/reactions",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 3,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        )

    private fun sampleIssue(reactions: Map<String, Int>): IssueDetail =
        IssueDetail(
            owner = "square",
            repo = "okhttp",
            number = 99,
            title = "Support all 8 reactions",
            body = "",
            state = "OPEN",
            author = "octocat",
            reactions = reactions,
        )

    private class FakeAuthRepository(
        signedInLogin: String?,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                if (signedInLogin != null) {
                    AuthState.SignedIn(GitHubUser(login = signedInLogin, name = signedInLogin, avatarUrl = ""))
                } else {
                    AuthState.SignedOut
                },
            )
        override val configuredClientId: Flow<String> = flowOf("")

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

        override suspend fun signOut() = Unit
    }

    private class FakeReactionRepository(
        private val prDetail: PullRequestDetail? = null,
        private val issueDetail: IssueDetail? = null,
        private val issueReactions: List<CommentReaction> = emptyList(),
    ) : LitHubRepository by unimplementedRepo {
        var nextToggleDeferred: CompletableDeferred<Result<Boolean>>? = null

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prDetail

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> =
            issueDetail?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Missing issue"))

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
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(issueReactions)

        override suspend fun toggleIssueReaction(
            owner: String,
            repo: String,
            number: Int,
            content: String,
        ): Result<Boolean> {
            val gate = nextToggleDeferred
            if (gate != null) {
                nextToggleDeferred = null
                return gate.await()
            }
            return Result.success(true)
        }

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        companion object {
            private val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }
}
