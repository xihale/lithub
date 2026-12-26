package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.RawRepoFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class DiffReviewSuggestionCommitTest {
    private fun samplePrDetail(
        state: PrState = PrState.OPEN,
        viewerCanWrite: Boolean = true,
        locked: Boolean = false,
        sourceBranch: String = "feature/fix-typo",
        headRepoFullName: String? = "octocat/hello-world",
    ): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "octocat/hello-world",
            number = 42,
            title = "Fix greeting",
            body = "",
            authorLogin = "octocat",
            state = state,
            sourceBranch = sourceBranch,
            targetBranch = "main",
            createdAtRelative = "2h ago",
            additions = 3,
            deletions = 1,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            locked = locked,
            headRepoFullName = headRepoFullName,
            viewerCanWrite = viewerCanWrite,
        )

    private fun sampleComment(
        id: String = "c-1",
        authorLogin: String = "reviewer",
        body: String = "```suggestion\nval greeting = \"hello\"\n```",
        isPending: Boolean = false,
    ): PrReviewThreadComment =
        PrReviewThreadComment(
            id = id,
            databaseId = 101L,
            authorLogin = authorLogin,
            body = body,
            createdAt = "2026-01-01T00:00:00Z",
            isPending = isPending,
        )

    private fun sampleThread(
        threadId: String = "thread-1",
        path: String = "src/Main.kt",
        startLine: Int? = null,
        line: Int? = 2,
        diffSide: String = "RIGHT",
        isOutdated: Boolean = false,
        isPending: Boolean = false,
        comment: PrReviewThreadComment = sampleComment(),
    ): PullRequestReviewThread =
        PullRequestReviewThread(
            threadId = threadId,
            isResolved = false,
            path = path,
            line = line,
            startLine = startLine,
            diffSide = diffSide,
            isOutdated = isOutdated,
            isPending = isPending,
            comments = listOf(comment),
        )

    private fun createHarness(
        prDetail: PullRequestDetail? = samplePrDetail(),
        threads: List<PullRequestReviewThread> = listOf(sampleThread()),
        baseSha: String? = null,
        headSha: String? = null,
    ): Harness {
        val repo =
            FakeSuggestionRepo(
                prDetail = prDetail,
                threads = threads,
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            DiffReviewViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        val collector = scope.launch { vm.uiState.collect {} }
        vm.bind("octocat/hello-world", 42, baseSha = baseSha, headSha = headSha)
        return Harness(repo, vm, scope, collector)
    }

    @Test
    fun eligibility_guardsPrStatePermissionsThreadStateAndHistoricalDiff() {
        val comment = sampleComment()
        val activeThread = sampleThread(comment = comment)

        assertEquals(
            SuggestionCommitEligibility.Eligible,
            evaluateSuggestionCommitEligibility(samplePrDetail(state = PrState.OPEN), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Eligible,
            evaluateSuggestionCommitEligibility(samplePrDetail(state = PrState.DRAFT), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_CLOSED),
            evaluateSuggestionCommitEligibility(samplePrDetail(state = PrState.CLOSED), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_MERGED),
            evaluateSuggestionCommitEligibility(samplePrDetail(state = PrState.MERGED), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_LOCKED),
            evaluateSuggestionCommitEligibility(samplePrDetail(locked = true), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.READ_ONLY),
            evaluateSuggestionCommitEligibility(samplePrDetail(viewerCanWrite = false), activeThread, comment, false),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.OUTDATED),
            evaluateSuggestionCommitEligibility(
                samplePrDetail(),
                sampleThread(isOutdated = true, comment = comment),
                comment,
                false,
            ),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PENDING),
            evaluateSuggestionCommitEligibility(
                samplePrDetail(),
                sampleThread(isPending = true, comment = comment),
                comment,
                false,
            ),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.LEFT_SIDE),
            evaluateSuggestionCommitEligibility(
                samplePrDetail(),
                sampleThread(diffSide = "LEFT", comment = comment),
                comment,
                false,
            ),
        )
        assertEquals(
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.HISTORICAL_DIFF),
            evaluateSuggestionCommitEligibility(samplePrDetail(), activeThread, comment, true),
        )
    }

    @Test
    fun commitSuggestion_success_updatesFileMarksCommittedAndRefreshesPrMetadata() {
        val comment = sampleComment()
        val thread = sampleThread(comment = comment)
        val harness =
            createHarness(
                prDetail = samplePrDetail(headRepoFullName = "contributor/hello-world-fork"),
                threads = listOf(thread),
            )
        try {
            val vm = harness.vm
            val repo = harness.repo
            repo.rawFileResult =
                Result.success(
                    RawRepoFile(
                        path = "src/Main.kt",
                        sha = "blob-sha-123",
                        contentUtf8 = "fun main() {\r\n    val greeting = \"hi\"\r\n}\r\n",
                    ),
                )
            val initialFilesLoads = repo.filesLoadCount
            val initialCommitLoads = repo.commitsLoadCount
            val initialThreadLoads = repo.threadsLoadCount

            vm.openCommitSuggestion(
                thread = thread,
                comment = comment,
                suggestionIndex = 0,
                suggestedLines = listOf("    val greeting = \"hello\""),
            )

            val sheet = vm.uiState.value.suggestionCommitSheet
            assertNotNull(sheet)
            assertEquals("Update Main.kt", vm.suggestionCommitTitle.value)
            assertEquals("contributor/hello-world-fork", sheet?.targetRepoFullName)
            assertEquals("feature/fix-typo", sheet?.targetBranch)

            vm.updateSuggestionCommitTitle("Apply reviewer greeting fix")
            vm.updateSuggestionCommitDescription("Makes greeting clearer.")
            vm.submitCommitSuggestion()

            assertNull(vm.uiState.value.suggestionCommitSheet)
            assertTrue(
                suggestionCardKey("thread-1", "c-1", 0) in vm.uiState.value.committedSuggestionKeys,
            )
            assertEquals("Suggestion committed to feature/fix-typo", vm.uiState.value.snackbarMessage)

            assertEquals("contributor", repo.lastUpsertOwner)
            assertEquals("hello-world-fork", repo.lastUpsertRepo)
            assertEquals("src/Main.kt", repo.lastUpsertPath)
            assertEquals("feature/fix-typo", repo.lastUpsertBranch)
            assertEquals("blob-sha-123", repo.lastUpsertSha)
            assertEquals(
                "fun main() {\r\n    val greeting = \"hello\"\r\n}\r\n",
                repo.lastUpsertContent,
            )
            assertEquals(
                "Apply reviewer greeting fix\n\nMakes greeting clearer.\n\n" +
                    "Co-authored-by: reviewer <reviewer@users.noreply.github.com>",
                repo.lastUpsertMessage,
            )

            assertEquals(initialFilesLoads + 1, repo.filesLoadCount)
            assertEquals(initialCommitLoads + 1, repo.commitsLoadCount)
            assertEquals(initialThreadLoads + 1, repo.threadsLoadCount)
        } finally {
            harness.close()
        }
    }

    @Test
    fun commitSuggestion_emptySuggestionDeletesTargetedLines() {
        val comment = sampleComment(body = "```suggestion\n```")
        val thread = sampleThread(startLine = 2, line = 3, comment = comment)
        val harness = createHarness(threads = listOf(thread))
        try {
            val vm = harness.vm
            val repo = harness.repo
            repo.rawFileResult =
                Result.success(
                    RawRepoFile(
                        path = "src/Main.kt",
                        sha = "sha-delete",
                        contentUtf8 = "line1\nremove1\nremove2\nline4\n",
                    ),
                )

            vm.openCommitSuggestion(thread, comment, 0, emptyList())
            vm.submitCommitSuggestion()

            assertNull(vm.uiState.value.suggestionCommitSheet)
            assertEquals("line1\nline4\n", repo.lastUpsertContent)
        } finally {
            harness.close()
        }
    }

    @Test
    fun commitSuggestion_http409Conflict_keepsSheetOpenAndPreservesUserDraft() {
        val comment = sampleComment()
        val thread = sampleThread(comment = comment)
        val harness = createHarness(threads = listOf(thread))
        try {
            val vm = harness.vm
            val repo = harness.repo
            repo.rawFileResult =
                Result.success(
                    RawRepoFile(path = "src/Main.kt", sha = "stale-sha", contentUtf8 = "a\nb\nc\n"),
                )
            repo.upsertResult = Result.failure(IllegalStateException("HTTP 409 Conflict"))

            vm.openCommitSuggestion(thread, comment, 0, listOf("b2"))
            vm.updateSuggestionCommitTitle("My custom commit title")
            vm.updateSuggestionCommitDescription("My custom body")
            vm.submitCommitSuggestion()

            val sheet = vm.uiState.value.suggestionCommitSheet
            assertNotNull(sheet)
            assertFalse(sheet!!.isSubmitting)
            assertTrue(sheet.isConflictError)
            assertTrue(sheet.errorMessage.orEmpty().contains("feature/fix-typo"))
            assertEquals("My custom commit title", vm.suggestionCommitTitle.value)
            assertEquals("My custom body", vm.suggestionCommitDescription.value)
            assertTrue(
                vm.uiState.value.committedSuggestionKeys
                    .isEmpty(),
            )

            val loadsBeforeRefresh = repo.filesLoadCount
            vm.refreshDiffFromSuggestionConflict()
            assertNull(vm.uiState.value.suggestionCommitSheet)
            assertEquals(loadsBeforeRefresh + 1, repo.filesLoadCount)
        } finally {
            harness.close()
        }
    }

    @Test
    fun commitSuggestion_http403AndNetworkAndOutOfBounds_surfaceActionableErrorsWithoutLosingDraft() {
        val comment = sampleComment()
        val thread = sampleThread(line = 10, comment = comment)
        val harness = createHarness(threads = listOf(thread))
        try {
            val vm = harness.vm
            val repo = harness.repo

            // 1. Out-of-bounds line range
            repo.rawFileResult =
                Result.success(
                    RawRepoFile(path = "src/Main.kt", sha = "sha-1", contentUtf8 = "only\ntwo\n"),
                )
            vm.openCommitSuggestion(thread, comment, 0, listOf("fixed"))
            vm.updateSuggestionCommitTitle("Keep my title")
            vm.submitCommitSuggestion()

            val oobSheet = vm.uiState.value.suggestionCommitSheet
            assertNotNull(oobSheet)
            assertTrue(oobSheet!!.isConflictError)
            assertTrue(oobSheet.errorMessage.orEmpty().contains("L10"))
            assertEquals("Keep my title", vm.suggestionCommitTitle.value)

            // 2. HTTP 403 permission error
            repo.rawFileResult =
                Result.success(
                    RawRepoFile(path = "src/Main.kt", sha = "sha-1", contentUtf8 = (1..12).joinToString("\n")),
                )
            repo.upsertResult = Result.failure(IllegalStateException("HTTP 403 Forbidden"))
            vm.submitCommitSuggestion()

            val forbiddenSheet = vm.uiState.value.suggestionCommitSheet
            assertNotNull(forbiddenSheet)
            assertFalse(forbiddenSheet!!.isConflictError)
            assertTrue(forbiddenSheet.errorMessage.orEmpty().contains("permission", ignoreCase = true))
            assertEquals("Keep my title", vm.suggestionCommitTitle.value)

            // 3. Network failure on raw file fetch
            repo.rawFileResult = Result.failure(IOException("Connection reset"))
            vm.submitCommitSuggestion()

            val networkSheet = vm.uiState.value.suggestionCommitSheet
            assertNotNull(networkSheet)
            assertFalse(networkSheet!!.isConflictError)
            assertFalse(networkSheet.errorMessage.isNullOrBlank())
            assertEquals("Keep my title", vm.suggestionCommitTitle.value)
        } finally {
            harness.close()
        }
    }

    @Test
    fun openCommitSuggestion_ignoredInHistoricalCommitRangeView() {
        val comment = sampleComment()
        val thread = sampleThread(comment = comment)
        val harness =
            createHarness(
                threads = listOf(thread),
                baseSha = "aaa1111",
                headSha = "bbb2222",
            )
        try {
            assertTrue(harness.vm.uiState.value.isHistoricalDiffView)
            harness.vm.openCommitSuggestion(thread, comment, 0, listOf("updated"))
            assertNull(harness.vm.uiState.value.suggestionCommitSheet)
        } finally {
            harness.close()
        }
    }

    private data class Harness(
        val repo: FakeSuggestionRepo,
        val vm: DiffReviewViewModel,
        val scope: CoroutineScope,
        val collector: kotlinx.coroutines.Job,
    ) {
        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    private class FakeSuggestionRepo(
        private val prDetail: PullRequestDetail?,
        private val threads: List<PullRequestReviewThread>,
    ) : LitHubRepository by unimplementedRepo {
        private val files =
            listOf(
                DiffFile(
                    path = "src/Main.kt",
                    fileName = "Main.kt",
                    status = "modified",
                    additions = 2,
                    deletions = 1,
                ),
            )
        private val filesFlow = MutableStateFlow(files)
        private val pendingFlow = MutableStateFlow<PendingPullRequestReview?>(null)

        var rawFileResult: Result<RawRepoFile> =
            Result.success(
                RawRepoFile(path = "src/Main.kt", sha = "sha-default", contentUtf8 = "a\nb\nc\n"),
            )
        var upsertResult: Result<String> = Result.success("new-commit-sha")
        var filesLoadCount = 0
        var commitsLoadCount = 0
        var threadsLoadCount = 0

        var lastUpsertOwner: String? = null
        var lastUpsertRepo: String? = null
        var lastUpsertPath: String? = null
        var lastUpsertContent: String? = null
        var lastUpsertMessage: String? = null
        var lastUpsertBranch: String? = null
        var lastUpsertSha: String? = null

        override fun observeDiffFiles(
            repoFullName: String,
            prNumber: Int,
        ): Flow<List<DiffFile>> = filesFlow

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = pendingFlow

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prDetail

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> {
            filesLoadCount++
            return Result.success(PagedResult(items = files, page = page, hasNextPage = false))
        }

        override suspend fun getCommitRangeDiffFiles(
            repoFullName: String,
            baseSha: String,
            headSha: String,
        ): Result<List<DiffFile>> = Result.success(files)

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> {
            commitsLoadCount++
            return Result.success(
                listOf(
                    CommitSummary(
                        sha = "head-sha-1",
                        shortSha = "head-sh",
                        messageHeadline = "Initial commit",
                        authorName = "Octocat",
                        authorLogin = "octocat",
                        authoredAt = "1h ago",
                    ),
                ),
            )
        }

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> {
            threadsLoadCount++
            return Result.success(threads)
        }

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun getRawRepoFileContent(
            owner: String,
            repo: String,
            path: String,
            ref: String?,
        ): Result<RawRepoFile> = rawFileResult

        override suspend fun upsertRepoFile(
            owner: String,
            repo: String,
            path: String,
            contentUtf8: String,
            commitMessage: String,
            branch: String,
            sha: String?,
        ): Result<String> {
            lastUpsertOwner = owner
            lastUpsertRepo = repo
            lastUpsertPath = path
            lastUpsertContent = contentUtf8
            lastUpsertMessage = commitMessage
            lastUpsertBranch = branch
            lastUpsertSha = sha
            return upsertResult
        }
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository
    }
}
