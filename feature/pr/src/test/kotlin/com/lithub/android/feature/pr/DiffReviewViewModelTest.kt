package com.lithub.android.feature.pr

import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.InlineReviewComment
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DiffReviewViewModelTest {
    private fun sampleFiles(): List<DiffFile> =
        listOf(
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

    private fun sampleThreads(): List<PullRequestReviewThread> =
        listOf(
            PullRequestReviewThread(
                threadId = "thread-1",
                isResolved = false,
                path = "src/Main.kt",
                line = 10,
                comments =
                    listOf(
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
        computeDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
        observedFilesInitiallyEmpty: Boolean = false,
    ): TestHarness {
        val repo =
            FakeDiffReviewRepository(
                files = files,
                threads = threads,
                observedFilesInitiallyEmpty = observedFilesInitiallyEmpty,
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = computeDispatcher,
            )
        val uiStateEmissions = mutableListOf<DiffReviewUiState>()
        val composerEmissions = mutableListOf<String>()
        val replyEmissions = mutableListOf<String>()
        val summaryEmissions = mutableListOf<String>()

        val jobs =
            listOf(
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
        val repo =
            FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
                pagedResult = Result.failure(SocketTimeoutException("timeout"))
                fallbackFiles = emptyList()
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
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
        val cachedFile =
            DiffFile(
                path = "core/model/LoadState.kt",
                fileName = "LoadState.kt",
                status = "modified",
                additions = 1,
                deletions = 0,
                hunks = emptyList(),
            )
        val repo =
            FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
                pagedResult = Result.failure(UnknownHostException("api.github.com"))
                fallbackFiles = listOf(cachedFile)
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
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
        val repo =
            FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
                pagedResult = Result.success(PagedResult(items = emptyList(), page = 1, hasNextPage = false))
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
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

    @Test
    fun uiOnlyGestures_doNotRecomputeMergedDomainState_andPreserveReferenceIdentity() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val initialState = vm.uiState.value
            val filesBefore = initialState.files
            val threadsBefore = initialState.threadsByFile
            val mergesBefore = vm.mergeComputationCount

            fun assertNoRemerge() {
                assertEquals(mergesBefore, vm.mergeComputationCount)
                assertSame(filesBefore, vm.uiState.value.files)
                assertSame(threadsBefore, vm.uiState.value.threadsByFile)
            }

            vm.selectFile(1)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertNoRemerge()

            vm.previousFile()
            assertEquals(0, vm.uiState.value.selectedFileIndex)
            assertNoRemerge()

            vm.nextFile()
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertNoRemerge()

            vm.setDiffMode(DiffViewMode.SPLIT)
            assertEquals(DiffViewMode.SPLIT, vm.uiState.value.diffMode)
            assertNoRemerge()

            vm.toggleWrapLines()
            assertTrue(vm.uiState.value.wrapLines)
            assertNoRemerge()

            vm.toggleRangeSelectionMode()
            assertTrue(vm.uiState.value.isSelectingRange)
            assertNoRemerge()

            vm.onDiffLineClicked(lineNumber = 10)
            assertEquals(10, vm.uiState.value.rangeAnchorLine)
            assertNoRemerge()

            vm.onDiffLineClicked(lineNumber = 14)
            assertFalse(vm.uiState.value.isSelectingRange)
            assertEquals(10, vm.uiState.value.composerStartLine)
            assertEquals(14, vm.uiState.value.activeComposerLine)
            assertNoRemerge()

            vm.dismissLineComposer()
            assertNull(vm.uiState.value.activeComposerLine)
            assertNoRemerge()

            vm.onDiffLineClicked(lineNumber = 12)
            assertEquals(12, vm.uiState.value.activeComposerLine)
            assertNoRemerge()

            vm.openFileTreeSheet()
            assertTrue(vm.uiState.value.isFileTreeSheetOpen)
            assertNoRemerge()

            vm.dismissFileTreeSheet()
            assertFalse(vm.uiState.value.isFileTreeSheetOpen)
            assertNoRemerge()

            vm.openReviewSheet()
            assertTrue(vm.uiState.value.isReviewSheetOpen)
            assertNoRemerge()

            vm.dismissReviewSheet()
            assertFalse(vm.uiState.value.isReviewSheetOpen)
            assertNoRemerge()
        } finally {
            harness.close()
        }
    }

    @Test
    fun domainMutations_recomputeMergedDomainState_andUpdateFilesAndThreads() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // 1. toggleFileViewed updates file.isViewed and triggers re-merge
            val mergesBeforeViewed = vm.mergeComputationCount
            assertFalse(
                vm.uiState.value.files
                    .first()
                    .isViewed,
            )
            vm.toggleFileViewed("src/Main.kt")
            assertTrue(
                vm.uiState.value.files
                    .first()
                    .isViewed,
            )
            assertTrue(vm.mergeComputationCount > mergesBeforeViewed)

            // 2. submitInlineComment adds pending thread and triggers re-merge
            val mergesBeforeInline = vm.mergeComputationCount
            vm.onDiffLineClicked(lineNumber = 15)
            vm.updateComposerDraft("Inline feedback")
            vm.submitInlineComment(addToReview = true)
            assertTrue(vm.mergeComputationCount > mergesBeforeInline)
            val threadsAfterInline =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
            assertTrue(threadsAfterInline.any { it.threadId == "created-thread" && it.isPending })

            // 3. submitThreadReply appends reply comment and triggers re-merge
            val mergesBeforeReply = vm.mergeComputationCount
            vm.openThreadReply("thread-1")
            vm.updateReplyDraft("Addressed")
            vm.submitThreadReply("thread-1")
            assertTrue(vm.mergeComputationCount > mergesBeforeReply)
            val repliedThread =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .first { it.threadId == "thread-1" }
            assertTrue(repliedThread.comments.any { it.body == "Addressed" })

            // 4. toggleResolveThread updates thread.isResolved and triggers re-merge
            val mergesBeforeResolve = vm.mergeComputationCount
            vm.toggleResolveThread("thread-1")
            assertTrue(vm.mergeComputationCount > mergesBeforeResolve)
            val resolvedThread =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .first { it.threadId == "thread-1" }
            assertTrue(resolvedThread.isResolved)

            // 5. submitReview settles pending threads and triggers re-merge
            val mergesBeforeSubmit = vm.mergeComputationCount
            vm.openReviewSheet()
            vm.updateReviewSummaryDraft("Looks great")
            vm.submitReview()
            assertTrue(vm.mergeComputationCount > mergesBeforeSubmit)
            val threadsAfterSubmit =
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
            assertFalse(threadsAfterSubmit.any { it.isPending })

            // 6. discardPendingReview removes pending threads and triggers re-merge
            vm.onDiffLineClicked(lineNumber = 20)
            vm.updateComposerDraft("Will discard")
            vm.submitInlineComment(addToReview = true)
            assertTrue(
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .any { it.isPending },
            )
            val mergesBeforeDiscard = vm.mergeComputationCount
            vm.discardPendingReview()
            assertTrue(vm.mergeComputationCount > mergesBeforeDiscard)
            assertFalse(
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    .orEmpty()
                    .any { it.isPending },
            )

            // 7. bind to a new PR updates key/files and triggers re-merge
            val mergesBeforeBind = vm.mergeComputationCount
            vm.bind("octocat/hello-world", 101)
            assertTrue(vm.mergeComputationCount > mergesBeforeBind)
            assertEquals(101, vm.uiState.value.prNumber)
        } finally {
            harness.close()
        }
    }

    @Test
    fun asyncComputeDispatcher_loadingNonEmptyPr_doesNotEmitTransientEmptyLoadState() {
        val computeDispatcher = StandardTestDispatcher()
        val harness =
            createHarness(
                computeDispatcher = computeDispatcher,
                observedFilesInitiallyEmpty = true,
            )
        try {
            val vm = harness.viewModel

            // Before computeDispatcher executes, localState already has isLoading=false and loadedFiles populated,
            // but uiState must stay on LoadState.Loading rather than flashing LoadState.Empty.
            assertEquals(LoadState.Loading, vm.uiState.value.loadState)
            assertFalse(harness.uiStateEmissions.any { it.loadState is LoadState.Empty })

            computeDispatcher.scheduler.advanceUntilIdle()

            assertTrue(vm.uiState.value.loadState is LoadState.Content)
            assertEquals(sampleFiles(), vm.uiState.value.files)
            assertFalse(harness.uiStateEmissions.any { it.loadState is LoadState.Empty })
            assertEquals(LoadState.Loading, harness.uiStateEmissions.first().loadState)
            assertTrue(harness.uiStateEmissions.last().loadState is LoadState.Content)
        } finally {
            harness.close()
        }
    }

    @Test
    fun benchmark_hundredFileSyntheticPr_uiOnlyGestures() {
        val syntheticFiles = buildSyntheticFiles(BENCHMARK_FILE_COUNT)
        val syntheticThreads = buildSyntheticThreads(BENCHMARK_FILE_COUNT)
        val harness = createHarness(files = syntheticFiles, threads = syntheticThreads)
        try {
            val vm = harness.viewModel
            val filesBefore = vm.uiState.value.files
            val threadsBefore = vm.uiState.value.threadsByFile

            fun runGestureBatch() {
                repeat(BENCHMARK_GESTURE_COUNT) { step ->
                    when (step % 8) {
                        0 -> vm.selectFile(step % BENCHMARK_FILE_COUNT)
                        1 -> vm.nextFile()
                        2 -> vm.previousFile()
                        3 -> vm.setDiffMode(if (step % 2 == 0) DiffViewMode.SPLIT else DiffViewMode.UNIFIED)
                        4 -> vm.toggleWrapLines()
                        5 -> vm.toggleRangeSelectionMode()
                        6 -> vm.onDiffLineClicked(lineNumber = 10 + (step % 20))
                        else -> {
                            vm.openFileTreeSheet()
                            vm.dismissFileTreeSheet()
                        }
                    }
                }
            }

            repeat(BENCHMARK_WARMUP_ITERATIONS) { runGestureBatch() }

            val mergesBefore = vm.mergeComputationCount
            val elapsedNanos =
                LongArray(BENCHMARK_MEASURED_ITERATIONS) {
                    val start = System.nanoTime()
                    runGestureBatch()
                    System.nanoTime() - start
                }
            val mergesDuringMeasured = vm.mergeComputationCount - mergesBefore
            elapsedNanos.sort()
            val medianMs = elapsedNanos[elapsedNanos.size / 2] / 1_000_000.0
            println(
                "DiffReviewViewModel benchmark ($BENCHMARK_FILE_COUNT files, $BENCHMARK_GESTURE_COUNT UI gestures): " +
                    "median=${"%.3f".format(medianMs)}ms, merges=$mergesDuringMeasured",
            )

            assertEquals(0, mergesDuringMeasured)
            assertSame(filesBefore, vm.uiState.value.files)
            assertSame(threadsBefore, vm.uiState.value.threadsByFile)
        } finally {
            harness.close()
        }
    }

    private fun buildSyntheticFiles(fileCount: Int): List<DiffFile> =
        List(fileCount) { fileIndex ->
            val path = "src/module${fileIndex / 10}/File$fileIndex.kt"
            DiffFile(
                path = path,
                fileName = "File$fileIndex.kt",
                status = "modified",
                additions = 25,
                deletions = 10,
                hunks =
                    List(BENCHMARK_HUNKS_PER_FILE) { hunkIndex ->
                        val baseLine = (hunkIndex + 1) * 20
                        DiffHunk(
                            header = "@@ -$baseLine,6 +$baseLine,8 @@",
                            lines =
                                List(8) { lineOffset ->
                                    DiffLine(
                                        oldLineNumber = baseLine + lineOffset,
                                        newLineNumber = baseLine + lineOffset,
                                        content = "val value_${fileIndex}_${hunkIndex}_$lineOffset = $lineOffset",
                                        type = if (lineOffset % 2 == 0) DiffLineType.ADD else DiffLineType.CONTEXT,
                                    )
                                },
                            inlineComments =
                                List(BENCHMARK_COMMENTS_PER_HUNK) { commentIndex ->
                                    InlineReviewComment(
                                        id = "legacy-$fileIndex-$hunkIndex-$commentIndex",
                                        lineNumber = baseLine + commentIndex + 1,
                                        authorLogin = "reviewer",
                                        body = "Nit on file $fileIndex hunk $hunkIndex comment $commentIndex",
                                        createdAtRelative = "1h ago",
                                        databaseId = (fileIndex * 100L) + (hunkIndex * 10L) + commentIndex + 1L,
                                    )
                                },
                        )
                    },
            )
        }

    private fun buildSyntheticThreads(fileCount: Int): List<PullRequestReviewThread> =
        buildList(fileCount * BENCHMARK_THREADS_PER_FILE) {
            for (fileIndex in 0 until fileCount) {
                val path = "src/module${fileIndex / 10}/File$fileIndex.kt"
                for (threadIndex in 0 until BENCHMARK_THREADS_PER_FILE) {
                    val dbId = 100_000L + (fileIndex * 10L) + threadIndex
                    add(
                        PullRequestReviewThread(
                            threadId = "thread-$fileIndex-$threadIndex",
                            isResolved = false,
                            commentDatabaseIds = listOf(dbId),
                            path = path,
                            line = 20 + threadIndex * 10,
                            comments =
                                listOf(
                                    PrReviewThreadComment(
                                        id = "comment-$fileIndex-$threadIndex",
                                        databaseId = dbId,
                                        authorLogin = "alice",
                                        authorAvatarUrl = "",
                                        body = "Review thread $threadIndex on $path",
                                        createdAt = "2026-01-01T00:00:00Z",
                                    ),
                                ),
                        ),
                    )
                }
            }
        }

    @Test
    fun loadMoreFiles_failureSetsLoadMoreFilesError_preservesLoadedFiles_andRetryRecovers() {
        val page1File = sampleFiles()[0]
        val page2File = sampleFiles()[1]
        val repo =
            FakeDiffReviewRepository(files = emptyList(), threads = emptyList()).apply {
                pagedResultForPage = { page ->
                    when (page) {
                        1 -> Result.success(PagedResult(items = listOf(page1File), page = 1, hasNextPage = true))
                        else -> Result.failure(SocketTimeoutException("page 2 timeout"))
                    }
                }
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("xihale/lithub", 512)
            assertEquals(listOf(page1File), vm.uiState.value.files)
            assertTrue(vm.uiState.value.hasMoreFiles)
            assertNull(vm.uiState.value.loadMoreFilesError)

            // Page 2 fails -> sets loadMoreFilesError while keeping page 1 files intact
            vm.loadMoreFiles()
            val failed = vm.uiState.value
            assertFalse(failed.isLoadingMoreFiles)
            assertTrue(failed.hasMoreFiles)
            assertEquals(GitHubError.Timeout, failed.loadMoreFilesError)
            assertEquals(listOf(page1File), failed.files)

            // Retry recovers -> clears loadMoreFilesError and appends page 2
            repo.pagedResultForPage = { page ->
                Result.success(PagedResult(items = listOf(page2File), page = page, hasNextPage = false))
            }
            vm.loadMoreFiles()
            val recovered = vm.uiState.value
            assertFalse(recovered.isLoadingMoreFiles)
            assertFalse(recovered.hasMoreFiles)
            assertNull(recovered.loadMoreFilesError)
            assertEquals(listOf(page1File, page2File), recovered.files)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun targetReviewComment_matchesByCommentDatabaseIdsAndCommentDatabaseId_andSelectsFile() {
        val threads =
            listOf(
                PullRequestReviewThread(
                    threadId = "thread-db-ids",
                    isResolved = false,
                    commentDatabaseIds = listOf(9001L),
                    path = "src/Helper.kt",
                    line = 12,
                ),
                PullRequestReviewThread(
                    threadId = "thread-comment-obj",
                    isResolved = false,
                    path = "src/Main.kt",
                    line = 5,
                    comments =
                        listOf(
                            PrReviewThreadComment(
                                id = "c-9002",
                                databaseId = 9002L,
                                authorLogin = "alice",
                                body = "Inline comment",
                            ),
                        ),
                ),
            )
        val harness = createHarness(threads = threads)
        try {
            val vm = harness.viewModel
            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 9001L)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Helper.kt", vm.uiState.value.resolvedTargetFilePath)
            assertEquals("thread-db-ids", vm.uiState.value.resolvedTargetThreadId)
            assertFalse(vm.uiState.value.targetReviewCommentNotFound)

            vm.markTargetReviewCommentFocused(9001L)
            assertTrue(vm.uiState.value.hasFocusedTargetReviewComment)

            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 9002L)
            assertEquals(0, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Main.kt", vm.uiState.value.resolvedTargetFilePath)
            assertEquals("thread-comment-obj", vm.uiState.value.resolvedTargetThreadId)
            assertFalse(vm.uiState.value.hasFocusedTargetReviewComment)
        } finally {
            harness.close()
        }
    }

    @Test
    fun targetReviewComment_paginatesToFindTargetFile() {
        val page1File =
            DiffFile(path = "src/Page1.kt", fileName = "Page1.kt", status = "modified", additions = 1, deletions = 0)
        val page2File =
            DiffFile(path = "src/Page2.kt", fileName = "Page2.kt", status = "modified", additions = 1, deletions = 0)
        val targetThread =
            PullRequestReviewThread(
                threadId = "thread-page2",
                isResolved = false,
                commentDatabaseIds = listOf(4242L),
                path = "src/Page2.kt",
                line = 20,
            )
        val repo =
            FakeDiffReviewRepository(
                files = listOf(page1File),
                threads = listOf(targetThread),
                observedFilesInitiallyEmpty = true,
            )
        val requestedPages = mutableListOf<Int>()
        repo.pagedResultForPage = { page ->
            requestedPages += page
            when (page) {
                1 -> Result.success(PagedResult(items = listOf(page1File), page = 1, hasNextPage = true))
                else -> Result.success(PagedResult(items = listOf(page2File), page = page, hasNextPage = false))
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 4242L)
            assertEquals(listOf(1, 2), requestedPages)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Page2.kt", vm.uiState.value.resolvedTargetFilePath)
            assertFalse(vm.uiState.value.targetReviewCommentNotFound)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun targetReviewComment_stopsAutoPaginationAtBound() {
        val unboundedRepo =
            FakeDiffReviewRepository(
                files = emptyList(),
                threads =
                    listOf(
                        PullRequestReviewThread(
                            threadId = "thread-far",
                            isResolved = false,
                            commentDatabaseIds = listOf(7777L),
                            path = "src/NeverReached.kt",
                            line = 1,
                        ),
                    ),
                observedFilesInitiallyEmpty = true,
            )
        val farPages = mutableListOf<Int>()
        unboundedRepo.pagedResultForPage = { page ->
            farPages += page
            val file =
                DiffFile(
                    path = "src/Other$page.kt",
                    fileName = "Other$page.kt",
                    status = "modified",
                    additions = 1,
                    deletions = 0,
                )
            Result.success(PagedResult(items = listOf(file), page = page, hasNextPage = true))
        }
        val boundedScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val boundedVm = DiffReviewViewModel(unboundedRepo, boundedScope, Dispatchers.Unconfined)
        val boundedCollector = boundedScope.launch { boundedVm.uiState.collect {} }
        try {
            boundedVm.bind("octocat/hello-world", 42, targetReviewCommentId = 7777L)
            assertEquals(1 + MAX_TARGET_COMMENT_AUTO_PAGINATION_PAGES, farPages.size)
            assertTrue(boundedVm.uiState.value.targetReviewCommentNotFound)
        } finally {
            boundedCollector.cancel()
            boundedScope.cancel()
        }
    }

    private fun hashPath(
        path: String,
        algorithm: String,
    ): String {
        val digest =
            java.security.MessageDigest
                .getInstance(algorithm)
                .digest(path.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun targetDiffAnchor_matchesSha256AndMd5Hashes_andClearsFocusAfterFirstScroll() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val helperSha256 = hashPath("src/Helper.kt", "SHA-256")
            vm.bind(
                repoFullName = "octocat/hello-world",
                prNumber = 42,
                targetDiffAnchor =
                    DiffTargetAnchor(
                        fileHash = helperSha256.uppercase(),
                        side = "RIGHT",
                        startLine = 40,
                        endLine = 48,
                    ),
            )
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Helper.kt", vm.uiState.value.resolvedTargetDiffFilePath)
            assertEquals(helperSha256, vm.uiState.value.targetFileHash)
            assertEquals("RIGHT", vm.uiState.value.targetDiffSide)
            assertEquals(40, vm.uiState.value.targetStartLine)
            assertEquals(48, vm.uiState.value.targetEndLine)
            assertFalse(vm.uiState.value.hasFocusedTargetDiffAnchor)
            assertFalse(vm.uiState.value.targetDiffAnchorNotFound)

            vm.markTargetDiffAnchorFocused(helperSha256)
            assertTrue(vm.uiState.value.hasFocusedTargetDiffAnchor)

            // Manual file switch does not snap back to deep-linked file
            vm.selectFile(0)
            assertEquals(0, vm.uiState.value.selectedFileIndex)

            // Legacy 32-char MD5 hash re-binds on same PR and selects matching file
            val mainMd5 = hashPath("src/Main.kt", "MD5")
            vm.bind(
                repoFullName = "octocat/hello-world",
                prNumber = 42,
                targetDiffAnchor = DiffTargetAnchor(fileHash = mainMd5),
            )
            assertEquals(0, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Main.kt", vm.uiState.value.resolvedTargetDiffFilePath)
            // File-only anchor marks focus complete immediately once file is selected
            assertTrue(vm.uiState.value.hasFocusedTargetDiffAnchor)
        } finally {
            harness.close()
        }
    }

    @Test
    fun targetDiffAnchor_autoPaginatesToFindLaterPageFile() {
        val page1File =
            DiffFile(path = "src/Page1.kt", fileName = "Page1.kt", status = "modified", additions = 1, deletions = 0)
        val page2File =
            DiffFile(path = "src/Page2.kt", fileName = "Page2.kt", status = "modified", additions = 1, deletions = 0)
        val repo =
            FakeDiffReviewRepository(
                files = listOf(page1File),
                threads = emptyList(),
                observedFilesInitiallyEmpty = true,
            )
        val requestedPages = mutableListOf<Int>()
        repo.pagedResultForPage = { page ->
            requestedPages += page
            when (page) {
                1 -> Result.success(PagedResult(items = listOf(page1File), page = 1, hasNextPage = true))
                else -> Result.success(PagedResult(items = listOf(page2File), page = page, hasNextPage = false))
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collector = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind(
                repoFullName = "octocat/hello-world",
                prNumber = 42,
                targetDiffAnchor = DiffTargetAnchor(fileHash = hashPath("src/Page2.kt", "SHA-256")),
            )
            assertEquals(listOf(1, 2), requestedPages)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("src/Page2.kt", vm.uiState.value.resolvedTargetDiffFilePath)
            assertFalse(vm.uiState.value.targetDiffAnchorNotFound)
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun targetDiffAnchor_fallsBackToIndexZeroWhenAbsentAfterPaginationCap() {
        val unboundedRepo =
            FakeDiffReviewRepository(
                files = emptyList(),
                threads = emptyList(),
                observedFilesInitiallyEmpty = true,
            )
        val farPages = mutableListOf<Int>()
        unboundedRepo.pagedResultForPage = { page ->
            farPages += page
            val file =
                DiffFile(
                    path = "src/Other$page.kt",
                    fileName = "Other$page.kt",
                    status = "modified",
                    additions = 1,
                    deletions = 0,
                )
            Result.success(PagedResult(items = listOf(file), page = page, hasNextPage = true))
        }
        val boundedScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val boundedVm = DiffReviewViewModel(unboundedRepo, boundedScope, Dispatchers.Unconfined)
        val boundedCollector = boundedScope.launch { boundedVm.uiState.collect {} }
        try {
            boundedVm.bind(
                repoFullName = "octocat/hello-world",
                prNumber = 42,
                targetDiffAnchor = DiffTargetAnchor(fileHash = hashPath("src/RemovedAfterForcePush.kt", "MD5")),
            )
            assertEquals(1 + MAX_TARGET_COMMENT_AUTO_PAGINATION_PAGES, farPages.size)
            assertEquals(0, boundedVm.uiState.value.selectedFileIndex)
            assertTrue(boundedVm.uiState.value.targetDiffAnchorNotFound)
        } finally {
            boundedCollector.cancel()
            boundedScope.cancel()
        }
    }

    @Test
    fun targetReviewComment_resolvesOutdatedThread_andReportsMissingCommentFallback() {
        val outdatedThread =
            PullRequestReviewThread(
                threadId = "thread-outdated",
                isResolved = true,
                isOutdated = true,
                commentDatabaseIds = listOf(6060L),
                path = "src/Helper.kt",
                line = null,
            )
        val harness = createHarness(threads = listOf(outdatedThread))
        try {
            val vm = harness.viewModel
            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 6060L)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("thread-outdated", vm.uiState.value.resolvedTargetThreadId)
            assertFalse(vm.uiState.value.targetReviewCommentNotFound)

            val hunks =
                listOf(
                    DiffHunk(
                        header = "@@ -1,2 +1,2 @@",
                        lines = listOf(DiffLine(null, 1, "val a = 1", DiffLineType.ADD)),
                    ),
                )
            val (hunkThreadsMap, unmatchedThreads) = partitionThreadsForFile(hunks, listOf(outdatedThread))
            assertEquals(
                2,
                findTargetReviewCommentListIndex(
                    hunkCount = hunks.size,
                    hunkThreadsMap = hunkThreadsMap,
                    unmatchedThreads = unmatchedThreads,
                    targetReviewCommentId = 6060L,
                    resolvedTargetThreadId = "thread-outdated",
                ),
            )

            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 999999L)
            assertTrue(vm.uiState.value.targetReviewCommentNotFound)
            vm.clearTargetReviewCommentNotFound()
            assertFalse(vm.uiState.value.targetReviewCommentNotFound)
            assertTrue(vm.uiState.value.hasFocusedTargetReviewComment)
        } finally {
            harness.close()
        }
    }

    @Test
    fun bindAndRetry_issueSingleCombinedDiffMetadataRequestWithForceRefreshOnRetry() {
        val thread =
            PullRequestReviewThread(
                threadId = "PRRT_combined",
                isResolved = false,
                path = "src/Main.kt",
                line = 5,
            )
        val pending =
            PendingPullRequestReview(
                reviewId = "PRR_combined",
                body = "Pending summary",
                commentCount = 1,
            )
        val repo =
            FakeDiffReviewRepository(
                files = sampleFiles(),
                threads = listOf(thread),
            )
        repo.enableCombinedDiffMetadata(pending)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )

        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42)
            assertEquals(1, repo.combinedDiffMetadataCalls)
            assertEquals(0, repo.forceRefreshDiffMetadataCalls)
            assertEquals(0, repo.separateThreadsCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
            assertEquals(
                "PRR_combined",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
            assertEquals(
                1,
                vm.uiState.value.threadsByFile["src/Main.kt"]
                    ?.size,
            )

            vm.retry()
            assertEquals(2, repo.combinedDiffMetadataCalls)
            assertEquals(1, repo.forceRefreshDiffMetadataCalls)
            assertEquals(0, repo.separateThreadsCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
        } finally {
            collectJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun retry_setsIsRefreshingOnLoadedContent_andPreservesSelectedFileAndDrafts() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val repo = harness.repo
            vm.selectFile(1)
            assertEquals(1, vm.uiState.value.selectedFileIndex)

            vm.onDiffLineClicked(lineNumber = 10)
            vm.updateComposerDraft("Unsaved inline review comment")
            vm.updateReviewSummaryDraft("Unsaved review summary")

            val pendingReload = CompletableDeferred<Result<PagedResult<DiffFile>>>()
            repo.suspendPagedResultForPage = { pendingReload.await() }

            vm.retry()

            val refreshingState = vm.uiState.value
            assertTrue(refreshingState.loadState is LoadState.Content)
            assertTrue(refreshingState.loadState.isRefreshing)
            assertFalse(refreshingState.isLoading)
            assertEquals(1, refreshingState.selectedFileIndex)
            assertEquals("Unsaved inline review comment", vm.composerDraft.value)
            assertEquals("Unsaved review summary", vm.reviewSummaryDraft.value)

            pendingReload.complete(
                Result.success(
                    PagedResult(items = sampleFiles(), page = 1, hasNextPage = false),
                ),
            )

            val settledState = vm.uiState.value
            assertTrue(settledState.loadState is LoadState.Content)
            assertFalse(settledState.loadState.isRefreshing)
            assertEquals(1, settledState.selectedFileIndex)
            assertEquals("Unsaved inline review comment", vm.composerDraft.value)
            assertEquals("Unsaved review summary", vm.reviewSummaryDraft.value)
        } finally {
            harness.close()
        }
    }

    @Test
    fun legacyThreadReplyAndResolve_emitRefreshSnackbarAction_andActionTriggersRetry() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val repo = harness.repo
            repo.enableCombinedDiffMetadata(pending = null)

            vm.openThreadReply("legacy-42")
            val replySnackbar = vm.uiState.value.snackbar
            assertEquals(
                UiText.StringResource(R.string.pr_diff_thread_cannot_reply_yet),
                replySnackbar?.message,
            )
            assertEquals(DiffSnackbarAction.RefreshDiff, replySnackbar?.undoAction)

            vm.clearSnackbar(replySnackbar?.id)
            assertNull(vm.uiState.value.snackbar)

            vm.toggleResolveThread("legacy-42")
            val resolveSnackbar = vm.uiState.value.snackbar
            assertEquals(
                UiText.StringResource(R.string.pr_diff_thread_cannot_resolve_yet),
                resolveSnackbar?.message,
            )
            assertEquals(DiffSnackbarAction.RefreshDiff, resolveSnackbar?.undoAction)

            val callsBefore = repo.forceRefreshDiffMetadataCalls
            vm.performSnackbarAction(DiffSnackbarAction.RefreshDiff)
            assertEquals(callsBefore + 1, repo.forceRefreshDiffMetadataCalls)
        } finally {
            harness.close()
        }
    }

    @Test
    fun commitsMetadataFailure_exposesError_andRetryFailedMetadataRetriesOnlyCommitsPreservingState() {
        val repo =
            FakeDiffReviewRepository(
                files = sampleFiles(),
                threads = sampleThreads(),
            ).apply {
                commitsResult = Result.failure(UnknownHostException("offline"))
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42)
            assertTrue(vm.uiState.value.loadState is LoadState.Content)
            assertEquals(GitHubError.NoInternet, vm.uiState.value.metadataErrors.commitsError)
            assertNull(vm.uiState.value.metadataErrors.reviewThreadsError)
            assertNull(vm.uiState.value.metadataErrors.pendingReviewError)

            vm.selectFile(1)
            vm.onDiffLineClicked(lineNumber = 10)
            vm.updateComposerDraft("Unsaved inline note")
            vm.updateReviewSummaryDraft("Unsaved summary")

            val filesBefore = repo.filesPagedCalls
            val threadsBefore = repo.separateThreadsCalls
            val pendingBefore = repo.separatePendingReviewCalls
            val commitsBefore = repo.commitsCalls

            repo.commitsResult =
                Result.success(
                    listOf(
                        CommitSummary(
                            sha = "abc1234",
                            shortSha = "abc1234",
                            messageHeadline = "Fix bug",
                            authorName = "octocat",
                            authorLogin = "octocat",
                            authorAvatarUrl = "",
                            authoredAt = "2026-01-01T00:00:00Z",
                        ),
                    ),
                )

            vm.retryFailedMetadata()

            assertEquals(filesBefore, repo.filesPagedCalls)
            assertEquals(threadsBefore, repo.separateThreadsCalls)
            assertEquals(pendingBefore, repo.separatePendingReviewCalls)
            assertEquals(commitsBefore + 1, repo.commitsCalls)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)
            assertEquals(1, vm.uiState.value.selectedFileIndex)
            assertEquals("Unsaved inline note", vm.composerDraft.value)
            assertEquals("Unsaved summary", vm.reviewSummaryDraft.value)
        } finally {
            collectJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun reviewThreadsFailureDuringDeepLink_suppressesNotFound_andRetryFocusesTargetComment() {
        val targetThread =
            PullRequestReviewThread(
                threadId = "thread-target",
                isResolved = false,
                commentDatabaseIds = listOf(909L),
                path = "src/Helper.kt",
                line = 12,
                comments =
                    listOf(
                        PrReviewThreadComment("c-909", 909L, "alice", "", "Deep link target", "2026-01-01T00:00:00Z"),
                    ),
            )
        val repo =
            FakeDiffReviewRepository(files = sampleFiles(), threads = listOf(targetThread)).apply {
                threadsResult = Result.failure(SocketTimeoutException("timed out"))
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42, targetReviewCommentId = 909L)

            val failedState = vm.uiState.value
            assertTrue(failedState.loadState is LoadState.Content)
            assertEquals(GitHubError.Timeout, failedState.metadataErrors.reviewThreadsError)
            assertEquals(GitHubError.Timeout, failedState.metadataErrors.pendingReviewError)
            assertNull(failedState.metadataErrors.commitsError)
            assertFalse(failedState.targetReviewCommentNotFound)
            assertFalse(failedState.hasFocusedTargetReviewComment)
            assertNull(failedState.resolvedTargetThreadId)

            val filesBefore = repo.filesPagedCalls
            val commitsBefore = repo.commitsCalls
            val combinedBefore = repo.combinedDiffMetadataCalls
            val forceRefreshBefore = repo.forceRefreshDiffMetadataCalls

            repo.threadsResult = Result.success(listOf(targetThread))
            vm.retryFailedMetadata()

            val recoveredState = vm.uiState.value
            assertEquals(filesBefore, repo.filesPagedCalls)
            assertEquals(commitsBefore, repo.commitsCalls)
            assertEquals(combinedBefore + 1, repo.combinedDiffMetadataCalls)
            assertEquals(forceRefreshBefore + 1, repo.forceRefreshDiffMetadataCalls)
            assertEquals(0, repo.separateThreadsCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
            assertFalse(recoveredState.metadataErrors.hasAny)
            assertFalse(recoveredState.targetReviewCommentNotFound)
            assertEquals("thread-target", recoveredState.resolvedTargetThreadId)
            assertEquals("src/Helper.kt", recoveredState.resolvedTargetFilePath)
            assertEquals(1, recoveredState.selectedFileIndex)
        } finally {
            collectJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun pendingReviewFailure_exposesError_andRetryFailedMetadataRetriesOnlyPendingReview() {
        val recoveredPending =
            PendingPullRequestReview(
                reviewId = "PRR_recovered",
                body = "Draft summary",
                commentCount = 2,
            )
        val repo =
            FakeDiffReviewRepository(
                files = sampleFiles(),
                threads = sampleThreads(),
            ).apply {
                pendingReviewResult = Result.failure(UnknownHostException("offline"))
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42)
            assertEquals(GitHubError.NoInternet, vm.uiState.value.metadataErrors.pendingReviewError)
            assertEquals(GitHubError.NoInternet, vm.uiState.value.metadataErrors.reviewThreadsError)
            assertNull(vm.uiState.value.metadataErrors.commitsError)

            val filesBefore = repo.filesPagedCalls
            val commitsBefore = repo.commitsCalls
            val combinedBefore = repo.combinedDiffMetadataCalls
            val forceRefreshBefore = repo.forceRefreshDiffMetadataCalls

            repo.pendingReviewResult = Result.success(recoveredPending)
            vm.retryFailedMetadata()

            assertEquals(filesBefore, repo.filesPagedCalls)
            assertEquals(commitsBefore, repo.commitsCalls)
            assertEquals(combinedBefore + 1, repo.combinedDiffMetadataCalls)
            assertEquals(forceRefreshBefore + 1, repo.forceRefreshDiffMetadataCalls)
            assertEquals(0, repo.separateThreadsCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)
            assertEquals(
                "PRR_recovered",
                vm.uiState.value.pendingReview
                    ?.reviewId,
            )
        } finally {
            collectJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun combinedDiffMetadataFailure_exposesErrors_andRetryUsesSingleCombinedRequest() {
        val repo =
            FakeDiffReviewRepository(
                files = sampleFiles(),
                threads = sampleThreads(),
            )
        repo.enableCombinedDiffMetadata(pending = null)
        repo.combinedDiffMetadataResult = Result.failure(SocketTimeoutException("timeout"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42)
            assertEquals(GitHubError.Timeout, vm.uiState.value.metadataErrors.reviewThreadsError)
            assertEquals(GitHubError.Timeout, vm.uiState.value.metadataErrors.pendingReviewError)
            assertEquals(1, repo.combinedDiffMetadataCalls)

            val filesBefore = repo.filesPagedCalls
            repo.combinedDiffMetadataResult = null
            vm.retryFailedMetadata()

            assertEquals(filesBefore, repo.filesPagedCalls)
            assertEquals(2, repo.combinedDiffMetadataCalls)
            assertEquals(1, repo.forceRefreshDiffMetadataCalls)
            assertEquals(0, repo.separateThreadsCalls)
            assertEquals(0, repo.separatePendingReviewCalls)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)
        } finally {
            collectJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun refreshReviewThreadsFailureAfterSubmit_exposesError_retriesOnlyThreads_andResetsOnNewBind() {
        val pending = PendingPullRequestReview(reviewId = "PRR_1", body = "Looks good", commentCount = 1)
        val repo =
            FakeDiffReviewRepository(
                files = sampleFiles(),
                threads = sampleThreads(),
            ).apply {
                pendingReviewResult = Result.success(pending)
            }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = DiffReviewViewModel(repo, scope, Dispatchers.Unconfined)
        val collectJob = scope.launch { vm.uiState.collect {} }

        try {
            vm.bind("octocat/hello-world", 42)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)

            repo.threadsResult = Result.failure(UnknownHostException("offline"))
            vm.submitReview()

            assertEquals(GitHubError.NoInternet, vm.uiState.value.metadataErrors.reviewThreadsError)
            assertNull(vm.uiState.value.metadataErrors.pendingReviewError)
            assertNull(vm.uiState.value.metadataErrors.commitsError)

            val filesBefore = repo.filesPagedCalls
            val commitsBefore = repo.commitsCalls
            val pendingBefore = repo.separatePendingReviewCalls
            val threadsBefore = repo.separateThreadsCalls

            repo.threadsResult = Result.success(sampleThreads())
            vm.retryFailedMetadata()

            assertEquals(filesBefore, repo.filesPagedCalls)
            assertEquals(commitsBefore, repo.commitsCalls)
            assertEquals(pendingBefore, repo.separatePendingReviewCalls)
            assertEquals(threadsBefore + 1, repo.separateThreadsCalls)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)

            // Binding to a new DiffKey resets active metadata errors
            repo.commitsResult = Result.failure(SocketTimeoutException("timeout"))
            vm.bind("octocat/hello-world", 43)
            assertEquals(GitHubError.Timeout, vm.uiState.value.metadataErrors.commitsError)

            repo.commitsResult = Result.success(emptyList())
            vm.bind("octocat/hello-world", 44)
            assertFalse(vm.uiState.value.metadataErrors.hasAny)
        } finally {
            collectJob.cancel()
            scope.cancel()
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
        observedFilesInitiallyEmpty: Boolean = false,
    ) : PrTestRepositoryBase() {
        private val filesFlow = MutableStateFlow(if (observedFilesInitiallyEmpty) emptyList() else files)
        private val pendingReviewFlow = MutableStateFlow<PendingPullRequestReview?>(null)

        var lastInlineCommentBody: String? = null
        var lastReplyBody: String? = null
        var lastReviewBody: String? = null
        var combinedDiffMetadataCalls: Int = 0
        var forceRefreshDiffMetadataCalls: Int = 0
        var separateThreadsCalls: Int = 0
        var separatePendingReviewCalls: Int = 0
        var commitsCalls: Int = 0
        var filesPagedCalls: Int = 0
        var commitsResult: Result<List<CommitSummary>> = Result.success(emptyList())
        var threadsResult: Result<List<PullRequestReviewThread>>? = null
        var pendingReviewResult: Result<PendingPullRequestReview?>? = null
        var combinedDiffMetadataResult: Result<PullRequestDiffReviewMetadata>? = null
        private var forceRefreshActive: Boolean = false

        fun enableCombinedDiffMetadata(pending: PendingPullRequestReview?) {
            pendingReviewFlow.value = pending
        }

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
            val previous = forceRefreshActive
            forceRefreshActive = true
            return try {
                block()
            } finally {
                forceRefreshActive = previous
            }
        }

        override suspend fun getPullRequestDiffReviewMetadata(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PullRequestDiffReviewMetadata> {
            combinedDiffMetadataCalls++
            if (forceRefreshActive) forceRefreshDiffMetadataCalls++
            return combinedDiffMetadataResult
                ?: (threadsResult ?: Result.success(threads)).fold(
                    onSuccess = { resolvedThreads ->
                        (pendingReviewResult ?: Result.success(pendingReviewFlow.value)).map { resolvedPending ->
                            PullRequestDiffReviewMetadata(
                                reviewThreads = resolvedThreads,
                                pendingReview = resolvedPending,
                            )
                        }
                    },
                    onFailure = { Result.failure(it) },
                )
        }

        var pagedResult: Result<PagedResult<DiffFile>> =
            Result.success(
                PagedResult(items = files, page = 1, hasNextPage = false),
            )
        var pagedResultForPage: ((Int) -> Result<PagedResult<DiffFile>>)? = null
        var suspendPagedResultForPage: (suspend (Int) -> Result<PagedResult<DiffFile>>)? = null
        var fallbackFiles: List<DiffFile> = emptyList()

        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = filesFlow

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = pendingReviewFlow

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> {
            separatePendingReviewCalls++
            return pendingReviewResult ?: Result.success(pendingReviewFlow.value)
        }

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = null

        override suspend fun toggleDiffFileViewed(
            repoFullName: String,
            prNumber: Int,
            filePath: String,
        ) {
            filesFlow.value =
                filesFlow.value.map { file ->
                    if (file.path == filePath) file.copy(isViewed = !file.isViewed) else file
                }
        }

        override suspend fun setPullRequestFileViewed(
            owner: String,
            repo: String,
            number: Int,
            path: String,
            viewed: Boolean,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun resolveReviewThread(threadId: String): Result<Unit> = Result.success(Unit)

        override suspend fun unresolveReviewThread(threadId: String): Result<Unit> = Result.success(Unit)

        override suspend fun deletePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
            pullRequestReviewId: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> {
            filesPagedCalls++
            val result =
                suspendPagedResultForPage?.invoke(page)
                    ?: pagedResultForPage?.invoke(page)
                    ?: pagedResult
            result.onSuccess { paged ->
                if (page == 1) {
                    filesFlow.value = paged.items
                } else {
                    filesFlow.value = filesFlow.value + paged.items
                }
            }
            return result
        }

        override suspend fun getDiffFiles(
            repoFullName: String,
            number: Int,
        ): List<DiffFile> = fallbackFiles

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> {
            commitsCalls++
            return commitsResult
        }

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> {
            separateThreadsCalls++
            return threadsResult ?: Result.success(threads)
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
        ): Result<PullRequestReviewThread> {
            lastInlineCommentBody = body
            return Result.success(
                PullRequestReviewThread(
                    threadId = "created-thread",
                    isResolved = false,
                    path = path,
                    line = line,
                    startLine = startLine,
                    diffSide = side,
                    comments =
                        listOf(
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
        ): Result<com.lithub.android.core.model.PendingPullRequestReview> =
            Result.success(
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
        private const val BENCHMARK_FILE_COUNT = 100
        private const val BENCHMARK_HUNKS_PER_FILE = 5
        private const val BENCHMARK_COMMENTS_PER_HUNK = 2
        private const val BENCHMARK_THREADS_PER_FILE = 2
        private const val BENCHMARK_GESTURE_COUNT = 200
        private const val BENCHMARK_WARMUP_ITERATIONS = 3
        private const val BENCHMARK_MEASURED_ITERATIONS = 9
    }
}
