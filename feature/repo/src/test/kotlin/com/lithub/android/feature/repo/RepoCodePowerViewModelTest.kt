package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.RepoContentItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.system.measureNanoTime
import com.lithub.android.core.designsystem.R as DesignSystemR

class RepoCodePowerViewModelTest {
    @Test
    fun editFileSheet_cleanDismissClosesImmediately_andRevertRestoresCleanState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = RepoCodePowerViewModel(FakeRepoPowerRepository(), customScope = scope)
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = "abc123")

            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Clean dismiss closes immediately without showing dialog
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)

            // Reopen, edit content, then revert back to original -> clean again
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = "abc123")
            vm.updateEditContent("val a = 2")
            assertTrue(vm.hasUnsavedEditChanges.value)

            vm.updateEditContent("val a = 1")
            assertFalse(vm.hasUnsavedEditChanges.value)

            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editFileSheet_dirtyFieldsTriggerDialog_keepEditingPreservesDraft_discardCloses() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = RepoCodePowerViewModel(FakeRepoPowerRepository(), customScope = scope)
            vm.openCreateFileSheet(currentDirectory = "src")

            // Path change marks dirty
            vm.updateEditPath("src/New.kt")
            assertTrue(vm.hasUnsavedEditChanges.value)

            // Request dismiss opens dialog instead of closing
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertTrue(vm.uiState.value.editSheet.showDiscardDialog)

            // Keep editing closes dialog and preserves exact unsaved text
            vm.keepEditingEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
            assertEquals("src/New.kt", vm.editPath.value)

            // Commit message, PR title, and PR body also mark dirty independently
            vm.openEditFileSheet(path = "README.md", content = "hello", knownSha = "sha1")
            vm.updateEditCommitMessage("Custom commit")
            assertTrue(vm.hasUnsavedEditChanges.value)
            vm.updateEditCommitMessage("Update README.md")
            assertFalse(vm.hasUnsavedEditChanges.value)

            vm.updateEditPrTitle("Custom PR")
            assertTrue(vm.hasUnsavedEditChanges.value)
            vm.updateEditPrTitle("Update README.md")
            assertFalse(vm.hasUnsavedEditChanges.value)

            vm.updateEditPrBody("Details")
            assertTrue(vm.hasUnsavedEditChanges.value)
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.showDiscardDialog)

            // Confirming discard closes sheet and resets dirty state
            vm.dismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
            assertFalse(vm.hasUnsavedEditChanges.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editFileSheet_isSubmittingBlocksDismiss_andSuccessResetsDirtyState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val gate = CompletableDeferred<Result<String>>()
            val repo = FakeRepoPowerRepository(upsertDeferred = gate)
            val vm = RepoCodePowerViewModel(repo, customScope = scope)
            var completed = false

            vm.openEditFileSheet(path = "src/App.kt", content = "old", knownSha = "sha1")
            vm.updateEditContent("new")
            assertTrue(vm.hasUnsavedEditChanges.value)

            vm.submitFileEdit(
                owner = "octocat",
                repo = "hello",
                baseBranch = "main",
            ) { _, _, _ -> completed = true }

            // While submitting, dismiss interception is disabled
            assertTrue(vm.uiState.value.editSheet.isSubmitting)
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
            vm.dismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)

            // Complete commit -> sheet closes cleanly with dirty state reset
            gate.complete(Result.success("new-sha"))
            assertTrue(completed)
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.isSubmitting)
            assertFalse(vm.hasUnsavedEditChanges.value)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editFileSheet_validationAndBranchErrors_useLocalizedStringResources() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val repo =
                FakeRepoPowerRepository(
                    createBranchResult = Result.failure(IllegalStateException("raw branch failure")),
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            // Blank file path
            vm.openCreateFileSheet(currentDirectory = "")
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertEquals(
                UiText.StringResource(R.string.repo_code_edit_error_invalid_file_path),
                vm.uiState.value.editSheet.errorMessage,
            )

            // Blank new branch name for PR target
            vm.updateEditPath("src/New.kt")
            vm.updateEditCommitTarget(FileCommitTarget.NEW_BRANCH_PR)
            vm.updateEditNewBranchName("   ")
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertEquals(
                UiText.StringResource(R.string.repo_code_edit_error_missing_branch_name),
                vm.uiState.value.editSheet.errorMessage,
            )

            // Same branch name as base branch
            vm.updateEditNewBranchName("main")
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertEquals(
                UiText.StringResource(R.string.repo_code_edit_error_branch_same_as_base, "main"),
                vm.uiState.value.editSheet.errorMessage,
            )

            // Missing file SHA on edit uses localized copy without SHA jargon
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = null)
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertEquals(
                UiText.StringResource(R.string.repo_code_edit_error_file_version_unavailable, "main"),
                vm.uiState.value.editSheet.errorMessage,
            )

            // Branch creation failure classifies to localized Unknown (never raw message)
            vm.openCreateFileSheet(currentDirectory = "src")
            vm.updateEditPath("src/New.kt")
            vm.updateEditCommitTarget(FileCommitTarget.NEW_BRANCH_PR)
            vm.updateEditNewBranchName("feature/test")
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertEquals(
                UiText.StringResource(DesignSystemR.string.designsystem_error_unknown),
                vm.uiState.value.editSheet.errorMessage,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun indexFilePaths_precomputesLowercaseAndHandlesPathsWithoutSlash() {
        val indexed =
            indexFilePaths(
                listOf(
                    "README.md",
                    "Feature/Repo/RepoCodeScreen.kt",
                    "Makefile",
                ),
            )

        assertEquals(3, indexed.size)
        assertEquals(
            IndexedFilePath(
                path = "README.md",
                pathLower = "readme.md",
                fileNameLower = "readme.md",
            ),
            indexed[0],
        )
        assertEquals(
            IndexedFilePath(
                path = "Feature/Repo/RepoCodeScreen.kt",
                pathLower = "feature/repo/repocodescreen.kt",
                fileNameLower = "repocodescreen.kt",
            ),
            indexed[1],
        )
        assertEquals(
            IndexedFilePath(
                path = "Makefile",
                pathLower = "makefile",
                fileNameLower = "makefile",
            ),
            indexed[2],
        )
    }

    @Test
    fun ensureFileTreeLoaded_populatesIndexedFilePaths() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repoPaths =
                    listOf(
                        "README.md",
                        "feature/repo/src/main/kotlin/RepoCodeScreen.kt",
                    )
                val vm =
                    RepoCodePowerViewModel(
                        FakeRepoPowerRepository(fileTreePaths = repoPaths),
                        customScope = scope,
                    )

                vm.ensureFileTreeLoaded(owner = "octocat", repo = "hello", ref = "main")
                val loadedState = vm.uiState.first { !it.isLoadingTree && it.treeLoadedKey != null }

                assertEquals("octocat/hello@main", loadedState.treeLoadedKey)
                assertEquals(repoPaths, loadedState.allFilePaths)
                assertEquals(indexFilePaths(repoPaths), loadedState.indexedFilePaths)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun loadMoreFileHistory_failurePreservesCommitsAndSetsLoadMoreError_retryRecovers() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val commit1 =
                CommitSummary(
                    sha = "sha1",
                    shortSha = "sha1",
                    messageHeadline = "Initial commit",
                    authorName = "Alice",
                    authorLogin = "alice",
                    authoredAt = "2026-01-01T00:00:00Z",
                )
            val commit2 =
                CommitSummary(
                    sha = "sha2",
                    shortSha = "sha2",
                    messageHeadline = "Follow-up commit",
                    authorName = "Bob",
                    authorLogin = "bob",
                    authoredAt = "2026-01-02T00:00:00Z",
                )
            val repo =
                FakeRepoPowerRepository(
                    fileCommitsHandler = { page ->
                        when (page) {
                            1 -> Result.success(PagedResult(listOf(commit1), page = 1, hasNextPage = true))
                            else -> Result.failure(IOException("page 2 network drop"))
                        }
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.openFileHistory(owner = "octocat", repo = "hello", path = "README.md", ref = "main")
            assertEquals(listOf(commit1), vm.uiState.value.fileHistoryCommits)
            assertTrue(vm.uiState.value.fileHistoryHasMore)
            assertNull(vm.uiState.value.fileHistoryError)
            assertNull(vm.uiState.value.fileHistoryLoadMoreError)

            // Page 2 fails: must keep page 1 commits and leave fileHistoryError null
            vm.loadMoreFileHistory(owner = "octocat", repo = "hello", ref = "main")
            val failed = vm.uiState.value
            assertFalse(failed.isLoadingMoreFileHistory)
            assertEquals(listOf(commit1), failed.fileHistoryCommits)
            assertNull(failed.fileHistoryError)
            assertEquals(GitHubError.NetworkError, failed.fileHistoryLoadMoreError)

            // Retry recovers and appends page 2
            repo.fileCommitsHandler = { page ->
                Result.success(PagedResult(listOf(commit2), page = page, hasNextPage = false))
            }
            vm.loadMoreFileHistory(owner = "octocat", repo = "hello", ref = "main")
            val recovered = vm.uiState.value
            assertFalse(recovered.isLoadingMoreFileHistory)
            assertNull(recovered.fileHistoryError)
            assertNull(recovered.fileHistoryLoadMoreError)
            assertEquals(listOf(commit1, commit2), recovered.fileHistoryCommits)
            assertFalse(recovered.fileHistoryHasMore)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun filterAndRankFilePaths_matchesReferenceFullSortAcrossRankingTiersAndMixedCase() {
        val paths =
            listOf(
                "README.md",
                "docs/readme.md",
                "app/src/MainActivity.kt",
                "feature/repo/RepoCodeScreen.kt",
                "feature/repo/RepoCodePowerViewModel.kt",
                "feature/repo/RepoCodePowerViewModelTest.kt",
                "feature/repo/MyRepoCodeHelper.kt",
                "core/data/RepoMetadata.kt",
                "core/network/RepositoryApi.kt",
                "scripts/rc_power_vm.py",
                "a/b/c/CodeScreen.kt",
                "z/y/x/CodeScreen.kt",
                "CodeScreen.kt",
                "UPPER/CASE/Path/FileName.KT",
                "nested/dir/sub/other.txt",
            )
        val indexed = indexFilePaths(paths)

        val queries =
            listOf(
                "codescreen.kt",
                "CodeScreen",
                "  REPO  ",
                "repocode",
                "rcvm",
                "filename.kt",
                "readme.md",
                "UPPER/CASE",
                "nonexistent_xyz_123",
            )

        for (query in queries) {
            for (limit in listOf(1, 3, 5, 10, 100)) {
                val expected = referenceFilterAndRankFilePaths(paths, query, limit)
                val actual = filterAndRankFilePaths(indexed, query, limit)
                assertEquals(
                    "Parity mismatch for query='$query', limit=$limit",
                    expected,
                    actual,
                )
            }
        }
    }

    @Test
    fun filterAndRankFilePaths_tieBreakingByScoreThenLengthThenLexicographicalPath() {
        val paths =
            listOf(
                "b/foo.kt",
                "a/foo.kt",
                "aa/foo.kt",
                "c/foo.kt",
                "foo.kt",
                "ab/foo.kt",
                "a/b/foo.kt",
            )
        val indexed = indexFilePaths(paths)

        val expected =
            listOf(
                "foo.kt", // score 0, len 6
                "a/foo.kt", // score 0, len 8, "a/..."
                "b/foo.kt", // score 0, len 8, "b/..."
                "c/foo.kt", // score 0, len 8, "c/..."
                "aa/foo.kt", // score 0, len 9, "aa/..."
                "ab/foo.kt", // score 0, len 9, "ab/..."
                "a/b/foo.kt", // score 0, len 10
            )

        assertEquals(expected, filterAndRankFilePaths(indexed, "foo.kt", limit = 10))
        assertEquals(expected.take(3), filterAndRankFilePaths(indexed, "foo.kt", limit = 3))
        assertEquals(
            referenceFilterAndRankFilePaths(paths, "foo.kt", limit = 4),
            filterAndRankFilePaths(indexed, "foo.kt", limit = 4),
        )
    }

    @Test
    fun filterAndRankFilePaths_handlesBlankQueriesAndLimitBoundaries() {
        val paths = listOf("a/First.kt", "b/Second.kt", "c/Third.kt")
        val indexed = indexFilePaths(paths)

        // Blank & whitespace queries preserve input order up to limit
        assertEquals(paths, filterAndRankFilePaths(indexed, "", limit = 10))
        assertEquals(paths.take(2), filterAndRankFilePaths(indexed, "   ", limit = 2))

        // Limit <= 0 returns emptyList without throwing
        assertEquals(emptyList<String>(), filterAndRankFilePaths(indexed, "first", limit = 0))
        assertEquals(emptyList<String>(), filterAndRankFilePaths(indexed, "first", limit = -5))
        assertEquals(emptyList<String>(), filterAndRankFilePaths(indexed, "", limit = 0))
        assertEquals(emptyList<String>(), filterAndRankFilePaths(emptyList(), "first", limit = 10))

        // Limit boundaries around total matches (3)
        assertEquals(1, filterAndRankFilePaths(indexed, ".kt", limit = 1).size)
        assertEquals(2, filterAndRankFilePaths(indexed, ".kt", limit = 2).size)
        assertEquals(3, filterAndRankFilePaths(indexed, ".kt", limit = 3).size)
        assertEquals(3, filterAndRankFilePaths(indexed, ".kt", limit = 50).size)
    }

    @Test
    fun filterAndRankFilePaths_benchmark50kPathsShowsSpeedupWithExactParity() {
        val syntheticPaths = buildSyntheticPaths(50_000)
        val indexedPaths = indexFilePaths(syntheticPaths)
        val queries =
            listOf(
                "RepoCodePowerViewModel.kt",
                "viewmodel",
                "screen",
                "feature/module_12",
                "rcpvm",
                "kt",
            )

        // Warmup both implementations
        for (query in queries) {
            val expected = referenceFilterAndRankFilePaths(syntheticPaths, query, limit = 100)
            val actual = filterAndRankFilePaths(indexedPaths, query, limit = 100)
            assertEquals("Parity mismatch on 50k dataset for query='$query'", expected, actual)
        }

        val iterations = 3
        var baselineNs = 0L
        var optimizedNs = 0L

        repeat(iterations) {
            baselineNs +=
                measureNanoTime {
                    for (query in queries) {
                        referenceFilterAndRankFilePaths(syntheticPaths, query, limit = 100)
                    }
                }
            optimizedNs +=
                measureNanoTime {
                    for (query in queries) {
                        filterAndRankFilePaths(indexedPaths, query, limit = 100)
                    }
                }
        }

        val baselineMs = baselineNs / 1_000_000.0
        val optimizedMs = optimizedNs / 1_000_000.0
        val speedup = baselineMs / optimizedMs
        println(
            "CodeFinder 50k benchmark (${queries.size * iterations} queries): " +
                "baseline=${"%.1f".format(baselineMs)}ms, " +
                "optimized=${"%.1f".format(optimizedMs)}ms, " +
                "speedup=${"%.2f".format(speedup)}x",
        )
        assertTrue(
            "Expected optimized indexed top-K heap (${"%.1f".format(optimizedMs)}ms) " +
                "to be faster than baseline unindexed full sort (${"%.1f".format(baselineMs)}ms)",
            optimizedNs < baselineNs,
        )
    }

    private fun buildSyntheticPaths(count: Int): List<String> {
        val prefixes = arrayOf("feature", "core", "app", "shared", "internal")
        val components =
            arrayOf(
                "RepoCodeScreen.kt",
                "RepoCodePowerViewModel.kt",
                "MainViewModel.kt",
                "RepositoryImpl.kt",
                "NetworkClient.kt",
                "UiState.kt",
                "README.md",
                "Config.json",
            )
        return List(count) { i ->
            val prefix = prefixes[i % prefixes.size]
            val module = "module_${i % 40}"
            val pkg = "pkg_${(i / 40) % 25}"
            val file =
                if (i % 17 == 0) {
                    components[i % components.size]
                } else {
                    "File_${i}_${components[i % components.size]}"
                }
            "$prefix/$module/src/main/kotlin/$pkg/$file"
        }
    }

    /**
     * Reference implementation matching the original unindexed full-sort algorithm.
     */
    private fun referenceFilterAndRankFilePaths(
        paths: List<String>,
        rawQuery: String,
        limit: Int = 100,
    ): List<String> {
        if (limit <= 0) return emptyList()
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return paths.take(limit)

        val scored = ArrayList<Pair<Int, String>>(minOf(paths.size, limit * 2))
        for (path in paths) {
            val score = referenceFuzzyPathScore(path = path, queryLower = query)
            if (score >= 0) {
                scored.add(score to path)
            }
        }
        scored.sortWith(compareBy<Pair<Int, String>> { it.first }.thenBy { it.second.length }.thenBy { it.second })
        return scored.take(limit).map { it.second }
    }

    private fun referenceFuzzyPathScore(
        path: String,
        queryLower: String,
    ): Int {
        val pathLower = path.lowercase()
        val fileNameLower = pathLower.substringAfterLast('/')
        return when {
            fileNameLower == queryLower -> 0
            fileNameLower.startsWith(queryLower) -> 10 + (fileNameLower.length - queryLower.length)
            fileNameLower.contains(queryLower) -> 100 + fileNameLower.indexOf(queryLower)
            pathLower.contains(queryLower) -> 300 + pathLower.indexOf(queryLower)
            else -> {
                var qi = 0
                var gaps = 0
                var lastMatch = -1
                for (i in pathLower.indices) {
                    if (pathLower[i] == queryLower[qi]) {
                        if (lastMatch >= 0 && i > lastMatch + 1) {
                            gaps += (i - lastMatch - 1)
                        }
                        lastMatch = i
                        qi++
                        if (qi == queryLower.length) {
                            return 600 + gaps
                        }
                    }
                }
                -1
            }
        }
    }

    private class FakeRepoPowerRepository(
        private val upsertDeferred: CompletableDeferred<Result<String>>? = null,
        private val fileTreePaths: List<String> = emptyList(),
        private val createBranchResult: Result<Unit> = Result.success(Unit),
        var fileCommitsHandler: (page: Int) -> Result<PagedResult<CommitSummary>> = { page ->
            Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        },
    ) : LitHubRepository by unimplementedRepo {
        override suspend fun getRepoDirectoryContents(
            owner: String,
            repo: String,
            path: String,
            ref: String?,
        ): Result<List<RepoContentItem>> = Result.success(emptyList())

        override suspend fun createBranch(
            owner: String,
            repo: String,
            newBranchName: String,
            fromBranch: String,
        ): Result<Unit> = createBranchResult

        override suspend fun getRepoFileTree(
            owner: String,
            repo: String,
            ref: String,
        ): Result<List<String>> = Result.success(fileTreePaths)

        override suspend fun getRepoFileCommitsPaged(
            owner: String,
            repo: String,
            path: String,
            ref: String?,
            page: Int,
        ): Result<PagedResult<CommitSummary>> = fileCommitsHandler(page)

        override suspend fun upsertRepoFile(
            owner: String,
            repo: String,
            path: String,
            contentUtf8: String,
            commitMessage: String,
            branch: String,
            sha: String?,
        ): Result<String> = upsertDeferred?.await() ?: Result.success("commit-sha")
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
