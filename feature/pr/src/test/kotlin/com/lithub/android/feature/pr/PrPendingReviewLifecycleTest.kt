package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThread
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PrPendingReviewLifecycleTest {
    private class FakePrRepository(
        private val files: List<DiffFile> = listOf(defaultSampleDiffFile()),
        private val prDetail: PullRequestDetail = defaultSamplePrDetail(),
        initialPending: PendingPullRequestReview? = null,
        initialThreads: List<PullRequestReviewThread> = emptyList(),
        initialReviews: List<PrReviewSummary> = emptyList(),
    ) : LitHubRepository by unimplementedRepo {
        val pendingFlow = MutableStateFlow(initialPending)
        var serverPending: PendingPullRequestReview? = initialPending
        var serverThreads: MutableList<PullRequestReviewThread> = initialThreads.toMutableList()
        var serverReviews: List<PrReviewSummary> = initialReviews

        var startPendingCalls = 0
        val createdThreads = mutableListOf<Pair<String?, String>>() // pullRequestReviewId to body
        val submittedPendingReviews = mutableListOf<Triple<String, String, String>>() // reviewId, event, body
        val submittedStandaloneReviews = mutableListOf<Pair<String, String>>() // event, body
        val deletedPendingReviews = mutableListOf<String>()

        var submitPendingGate: CompletableDeferred<Result<Unit>>? = null
        var deletePendingGate: CompletableDeferred<Result<Unit>>? = null
        var submitPendingError: Throwable? = null
        var deletePendingError: Throwable? = null
        var pendingByPr: MutableMap<Int, PendingPullRequestReview?>? = null

        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = MutableStateFlow(files)

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> =
            Result.success(
                PagedResult(items = files, page = 1, hasNextPage = false),
            )

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ) = Result.success(emptyList<com.lithub.android.core.model.CommitSummary>())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(serverThreads.toList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = pendingFlow.asStateFlow()

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> {
            val resolved = pendingByPr?.let { it[number] } ?: serverPending
            pendingFlow.value = resolved
            return Result.success(resolved)
        }

        override suspend fun startPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
            commitOid: String?,
        ): Result<PendingPullRequestReview> {
            startPendingCalls++
            val existing = serverPending
            if (existing != null) return Result.success(existing)
            val created =
                PendingPullRequestReview(
                    reviewId = "PRR_started_$startPendingCalls",
                    databaseId = 100L + startPendingCalls,
                    body = "",
                    commentCount = 0,
                    authorLogin = "reviewer1",
                )
            serverPending = created
            pendingFlow.value = created
            return Result.success(created)
        }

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
        ): Result<PrReviewThread> {
            createdThreads += pullRequestReviewId to body
            val isPending = !pullRequestReviewId.isNullOrBlank()
            val idNum = createdThreads.size
            val thread =
                PullRequestReviewThread(
                    threadId = "PRRT_$idNum",
                    isResolved = false,
                    commentDatabaseIds = listOf(1000L + idNum),
                    path = path,
                    line = line,
                    startLine = startLine,
                    diffSide = side,
                    isOutdated = false,
                    isPending = isPending,
                    comments =
                        listOf(
                            PrReviewThreadComment(
                                id = "PRRC_$idNum",
                                databaseId = 1000L + idNum,
                                authorLogin = "reviewer1",
                                body = body,
                                createdAt = "Just now",
                                isPending = isPending,
                            ),
                        ),
                )
            serverThreads += thread
            if (isPending && serverPending != null) {
                serverPending = serverPending!!.copy(commentCount = serverPending!!.commentCount + 1)
                pendingFlow.value = serverPending
            }
            return Result.success(thread)
        }

        override suspend fun submitPendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
            event: String,
            body: String,
        ): Result<Unit> {
            submittedPendingReviews += Triple(pullRequestReviewId, event, body)
            submitPendingGate?.let { return it.await() }
            submitPendingError?.let { return Result.failure(it) }
            serverPending = null
            pendingFlow.value = null
            serverThreads =
                serverThreads
                    .map { thread ->
                        thread.copy(
                            isPending = false,
                            comments = thread.comments.map { it.copy(isPending = false) },
                        )
                    }.toMutableList()
            return Result.success(Unit)
        }

        override suspend fun submitPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            event: String,
            body: String,
        ): Result<Unit> {
            submittedStandaloneReviews += event to body
            return Result.success(Unit)
        }

        override suspend fun deletePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
        ): Result<Unit> {
            deletedPendingReviews += pullRequestReviewId
            deletePendingGate?.let { return it.await() }
            deletePendingError?.let { return Result.failure(it) }
            serverPending = null
            pendingFlow.value = null
            serverThreads.removeAll { it.isPending }
            return Result.success(Unit)
        }

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = MutableStateFlow(prDetail.copy(repoFullName = repoFullName, number = number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = prDetail.copy(repoFullName = repoFullName, number = number)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<com.lithub.android.core.model.PrTimelineEvent>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(serverReviews)

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = MutableStateFlow(emptyList())

        companion object {
            private val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected call: ${method.name}")
                } as LitHubRepository
        }
    }

    private class FakeAuthRepository(
        login: String = "reviewer1",
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(
                    user =
                        GitHubUser(
                            login = login,
                            name = login,
                            avatarUrl = "",
                            bio = "",
                            publicRepos = 0,
                            followers = 0,
                        ),
                ),
            )
        override val configuredClientId: Flow<String> = MutableStateFlow("")

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

        override fun cancelDeviceFlow() = Unit

        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ) = Result.failure<com.lithub.android.core.model.AuthSession>(UnsupportedOperationException())

        override suspend fun signInWithPersonalAccessToken(token: String) =
            Result.failure<com.lithub.android.core.model.AuthSession>(UnsupportedOperationException())

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun signOut() = Unit
    }

    private fun sampleDiffFile(): DiffFile = defaultSampleDiffFile()

    private fun samplePrDetail(): PullRequestDetail = defaultSamplePrDetail()

    @Test
    fun canSubmitPrReview_enforcesNonEmptySummaryOnlyWhenZeroPendingCommentsForCommentOrRequestChanges() {
        assertTrue(canSubmitPrReview(DiffReviewSubmitOption.APPROVE, "", 0))
        assertFalse(canSubmitPrReview(DiffReviewSubmitOption.COMMENT, "   ", 0))
        assertFalse(canSubmitPrReview(DiffReviewSubmitOption.REQUEST_CHANGES, "", 0))
        assertTrue(canSubmitPrReview(DiffReviewSubmitOption.COMMENT, "Looks good", 0))
        assertTrue(canSubmitPrReview(DiffReviewSubmitOption.REQUEST_CHANGES, "Please fix", 0))
        assertTrue(canSubmitPrReview(DiffReviewSubmitOption.COMMENT, "", 1))
        assertTrue(canSubmitPrReview(DiffReviewSubmitOption.REQUEST_CHANGES, "", 2))
    }

    @Test
    fun diffReview_batchingTwoInlineComments_createsOnePendingReviewAndAttachesBoth() {
        val repo = FakePrRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)

            vm.onDiffLineClicked(2, "RIGHT")
            vm.updateComposerDraft("First comment")
            vm.submitInlineComment(addToReview = true)

            vm.onDiffLineClicked(3, "RIGHT")
            vm.updateComposerDraft("Second comment")
            vm.submitInlineComment(addToReview = true)

            assertEquals(1, repo.startPendingCalls)
            assertEquals(2, repo.createdThreads.size)
            assertEquals("PRR_started_1", repo.createdThreads[0].first)
            assertEquals("PRR_started_1", repo.createdThreads[1].first)
            assertTrue(vm.uiState.value.hasPendingReview)
            assertEquals(2, vm.uiState.value.pendingCommentCount)
            val currentThreads =
                vm.uiState.value.let { state ->
                    state.currentFile
                        ?.path
                        ?.let(state.threadsByFile::get)
                        .orEmpty()
                }
            assertTrue(currentThreads.all { it.isPending })
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_standaloneInlineComment_postsWithoutStartingPendingReview() {
        val repo = FakePrRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)

            vm.onDiffLineClicked(2, "RIGHT")
            vm.updateComposerDraft("Quick standalone note")
            vm.submitInlineComment(addToReview = false)

            assertEquals(0, repo.startPendingCalls)
            assertEquals(1, repo.createdThreads.size)
            assertNull(repo.createdThreads[0].first)
            assertFalse(vm.uiState.value.hasPendingReview)
            assertEquals(0, vm.uiState.value.pendingCommentCount)
            val currentThreads =
                vm.uiState.value.let { state ->
                    state.currentFile
                        ?.path
                        ?.let(state.threadsByFile::get)
                        .orEmpty()
                }
            assertFalse(currentThreads.single().isPending)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_submitPendingReview_preventsDuplicateInFlightCallsAndClearsPendingState() {
        val gate = CompletableDeferred<Result<Unit>>()
        val pending = PendingPullRequestReview(reviewId = "PRR_web", commentCount = 2, authorLogin = "reviewer1")
        val repo =
            FakePrRepository(initialPending = pending).apply {
                submitPendingGate = gate
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)
            assertTrue(vm.uiState.value.hasPendingReview)
            assertEquals(2, vm.uiState.value.pendingCommentCount)

            vm.openReviewSheet()
            vm.setReviewOption(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("Please address inline notes")

            // Dismissing the sheet must preserve the review summary draft
            vm.dismissReviewSheet()
            assertEquals("Please address inline notes", vm.reviewSummaryDraft.value)

            vm.openReviewSheet()
            vm.submitReview()
            // Rapid duplicate taps while request is in flight must not trigger a second call
            vm.submitReview()
            vm.submitReview()

            assertTrue(vm.uiState.value.isSubmittingReview)
            assertEquals(1, repo.submittedPendingReviews.size)

            gate.complete(Result.success(Unit))

            assertFalse(vm.uiState.value.isSubmittingReview)
            assertFalse(vm.uiState.value.isReviewSheetOpen)
            assertFalse(vm.uiState.value.hasPendingReview)
            assertEquals("", vm.reviewSummaryDraft.value)
            assertEquals(
                Triple("PRR_web", "REQUEST_CHANGES", "Please address inline notes"),
                repo.submittedPendingReviews.single(),
            )
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_externalDiscardOnWeb_refreshesStateAndPreservesSummaryDraft() {
        val pending = PendingPullRequestReview(reviewId = "PRR_stale", commentCount = 1, authorLogin = "reviewer1")
        val repo = FakePrRepository(initialPending = pending)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)
            vm.openReviewSheet()
            vm.setReviewOption(DiffReviewSubmitOption.COMMENT)
            vm.updateReviewSummaryDraft("Important summary that must not be lost")

            // Simulate pending review discarded on GitHub Web before mobile submits
            repo.serverPending = null
            repo.submitPendingError =
                IllegalStateException(
                    "Could not resolve to a node with the global id of " +
                        "'PRR_stale'.",
                )

            vm.submitReview()

            assertFalse(vm.uiState.value.isSubmittingReview)
            assertFalse(vm.uiState.value.hasPendingReview)
            assertEquals("Important summary that must not be lost", vm.reviewSummaryDraft.value)
            assertTrue(
                vm.uiState.value.snackbarMessage.orEmpty().contains(
                    "already submitted or discarded",
                    ignoreCase = true,
                ),
            )
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_discardPendingReview_deletesReviewRemovesPendingThreadsAndResetsCounter() {
        val pendingThread =
            PullRequestReviewThread(
                threadId = "PRRT_pending",
                isResolved = false,
                path = "src/App.kt",
                line = 2,
                isPending = true,
                comments = listOf(PrReviewThreadComment(id = "c1", body = "Pending note", isPending = true)),
            )
        val submittedThread =
            PullRequestReviewThread(
                threadId = "PRRT_submitted",
                isResolved = false,
                path = "src/App.kt",
                line = 3,
                isPending = false,
                comments = listOf(PrReviewThreadComment(id = "c2", body = "Submitted note", isPending = false)),
            )
        val repo =
            FakePrRepository(
                initialPending = PendingPullRequestReview(reviewId = "PRR_discard", commentCount = 1),
                initialThreads = listOf(pendingThread, submittedThread),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)
            assertEquals(1, vm.uiState.value.pendingCommentCount)
            val initialThreads =
                vm.uiState.value.let { state ->
                    state.currentFile
                        ?.path
                        ?.let(state.threadsByFile::get)
                        .orEmpty()
                }
            assertEquals(2, initialThreads.size)

            vm.discardPendingReview()

            assertEquals(listOf("PRR_discard"), repo.deletedPendingReviews)
            assertFalse(vm.uiState.value.hasPendingReview)
            assertEquals(0, vm.uiState.value.pendingCommentCount)
            val remainingThreads =
                vm.uiState.value.let { state ->
                    state.currentFile
                        ?.path
                        ?.let(state.threadsByFile::get)
                        .orEmpty()
                }
            assertEquals(1, remainingThreads.size)
            assertEquals("PRRT_submitted", remainingThreads.single().threadId)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_openReviewSheetNeverSubmitsPlaceholderText_andExcludesPendingFromReviewerSummaries() {
        val pendingReview =
            PendingPullRequestReview(reviewId = "PRR_detail", commentCount = 3, authorLogin = "reviewer1")
        val reviews =
            listOf(
                PrReviewSummary(id = 1L, reviewerLogin = "reviewer1", state = "PENDING", body = ""),
                PrReviewSummary(id = 2L, reviewerLogin = "alice", state = "APPROVED", body = "LGTM"),
            )
        val repo = FakePrRepository(initialPending = pendingReview, initialReviews = reviews)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel(repo, FakeAuthRepository(), scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)

            // Pending review is surfaced separately while excluded from submitted reviewer summaries
            assertNotNull(vm.uiState.value.pendingReview)
            assertEquals(3, vm.uiState.value.pendingCommentCount)
            assertEquals(
                listOf("alice"),
                vm.uiState.value.reviewerSummaries
                    .map { it.reviewerLogin },
            )

            // Tapping Approve or Request Changes opens the unified sheet without firing API calls
            vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(DiffReviewSubmitOption.APPROVE, vm.uiState.value.selectedReviewOption)
            assertTrue(repo.submittedStandaloneReviews.isEmpty())
            assertTrue(repo.submittedPendingReviews.isEmpty())

            vm.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            assertEquals(DiffReviewSubmitOption.COMMENT, vm.uiState.value.selectedReviewOption)

            vm.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            assertEquals(DiffReviewSubmitOption.REQUEST_CHANGES, vm.uiState.value.selectedReviewOption)
            assertTrue(repo.submittedStandaloneReviews.isEmpty())
            assertTrue(repo.submittedPendingReviews.isEmpty())

            // Submitting submits the active pending review with exact user summary (no hardcoded placeholder)
            vm.updateReviewSummaryDraft("")
            vm.submitReview()
            assertEquals(
                Triple("PRR_detail", "REQUEST_CHANGES", ""),
                repo.submittedPendingReviews.single(),
            )
            assertFalse(vm.uiState.value.hasPendingReview)
            assertEquals(PrReviewAction.REQUEST_CHANGES, vm.uiState.value.reviewDecision)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_withoutPendingReview_requiresNonEmptySummaryForCommentAndRequestChanges() {
        val repo = FakePrRepository(initialPending = null)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel(repo, FakeAuthRepository(), scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)

            vm.openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
            vm.updateReviewSummaryDraft("   ")
            vm.submitReview()
            assertTrue(repo.submittedStandaloneReviews.isEmpty())

            vm.setReviewOption(DiffReviewSubmitOption.COMMENT)
            vm.submitReview()
            assertTrue(repo.submittedStandaloneReviews.isEmpty())

            vm.setReviewOption(DiffReviewSubmitOption.APPROVE)
            vm.submitReview()
            assertEquals(listOf("APPROVE" to ""), repo.submittedStandaloneReviews)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun diffReview_discardPendingReview_ignoresLateSuccessAndFailureAfterPullRequestSwitch() {
        val pendingPr42 = PendingPullRequestReview(reviewId = "PRR_42", commentCount = 1)
        val pendingPr43 = PendingPullRequestReview(reviewId = "PRR_43", commentCount = 2)
        val repo =
            FakePrRepository(initialPending = pendingPr42).apply {
                pendingByPr = mutableMapOf(42 to pendingPr42, 43 to pendingPr43)
            }
        val firstGate = CompletableDeferred<Result<Unit>>()
        repo.deletePendingGate = firstGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)
            vm.openReviewSheet()
            vm.discardPendingReview()
            assertTrue(vm.uiState.value.isDiscardingReview)

            // Switch to PR 43 before PR 42 discard finishes
            vm.bind("octocat/hello-world", 43)
            vm.openReviewSheet()
            assertEquals(
                "PRR_43",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )

            // Late success for PR 42 must not close PR 43 sheet, clear its pending review, or emit snackbar
            firstGate.complete(Result.success(Unit))
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(
                "PRR_43",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
            assertNull(vm.uiState.value.snackbarMessage)
            assertNull(vm.uiState.value.snackbarError)

            // Now test late failure after switching from PR 43 to PR 44
            val pendingPr44 = PendingPullRequestReview(reviewId = "PRR_44", commentCount = 1)
            repo.pendingByPr?.set(44, pendingPr44)
            val secondGate = CompletableDeferred<Result<Unit>>()
            repo.deletePendingGate = secondGate

            vm.discardPendingReview()
            assertTrue(vm.uiState.value.isDiscardingReview)
            vm.bind("octocat/hello-world", 44)
            vm.openReviewSheet()

            secondGate.complete(Result.failure(java.io.IOException("Late failure")))
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(
                "PRR_44",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
            assertNull(vm.uiState.value.snackbarMessage)
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun prDetail_discardPendingReview_ignoresLateSuccessAndFailureAfterPullRequestSwitch() {
        val pendingPr42 = PendingPullRequestReview(reviewId = "PRR_42", commentCount = 1)
        val pendingPr43 = PendingPullRequestReview(reviewId = "PRR_43", commentCount = 2)
        val repo =
            FakePrRepository(initialPending = pendingPr42).apply {
                pendingByPr = mutableMapOf(42 to pendingPr42, 43 to pendingPr43)
            }
        val firstGate = CompletableDeferred<Result<Unit>>()
        repo.deletePendingGate = firstGate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel(repo, FakeAuthRepository(), scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42)
            vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            vm.discardPendingReview()
            assertTrue(vm.uiState.value.isDiscardingReview)

            // Switch to PR 43 before PR 42 discard finishes
            vm.bind("octocat/hello-world", 43)
            vm.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            assertEquals(
                "PRR_43",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )

            firstGate.complete(Result.success(Unit))
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(
                "PRR_43",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
            assertNull(vm.uiState.value.snackbar)
            assertNull(vm.uiState.value.snackbarError)

            // Test late failure after switching from PR 43 to PR 44
            val pendingPr44 = PendingPullRequestReview(reviewId = "PRR_44", commentCount = 1)
            repo.pendingByPr?.set(44, pendingPr44)
            val secondGate = CompletableDeferred<Result<Unit>>()
            repo.deletePendingGate = secondGate

            vm.discardPendingReview()
            assertTrue(vm.uiState.value.isDiscardingReview)
            vm.bind("octocat/hello-world", 44)
            vm.openReviewSheet(DiffReviewSubmitOption.APPROVE)

            secondGate.complete(Result.failure(java.io.IOException("Late failure")))
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertEquals(
                "PRR_44",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
            assertNull(vm.uiState.value.snackbar)
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun bothViewModels_submitReview_ignoresLateResponseAfterPullRequestSwitch_andBlocksOverlappingDiscard() {
        val pendingPr42 = PendingPullRequestReview(reviewId = "PRR_42", commentCount = 1)
        val pendingPr43 = PendingPullRequestReview(reviewId = "PRR_43", commentCount = 2)
        val diffRepo =
            FakePrRepository(initialPending = pendingPr42).apply {
                pendingByPr = mutableMapOf(42 to pendingPr42, 43 to pendingPr43)
            }
        val detailRepo =
            FakePrRepository(initialPending = pendingPr42).apply {
                pendingByPr = mutableMapOf(42 to pendingPr42, 43 to pendingPr43)
            }
        val diffGate = CompletableDeferred<Result<Unit>>()
        val detailGate = CompletableDeferred<Result<Unit>>()
        diffRepo.submitPendingGate = diffGate
        detailRepo.submitPendingGate = detailGate

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val diffVm = DiffReviewViewModel(diffRepo, scope, Dispatchers.Unconfined)
        val detailVm = PrDetailViewModel(detailRepo, FakeAuthRepository(), scope, Dispatchers.Unconfined)
        val c1 = scope.launch { diffVm.uiState.collect {} }
        val c2 = scope.launch { detailVm.uiState.collect {} }
        try {
            diffVm.bind("octocat/hello-world", 42)
            diffVm.openReviewSheet()
            diffVm.submitReview()
            // Overlapping discard while submitting must be ignored
            diffVm.discardPendingReview()
            assertTrue(diffRepo.deletedPendingReviews.isEmpty())

            diffVm.bind("octocat/hello-world", 43)
            diffVm.openReviewSheet()
            diffVm.updateReviewSummaryDraft("Draft for PR 43")
            diffGate.complete(Result.success(Unit))
            assertTrue(diffVm.uiState.value.isReviewSheetOpen)
            assertEquals("Draft for PR 43", diffVm.reviewSummaryDraft.value)
            assertEquals(
                "PRR_43",
                diffVm.uiState.value.pendingReview
                    ?.reviewId,
            )

            detailVm.bind("octocat/hello-world", 42)
            detailVm.openReviewSheet(DiffReviewSubmitOption.APPROVE)
            detailVm.submitReview()
            // Overlapping discard while submitting must be ignored
            detailVm.discardPendingReview()
            assertTrue(detailRepo.deletedPendingReviews.isEmpty())

            detailVm.bind("octocat/hello-world", 43)
            detailVm.openReviewSheet(DiffReviewSubmitOption.COMMENT)
            detailVm.updateReviewSummaryDraft("Detail draft for PR 43")
            detailGate.complete(Result.success(Unit))
            assertTrue(detailVm.uiState.value.isReviewSheetOpen)
            assertEquals("Detail draft for PR 43", detailVm.reviewSummaryDraft.value)
            assertEquals(
                "PRR_43",
                detailVm.uiState.value.pendingReview
                    ?.reviewId,
            )
        } finally {
            c1.cancel()
            c2.cancel()
            scope.cancel()
        }
    }
}

private fun defaultSampleDiffFile(): DiffFile =
    DiffFile(
        path = "src/App.kt",
        fileName = "App.kt",
        status = "modified",
        additions = 2,
        deletions = 0,
        isViewed = false,
        hunks =
            listOf(
                DiffHunk(
                    header = "@@ -1,2 +1,4 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 1,
                                newLineNumber = 1,
                                type = DiffLineType.CONTEXT,
                                content = "fun main() {",
                            ),
                            DiffLine(
                                oldLineNumber = null,
                                newLineNumber = 2,
                                type = DiffLineType.ADD,
                                content = "    println(\"hi\")",
                            ),
                            DiffLine(
                                oldLineNumber = null,
                                newLineNumber = 3,
                                type = DiffLineType.ADD,
                                content = "    println(\"bye\")",
                            ),
                        ),
                ),
            ),
    )

private fun defaultSamplePrDetail(): PullRequestDetail =
    PullRequestDetail(
        id = "pr-42",
        repoFullName = "octocat/hello-world",
        number = 42,
        title = "Add feature",
        body = "Description",
        authorLogin = "author1",
        state = PrState.OPEN,
        sourceBranch = "feat",
        targetBranch = "main",
        createdAtRelative = "1h ago",
        additions = 10,
        deletions = 2,
        changedFilesCount = 1,
        checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        comments = emptyList(),
        viewerCanReview = true,
        viewerCanMerge = true,
        isViewerAuthor = false,
    )
