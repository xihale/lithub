package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThread
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class UnsavedChangesGuardViewModelTest {

    // --- DiffReviewViewModel tests ---

    @Test
    fun diffReview_dirtyDraftInterceptsFileSwitchLineSwitchDismissAndBack_replaysOnDiscard() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo = FakePrRepository(diffFiles = sampleDiffFiles())
        val vm = DiffReviewViewModel(repo, customScope = scope, computeDispatcher = Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        val dirtyCollector = scope.launch { vm.hasUnsavedDraft.collect {} }
        try {
            vm.bind("octocat/hello", 42)

            // 1. Dirty composer + nextFile -> intercepts, keep editing preserves draft, discard switches file
            vm.onDiffLineClicked(lineNumber = 5, side = "RIGHT")
            vm.updateComposerDraft("Nit: rename variable")
            assertTrue(vm.hasUnsavedDraft.value)

            vm.nextFile()
            assertTrue(vm.uiState.value.showDiscardDialog)
            assertEquals(0, vm.uiState.value.selectedFileIndex)

            vm.cancelDiscardDialog()
            assertFalse(vm.uiState.value.showDiscardDialog)
            assertEquals("Nit: rename variable", vm.composerDraft.value)

            vm.nextFile()
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction()
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("", vm.composerDraft.value)
            assertNull(vm.uiState.value.activeComposerLine)
            assertFalse(vm.uiState.value.showDiscardDialog)

            // 2. Dirty composer + previousFile -> replays to file 0 on discard
            vm.onDiffLineClicked(lineNumber = 8, side = "RIGHT")
            vm.updateComposerDraft("Another note")
            vm.previousFile()
            assertTrue(vm.uiState.value.showDiscardDialog)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            vm.confirmDiscardAction()
            assertEquals(0, vm.uiState.value.selectedFileIndex)

            // 3. Dirty composer + onDiffLineClicked(otherLine) -> replays line switch on discard
            vm.onDiffLineClicked(lineNumber = 12, side = "RIGHT")
            vm.updateComposerDraft("Line 12 note")
            vm.onDiffLineClicked(lineNumber = 20, side = "LEFT")
            assertTrue(vm.uiState.value.showDiscardDialog)
            assertEquals(12, vm.uiState.value.activeComposerLine)
            vm.confirmDiscardAction()
            assertEquals(20, vm.uiState.value.activeComposerLine)
            assertEquals("LEFT", vm.uiState.value.composerSide)
            assertEquals("", vm.composerDraft.value)

            // 4. Dirty composer + dismissLineComposer -> closes on discard
            vm.updateComposerDraft("Closing note")
            vm.dismissLineComposer()
            assertTrue(vm.uiState.value.showDiscardDialog)
            assertEquals(20, vm.uiState.value.activeComposerLine)
            vm.confirmDiscardAction()
            assertNull(vm.uiState.value.activeComposerLine)

            // 5. Dirty reply + selectFile & dismissThreadReply & navigateBack
            vm.openThreadReply("thread-1")
            vm.updateReplyDraft("Thanks, updated!")
            assertTrue(vm.hasUnsavedDraft.value)

            vm.selectFile(1)
            assertTrue(vm.uiState.value.showDiscardDialog)
            assertEquals(0, vm.uiState.value.selectedFileIndex)
            vm.confirmDiscardAction()
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertNull(vm.uiState.value.activeReplyThreadId)

            vm.openThreadReply("thread-1")
            vm.updateReplyDraft("Will fix")
            var navigatedBack = false
            assertFalse(vm.requestNavigateBack())
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction(onNavigateBack = { navigatedBack = true })
            assertTrue(navigatedBack)
            assertFalse(vm.hasUnsavedDraft.value)
        } finally {
            dirtyCollector.cancel()
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_submittingBlocksGuard_andSuccessClearsDirtyState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val inlineGate = CompletableDeferred<Result<PrReviewThread>>()
        val replyGate = CompletableDeferred<Result<PrReviewThreadComment>>()
        val repo = FakePrRepository(
            diffFiles = sampleDiffFiles(),
            createThreadDeferred = inlineGate,
            replyThreadDeferred = replyGate,
        )
        val vm = DiffReviewViewModel(repo, customScope = scope, computeDispatcher = Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        val dirtyCollector = scope.launch { vm.hasUnsavedDraft.collect {} }
        try {
            vm.bind("octocat/hello", 42)

            // Inline comment submission
            vm.onDiffLineClicked(lineNumber = 5, side = "RIGHT")
            vm.updateComposerDraft("Ship it")
            vm.submitInlineComment(addToReview = false)
            assertTrue(vm.uiState.value.isSubmittingInlineComment)
            assertFalse(vm.requestNavigateBack())
            assertFalse(vm.uiState.value.showDiscardDialog)

            inlineGate.complete(
                Result.success(
                    PullRequestReviewThread(
                        threadId = "t-new",
                        isResolved = false,
                        path = "src/A.kt",
                        line = 5,
                    ),
                ),
            )
            assertFalse(vm.uiState.value.isSubmittingInlineComment)
            assertFalse(vm.hasUnsavedDraft.value)
            assertFalse(vm.uiState.value.showDiscardDialog)
            assertTrue(vm.requestNavigateBack())

            // Thread reply submission
            vm.openThreadReply("t-new")
            vm.updateReplyDraft("Done")
            vm.submitThreadReply("t-new")
            assertTrue(vm.uiState.value.isSubmittingReply)
            vm.dismissThreadReply()
            assertFalse(vm.uiState.value.showDiscardDialog)

            replyGate.complete(
                Result.success(
                    PrReviewThreadComment(id = "c1", databaseId = 10L, authorLogin = "alice", body = "Done"),
                ),
            )
            assertFalse(vm.uiState.value.isSubmittingReply)
            assertFalse(vm.hasUnsavedDraft.value)
            assertNull(vm.uiState.value.activeReplyThreadId)
        } finally {
            dirtyCollector.cancel()
            collector.cancel()
            scope.cancel()
        }
    }

    // --- IssueDetailViewModel tests ---

    @Test
    fun issueDetail_editIssueAndCommentSheets_guardDirtyAndResetOnSave() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val issue = IssueDetail(
            owner = "octocat",
            repo = "hello",
            number = 7,
            title = "Original title",
            body = "Original body",
            state = "OPEN",
            author = "alice",
            viewerCanEdit = true,
            comments = listOf(
                TimelineComment(
                    id = "101",
                    databaseId = 101L,
                    authorLogin = "alice",
                    body = "Original comment",
                    createdAtRelative = "1m ago",
                ),
            ),
        )
        val updateIssueGate = CompletableDeferred<Result<IssueDetail>>()
        val updateCommentGate = CompletableDeferred<Result<TimelineComment>>()
        val repo = FakePrRepository(
            issueDetail = issue,
            updateIssueDeferred = updateIssueGate,
            updateCommentDeferred = updateCommentGate,
        )
        val vm = IssueDetailViewModel(repo, FakeAuthRepository("alice"), externalScope = scope)
        try {
            vm.bind("octocat", "hello", 7)

            // Clean issue edit dismisses immediately
            vm.openEditSheet()
            assertTrue(vm.uiState.value.isEditSheetOpen)
            assertFalse(vm.uiState.value.hasUnsavedIssueEdit)
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.isEditSheetOpen)
            assertFalse(vm.uiState.value.showEditIssueDiscardDialog)

            // Dirty issue edit opens dialog, keep editing preserves draft, revert restores clean
            vm.openEditSheet()
            vm.updateEditTitle("Updated title")
            assertTrue(vm.uiState.value.hasUnsavedIssueEdit)
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.showEditIssueDiscardDialog)
            vm.keepEditingIssue()
            assertFalse(vm.uiState.value.showEditIssueDiscardDialog)
            assertEquals("Updated title", vm.uiState.value.editTitleDraft)

            vm.updateEditTitle("Original title")
            assertFalse(vm.uiState.value.hasUnsavedIssueEdit)
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.isEditSheetOpen)

            // Save issue edit blocks dismiss while saving and resets cleanly on success
            vm.openEditSheet()
            vm.updateEditBody("New body")
            vm.saveIssueEdit()
            assertTrue(vm.uiState.value.isSavingEdit)
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.showEditIssueDiscardDialog)
            assertTrue(vm.uiState.value.isEditSheetOpen)

            updateIssueGate.complete(Result.success(issue.copy(body = "New body")))
            assertFalse(vm.uiState.value.isSavingEdit)
            assertFalse(vm.uiState.value.isEditSheetOpen)
            assertFalse(vm.uiState.value.hasUnsavedIssueEdit)

            // Comment edit: clean dismiss, dirty guard, and save reset
            val comment = issue.comments.first()
            vm.openEditComment(comment)
            assertFalse(vm.uiState.value.hasUnsavedCommentEdit)
            vm.requestDismissEditComment()
            assertNull(vm.uiState.value.editingCommentId)

            vm.openEditComment(comment)
            vm.updateEditCommentDraft("Edited comment")
            assertTrue(vm.uiState.value.hasUnsavedCommentEdit)
            vm.requestDismissEditComment()
            assertTrue(vm.uiState.value.showEditCommentDiscardDialog)
            vm.keepEditingComment()
            assertFalse(vm.uiState.value.showEditCommentDiscardDialog)

            vm.saveCommentEdit()
            assertTrue(vm.uiState.value.isSavingCommentEdit)
            vm.requestDismissEditComment()
            assertFalse(vm.uiState.value.showEditCommentDiscardDialog)

            updateCommentGate.complete(Result.success(comment.copy(body = "Edited comment")))
            assertFalse(vm.uiState.value.isSavingCommentEdit)
            assertNull(vm.uiState.value.editingCommentId)
            assertFalse(vm.uiState.value.hasUnsavedCommentEdit)
        } finally {
            scope.cancel()
        }
    }

    // --- PrDetailViewModel tests ---

    @Test
    fun prDetail_editCommentSheet_guardsDirtyAndResetsOnSave() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val comment = TimelineComment(
            id = "202",
            databaseId = 202L,
            authorLogin = "alice",
            body = "PR comment",
            createdAtRelative = "2m ago",
        )
        val pr = PullRequestDetail(
            id = "pr-1",
            repoFullName = "octocat/hello",
            number = 42,
            title = "Feature PR",
            body = "PR body",
            authorLogin = "alice",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            comments = listOf(comment),
        )
        val updateCommentGate = CompletableDeferred<Result<TimelineComment>>()
        val repo = FakePrRepository(
            prDetail = pr,
            updateCommentDeferred = updateCommentGate,
        )
        val vm = PrDetailViewModel(
            repository = repo,
            authRepository = FakeAuthRepository("alice"),
            externalScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello", 42)

            // Clean dismiss closes immediately
            vm.openEditComment(comment)
            assertEquals(202L, vm.uiState.value.editingCommentId)
            assertFalse(vm.hasUnsavedCommentEdit.value)
            vm.requestDismissEditComment()
            assertNull(vm.uiState.value.editingCommentId)
            assertFalse(vm.uiState.value.showEditCommentDiscardDialog)

            // Dirty edit triggers dialog, keep editing preserves text, discard closes
            vm.openEditComment(comment)
            vm.updateEditCommentDraft("PR comment updated")
            assertTrue(vm.hasUnsavedCommentEdit.value)
            vm.requestDismissEditComment()
            assertTrue(vm.uiState.value.showEditCommentDiscardDialog)
            vm.keepEditingComment()
            assertFalse(vm.uiState.value.showEditCommentDiscardDialog)
            assertEquals("PR comment updated", vm.editCommentDraft.value)

            vm.dismissEditComment()
            assertNull(vm.uiState.value.editingCommentId)
            assertFalse(vm.hasUnsavedCommentEdit.value)

            // Save blocks dismiss while in-flight and resets on success
            vm.openEditComment(comment)
            vm.updateEditCommentDraft("Saved PR comment")
            vm.saveCommentEdit()
            assertTrue(vm.uiState.value.isSavingCommentEdit)
            vm.requestDismissEditComment()
            assertFalse(vm.uiState.value.showEditCommentDiscardDialog)

            updateCommentGate.complete(Result.success(comment.copy(body = "Saved PR comment")))
            assertFalse(vm.uiState.value.isSavingCommentEdit)
            assertNull(vm.uiState.value.editingCommentId)
            assertFalse(vm.hasUnsavedCommentEdit.value)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_editPrSheet_gatesPermissionGuardsDirtyAndPersistsViaUpdatePullRequest() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val readOnlyPr = PullRequestDetail(
            id = "pr-readonly",
            repoFullName = "octocat/hello",
            number = 10,
            title = "Read-only PR",
            body = "Read-only body",
            authorLogin = "bob",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 1,
            deletions = 0,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            viewerCanClose = false,
            viewerCanWrite = false,
            viewerCanMerge = false,
            isViewerAuthor = false,
        )
        val readOnlyRepo = FakePrRepository(prDetail = readOnlyPr)
        val readOnlyVm = PrDetailViewModel(readOnlyRepo, FakeAuthRepository("alice"), scope, Dispatchers.Unconfined)
        val readOnlyCollector = scope.launch { readOnlyVm.uiState.collect {} }

        val editablePr = readOnlyPr.copy(
            id = "pr-editable",
            number = 11,
            title = "Original PR title",
            body = "Original PR body",
            authorLogin = "alice",
            isViewerAuthor = true,
            viewerCanClose = true,
        )
        val updatePrGate = CompletableDeferred<Result<PullRequestDetail>>()
        val editableRepo = FakePrRepository(prDetail = editablePr, updatePullRequestDeferred = updatePrGate)
        val vm = PrDetailViewModel(editableRepo, FakeAuthRepository("alice"), scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            // Unauthorized user cannot open edit sheet
            readOnlyVm.bind("octocat/hello", 10)
            assertFalse(readOnlyVm.uiState.value.canEdit)
            readOnlyVm.openEditSheet()
            assertFalse(readOnlyVm.uiState.value.isEditSheetOpen)

            // Authorized user can open edit sheet prefilled with title and body
            vm.bind("octocat/hello", 11)
            assertTrue(vm.uiState.value.canEdit)
            vm.openEditSheet()
            assertTrue(vm.uiState.value.isEditSheetOpen)
            assertEquals("Original PR title", vm.uiState.value.editTitleDraft)
            assertEquals("Original PR body", vm.uiState.value.editBodyDraft)
            assertFalse(vm.uiState.value.hasUnsavedPrEdit)

            // Clean dismiss closes immediately without dialog
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.isEditSheetOpen)
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)

            // Dirty edit shows discard confirmation dialog
            vm.openEditSheet()
            vm.updateEditTitle("Updated PR title")
            vm.updateEditBody("Updated PR body")
            assertTrue(vm.uiState.value.hasUnsavedPrEdit)

            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.showEditPrDiscardDialog)
            assertTrue(vm.uiState.value.isEditSheetOpen)

            vm.keepEditingPr()
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)
            assertEquals("Updated PR title", vm.uiState.value.editTitleDraft)

            vm.dismissEditSheet()
            assertFalse(vm.uiState.value.isEditSheetOpen)
            assertFalse(vm.uiState.value.hasUnsavedPrEdit)

            // Save calls updatePullRequest, blocks dismiss while in-flight, and updates PR header on success
            vm.openEditSheet()
            vm.updateEditTitle("Final PR title")
            vm.updateEditBody("Final PR body")
            vm.savePrEdit()
            assertTrue(vm.uiState.value.isSavingEdit)
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)

            updatePrGate.complete(
                Result.success(
                    editablePr.copy(title = "Final PR title", body = "Final PR body"),
                ),
            )
            assertFalse(vm.uiState.value.isSavingEdit)
            assertFalse(vm.uiState.value.isEditSheetOpen)
            assertEquals("Final PR title", vm.uiState.value.pr?.title)
            assertEquals("Final PR body", vm.uiState.value.pr?.body)
            assertEquals("Final PR title" to "Final PR body", editableRepo.lastUpdatedPrTitleAndBody)
        } finally {
            readOnlyCollector.cancel()
            collector.cancel()
            scope.cancel()
        }
    }

    private fun sampleDiffFiles(): List<DiffFile> = listOf(
        DiffFile(
            path = "src/A.kt",
            fileName = "A.kt",
            status = "modified",
            additions = 3,
            deletions = 1,
        ),
        DiffFile(
            path = "src/B.kt",
            fileName = "B.kt",
            status = "modified",
            additions = 5,
            deletions = 2,
        ),
    )

    private class FakeAuthRepository(login: String) : AuthRepository by unimplementedAuthRepo {
        override val authState: StateFlow<AuthState> = MutableStateFlow(
            AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
        )
    }

    private class FakePrRepository(
        private val diffFiles: List<DiffFile> = emptyList(),
        private val issueDetail: IssueDetail? = null,
        private val prDetail: PullRequestDetail? = null,
        private val createThreadDeferred: CompletableDeferred<Result<PrReviewThread>>? = null,
        private val replyThreadDeferred: CompletableDeferred<Result<PrReviewThreadComment>>? = null,
        private val updateIssueDeferred: CompletableDeferred<Result<IssueDetail>>? = null,
        private val updatePullRequestDeferred: CompletableDeferred<Result<PullRequestDetail>>? = null,
        private val updateCommentDeferred: CompletableDeferred<Result<TimelineComment>>? = null,
    ) : LitHubRepository by unimplementedRepo {
        var lastUpdatedPrTitleAndBody: Pair<String?, String?>? = null
        override fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>> = flowOf(diffFiles)

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> = Result.success(
            PagedResult(items = diffFiles, page = page, hasNextPage = false),
        )

        override suspend fun getPullRequestCommits(repoFullName: String, prNumber: Int): Result<List<CommitSummary>> =
            Result.success(emptyList())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(emptyList())

        override suspend fun createPullRequestReviewThread(
            owner: String,
            repo: String,
            number: Int,
            path: String,
            startLine: Int?,
            line: Int,
            side: String,
            body: String,
            pullRequestReviewId: String?,
        ): Result<PrReviewThread> = createThreadDeferred?.await()
            ?: Result.success(PullRequestReviewThread(threadId = "t1", isResolved = false, path = path, line = line))

        override suspend fun replyToReviewThread(threadId: String, body: String): Result<PrReviewThreadComment> =
            replyThreadDeferred?.await()
                ?: Result.success(PrReviewThreadComment(id = "r1", body = body))

        override suspend fun getIssueDetail(owner: String, repo: String, number: Int): Result<IssueDetail> =
            issueDetail?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Missing issue"))

        override suspend fun getIssueTimeline(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<List<PrTimelineEvent>> = Result.success(emptyList())

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override suspend fun updateIssue(
            owner: String,
            repo: String,
            number: Int,
            title: String?,
            body: String?,
            state: String?,
            stateReason: String?,
            assignees: List<String>?,
            milestone: Int?,
        ): Result<IssueDetail> = updateIssueDeferred?.await()
            ?: Result.success(requireNotNull(issueDetail))

        override suspend fun updateIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
            body: String,
        ): Result<TimelineComment> = updateCommentDeferred?.await()
            ?: Result.success(
                TimelineComment(
                    id = commentId.toString(),
                    databaseId = commentId,
                    authorLogin = "alice",
                    body = body,
                    createdAtRelative = "just now",
                ),
            )

        override fun observePullRequest(repoFullName: String, number: Int): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(repoFullName: String, number: Int): PullRequestDetail? = prDetail

        override suspend fun updatePullRequest(
            repoFullName: String,
            prNumber: Int,
            title: String?,
            body: String?,
            state: String?,
        ): Result<PullRequestDetail> {
            lastUpdatedPrTitleAndBody = title to body
            return updatePullRequestDeferred?.await()
                ?: Result.success(
                    requireNotNull(prDetail).copy(
                        title = title ?: prDetail.title,
                        body = body ?: prDetail.body,
                    ),
                )
        }

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())
    }

    companion object {
        private val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            error("Unexpected call to LitHubRepository.${method.name}")
        } as LitHubRepository

        private val unimplementedAuthRepo: AuthRepository = Proxy.newProxyInstance(
            AuthRepository::class.java.classLoader,
            arrayOf(AuthRepository::class.java),
        ) { _, method, _ ->
            error("Unexpected call to AuthRepository.${method.name}")
        } as AuthRepository
    }
}
