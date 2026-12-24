package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoCodePowerViewModelTest {
    @Test
    fun editFileSheet_cleanDismissClosesImmediately_andRevertRestoresCleanState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = RepoCodePowerViewModel(FakeRepoPowerRepository(), customScope = scope)
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = "abc123")

            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)

            // Clean dismiss closes immediately without showing dialog
            vm.requestDismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)

            // Reopen, edit content, then revert back to original -> clean again
            vm.openEditFileSheet(path = "src/App.kt", content = "val a = 1", knownSha = "abc123")
            vm.updateEditContent("val a = 2")
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)

            vm.updateEditContent("val a = 1")
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)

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
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)

            // Request dismiss opens dialog instead of closing
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertTrue(vm.uiState.value.editSheet.showDiscardDialog)

            // Keep editing closes dialog and preserves exact unsaved text
            vm.keepEditingEditSheet()
            assertTrue(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
            assertEquals("src/New.kt", vm.uiState.value.editSheet.path)

            // Commit message, PR title, and PR body also mark dirty independently
            vm.openEditFileSheet(path = "README.md", content = "hello", knownSha = "sha1")
            vm.updateEditCommitMessage("Custom commit")
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)
            vm.updateEditCommitMessage("Update README.md")
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)

            vm.updateEditPrTitle("Custom PR")
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)
            vm.updateEditPrTitle("Update README.md")
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)

            vm.updateEditPrBody("Details")
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)
            vm.requestDismissEditSheet()
            assertTrue(vm.uiState.value.editSheet.showDiscardDialog)

            // Confirming discard closes sheet and resets dirty state
            vm.dismissEditSheet()
            assertFalse(vm.uiState.value.editSheet.isOpen)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)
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
            assertTrue(vm.uiState.value.editSheet.hasUnsavedChanges)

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
            assertFalse(vm.uiState.value.editSheet.hasUnsavedChanges)
            assertFalse(vm.uiState.value.editSheet.showDiscardDialog)
        } finally {
            scope.cancel()
        }
    }

    private class FakeRepoPowerRepository(private val upsertDeferred: CompletableDeferred<Result<String>>? = null) :
        LitHubRepository by unimplementedRepo {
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
