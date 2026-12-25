package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrReviewThread
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PullRequestReviewThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DiffReviewViewModelTest {

    private fun sampleFiles(): List<DiffFile> = listOf(
        DiffFile(
            path = "src/Main.kt",
            fileName = "Main.kt",
            status = "modified",
            additions = 5,
            deletions = 2,
        ),
        DiffFile(
            path = "src/Helper.kt",
            fileName = "Helper.kt",
            status = "modified",
            additions = 3,
            deletions = 1,
        ),
    )

    private fun sampleThreads(): List<PullRequestReviewThread> = listOf(
        PullRequestReviewThread(
            threadId = "thread-1",
            isResolved = false,
            path = "src/Main.kt",
            line = 10,
            comments = listOf(
                PrReviewThreadComment(
                    id = "c-1",
                    databaseId = 101L,
                    authorLogin = "alice",
                    authorAvatarUrl = "",
                    body = "Looks good, one small nit.",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            ),
        ),
    )

    private fun createHarness(
        files: List<DiffFile> = sampleFiles(),
        threads: List<PullRequestReviewThread> = sampleThreads(),
    ): TestHarness {
        val repo = FakeDiffReviewRepository(files = files, threads = threads)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val uiStateEmissions = mutableListOf<DiffReviewUiState>()
        val composerEmissions = mutableListOf<String>()
        val replyEmissions = mutableListOf<String>()
        val summaryEmissions = mutableListOf<String>()

        val jobs = listOf(
            scope.launch { vm.uiState.collect { uiStateEmissions += it } },
            scope.launch { vm.composerDraft.collect { composerEmissions += it } },
            scope.launch { vm.replyDraft.collect { replyEmissions += it } },
            scope.launch { vm.reviewSummaryDraft.collect { summaryEmissions += it } },
        )
        vm.bind("octocat/hello-world", 42)
        return TestHarness(
            repo = repo,
            viewModel = vm,
            scope = scope,
            jobs = jobs,
            uiStateEmissions = uiStateEmissions,
            composerEmissions = composerEmissions,
            replyEmissions = replyEmissions,
            summaryEmissions = summaryEmissions,
        )
    }

    @Test
    fun draftUpdates_doNotEmitOnUiState_andIsolateCollectors() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            vm.onDiffLineClicked(lineNumber = 10)

            val uiCountBeforeTyping = harness.uiStateEmissions.size
            val replyCountBeforeComposer = harness.replyEmissions.size
            val summaryCountBeforeComposer = harness.summaryEmissions.size

            vm.updateComposerDraft("First line")
            vm.updateComposerDraft("First line updated")
            vm.insertSuggestion(listOf("val x = 1", "val y = 2"))

            assertEquals(uiCountBeforeTyping, harness.uiStateEmissions.size)
            assertEquals(replyCountBeforeComposer, harness.replyEmissions.size)
            assertEquals(summaryCountBeforeComposer, harness.summaryEmissions.size)
            assertEquals(
                "First line updated\n```suggestion\nval x = 1\nval y = 2\n```",
                vm.composerDraft.value,
            )

            vm.openThreadReply("thread-1")
            val uiCountBeforeReplyTyping = harness.uiStateEmissions.size
            val composerCountBeforeReply = harness.composerEmissions.size
            val summaryCountBeforeReply = harness.summaryEmissions.size

            vm.updateReplyDraft("Thanks!")
            vm.updateReplyDraft("Thanks, updated!")

            assertEquals(uiCountBeforeReplyTyping, harness.uiStateEmissions.size)
            assertEquals(composerCountBeforeReply, harness.composerEmissions.size)
            assertEquals(summaryCountBeforeReply, harness.summaryEmissions.size)
            assertEquals("Thanks, updated!", vm.replyDraft.value)

            vm.openReviewSheet()
            val uiCountBeforeSummaryTyping = harness.uiStateEmissions.size
            val composerCountBeforeSummary = harness.composerEmissions.size
            val replyCountBeforeSummary = harness.replyEmissions.size

            vm.updateReviewSummaryDraft("LGTM")
            vm.updateReviewSummaryDraft("LGTM with minor comments")

            assertEquals(uiCountBeforeSummaryTyping, harness.uiStateEmissions.size)
            assertEquals(composerCountBeforeSummary, harness.composerEmissions.size)
            assertEquals(replyCountBeforeSummary, harness.replyEmissions.size)
            assertEquals("LGTM with minor comments", vm.reviewSummaryDraft.value)
        } finally {
            harness.close()
        }
    }

    @Test
    fun drafts_resetOnDismiss_selectFile_bind_andSubmit() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Dismissing inline composer with a dirty draft prompts confirmation and clears composerDraft on discard
            vm.onDiffLineClicked(lineNumber = 10)
            assertEquals("", vm.composerDraft.value)
            vm.updateComposerDraft("will fix")
            vm.dismissLineComposer()
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction()
            assertEquals("", vm.composerDraft.value)
            assertNull(vm.uiState.value.activeComposerLine)

            // Submitting inline comment trims body and clears composerDraft
            vm.onDiffLineClicked(lineNumber = 12)
            vm.updateComposerDraft("  Please rename this variable  ")
            vm.submitInlineComment()
            assertEquals("Please rename this variable", harness.repo.lastInlineCommentBody)
            assertEquals("", vm.composerDraft.value)
            assertNull(vm.uiState.value.activeComposerLine)

            // Dismissing thread reply with a dirty draft prompts confirmation and clears replyDraft on discard
            vm.openThreadReply("thread-1")
            vm.updateReplyDraft("Draft reply")
            vm.dismissThreadReply()
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction()
            assertEquals("", vm.replyDraft.value)
            assertNull(vm.uiState.value.activeReplyThreadId)

            // Submitting thread reply trims body and clears replyDraft
            vm.openThreadReply("thread-1")
            vm.updateReplyDraft("  Done in latest commit  ")
            vm.submitThreadReply("thread-1")
            assertEquals("Done in latest commit", harness.repo.lastReplyBody)
            assertEquals("", vm.replyDraft.value)
            assertNull(vm.uiState.value.activeReplyThreadId)

            // Submitting review trims summary and clears reviewSummaryDraft
            vm.openReviewSheet()
            vm.updateReviewSummaryDraft("  Ship it!  ")
            vm.submitReview()
            assertEquals("Ship it!", harness.repo.lastReviewBody)
            assertEquals("", vm.reviewSummaryDraft.value)

            // selectFile clears composerDraft and replyDraft (after discard confirmation) while preserving reviewSummaryDraft
            vm.onDiffLineClicked(lineNumber = 10)
            vm.updateComposerDraft("unsent inline")
            vm.openThreadReply("thread-1")
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction()
            vm.updateReplyDraft("unsent reply")
            vm.updateReviewSummaryDraft("overall summary")
            vm.selectFile(1)
            assertTrue(vm.uiState.value.showDiscardDialog)
            vm.confirmDiscardAction()
            assertEquals("", vm.composerDraft.value)
            assertEquals("", vm.replyDraft.value)
            assertEquals("overall summary", vm.reviewSummaryDraft.value)

            // bind to a new PR clears all three drafts
            vm.updateComposerDraft("c")
            vm.updateReplyDraft("r")
            vm.bind("octocat/hello-world", 99)
            assertEquals("", vm.composerDraft.value)
            assertEquals("", vm.replyDraft.value)
            assertEquals("", vm.reviewSummaryDraft.value)
        } finally {
            harness.close()
        }
    }

    @Test
    fun pagedFilesFailure_andEmptyFallback_setsErrorLoadState_andRetryRecovers() {
        val repo = FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
            pagedResult = Result.failure(SocketTimeoutException("timeout"))
            fallbackFiles = emptyList()
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 412)

            val failed = vm.uiState.value
            assertFalse(failed.isLoading)
            assertEquals("Request timed out. Try again.", failed.errorMessage)
            assertEquals(LoadState.Error("Request timed out. Try again.", GitHubError.Timeout), failed.loadState)
            assertTrue(failed.files.isEmpty())

            val loadedFile = sampleFiles().first()
            repo.pagedResult = Result.success(PagedResult(items = listOf(loadedFile), page = 1, hasNextPage = false))
            vm.retry()

            val recovered = vm.uiState.value
            assertNull(recovered.errorMessage)
            assertTrue(recovered.loadState is LoadState.Content)
            assertEquals(listOf(loadedFile), recovered.files)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun pagedFilesFailure_withCachedFallbackFiles_setsStaleContentAndPreservesFiles() {
        val cachedFile = DiffFile(
            path = "core/model/LoadState.kt",
            fileName = "LoadState.kt",
            status = "modified",
            additions = 1,
            deletions = 0,
            hunks = emptyList(),
        )
        val repo = FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
            pagedResult = Result.failure(UnknownHostException("api.github.com"))
            fallbackFiles = listOf(cachedFile)
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 408)

            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertEquals("No internet connection.", state.errorMessage)
            assertTrue(state.loadState is LoadState.StaleContent)
            val stale = state.loadState as LoadState.StaleContent
            assertEquals(listOf(cachedFile), stale.data)
            assertEquals("No internet connection.", stale.errorMessage)
            assertEquals(listOf(cachedFile), state.files)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun pagedFilesSuccess_withEmptyList_setsEmptyLoadState() {
        val repo = FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
            pagedResult = Result.success(PagedResult(items = emptyList(), page = 1, hasNextPage = false))
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 100)

            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertNull(state.errorMessage)
            assertEquals(LoadState.Empty, state.loadState)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun syncDefaultWrapLines_updatesDefaultUntilUserExplicitlyToggles() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Default starts false
            assertFalse(vm.uiState.value.wrapLines)

            // Syncing preference before manual toggle updates wrapLines
            vm.syncDefaultWrapLines(true)
            assertTrue(vm.uiState.value.wrapLines)

            // Live preference change still updates when not overridden
            vm.syncDefaultWrapLines(false)
            assertFalse(vm.uiState.value.wrapLines)

            vm.syncDefaultWrapLines(true)
            assertTrue(vm.uiState.value.wrapLines)

            // User explicitly toggles wrap off for this session
            vm.toggleWrapLines()
            assertFalse(vm.uiState.value.wrapLines)

            // Subsequent preference emissions must NOT overwrite the user's explicit toggle
            vm.syncDefaultWrapLines(false)
            assertFalse(vm.uiState.value.wrapLines)
            vm.syncDefaultWrapLines(true)
            assertFalse(vm.uiState.value.wrapLines)

            // Binding a different PR resets the per-PR manual override back to the saved default
            vm.bind("octocat/hello-world", 99)
            assertTrue(vm.uiState.value.wrapLines)
        } finally {
            harness.close()
        }
    }

    private class TestHarness(
        val repo: FakeDiffReviewRepository,
        val viewModel: DiffReviewViewModel,
        val scope: CoroutineScope,
        val jobs: List<Job>,
        val uiStateEmissions: MutableList<DiffReviewUiState>,
        val composerEmissions: MutableList<String>,
        val replyEmissions: MutableList<String>,
        val summaryEmissions: MutableList<String>,
    ) {
        fun close() {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    private class FakeDiffReviewRepository(
        private val files: List<DiffFile>,
        private val threads: List<PullRequestReviewThread>,
    ) : LitHubRepository by unimplementedRepo {
        private val filesFlow = MutableStateFlow(files)

        var lastInlineCommentBody: String? = null
        var lastReplyBody: String? = null
        var lastReviewBody: String? = null
        var pagedResult: Result<PagedResult<DiffFile>> = Result.success(
            PagedResult(items = files, page = 1, hasNextPage = false),
        )
        var fallbackFiles: List<DiffFile> = emptyList()

        override fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>> = filesFlow

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> = pagedResult

        override suspend fun getDiffFiles(repoFullName: String, number: Int): List<DiffFile> = fallbackFiles

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(emptyList())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(threads)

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
            lastInlineCommentBody = body
            return Result.success(
                PullRequestReviewThread(
                    threadId = "created-thread",
                    isResolved = false,
                    path = path,
                    line = line,
                    startLine = startLine,
                    diffSide = side,
                    comments = listOf(
                        PrReviewThreadComment(
                            id = "c-new",
                            databaseId = 202L,
                            authorLogin = "me",
                            authorAvatarUrl = "",
                            body = body,
                            createdAt = "2026-01-01T00:00:00Z",
                        ),
                    ),
                ),
            )
        }

        override suspend fun replyToReviewThread(
            threadId: String,
            body: String,
        ): Result<PrReviewThreadComment> {
            lastReplyBody = body
            return Result.success(
                PrReviewThreadComment(
                    id = "c-reply",
                    databaseId = 303L,
                    authorLogin = "me",
                    authorAvatarUrl = "",
                    body = body,
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )
        }

        override suspend fun startPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
            commitOid: String?,
        ): Result<com.lithub.android.core.model.PendingPullRequestReview> = Result.success(
            com.lithub.android.core.model.PendingPullRequestReview(
                reviewId = "pending-review-1",
                commentCount = 0,
            ),
        )

        override suspend fun submitPendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
            event: String,
            body: String,
        ): Result<Unit> {
            lastReviewBody = body
            return Result.success(Unit)
        }

        override suspend fun submitPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            event: String,
            body: String,
        ): Result<Unit> {
            lastReviewBody = body
            return Result.success(Unit)
        }
    }

    companion object {
        private val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            error("Unexpected call to LitHubRepository.${method.name}")
        } as LitHubRepository
    }
}
