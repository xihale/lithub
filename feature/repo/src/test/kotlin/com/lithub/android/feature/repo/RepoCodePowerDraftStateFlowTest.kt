package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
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
                    id = 1L,
                    authorLogin = "octocat",
                    authorAvatarUrl = "",
                    body = "LGTM",
                    createdAt = "2026-01-01T00:00:00Z",
                    path = null,
                    line = null,
                ),
            ),
        var commitCommentsResult: Result<List<CommitCommentItem>> = Result.success(emptyList()),
        var upsertResult: Result<String> = Result.success("new-sha"),
        var deleteResult: Result<Unit> = Result.success(Unit),
        var createBranchResult: Result<Unit> = Result.success(Unit),
        var createPrResult: Result<PullRequestDetail> =
            Result.success(
                PullRequestDetail(
                    id = "pr-42",
                    repoFullName = "octocat/hello",
                    number = 42,
                    title = "Update file",
                    body = "",
                    authorLogin = "octocat",
                    state = PrState.OPEN,
                    sourceBranch = "patch-0001",
                    targetBranch = "main",
                    createdAtRelative = "just now",
                    additions = 1,
                    deletions = 0,
                    changedFilesCount = 1,
                    checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PASSING),
                ),
            ),
    ) : LitHubRepository by unimplementedDraftRepo() {
        var lastUpsertPath: String? = null
        var lastUpsertContent: String? = null
        var lastUpsertMessage: String? = null
        var lastUpsertBranch: String? = null
        var lastPrTitle: String? = null
        var lastPrBody: String? = null
        var lastCommitCommentBody: String? = null

        override suspend fun getCommitComments(
            owner: String,
            repo: String,
            sha: String,
        ): Result<List<CommitCommentItem>> = commitCommentsResult

        override suspend fun addCommitComment(
            owner: String,
            repo: String,
            sha: String,
            body: String,
            path: String?,
            line: Int?,
        ): Result<CommitCommentItem> {
            lastCommitCommentBody = body
            return addCommitCommentResult
        }

        override suspend fun createBranch(
            owner: String,
            repo: String,
            newBranchName: String,
            fromBranch: String,
        ): Result<Unit> = createBranchResult

        override suspend fun upsertRepoFile(
            owner: String,
            repo: String,
            path: String,
            contentUtf8: String,
            commitMessage: String,
            branch: String,
            sha: String?,
        ): Result<String> {
            lastUpsertPath = path
            lastUpsertContent = contentUtf8
            lastUpsertMessage = commitMessage
            lastUpsertBranch = branch
            return upsertResult
        }

        override suspend fun deleteRepoFile(
            owner: String,
            repo: String,
            path: String,
            commitMessage: String,
            branch: String,
            sha: String,
        ): Result<Unit> = deleteResult

        override suspend fun createPullRequest(
            owner: String,
            repo: String,
            title: String,
            body: String?,
            head: String,
            base: String,
            draft: Boolean,
        ): Result<PullRequestDetail> {
            lastPrTitle = title
            lastPrBody = body
            return createPrResult
        }
    }

    private class Harness(
        val repo: FakeDraftRepo,
        val vm: RepoCodePowerViewModel,
        val scope: CoroutineScope,
    ) {
        val uiStateEmissions = mutableListOf<RepoCodePowerUiState>()
        val hasCommitCommentDraftEmissions = mutableListOf<Boolean>()
        val hasUnsavedEditChangesEmissions = mutableListOf<Boolean>()

        private val jobs: List<Job> =
            listOf(
                scope.launch { vm.uiState.collect { uiStateEmissions += it } },
                scope.launch { vm.hasCommitCommentDraft.collect { hasCommitCommentDraftEmissions += it } },
                scope.launch { vm.hasUnsavedEditChanges.collect { hasUnsavedEditChangesEmissions += it } },
            )

        fun close() {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    private fun createHarness(repo: FakeDraftRepo = FakeDraftRepo()): Harness {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = RepoCodePowerViewModel(repo, customScope = scope)
        return Harness(repo = repo, vm = vm, scope = scope)
    }

    private fun type50Chars(
        prefix: String = "",
        setter: (String) -> Unit,
    ) {
        var acc = prefix
        repeat(50) { i ->
            acc += ('a' + (i % 26))
            setter(acc)
        }
    }

    @Test
    fun typing50CharsInEachIsolatedTextInput_emitsZeroUiStateUpdates() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "src")
            val baselineUiEmissions = h.uiStateEmissions.size

            type50Chars { vm.setFileQuery(it) }
            assertEquals(50, vm.fileQuery.value.length)
            type50Chars { vm.setCodeQuery(it) }
            assertEquals(50, vm.codeQuery.value.length)
            type50Chars(prefix = "src/") { vm.updateEditPath(it) }
            assertEquals(54, vm.editPath.value.length)
            type50Chars { vm.updateEditContent(it) }
            assertEquals(50, vm.editContent.value.length)
            type50Chars { vm.updateEditCommitMessage(it) }
            assertEquals(50, vm.editCommitMessage.value.length)
            type50Chars { vm.updateEditNewBranchName(it) }
            assertEquals(50, vm.editNewBranchName.value.length)
            type50Chars { vm.updateEditPrTitle(it) }
            assertEquals(50, vm.editPrTitle.value.length)
            type50Chars { vm.updateEditPrBody(it) }
            assertEquals(50, vm.editPrBody.value.length)
            type50Chars { vm.updateCommitCommentDraft(it) }
            assertEquals(50, vm.commitCommentDraft.value.length)

            assertEquals(baselineUiEmissions, h.uiStateEmissions.size)
        } finally {
            h.close()
        }
    }

    @Test
    fun editSheetErrorClearsOnceOnFirstKeystroke_andSubsequentKeystrokesEmitZeroUiStateUpdates() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "")
            // Trigger validation error: empty path
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, _, _ -> }
            assertNotNull(vm.uiState.value.editSheet.errorMessage)

            val beforeFirstKey = h.uiStateEmissions.size
            vm.updateEditPath("a")
            assertNull(vm.uiState.value.editSheet.errorMessage)
            assertEquals(beforeFirstKey + 1, h.uiStateEmissions.size)

            // Subsequent keystrokes emit 0 uiState updates
            val afterClear = h.uiStateEmissions.size
            vm.updateEditPath("ab")
            vm.updateEditContent("hello")
            vm.updateEditCommitMessage("msg")
            vm.updateEditNewBranchName("feat")
            vm.updateEditPrTitle("title")
            vm.updateEditPrBody("body")
            assertEquals(afterClear, h.uiStateEmissions.size)
        } finally {
            h.close()
        }
    }

    @Test
    fun commitCommentErrorClearsOnceOnFirstKeystroke_andSubsequentKeystrokesEmitZeroUiStateUpdates() {
        val repo = FakeDraftRepo(addCommitCommentResult = Result.failure(IOException("network down")))
        val h = createHarness(repo)
        try {
            val vm = h.vm
            vm.loadCommitComments(owner = "octocat", repo = "hello", sha = "abc123")
            vm.updateCommitCommentDraft("Nice commit!")
            vm.submitCommitComment(owner = "octocat", repo = "hello", sha = "abc123")
            assertNotNull(vm.uiState.value.commitCommentError)

            val beforeFirstKey = h.uiStateEmissions.size
            vm.updateCommitCommentDraft("Nice commit!!")
            assertNull(vm.uiState.value.commitCommentError)
            assertEquals(beforeFirstKey + 1, h.uiStateEmissions.size)

            val afterClear = h.uiStateEmissions.size
            repeat(10) { i ->
                vm.updateCommitCommentDraft("Nice commit!!$i")
            }
            assertEquals(afterClear, h.uiStateEmissions.size)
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

            // Whitespace-only stays false -> no new emission
            vm.updateCommitCommentDraft("   ")
            assertEquals(listOf(false), h.hasCommitCommentDraftEmissions)

            // First non-blank flips to true once
            vm.updateCommitCommentDraft("h")
            vm.updateCommitCommentDraft("he")
            vm.updateCommitCommentDraft("hello")
            assertEquals(listOf(false, true), h.hasCommitCommentDraftEmissions)

            // Back to blank flips to false once
            vm.updateCommitCommentDraft("")
            vm.updateCommitCommentDraft("  ")
            assertEquals(listOf(false, true, false), h.hasCommitCommentDraftEmissions)

            // Type again and submit -> clears draft and flips back to false
            vm.updateCommitCommentDraft("Ship it")
            assertEquals(listOf(false, true, false, true), h.hasCommitCommentDraftEmissions)

            vm.submitCommitComment(owner = "octocat", repo = "hello", sha = "abc123")
            assertEquals("Ship it", h.repo.lastCommitCommentBody)
            assertEquals("", vm.commitCommentDraft.value)
            assertEquals(listOf(false, true, false, true, false), h.hasCommitCommentDraftEmissions)
        } finally {
            h.close()
        }
    }

    @Test
    fun createMode_updateEditPathAutoFillsCommitMessageAndPrTitle_andExcludesNewBranchNameFromDirty() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openCreateFileSheet(currentDirectory = "src")
            assertEquals("src/", vm.editPath.value)
            assertEquals("", vm.editCommitMessage.value)
            assertEquals("", vm.editPrTitle.value)
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Changing newBranchName alone does NOT mark unsaved changes
            vm.updateEditNewBranchName("custom-branch")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Typing path in CREATE mode auto-fills commitMessage and prTitle
            vm.updateEditPath("src/Foo.kt")
            assertEquals("Create Foo.kt", vm.editCommitMessage.value)
            assertEquals("Create Foo.kt", vm.editPrTitle.value)
            assertTrue(vm.hasUnsavedEditChanges.value)

            // Updating path again keeps auto-filling while prefix is "Create "
            vm.updateEditPath("src/Bar.kt")
            assertEquals("Create Bar.kt", vm.editCommitMessage.value)
            assertEquals("Create Bar.kt", vm.editPrTitle.value)

            // Custom commitMessage is preserved when path changes, while prTitle still auto-fills
            vm.updateEditCommitMessage("Add custom file")
            vm.updateEditPath("src/Baz.kt")
            assertEquals("Add custom file", vm.editCommitMessage.value)
            assertEquals("Add custom file", vm.editPrTitle.value)

            // Custom prTitle is also preserved
            vm.updateEditPrTitle("My PR title")
            vm.updateEditPath("src/Qux.kt")
            assertEquals("Add custom file", vm.editCommitMessage.value)
            assertEquals("My PR title", vm.editPrTitle.value)

            // Submitting PR reads isolated draft flows accurately
            vm.updateEditCommitTarget(FileCommitTarget.NEW_BRANCH_PR)
            vm.updateEditContent("class Qux")
            vm.updateEditPrBody("PR details")
            var completedPath: String? = null
            vm.submitFileEdit(owner = "octocat", repo = "hello", baseBranch = "main") { _, path, _ ->
                completedPath = path
            }
            assertEquals("src/Qux.kt", completedPath)
            assertEquals("class Qux", h.repo.lastUpsertContent)
            assertEquals("Add custom file", h.repo.lastUpsertMessage)
            assertEquals("custom-branch", h.repo.lastUpsertBranch)
            assertEquals("My PR title", h.repo.lastPrTitle)
            assertEquals("PR details", h.repo.lastPrBody)
            assertFalse(vm.uiState.value.editSheet.isOpen)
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
    fun deleteMode_tracksDirtyChangesAndResetsCleanlyOnDismiss() {
        val h = createHarness()
        try {
            val vm = h.vm
            vm.openDeleteFileSheet(path = "docs/old.md", knownSha = "sha99")
            assertEquals("docs/old.md", vm.editPath.value)
            assertEquals("Delete old.md", vm.editCommitMessage.value)
            assertEquals("Delete old.md", vm.editPrTitle.value)
            assertFalse(vm.hasUnsavedEditChanges.value)

            // newBranchName excluded from dirty tracking
            vm.updateEditNewBranchName("cleanup-docs")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Editing commit message marks dirty, reverting restores clean
            vm.updateEditCommitMessage("Remove deprecated doc")
            assertTrue(vm.hasUnsavedEditChanges.value)

            vm.updateEditCommitMessage("Delete old.md")
            assertFalse(vm.hasUnsavedEditChanges.value)

            // Clean dismiss closes immediately
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.hasUnsavedEditChanges.value)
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
