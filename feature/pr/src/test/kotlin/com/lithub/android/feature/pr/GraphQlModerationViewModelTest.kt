package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TrackedItemKey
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

class GraphQlModerationViewModelTest {
    @Test
    fun prDetailViewModel_hydratesAndModeratesTimelineComment() {
        val repo = FakeModerationRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeModerationAuthRepository("octocat"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val job = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 42)
            val hydrated =
                vm.uiState.value.timelineEvents
                    .single()
            assertTrue(hydrated.viewerCanMinimize)
            assertFalse(hydrated.isMinimized)

            vm.requestMinimizeComment(hydrated.toTimelineComment())
            assertEquals("IC_101", vm.uiState.value.minimizingCommentNodeId)

            vm.confirmMinimizeComment("OFF_TOPIC")
            assertNull(vm.uiState.value.minimizingCommentNodeId)
            val minimized =
                vm.uiState.value.timelineEvents
                    .single()
            assertTrue(minimized.isMinimized)
            assertEquals("OFF_TOPIC", minimized.minimizedReason)
            assertTrue(minimized.viewerCanUnminimize)

            vm.unminimizeComment(minimized.toTimelineComment())
            val unminimized =
                vm.uiState.value.timelineEvents
                    .single()
            assertFalse(unminimized.isMinimized)
            assertTrue(unminimized.viewerCanMinimize)
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetailViewModel_dismissReviewGuardsAndRefreshesReviews() {
        val repo = FakeModerationRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeModerationAuthRepository("octocat"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val job = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 42)
            assertTrue(vm.uiState.value.canDismissReviews)

            val commented = PrReviewSummary(id = 2L, reviewerLogin = "bob", state = "COMMENTED", nodeId = "PRR_2")
            vm.requestDismissReview(commented)
            assertNull(vm.uiState.value.dismissingReview)

            val missingNodeId = PrReviewSummary(id = 3L, reviewerLogin = "bob", state = "APPROVED", nodeId = "")
            vm.requestDismissReview(missingNodeId)
            assertNull(vm.uiState.value.dismissingReview)

            val approved =
                vm.uiState.value.reviewerSummaries
                    .single()
            vm.requestDismissReview(approved)
            assertNotNull(vm.uiState.value.dismissingReview)

            vm.confirmDismissReview("   ")
            assertTrue(repo.dismissedReviews.isEmpty())

            vm.confirmDismissReview("Needs re-review after rebase")
            assertNull(vm.uiState.value.dismissingReview)
            assertEquals(listOf("PRR_1" to "Needs re-review after rebase"), repo.dismissedReviews)
            assertEquals(
                "DISMISSED",
                vm.uiState.value.reviewerSummaries
                    .single()
                    .state,
            )
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun issueDetailViewModel_hydratesAndModeratesComment() {
        val repo = FakeModerationRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeModerationAuthRepository("octocat"),
                externalScope = scope,
            )
        val job = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale", "lithub", 7)
            val hydrated =
                vm.uiState.value.timelineEvents
                    .single()
            assertTrue(hydrated.viewerCanMinimize)

            vm.requestMinimizeComment(hydrated.toTimelineComment())
            vm.confirmMinimizeComment("SPAM")
            val minimized =
                vm.uiState.value.timelineEvents
                    .single()
            assertTrue(minimized.isMinimized)
            assertEquals("SPAM", minimized.minimizedReason)
            assertTrue(
                vm.uiState.value.issue
                    ?.comments
                    ?.single()
                    ?.isMinimized == true,
            )

            vm.unminimizeComment(minimized.toTimelineComment())
            assertFalse(
                vm.uiState.value.timelineEvents
                    .single()
                    .isMinimized,
            )
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReviewViewModel_minimizesAndUnminimizesInlineReviewComment() {
        val repo = FakeModerationRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val job = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 42)
            val initial =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .single()
                    .comments
                    .single()
            assertTrue(initial.viewerCanMinimize)
            assertFalse(initial.isMinimized)

            vm.requestMinimizeReviewComment(initial)
            assertEquals("PRRC_1", vm.uiState.value.minimizingCommentNodeId)

            vm.confirmMinimizeReviewComment("RESOLVED")
            assertNull(vm.uiState.value.minimizingCommentNodeId)
            val minimized =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .single()
                    .comments
                    .single()
            assertTrue(minimized.isMinimized)
            assertEquals("RESOLVED", minimized.minimizedReason)
            assertTrue(minimized.viewerCanUnminimize)

            vm.unminimizeReviewComment(minimized)
            val unminimized =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .single()
                    .comments
                    .single()
            assertFalse(unminimized.isMinimized)
            assertTrue(unminimized.viewerCanMinimize)
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    private class FakeModerationRepository : PrTestRepositoryBase() {
        private var reviewState = "APPROVED"
        val dismissedReviews = mutableListOf<Pair<String, String>>()

        private val baseTimelineEvent =
            PrTimelineEvent(
                id = "101",
                nodeId = "IC_101",
                eventType = "commented",
                actorLogin = "alice",
                body = "Comment body",
            )

        private val baseComment =
            TimelineComment(
                id = "101",
                nodeId = "IC_101",
                authorLogin = "alice",
                body = "Comment body",
                createdAtRelative = "1m ago",
                databaseId = 101L,
            )

        private val samplePr =
            PullRequestDetail(
                id = "pr-42",
                repoFullName = "xihale/lithub",
                number = 42,
                title = "Unify moderation",
                body = "Body",
                authorLogin = "octocat",
                state = PrState.OPEN,
                sourceBranch = "feat",
                targetBranch = "main",
                createdAtRelative = "now",
                additions = 1,
                deletions = 0,
                changedFilesCount = 1,
                viewerCanClose = true,
                viewerCanWrite = true,
                comments = listOf(baseComment),
                checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            )

        private val sampleIssue =
            IssueDetail(
                owner = "xihale",
                repo = "lithub",
                number = 7,
                title = "Issue moderation",
                body = "Body",
                state = "OPEN",
                author = "octocat",
                comments = listOf(baseComment),
            )

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(samplePr)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = samplePr

        override suspend fun getPullRequestDetailResult(
            repoFullName: String,
            number: Int,
        ): Result<PullRequestDetail> = Result.success(samplePr)

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = Result.success(sampleIssue)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(items = listOf(baseTimelineEvent), page = page, hasNextPage = false))

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> =
            Result.success(
                listOf(
                    PrReviewSummary(
                        id = 1L,
                        reviewerLogin = "alice",
                        state = reviewState,
                        submittedAt = "2026-04-01T10:00:00Z",
                        nodeId = "PRR_1",
                    ),
                ),
            )

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun getCommentModerationStates(
            nodeIds: List<String>,
        ): Result<Map<String, CommentModerationState>> =
            Result.success(
                nodeIds.associateWith { id ->
                    CommentModerationState(
                        nodeId = id,
                        isMinimized = false,
                        minimizedReason = null,
                        viewerCanMinimize = true,
                        viewerCanUnminimize = false,
                    )
                },
            )

        override suspend fun minimizeComment(
            subjectId: String,
            classifier: String,
        ): Result<CommentModerationState> =
            Result.success(
                CommentModerationState(
                    nodeId = subjectId,
                    isMinimized = true,
                    minimizedReason = classifier,
                    viewerCanMinimize = false,
                    viewerCanUnminimize = true,
                ),
            )

        override suspend fun unminimizeComment(subjectId: String): Result<CommentModerationState> =
            Result.success(
                CommentModerationState(
                    nodeId = subjectId,
                    isMinimized = false,
                    minimizedReason = null,
                    viewerCanMinimize = true,
                    viewerCanUnminimize = false,
                ),
            )

        override suspend fun dismissPullRequestReview(
            pullRequestReviewId: String,
            message: String,
        ): Result<Unit> {
            dismissedReviews += pullRequestReviewId to message
            reviewState = "DISMISSED"
            return Result.success(Unit)
        }

        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = flowOf(emptyList())

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> =
            Result.success(
                PagedResult(
                    items = listOf(DiffFile("src/Main.kt", "Main.kt", "modified", 1, 0)),
                    page = page,
                    hasNextPage = false,
                ),
            )

        override suspend fun getPullRequestDiffReviewMetadata(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PullRequestDiffReviewMetadata> =
            Result.success(
                PullRequestDiffReviewMetadata(
                    reviewThreads =
                        listOf(
                            PullRequestReviewThread(
                                threadId = "PRRT_1",
                                isResolved = false,
                                path = "src/Main.kt",
                                line = 1,
                                comments =
                                    listOf(
                                        PrReviewThreadComment(
                                            id = "PRRC_1",
                                            databaseId = 201L,
                                            authorLogin = "alice",
                                            authorAvatarUrl = "",
                                            body = "Inline nit",
                                            createdAt = "2026-04-01T10:00:00Z",
                                            nodeId = "PRRC_1",
                                            viewerCanMinimize = true,
                                        ),
                                    ),
                            ),
                        ),
                    pendingReview = null,
                ),
            )

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())
    }

    private class FakeModerationAuthRepository(
        signedInLogin: String,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = signedInLogin, name = signedInLogin, avatarUrl = "")),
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
}
