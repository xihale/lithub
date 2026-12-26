package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class PrDetailDraftStateFlowTest {
    private class FakePrRepository(
        private val prDetail: PullRequestDetail,
        private val pendingReview: PendingPullRequestReview? = null,
        var postCommentResult: Result<TimelineComment> =
            Result.success(
                TimelineComment(
                    id = "c-new",
                    databaseId = 999L,
                    authorLogin = "alice",
                    body = "posted",
                    createdAtRelative = "just now",
                ),
            ),
    ) : LitHubRepository by unimplementedRepo() {
        val postedComments = mutableListOf<String>()

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail.copy(repoFullName = repoFullName, number = number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = prDetail.copy(repoFullName = repoFullName, number = number)

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(pendingReview)

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(pendingReview)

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
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun postPullRequestComment(
            repoFullName: String,
            prNumber: Int,
            body: String,
        ): Result<TimelineComment> {
            postedComments += body
            return postCommentResult
        }
    }

    private class FakeAuthRepository(
        login: String = "alice",
    ) : AuthRepository by unimplementedAuth() {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private class TestHarness(
        val repo: FakePrRepository,
        val vm: PrDetailViewModel,
        val scope: CoroutineScope,
        val jobs: List<Job>,
        val uiStateEmissions: MutableList<PrDetailUiState>,
        val commentEmissions: MutableList<String>,
        val hasCommentDraftEmissions: MutableList<Boolean>,
        val reviewSummaryEmissions: MutableList<String>,
        val editCommentEmissions: MutableList<String>,
        val hasUnsavedEditEmissions: MutableList<Boolean>,
        val mergeTitleEmissions: MutableList<String>,
        val mergeMessageEmissions: MutableList<String>,
    ) {
        fun close() {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    private fun sampleComment(): TimelineComment =
        TimelineComment(
            id = "c-101",
            databaseId = 101L,
            authorLogin = "alice",
            body = "Original comment",
            createdAtRelative = "2m ago",
        )

    private fun samplePr(): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "acme/lithub",
            number = 42,
            title = "Split PR draft stateflows",
            body = "PR description",
            authorLogin = "alice",
            state = PrState.OPEN,
            sourceBranch = "feat/draft-flows",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 20,
            deletions = 5,
            changedFilesCount = 2,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            viewerCanReview = true,
            viewerCanMerge = true,
            comments = listOf(sampleComment()),
        )

    private fun createHarness(pendingReview: PendingPullRequestReview? = null): TestHarness {
        val repo = FakePrRepository(samplePr(), pendingReview = pendingReview)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiStateEmissions = mutableListOf<PrDetailUiState>()
        val commentEmissions = mutableListOf<String>()
        val hasCommentDraftEmissions = mutableListOf<Boolean>()
        val reviewSummaryEmissions = mutableListOf<String>()
        val editCommentEmissions = mutableListOf<String>()
        val hasUnsavedEditEmissions = mutableListOf<Boolean>()
        val mergeTitleEmissions = mutableListOf<String>()
        val mergeMessageEmissions = mutableListOf<String>()

        val jobs =
            listOf(
                scope.launch { vm.uiState.collect { uiStateEmissions += it } },
                scope.launch { vm.commentDraft.collect { commentEmissions += it } },
                scope.launch { vm.hasCommentDraft.collect { hasCommentDraftEmissions += it } },
                scope.launch { vm.reviewSummaryDraft.collect { reviewSummaryEmissions += it } },
                scope.launch { vm.editCommentDraft.collect { editCommentEmissions += it } },
                scope.launch { vm.hasUnsavedCommentEdit.collect { hasUnsavedEditEmissions += it } },
                scope.launch { vm.mergeCommitTitle.collect { mergeTitleEmissions += it } },
                scope.launch { vm.mergeCommitMessage.collect { mergeMessageEmissions += it } },
            )
        vm.bind("acme/lithub", 42)
        return TestHarness(
            repo = repo,
            vm = vm,
            scope = scope,
            jobs = jobs,
            uiStateEmissions = uiStateEmissions,
            commentEmissions = commentEmissions,
            hasCommentDraftEmissions = hasCommentDraftEmissions,
            reviewSummaryEmissions = reviewSummaryEmissions,
            editCommentEmissions = editCommentEmissions,
            hasUnsavedEditEmissions = hasUnsavedEditEmissions,
            mergeTitleEmissions = mergeTitleEmissions,
            mergeMessageEmissions = mergeMessageEmissions,
        )
    }

    @Test
    fun typingInAllFiveDraftFields_emitsZeroUiStateUpdates_andIsolatesCollectors() {
        val h = createHarness()
        try {
            val vm = h.vm

            // 1. Comment draft
            val uiBeforeComment = h.uiStateEmissions.size
            val reviewBeforeComment = h.reviewSummaryEmissions.size
            val editBeforeComment = h.editCommentEmissions.size
            val mergeTitleBeforeComment = h.mergeTitleEmissions.size
            val mergeMsgBeforeComment = h.mergeMessageEmissions.size

            vm.updateCommentDraft("H")
            vm.updateCommentDraft("Hello")
            vm.updateCommentDraft("Hello world")

            assertEquals(uiBeforeComment, h.uiStateEmissions.size)
            assertEquals(reviewBeforeComment, h.reviewSummaryEmissions.size)
            assertEquals(editBeforeComment, h.editCommentEmissions.size)
            assertEquals(mergeTitleBeforeComment, h.mergeTitleEmissions.size)
            assertEquals(mergeMsgBeforeComment, h.mergeMessageEmissions.size)
            assertEquals("Hello world", vm.commentDraft.value)

            // 2. Review summary draft
            vm.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            val uiBeforeReview = h.uiStateEmissions.size
            val commentBeforeReview = h.commentEmissions.size

            vm.updateReviewSummaryDraft("L")
            vm.updateReviewSummaryDraft("LGTM")

            assertEquals(uiBeforeReview, h.uiStateEmissions.size)
            assertEquals(commentBeforeReview, h.commentEmissions.size)
            assertEquals("LGTM", vm.reviewSummaryDraft.value)

            // 3. Edit comment draft
            vm.openEditComment(sampleComment())
            val uiBeforeEdit = h.uiStateEmissions.size
            val reviewBeforeEdit = h.reviewSummaryEmissions.size

            vm.updateEditCommentDraft("Original comment!")
            vm.updateEditCommentDraft("Original comment!!")

            assertEquals(uiBeforeEdit, h.uiStateEmissions.size)
            assertEquals(reviewBeforeEdit, h.reviewSummaryEmissions.size)
            assertEquals("Original comment!!", vm.editCommentDraft.value)

            // 4 & 5. Merge commit title & message
            vm.openMergeSheet()
            val uiBeforeMerge = h.uiStateEmissions.size
            val editBeforeMerge = h.editCommentEmissions.size

            vm.updateMergeCommitTitle("feat: custom title")
            vm.updateMergeCommitTitle("feat: custom title (#42)")
            vm.updateMergeCommitMessage("Line 1")
            vm.updateMergeCommitMessage("Line 1\nLine 2")

            assertEquals(uiBeforeMerge, h.uiStateEmissions.size)
            assertEquals(editBeforeMerge, h.editCommentEmissions.size)
            assertEquals("feat: custom title (#42)", vm.mergeCommitTitle.value)
            assertEquals("Line 1\nLine 2", vm.mergeCommitMessage.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun hasCommentDraft_andHasUnsavedCommentEdit_onlyEmitOnBooleanTransitions() {
        val h = createHarness()
        try {
            val vm = h.vm

            // hasCommentDraft starts false
            assertEquals(listOf(false), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("   ")
            assertEquals(listOf(false), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("a")
            vm.updateCommentDraft("ab")
            vm.updateCommentDraft("abc")
            assertEquals(listOf(false, true), h.hasCommentDraftEmissions)

            vm.updateCommentDraft("   ")
            vm.updateCommentDraft("")
            assertEquals(listOf(false, true, false), h.hasCommentDraftEmissions)

            // hasUnsavedCommentEdit starts false
            assertEquals(listOf(false), h.hasUnsavedEditEmissions)

            val comment = sampleComment()
            vm.openEditComment(comment)
            assertEquals(listOf(false), h.hasUnsavedEditEmissions)

            vm.updateEditCommentDraft("Original comment 1")
            vm.updateEditCommentDraft("Original comment 12")
            assertEquals(listOf(false, true), h.hasUnsavedEditEmissions)

            vm.updateEditCommentDraft(comment.body)
            assertEquals(listOf(false, true, false), h.hasUnsavedEditEmissions)

            vm.updateEditCommentDraft("Changed again")
            assertEquals(listOf(false, true, false, true), h.hasUnsavedEditEmissions)

            vm.dismissEditComment()
            assertEquals(listOf(false, true, false, true, false), h.hasUnsavedEditEmissions)
        } finally {
            h.close()
        }
    }

    @Test
    fun bindToDifferentPr_resetsAllFiveDraftFlows() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.updateCommentDraft("comment draft")
            vm.updateReviewSummaryDraft("review draft")
            vm.openEditComment(sampleComment())
            vm.updateEditCommentDraft("edited body")
            vm.openMergeSheet()
            vm.updateMergeCommitTitle("custom merge title")
            vm.updateMergeCommitMessage("custom merge body")

            assertTrue(vm.hasCommentDraft.value)
            assertTrue(vm.hasUnsavedCommentEdit.value)

            vm.bind("acme/lithub", 99)

            assertEquals("", vm.commentDraft.value)
            assertEquals("", vm.reviewSummaryDraft.value)
            assertEquals("", vm.editCommentDraft.value)
            assertEquals("", vm.mergeCommitTitle.value)
            assertEquals("", vm.mergeCommitMessage.value)
            assertFalse(vm.hasCommentDraft.value)
            assertFalse(vm.hasUnsavedCommentEdit.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun commentActions_andPendingReviewPrefill_updateDedicatedDraftFlows() {
        val pending =
            PendingPullRequestReview(
                reviewId = "PRR_77",
                databaseId = 77L,
                body = "Prefilled pending summary",
                commentCount = 2,
            )
        val h = createHarness(pendingReview = pending)
        try {
            val vm = h.vm

            // Pending review prefill populates reviewSummaryDraft
            assertEquals("Prefilled pending summary", vm.reviewSummaryDraft.value)

            // Quote reply and mention reply update commentDraft
            vm.quoteReply("Quoted line")
            assertEquals("\n\n${formatQuoteReply("Quoted line")}", vm.commentDraft.value)
            assertTrue(vm.hasCommentDraft.value)

            vm.openCommentSheet(replyTo = "bob")
            assertTrue(vm.commentDraft.value.contains("@bob"))

            // Failed comment submission preserves commentDraft
            h.repo.postCommentResult = Result.failure(IOException("offline"))
            val draftBeforeFail = vm.commentDraft.value
            vm.submitComment()
            assertEquals(draftBeforeFail, vm.commentDraft.value)

            // Successful comment submission clears commentDraft
            h.repo.postCommentResult = Result.success(sampleComment())
            vm.submitComment()
            assertEquals("", vm.commentDraft.value)
            assertFalse(vm.hasCommentDraft.value)
        } finally {
            h.close()
        }
    }
}

private fun unimplementedRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
    } as LitHubRepository

private fun unimplementedAuth(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to AuthRepository.${method.name}")
    } as AuthRepository
