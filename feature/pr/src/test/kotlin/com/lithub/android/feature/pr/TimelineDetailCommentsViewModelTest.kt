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
import com.lithub.android.core.model.TimelineComment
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class TimelineDetailCommentsViewModelTest {
    @Test
    fun prDetailViewModel_editsDeletesTaskTogglesAndReactsOnTimelineSourcedComments() {
        val timelineComment =
            PrTimelineEvent(
                id = "501",
                eventType = "commented",
                actorLogin = "octocat",
                actorAvatarUrl = "https://avatars.example/octocat.png",
                createdAt = "2026-04-01T10:00:00Z",
                body = "- [ ] Add tests\nOriginal PR comment",
                authorRole = "Owner",
                reactions = mapOf("+1" to 2),
            )
        val repo =
            FakeTimelineCommentsRepository(
                prDetail = samplePr(comments = emptyList()),
                timelinePages = mapOf(1 to PagedResult(items = listOf(timelineComment), page = 1, hasNextPage = false)),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("xihale/lithub", 42)

            assertTrue(
                vm.uiState.value.pr
                    ?.comments
                    .orEmpty()
                    .isEmpty(),
            )
            assertEquals(1, repo.timelinePageCalls.size)
            assertEquals(1, vm.uiState.value.timelineEvents.size)
            val initialEvent =
                vm.uiState.value.timelineEvents
                    .single()
            assertEquals("Owner", initialEvent.authorRole)
            assertEquals(mapOf("+1" to 2), initialEvent.reactions)

            val commentFromTimeline = initialEvent.toTimelineComment()
            assertEquals(501L, commentFromTimeline.databaseId)

            // 1. Reaction toggle optimistic + rollback on failure
            val reactionGate = CompletableDeferred<Result<Boolean>>()
            repo.nextReactionResult = reactionGate
            vm.toggleCommentReaction(commentFromTimeline, "heart")
            assertEquals(
                mapOf("+1" to 2, "heart" to 1),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertTrue(
                "heart" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )
            reactionGate.complete(Result.failure(IllegalStateException("HTTP 500")))
            assertEquals(
                mapOf("+1" to 2),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertFalse(
                "heart" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )

            // 2. Reaction toggle success
            vm.toggleCommentReaction(commentFromTimeline, "rocket")
            assertEquals(
                mapOf("+1" to 2, "rocket" to 1),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertTrue(
                "rocket" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )

            // 3. Task checkbox toggle on timeline-sourced comment
            vm.toggleCommentTaskCheckbox(commentFromTimeline, checkboxIndex = 0, checked = true)
            assertEquals(
                "- [x] Add tests\nOriginal PR comment",
                vm.uiState.value.timelineEvents
                    .single()
                    .body,
            )

            // 4. Edit comment
            vm.openEditComment(
                vm.uiState.value.timelineEvents
                    .single()
                    .toTimelineComment(),
            )
            vm.updateEditCommentDraft("Edited PR comment body")
            vm.saveCommentEdit()
            assertEquals(
                "Edited PR comment body",
                vm.uiState.value.timelineEvents
                    .single()
                    .body,
            )

            // 5. Delete comment
            vm.requestDeleteComment(
                vm.uiState.value.timelineEvents
                    .single()
                    .toTimelineComment(),
            )
            vm.confirmDeleteComment()
            assertTrue(
                vm.uiState.value.timelineEvents
                    .isEmpty(),
            )
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun issueDetailViewModel_editsDeletesTaskTogglesReactsAndPostsOnTimelineSourcedComments() {
        val timelineComment =
            PrTimelineEvent(
                id = "701",
                eventType = "commented",
                actorLogin = "octocat",
                actorAvatarUrl = "https://avatars.example/octocat.png",
                createdAt = "2026-04-01T11:00:00Z",
                body = "- [ ] Verify timeline\nOriginal issue comment",
                authorRole = "Member",
                reactions = mapOf("+1" to 1),
            )
        val repo =
            FakeTimelineCommentsRepository(
                issueDetail = sampleIssue(comments = emptyList()),
                timelinePages = mapOf(1 to PagedResult(items = listOf(timelineComment), page = 1, hasNextPage = false)),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                externalScope = scope,
            )

        try {
            vm.bind("xihale", "lithub", 99)

            assertTrue(
                vm.uiState.value.issue
                    ?.comments
                    .orEmpty()
                    .isEmpty(),
            )
            assertEquals(1, repo.timelinePageCalls.size)
            val initialEvent =
                vm.uiState.value.timelineEvents
                    .single()
            assertEquals("Member", initialEvent.authorRole)
            assertEquals(mapOf("+1" to 1), initialEvent.reactions)

            val commentFromTimeline = initialEvent.toTimelineComment()

            // 1. Reaction toggle optimistic + rollback on failure
            val reactionGate = CompletableDeferred<Result<Boolean>>()
            repo.nextReactionResult = reactionGate
            vm.toggleCommentReaction(commentFromTimeline, "heart")
            assertEquals(
                mapOf("+1" to 1, "heart" to 1),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertTrue(
                "heart" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )
            reactionGate.complete(Result.failure(IllegalStateException("Network error")))
            assertEquals(
                mapOf("+1" to 1),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertFalse(
                "heart" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )
            assertNotNull(vm.uiState.value.snackbarError)

            // 2. Reaction toggle success
            vm.toggleCommentReaction(commentFromTimeline, "eyes")
            assertEquals(
                mapOf("+1" to 1, "eyes" to 1),
                vm.uiState.value.timelineEvents
                    .single()
                    .reactions,
            )
            assertTrue(
                "eyes" in
                    vm.uiState.value.timelineEvents
                        .single()
                        .viewerReactions,
            )

            // 3. Task checkbox toggle
            vm.toggleCommentTaskCheckbox(commentFromTimeline, checkboxIndex = 0, checked = true)
            assertEquals(
                "- [x] Verify timeline\nOriginal issue comment",
                vm.uiState.value.timelineEvents
                    .single()
                    .body,
            )

            // 4. Edit comment
            vm.openEditComment(
                vm.uiState.value.timelineEvents
                    .single()
                    .toTimelineComment(),
            )
            vm.updateEditCommentDraft("Edited issue comment")
            vm.saveCommentEdit()
            assertEquals(
                "Edited issue comment",
                vm.uiState.value.timelineEvents
                    .single()
                    .body,
            )

            // 5. Post a new local comment -> stays in unmatchedComments until timeline tail includes it
            vm.updateCommentDraft("Brand new comment")
            vm.postComment()
            val partition =
                partitionDetailTimeline(
                    timelineEvents = vm.uiState.value.timelineEvents,
                    comments =
                        vm.uiState.value.issue
                            ?.comments
                            .orEmpty(),
                    collapseLowSignal = false,
                    dedupeClosedAfterMerged = false,
                )
            assertEquals(2, partition.totalCommentCount)
            assertEquals(listOf("999"), partition.unmatchedComments.map { it.id })

            // 6. Delete timeline-sourced comment
            vm.requestDeleteComment(
                vm.uiState.value.timelineEvents
                    .single()
                    .toTimelineComment(),
            )
            vm.confirmDeleteComment()
            assertTrue(
                vm.uiState.value.timelineEvents
                    .isEmpty(),
            )
            val afterDeletePartition =
                partitionDetailTimeline(
                    timelineEvents = vm.uiState.value.timelineEvents,
                    comments =
                        vm.uiState.value.issue
                            ?.comments
                            .orEmpty(),
                    collapseLowSignal = false,
                    dedupeClosedAfterMerged = false,
                )
            assertEquals(1, afterDeletePartition.totalCommentCount)
        } finally {
            scope.cancel()
        }
    }

    private fun samplePr(comments: List<TimelineComment>): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "xihale/lithub",
            number = 42,
            title = "Timeline comments",
            body = "PR body",
            authorLogin = "octocat",
            state = PrState.OPEN,
            sourceBranch = "feat/timeline",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 5,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            comments = comments,
        )

    private fun sampleIssue(comments: List<TimelineComment>): IssueDetail =
        IssueDetail(
            owner = "xihale",
            repo = "lithub",
            number = 99,
            title = "Timeline issue",
            body = "Issue body",
            state = "OPEN",
            author = "octocat",
            comments = comments,
        )

    private class FakeAuthRepository(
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

    private class FakeTimelineCommentsRepository(
        private val prDetail: PullRequestDetail? = null,
        private val issueDetail: IssueDetail? = null,
        private val timelinePages: Map<Int, PagedResult<PrTimelineEvent>>,
    ) : LitHubRepository by unimplementedRepo {
        val timelinePageCalls = mutableListOf<Int>()
        var nextReactionResult: CompletableDeferred<Result<Boolean>>? = null

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prDetail

        override suspend fun getPullRequestDetailResult(
            repoFullName: String,
            number: Int,
        ): Result<PullRequestDetail> =
            prDetail?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Missing PR"))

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
        ): Result<PagedResult<PrTimelineEvent>> {
            timelinePageCalls += page
            return Result.success(timelinePages[page] ?: PagedResult(emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun updateIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
            body: String,
        ): Result<TimelineComment> =
            Result.success(
                TimelineComment(
                    id = commentId.toString(),
                    authorLogin = "octocat",
                    body = body,
                    createdAtRelative = "now",
                    databaseId = commentId,
                ),
            )

        override suspend fun deleteIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun toggleIssueCommentReaction(
            owner: String,
            repo: String,
            commentId: Long,
            content: String,
        ): Result<Boolean> {
            val gate = nextReactionResult
            if (gate != null) {
                nextReactionResult = null
                return gate.await()
            }
            return Result.success(true)
        }

        override suspend fun postIssueComment(
            owner: String,
            repo: String,
            number: Int,
            body: String,
        ): Result<TimelineComment> =
            Result.success(
                TimelineComment(
                    id = "999",
                    authorLogin = "octocat",
                    body = body,
                    createdAtRelative = "now",
                    databaseId = 999L,
                ),
            )

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observeSavedReplies() = flowOf(emptyList<com.lithub.android.core.model.SavedReply>())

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
