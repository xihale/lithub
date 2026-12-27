package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.countMarkdownTaskCheckboxes
import com.lithub.android.core.designsystem.component.toggleMarkdownTaskCheckbox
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class TaskCheckboxToggleViewModelTest {
    @Test
    fun issueDetail_toggleIssueTaskCheckbox_updatesOptimisticallyDeduplicatesAndPersists() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initialBody = "- [ ] First task\n- [ ] Second task"
        val issue = sampleIssue(body = initialBody, viewerCanEdit = true)
        val gate = CompletableDeferred<Result<IssueDetail>>()
        val repo = FakeTaskRepository(issueDetail = issue, updateIssueDeferred = gate)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        try {
            vm.bind("octocat", "hello", 12)

            vm.toggleIssueTaskCheckbox(checkboxIndex = 0, checked = true)
            assertEquals(
                "- [x] First task\n- [ ] Second task",
                vm.uiState.value.issue
                    ?.body,
            )
            assertEquals(1, repo.updateIssueCalls.size)

            // Overlapping toggle while first save is in-flight is ignored
            vm.toggleIssueTaskCheckbox(checkboxIndex = 1, checked = true)
            assertEquals(
                "- [x] First task\n- [ ] Second task",
                vm.uiState.value.issue
                    ?.body,
            )
            assertEquals(1, repo.updateIssueCalls.size)

            gate.complete(Result.success(issue.copy(body = "- [x] First task\n- [ ] Second task")))
            assertEquals(
                "- [x] First task\n- [ ] Second task",
                vm.uiState.value.issue
                    ?.body,
            )
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetail_toggleIssueTaskCheckbox_rollsBackAndShowsSnackbarOnFailure() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initialBody = "- [ ] First task\n- [x] Second task"
        val issue = sampleIssue(body = initialBody, viewerCanEdit = true)
        val gate = CompletableDeferred<Result<IssueDetail>>()
        val repo = FakeTaskRepository(issueDetail = issue, updateIssueDeferred = gate)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        try {
            vm.bind("octocat", "hello", 12)

            vm.toggleIssueTaskCheckbox(checkboxIndex = 0, checked = true)
            assertEquals(
                "- [x] First task\n- [x] Second task",
                vm.uiState.value.issue
                    ?.body,
            )

            gate.complete(Result.failure(IOException("Network down")))
            assertEquals(
                initialBody,
                vm.uiState.value.issue
                    ?.body,
            )
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetail_toggleIssueTaskCheckbox_ignoresWhenReadOnly() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initialBody = "- [ ] Read-only task"
        val issue = sampleIssue(body = initialBody, viewerCanEdit = false)
        val repo = FakeTaskRepository(issueDetail = issue)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        try {
            vm.bind("octocat", "hello", 12)

            vm.toggleIssueTaskCheckbox(checkboxIndex = 0, checked = true)
            assertEquals(
                initialBody,
                vm.uiState.value.issue
                    ?.body,
            )
            assertEquals(0, repo.updateIssueCalls.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetail_toggleCommentTaskCheckbox_gatesPermissionsDeduplicatesAndRollsBack() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val ownComment =
            TimelineComment(
                id = "101",
                databaseId = 101L,
                authorLogin = "alice",
                body = "- [ ] Own task 1\n- [ ] Own task 2",
                createdAtRelative = "1m ago",
            )
        val otherComment =
            TimelineComment(
                id = "102",
                databaseId = 102L,
                authorLogin = "bob",
                body = "- [ ] Bob's task",
                createdAtRelative = "2m ago",
            )
        val pendingComment =
            TimelineComment(
                id = "pending-1",
                databaseId = 0L,
                authorLogin = "alice",
                body = "- [ ] Pending task",
                createdAtRelative = "now",
            )
        val issue =
            sampleIssue(
                body = "Issue body",
                viewerCanEdit = true,
                comments = listOf(ownComment, otherComment, pendingComment),
            )
        val gate = CompletableDeferred<Result<TimelineComment>>()
        val repo = FakeTaskRepository(issueDetail = issue, updateCommentDeferred = gate)
        val vm =
            IssueDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        try {
            vm.bind("octocat", "hello", 12)

            // Non-author and unsynced comments are ignored
            vm.toggleCommentTaskCheckbox(otherComment, 0, true)
            vm.toggleCommentTaskCheckbox(pendingComment, 0, true)
            assertEquals(0, repo.updateCommentCalls.size)

            // Own comment updates optimistically and deduplicates overlapping toggles
            vm.toggleCommentTaskCheckbox(ownComment, 0, true)
            assertEquals(
                "- [x] Own task 1\n- [ ] Own task 2",
                vm.uiState.value.issue
                    ?.comments
                    ?.first { it.databaseId == 101L }
                    ?.body,
            )
            vm.toggleCommentTaskCheckbox(ownComment, 1, true)
            assertEquals(1, repo.updateCommentCalls.size)

            // Failure rolls back to original comment body and sets snackbarError
            gate.complete(Result.failure(IOException("Failed")))
            assertEquals(
                ownComment.body,
                vm.uiState.value.issue
                    ?.comments
                    ?.first { it.databaseId == 101L }
                    ?.body,
            )
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun prDetail_togglePullRequestTaskCheckbox_updatesOptimisticallyDeduplicatesAndRollsBack() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initialBody = "- [ ] PR item 1\n- [ ] PR item 2"
        val pr = samplePr(body = initialBody, viewerCanClose = false, viewerCanWrite = true)
        val gate = CompletableDeferred<Result<PullRequestDetail>>()
        val repo = FakeTaskRepository(prDetail = pr, updatePrDeferred = gate)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello", 42)

            vm.togglePullRequestTaskCheckbox(checkboxIndex = 0, checked = true)
            assertEquals(
                "- [x] PR item 1\n- [ ] PR item 2",
                vm.uiState.value.pr
                    ?.body,
            )
            assertEquals(1, repo.updatePrCalls.size)

            // Overlapping toggle is ignored while in-flight
            vm.togglePullRequestTaskCheckbox(checkboxIndex = 1, checked = true)
            assertEquals(1, repo.updatePrCalls.size)

            // Failure rolls back to previous PR body
            gate.complete(Result.failure(IOException("Conflict")))
            assertEquals(
                initialBody,
                vm.uiState.value.pr
                    ?.body,
            )
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_togglePullRequestTaskCheckbox_gatesPermissionsAndPersistsOnSuccess() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initialBody = "- [ ] PR item"

        // Read-only PR ignores toggle
        val readOnlyPr = samplePr(body = initialBody, viewerCanClose = false, viewerCanWrite = false)
        val readOnlyRepo = FakeTaskRepository(prDetail = readOnlyPr)
        val readOnlyVm =
            PrDetailViewModel(
                repository = readOnlyRepo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val roCollector = scope.launch { readOnlyVm.uiState.collect {} }
        try {
            readOnlyVm.bind("octocat/hello", 42)
            readOnlyVm.togglePullRequestTaskCheckbox(0, true)
            assertEquals(
                initialBody,
                readOnlyVm.uiState.value.pr
                    ?.body,
            )
            assertEquals(0, readOnlyRepo.updatePrCalls.size)
        } finally {
            roCollector.cancel()
        }

        // PR with viewerCanClose = true persists updated body
        val editablePr = samplePr(body = initialBody, viewerCanClose = true, viewerCanWrite = false)
        val editableRepo = FakeTaskRepository(prDetail = editablePr)
        val editableVm =
            PrDetailViewModel(
                repository = editableRepo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val edCollector = scope.launch { editableVm.uiState.collect {} }
        try {
            editableVm.bind("octocat/hello", 42)
            editableVm.togglePullRequestTaskCheckbox(0, true)
            assertEquals(
                "- [x] PR item",
                editableVm.uiState.value.pr
                    ?.body,
            )
            assertEquals(1, editableRepo.updatePrCalls.size)
            assertNull(editableVm.uiState.value.snackbarError)
        } finally {
            edCollector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_toggleCommentTaskCheckbox_updatesOptimisticallyAndGatesPermissions() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val ownComment =
            TimelineComment(
                id = "201",
                databaseId = 201L,
                authorLogin = "alice",
                body = "- [ ] PR comment task",
                createdAtRelative = "1m ago",
            )
        val otherComment =
            TimelineComment(
                id = "202",
                databaseId = 202L,
                authorLogin = "bob",
                body = "- [ ] Other comment task",
                createdAtRelative = "2m ago",
            )
        val pr =
            samplePr(
                body = "PR body",
                viewerCanClose = true,
                viewerCanWrite = true,
                comments = listOf(ownComment, otherComment),
            )
        val gate = CompletableDeferred<Result<TimelineComment>>()
        val repo = FakeTaskRepository(prDetail = pr, updateCommentDeferred = gate)
        val vm =
            PrDetailViewModel(
                repository = repo,
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello", 42)

            vm.toggleCommentTaskCheckbox(otherComment, 0, true)
            assertEquals(0, repo.updateCommentCalls.size)

            vm.toggleCommentTaskCheckbox(ownComment, 0, true)
            assertEquals(
                "- [x] PR comment task",
                vm.uiState.value.pr
                    ?.comments
                    ?.first { it.databaseId == 201L }
                    ?.body,
            )
            assertEquals(1, repo.updateCommentCalls.size)

            gate.complete(Result.success(ownComment.copy(body = "- [x] PR comment task")))
            assertEquals(
                "- [x] PR comment task",
                vm.uiState.value.pr
                    ?.comments
                    ?.first { it.databaseId == 201L }
                    ?.body,
            )
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prSuggestionSegments_preserveDocumentCheckboxOffsets() {
        val prBody =
            """
            - [ ] Before suggestion
            ```suggestion
            - [ ] Inside suggestion block
            ```
            - [ ] After suggestion
            """.trimIndent()

        val segments = parsePrMarkdownSegments(prBody)
        assertEquals(3, segments.size)

        val beforeSegment = segments[0] as PrMarkdownSegment.Markdown
        val afterSegment = segments[2] as PrMarkdownSegment.Markdown
        val beforeCount = countMarkdownTaskCheckboxes(beforeSegment.text)
        assertEquals(1, beforeCount)
        assertEquals(1, countMarkdownTaskCheckboxes(afterSegment.text))

        // Local index 0 in afterSegment maps to document index 1 (skipping suggestion fence)
        val updated = toggleMarkdownTaskCheckbox(prBody, beforeCount + 0, checked = true)
        assertEquals(
            """
            - [ ] Before suggestion
            ```suggestion
            - [ ] Inside suggestion block
            ```
            - [x] After suggestion
            """.trimIndent(),
            updated,
        )
    }

    private fun sampleIssue(
        body: String,
        viewerCanEdit: Boolean,
        comments: List<TimelineComment> = emptyList(),
    ): IssueDetail =
        IssueDetail(
            owner = "octocat",
            repo = "hello",
            number = 12,
            title = "Checklist issue",
            body = body,
            state = "OPEN",
            author = "alice",
            createdAt = "5m ago",
            viewerCanEdit = viewerCanEdit,
            comments = comments,
        )

    private fun samplePr(
        body: String,
        viewerCanClose: Boolean,
        viewerCanWrite: Boolean,
        comments: List<TimelineComment> = emptyList(),
    ): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "octocat/hello",
            number = 42,
            title = "Checklist PR",
            body = body,
            authorLogin = "alice",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 5,
            deletions = 1,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            viewerCanClose = viewerCanClose,
            viewerCanWrite = viewerCanWrite,
            comments = comments,
        )

    private class FakeAuthRepository(
        login: String,
    ) : AuthRepository by unimplementedAuthRepo {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private class FakeTaskRepository(
        private val issueDetail: IssueDetail? = null,
        private val prDetail: PullRequestDetail? = null,
        private val updateIssueDeferred: CompletableDeferred<Result<IssueDetail>>? = null,
        private val updatePrDeferred: CompletableDeferred<Result<PullRequestDetail>>? = null,
        private val updateCommentDeferred: CompletableDeferred<Result<TimelineComment>>? = null,
    ) : LitHubRepository by unimplementedRepo {
        val updateIssueCalls = mutableListOf<String?>()
        val updatePrCalls = mutableListOf<String?>()
        val updateCommentCalls = mutableListOf<Pair<Long, String>>()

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

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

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
        ): Result<IssueDetail> {
            updateIssueCalls += body
            return updateIssueDeferred?.await()
                ?: Result.success(requireNotNull(issueDetail).copy(body = body ?: issueDetail.body))
        }

        override suspend fun updatePullRequest(
            repoFullName: String,
            prNumber: Int,
            title: String?,
            body: String?,
            state: String?,
        ): Result<PullRequestDetail> {
            updatePrCalls += body
            return updatePrDeferred?.await()
                ?: Result.success(requireNotNull(prDetail).copy(body = body ?: prDetail.body))
        }

        override suspend fun updateIssueComment(
            owner: String,
            repo: String,
            commentId: Long,
            body: String,
        ): Result<TimelineComment> {
            updateCommentCalls += (commentId to body)
            return updateCommentDeferred?.await()
                ?: Result.success(
                    TimelineComment(
                        id = commentId.toString(),
                        databaseId = commentId,
                        authorLogin = "alice",
                        body = body,
                        createdAtRelative = "just now",
                    ),
                )
        }

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prDetail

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
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository

        private val unimplementedAuthRepo: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to AuthRepository.${method.name}")
            } as AuthRepository
    }
}
