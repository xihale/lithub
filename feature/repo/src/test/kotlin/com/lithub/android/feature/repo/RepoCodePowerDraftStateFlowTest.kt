package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.PagedResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class RepoCodePowerDraftStateFlowTest {
    private class FakeDraftRepo(
        var addCommitCommentResult: Result<CommitCommentItem> =
            Result.success(
                CommitCommentItem(
                    id = 101L,
                    authorLogin = "octocat",
                    authorAvatarUrl = "",
                    body = "LGTM",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            ),
        var searchCodeResult: Result<PagedResult<CodeSearchMatch>> =
            Result.success(
                PagedResult(
                    items =
                        listOf(
                            CodeSearchMatch(
                                id = "m-1",
                                repoFullName = "octocat/hello",
                                filePath = "src/App.kt",
                                lineNumber = 1,
                                matchedLine = "fun main() {}",
                                matchToken = "main",
                                language = "kotlin",
                            ),
                        ),
                    page = 1,
                    hasNextPage = false,
                ),
            ),
        var upsertDeferred: CompletableDeferred<Result<String>>? = null,
    ) : LitHubRepository by unimplementedDraftRepo() {
        var lastCodeSearchQuery: String? = null
        var lastUpsertedContent: String? = null
        var lastUpsertedCommitMessage: String? = null

        override suspend fun searchCodePaged(
            query: String,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<CodeSearchMatch>> {
            lastCodeSearchQuery = query
            return searchCodeResult
        }

        override suspend fun getCommitComments(
            owner: String,
            repo: String,
            sha: String,
        ): Result<List<CommitCommentItem>> = Result.success(emptyList())

        override suspend fun addCommitComment(
            owner: String,
            repo: String,
            sha: String,
            body: String,
            path: String?,
            line: Int?,
        ): Result<CommitCommentItem> = addCommitCommentResult

        override suspend fun upsertRepoFile(
            owner: String,
            repo: String,
            path: String,
            contentUtf8: String,
            commitMessage: String,
            branch: String,
            sha: String?,
        ): Result<String> {
            lastUpsertedContent = contentUtf8
            lastUpsertedCommitMessage = commitMessage
            return upsertDeferred?.await() ?: Result.success("new-sha")
        }
    }

    private class TestHarness(
        val repo: FakeDraftRepo,
        val vm: RepoCodePowerViewModel,
        val scope: CoroutineScope,
    ) {
        val uiStateEmissions = mutableListOf<RepoCodePowerUiState>()
        val fileQueryEmissions = mutableListOf<String>()
        val codeQueryEmissions = mutableListOf<String>()
        val commitCommentDraftEmissions = mutableListOf<String>()
        val hasCommitCommentDraftEmissions = mutableListOf<Boolean>()
        val editPathEmissions = mutableListOf<String>()
        val editContentEmissions = mutableListOf<String>()
        val editCommitMessageEmissions = mutableListOf<String>()
        val editNewBranchNameEmissions = mutableListOf<String>()
        val editPrTitleEmissions = mutableListOf<String>()
        val editPrBodyEmissions = mutableListOf<String>()
        val hasUnsavedEditChangesEmissions = mutableListOf<Boolean>()

        private val jobs: List<Job> =
            listOf(
                scope.launch { vm.uiState.collect { uiStateEmissions += it } },
                scope.launch { vm.fileQuery.collect { fileQueryEmissions += it } },
                scope.launch { vm.codeQuery.collect { codeQueryEmissions += it } },
                scope.launch { vm.commitCommentDraft.collect { commitCommentDraftEmissions += it } },
                scope.launch { vm.hasCommitCommentDraft.collect { hasCommitCommentDraftEmissions += it } },
                scope.launch { vm.editPath.collect { editPathEmissions += it } },
                scope.launch { vm.editContent.collect { editContentEmissions += it } },
                scope.launch { vm.editCommitMessage.collect { editCommitMessageEmissions += it } },
                scope.launch { vm.editNewBranchName.collect { editNewBranchNameEmissions += it } },
                scope.launch { vm.editPrTitle.collect { editPrTitleEmissions += it } },
                scope.launch { vm.editPrBody.collect { editPrBodyEmissions += it } },
                scope.launch { vm.hasUnsavedEditChanges.collect { hasUnsavedEditChangesEmissions += it } },
            )

        fun close() {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    private fun createHarness(repo: FakeDraftRepo = FakeDraftRepo()): TestHarness {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = RepoCodePowerViewModel(repository = repo, customScope = scope)
        return TestHarness(repo = repo, vm = vm, scope = scope)
    }

    @Test
    fun typing50CharactersInAll9Inputs_emitsZeroUiStateUpdates() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "src")

            val baselineUiEmissions = h.uiStateEmissions.size
            val baselineFileQuery = h.fileQueryEmissions.size
            val baselineCodeQuery = h.codeQueryEmissions.size
            val baselineComment = h.commitCommentDraftEmissions.size
            val baselinePath = h.editPathEmissions.size
            val baselineContent = h.editContentEmissions.size
            val baselineCommitMsg = h.editCommitMessageEmissions.size
            val baselineBranch = h.editNewBranchNameEmissions.size
            val baselinePrTitle = h.editPrTitleEmissions.size
            val baselinePrBody = h.editPrBodyEmissions.size

            val keystrokes = 50
            repeat(keystrokes) { i ->
                val text = "x".repeat(i + 1)
                vm.setFileQuery(text)
                vm.setCodeQuery(text)
                vm.updateCommitCommentDraft(text)
                vm.updateEditPath("src/file_$i.kt")
                vm.updateEditContent(text)
                vm.updateEditCommitMessage("msg $i")
                vm.updateEditNewBranchName("branch-$i")
                vm.updateEditPrTitle("pr $i")
                vm.updateEditPrBody("body $i")
            }

            // Before this refactor, 50 keystrokes per input emitted 50 root uiState updates each (450 total).
            // With isolated StateFlows, root uiState emits 0 updates across all 9 inputs.
            assertEquals(baselineUiEmissions, h.uiStateEmissions.size)
            assertEquals(keystrokes, h.fileQueryEmissions.size - baselineFileQuery)
            assertEquals(keystrokes, h.codeQueryEmissions.size - baselineCodeQuery)
            assertEquals(keystrokes, h.commitCommentDraftEmissions.size - baselineComment)
            assertEquals(keystrokes, h.editPathEmissions.size - baselinePath)
            assertEquals(keystrokes, h.editContentEmissions.size - baselineContent)
            assertEquals(keystrokes, h.editNewBranchNameEmissions.size - baselineBranch)
            assertEquals(keystrokes, h.editPrBodyEmissions.size - baselinePrBody)
            assertTrue(h.editCommitMessageEmissions.size - baselineCommitMsg >= keystrokes)
            assertTrue(h.editPrTitleEmissions.size - baselinePrTitle >= keystrokes)
        } finally {
            h.close()
        }
    }

    @Test
    fun typingWhenEditErrorActive_clearsErrorOnceThenEmitsZeroUiStateUpdates() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "")
            // Trigger validation error on empty path
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertNotNull(vm.uiState.value.editSheet.errorMessage)

            val uiCountAfterError = h.uiStateEmissions.size
            // First keystroke clears errorMessage -> exactly 1 uiState emission
            vm.updateEditContent("a")
            assertNull(vm.uiState.value.editSheet.errorMessage)
            assertEquals(uiCountAfterError + 1, h.uiStateEmissions.size)

            // Subsequent 49 keystrokes emit 0 uiState updates
            repeat(49) { i ->
                vm.updateEditContent("a" + "b".repeat(i + 1))
            }
            assertEquals(uiCountAfterError + 1, h.uiStateEmissions.size)
        } finally {
            h.close()
        }
    }

    @Test
    fun typingWhenCommitCommentErrorActive_clearsErrorOnceThenEmitsZeroUiStateUpdates() {
        val repo =
            FakeDraftRepo(
                addCommitCommentResult = Result.failure(IOException("network error")),
            )
        val h = createHarness(repo)
        try {
            val vm = h.vm
            vm.loadCommitComments(owner = "octocat", repo = "hello", sha = "abc123")
            vm.updateCommitCommentDraft("initial")
            vm.submitCommitComment(owner = "octocat", repo = "hello", sha = "abc123")
            assertEquals(GitHubError.NetworkError, vm.uiState.value.commitCommentError)

            val uiCountAfterError = h.uiStateEmissions.size
            // First keystroke clears commitCommentError -> exactly 1 uiState emission
            vm.updateCommitCommentDraft("initial!")
            assertNull(vm.uiState.value.commitCommentError)
            assertEquals(uiCountAfterError + 1, h.uiStateEmissions.size)

            // Subsequent 49 keystrokes emit 0 uiState updates
            repeat(49) { i ->
                vm.updateCommitCommentDraft("initial!" + "x".repeat(i + 1))
            }
            assertEquals(uiCountAfterError + 1, h.uiStateEmissions.size)
        } finally {
            h.close()
        }
    }

    @Test
    fun hasCommitCommentDraft_emitsOnlyOnBlankNonBlankTransitions_andResetsOnSubmit() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.loadCommitComments(owner = "octocat", repo = "hello", sha = "abc123")
            assertEquals(listOf(false), h.hasCommitCommentDraftEmissions)

            // Whitespace stays blank -> no emission
            vm.updateCommitCommentDraft("   ")
            assertEquals(listOf(false), h.hasCommitCommentDraftEmissions)

            // Non-blank flips to true once; typing more characters does not re-emit
            vm.updateCommitCommentDraft("H")
            vm.updateCommitCommentDraft("He")
            vm.updateCommitCommentDraft("Hello")
            assertEquals(listOf(false, true), h.hasCommitCommentDraftEmissions)

            // Back to whitespace flips to false once
            vm.updateCommitCommentDraft("   ")
            vm.updateCommitCommentDraft("")
            assertEquals(listOf(false, true, false), h.hasCommitCommentDraftEmissions)

            // Type again and submit -> clears draft and flips hasCommitCommentDraft to false
            vm.updateCommitCommentDraft("Nice commit")
            assertEquals(listOf(false, true, false, true), h.hasCommitCommentDraftEmissions)

            vm.submitCommitComment(owner = "octocat", repo = "hello", sha = "abc123")
            assertEquals("", vm.commitCommentDraft.value)
            assertFalse(vm.hasCommitCommentDraft.value)
            assertEquals(listOf(false, true, false, true, false), h.hasCommitCommentDraftEmissions)
        } finally {
            h.close()
        }
    }

    @Test
    fun hasUnsavedEditChanges_excludesNewBranchName_andTracksCreateEditDeleteModes() {
        val h = createHarness()
        try {
            val vm = h.vm

            // EDIT mode: newBranchName does not flip dirty state
            vm.openEditFileSheet(path = "README.md", content = "hello", knownSha = "sha1")
            assertFalse(vm.hasUnsavedEditChanges.value)
            vm.updateEditNewBranchName("feature/custom-branch")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Content edit flips dirty; revert flips clean
            vm.updateEditContent("hello world")
            assertTrue(vm.hasUnsavedEditChanges.value)
            vm.updateEditContent("hello")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // DELETE mode: clean on open, dirty on commitMessage edit, clean on revert
            vm.openDeleteFileSheet(path = "README.md", knownSha = "sha1")
            assertFalse(vm.hasUnsavedEditChanges.value)
            vm.updateEditCommitMessage("Remove obsolete README")
            assertTrue(vm.hasUnsavedEditChanges.value)
            vm.updateEditCommitMessage("Delete README.md")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // CREATE mode: path edit flips dirty, dismiss resets all drafts
            vm.openCreateFileSheet(currentDirectory = "docs")
            assertFalse(vm.hasUnsavedEditChanges.value)
            vm.updateEditPath("docs/guide.md")
            assertTrue(vm.hasUnsavedEditChanges.value)

            vm.dismissEditSheet()
            assertFalse(vm.hasUnsavedEditChanges.value)
            assertEquals("", vm.editPath.value)
            assertEquals("", vm.editContent.value)
            assertEquals("", vm.editCommitMessage.value)
            assertEquals("", vm.editNewBranchName.value)
            assertEquals("", vm.editPrTitle.value)
            assertEquals("", vm.editPrBody.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun updateEditPath_preservesCreateAutoFillRulesAndRespectsCustomOverrides() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "src")

            vm.updateEditPath("src/Foo.kt")
            assertEquals("Create Foo.kt", vm.editCommitMessage.value)
            assertEquals("Create Foo.kt", vm.editPrTitle.value)

            // Updating path again keeps auto-updating messages starting with "Create "
            vm.updateEditPath("src/Bar.kt")
            assertEquals("Create Bar.kt", vm.editCommitMessage.value)
            assertEquals("Create Bar.kt", vm.editPrTitle.value)

            // Trailing slash (blank filename) clears auto-generated messages
            vm.updateEditPath("src/")
            assertEquals("", vm.editCommitMessage.value)
            assertEquals("", vm.editPrTitle.value)

            // Custom commit message and PR title are NOT overwritten by subsequent path edits
            vm.updateEditCommitMessage("Add initial module")
            vm.updateEditPrTitle("Initial PR")
            vm.updateEditPath("src/Baz.kt")
            assertEquals("Add initial module", vm.editCommitMessage.value)
            assertEquals("Initial PR", vm.editPrTitle.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun searchCodeInRepo_readsIsolatedCodeQuery() {
        val repo = FakeDraftRepo()
        val h = createHarness(repo)
        try {
            val vm = h.vm
            vm.setCodeQuery("  RepoCodePower  ")
            vm.searchCodeInRepo(owner = "octocat", repo = "hello")

            assertEquals("RepoCodePower repo:octocat/hello", repo.lastCodeSearchQuery)
            assertEquals(1, vm.uiState.value.codeMatches.size)
            assertTrue(vm.uiState.value.hasSearchedCode)
        } finally {
            h.close()
        }
    }
}

private fun unimplementedDraftRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository
