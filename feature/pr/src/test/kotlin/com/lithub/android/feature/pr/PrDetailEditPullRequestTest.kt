package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class PrDetailEditPullRequestTest {
    private data class UpdatePullRequestCall(
        val repoFullName: String,
        val prNumber: Int,
        val title: String?,
        val body: String?,
        val state: String?,
    )

    private class FakePrRepository(
        private val prsByNumber: MutableMap<Int, PullRequestDetail>,
        var updatePullRequestDeferred: CompletableDeferred<Result<PullRequestDetail>>? = null,
        var updatePullRequestResult: Result<PullRequestDetail>? = null,
    ) : LitHubRepository by unimplementedRepo() {
        val updateCalls = mutableListOf<UpdatePullRequestCall>()
        var timelineFetchCount = 0

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prsByNumber[number]?.copy(repoFullName = repoFullName, number = number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prsByNumber[number]?.copy(repoFullName = repoFullName, number = number)

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(null)

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> {
            timelineFetchCount += 1
            return Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun updatePullRequest(
            repoFullName: String,
            prNumber: Int,
            title: String?,
            body: String?,
            state: String?,
        ): Result<PullRequestDetail> {
            updateCalls += UpdatePullRequestCall(repoFullName, prNumber, title, body, state)
            val deferred = updatePullRequestDeferred
            val preset = updatePullRequestResult
            return when {
                deferred != null -> deferred.await()
                preset != null -> preset
                else -> {
                    val current = prsByNumber.getValue(prNumber)
                    val updated =
                        current.copy(
                            title = title ?: current.title,
                            body = body ?: current.body,
                        )
                    prsByNumber[prNumber] = updated
                    Result.success(updated)
                }
            }
        }
    }

    private class FakeAuthRepository(
        login: String = "alice",
    ) : AuthRepository by unimplementedAuth() {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private fun samplePr(
        number: Int = 42,
        title: String = "Original PR title",
        state: PrState = PrState.OPEN,
        isViewerAuthor: Boolean = false,
        viewerCanWrite: Boolean = false,
        viewerCanClose: Boolean = false,
    ): PullRequestDetail =
        PullRequestDetail(
            id = "pr-$number",
            repoFullName = "acme/lithub",
            number = number,
            title = title,
            body = "Original PR body",
            authorLogin = if (isViewerAuthor) "alice" else "bob",
            state = state,
            sourceBranch = "feat/edit-pr",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 12,
            deletions = 3,
            changedFilesCount = 2,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
            isViewerAuthor = isViewerAuthor,
            viewerCanWrite = viewerCanWrite,
            viewerCanClose = viewerCanClose,
        )

    @Test
    fun canEditPr_gatesPermissionsAcrossStates_andBlocksUnauthorizedActions() {
        val cases =
            listOf(
                samplePr(number = 1, state = PrState.OPEN, isViewerAuthor = true) to true,
                samplePr(number = 2, state = PrState.CLOSED, viewerCanWrite = true) to true,
                samplePr(number = 3, state = PrState.MERGED, viewerCanClose = true) to true,
                samplePr(number = 4, state = PrState.OPEN) to false,
                samplePr(number = 5, state = PrState.MERGED) to false,
            )
        val repo = FakePrRepository(cases.associate { it.first.number to it.first }.toMutableMap())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        try {
            cases.forEach { (pr, expectedCanEdit) ->
                vm.bind("acme/lithub", pr.number)
                assertEquals(
                    "Unexpected canEditPr for PR #${pr.number}",
                    expectedCanEdit,
                    vm.uiState.value.canEditPr,
                )
            }

            // PR #5 is unauthorized: opening or saving must be a no-op.
            vm.openEditPrSheet()
            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            vm.updateEditPrTitle("Sneaky title")
            vm.savePullRequestEdit()
            assertTrue(repo.updateCalls.isEmpty())
        } finally {
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun savePullRequestEdit_rejectsBlankTitle_beforeCallingRepository() {
        val pr = samplePr(isViewerAuthor = true)
        val repo = FakePrRepository(mutableMapOf(pr.number to pr))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", pr.number)
            vm.openEditPrSheet()
            assertTrue(vm.uiState.value.isEditPrSheetOpen)

            vm.updateEditPrTitle("   \t\n  ")
            vm.savePullRequestEdit()

            assertTrue(repo.updateCalls.isEmpty())
            assertTrue(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.isSavingPrEdit)
        } finally {
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun editPrDrafts_emitZeroUiStateUpdates_whenTyping() {
        val pr = samplePr(isViewerAuthor = true)
        val repo = FakePrRepository(mutableMapOf(pr.number to pr))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiEmissions = mutableListOf<PrDetailUiState>()
        val titleEmissions = mutableListOf<String>()
        val bodyEmissions = mutableListOf<String>()
        val dirtyEmissions = mutableListOf<Boolean>()
        val jobs =
            listOf(
                scope.launch { vm.uiState.collect { uiEmissions += it } },
                scope.launch { vm.editPrTitleDraft.collect { titleEmissions += it } },
                scope.launch { vm.editPrBodyDraft.collect { bodyEmissions += it } },
                scope.launch { vm.hasUnsavedPrEdit.collect { dirtyEmissions += it } },
            )
        try {
            vm.bind("acme/lithub", pr.number)
            vm.openEditPrSheet()
            val uiCountAfterOpen = uiEmissions.size

            vm.updateEditPrTitle("Updated")
            vm.updateEditPrTitle("Updated PR title")
            vm.updateEditPrBody("Updated body line 1")
            vm.updateEditPrBody("Updated body line 1\nline 2")

            assertEquals(uiCountAfterOpen, uiEmissions.size)
            assertEquals("Updated PR title", vm.editPrTitleDraft.value)
            assertEquals("Updated body line 1\nline 2", vm.editPrBodyDraft.value)
            assertTrue(vm.hasUnsavedPrEdit.value)
            assertTrue(titleEmissions.size >= 3)
            assertTrue(bodyEmissions.size >= 3)
            assertTrue(dirtyEmissions.last())
        } finally {
            jobs.forEach { it.cancel() }
            scope.cancel()
        }
    }

    @Test
    fun unsavedChangesGuard_promptsOnDirty_andResetsOnDiscard() {
        val pr = samplePr(viewerCanWrite = true)
        val repo = FakePrRepository(prsByNumber = mutableMapOf(pr.number to pr))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        val dirtyJob = scope.launch { vm.hasUnsavedPrEdit.collect {} }
        try {
            vm.bind("acme/lithub", pr.number)

            // Clean dismiss closes immediately without showing discard dialog.
            vm.openEditPrSheet()
            assertTrue(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.hasUnsavedPrEdit.value)
            vm.requestDismissEditPrSheet()
            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)

            // Dirty body triggers discard dialog; keepEditingPr preserves draft.
            vm.openEditPrSheet()
            vm.updateEditPrBody("Edited markdown description")
            assertTrue(vm.hasUnsavedPrEdit.value)
            vm.requestDismissEditPrSheet()
            assertTrue(vm.uiState.value.showEditPrDiscardDialog)
            assertTrue(vm.uiState.value.isEditPrSheetOpen)

            vm.keepEditingPr()
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)
            assertEquals("Edited markdown description", vm.editPrBodyDraft.value)

            // Reverting to initial body restores clean dismiss.
            vm.updateEditPrBody(pr.body)
            assertFalse(vm.hasUnsavedPrEdit.value)
            vm.requestDismissEditPrSheet()
            assertFalse(vm.uiState.value.isEditPrSheetOpen)

            // Confirming discard clears drafts and closes sheet.
            vm.openEditPrSheet()
            vm.updateEditPrTitle("Draft title")
            vm.requestDismissEditPrSheet()
            assertTrue(vm.uiState.value.showEditPrDiscardDialog)
            vm.dismissEditPrSheet()
            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)
            assertEquals("", vm.editPrTitleDraft.value)
            assertEquals("", vm.editPrBodyDraft.value)
        } finally {
            dirtyJob.cancel()
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun savePullRequestEdit_blocksDismissWhileSaving_andClearsDirtyOnSuccess() {
        val pr = samplePr(viewerCanWrite = true)
        val gate = CompletableDeferred<Result<PullRequestDetail>>()
        val repo =
            FakePrRepository(
                prsByNumber = mutableMapOf(pr.number to pr),
                updatePullRequestDeferred = gate,
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        val dirtyJob = scope.launch { vm.hasUnsavedPrEdit.collect {} }
        try {
            vm.bind("acme/lithub", pr.number)
            vm.openEditPrSheet()
            vm.updateEditPrTitle("  New title  ")
            vm.updateEditPrBody("New body")
            vm.savePullRequestEdit()
            assertTrue(vm.uiState.value.isSavingPrEdit)

            vm.requestDismissEditPrSheet()
            vm.dismissEditPrSheet()
            assertTrue(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.showEditPrDiscardDialog)

            gate.complete(Result.success(pr.copy(title = "New title", body = "New body")))
            assertFalse(vm.uiState.value.isSavingPrEdit)
            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.hasUnsavedPrEdit.value)
        } finally {
            dirtyJob.cancel()
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun savePullRequestEdit_success_updatesPrTitleAndBody_clearsDrafts_andRefreshesTimeline() {
        val pr = samplePr(isViewerAuthor = true, state = PrState.MERGED)
        val repo = FakePrRepository(mutableMapOf(pr.number to pr))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", pr.number)
            val timelineFetchesBefore = repo.timelineFetchCount

            vm.openEditPrSheet()
            vm.updateEditPrTitle("  Refined PR title  ")
            vm.updateEditPrBody("## Summary\n- Updated details")
            vm.savePullRequestEdit()

            assertEquals(1, repo.updateCalls.size)
            val call = repo.updateCalls.single()
            assertEquals("acme/lithub", call.repoFullName)
            assertEquals(42, call.prNumber)
            assertEquals("Refined PR title", call.title)
            assertEquals("## Summary\n- Updated details", call.body)
            assertNull(call.state)

            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.isSavingPrEdit)
            assertEquals(
                "Refined PR title",
                vm.uiState.value.pr
                    ?.title,
            )
            assertEquals(
                "## Summary\n- Updated details",
                vm.uiState.value.pr
                    ?.body,
            )
            assertEquals(
                UiText.StringResource(R.string.pr_updated, 42),
                vm.uiState.value.snackbarMessage,
            )
            assertNull(vm.uiState.value.snackbarError)
            assertEquals("", vm.editPrTitleDraft.value)
            assertEquals("", vm.editPrBodyDraft.value)
            assertTrue(repo.timelineFetchCount > timelineFetchesBefore)
        } finally {
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun savePullRequestEdit_failure_retainsOpenSheetAndDrafts_andSetsSnackbarError() {
        val pr = samplePr(viewerCanClose = true)
        val repo =
            FakePrRepository(
                prsByNumber = mutableMapOf(pr.number to pr),
                updatePullRequestResult = Result.failure(IOException("Network unavailable")),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        try {
            vm.bind("acme/lithub", pr.number)
            vm.openEditPrSheet()
            vm.updateEditPrTitle("Retained title")
            vm.updateEditPrBody("Retained body")
            vm.savePullRequestEdit()

            assertTrue(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.uiState.value.isSavingPrEdit)
            assertEquals("Retained title", vm.editPrTitleDraft.value)
            assertEquals("Retained body", vm.editPrBodyDraft.value)
            assertEquals(
                pr.title,
                vm.uiState.value.pr
                    ?.title,
            )
            assertEquals(
                pr.body,
                vm.uiState.value.pr
                    ?.body,
            )
            assertNotNull(vm.uiState.value.snackbarError)
            assertNull(vm.uiState.value.snackbarMessage)
        } finally {
            uiJob.cancel()
            scope.cancel()
        }
    }

    @Test
    fun bindToDifferentPr_clearsEditDraftsAndOverrides() {
        val pr1 = samplePr(number = 42, title = "PR 42", isViewerAuthor = true).copy(body = "Body 42")
        val pr2 = samplePr(number = 99, title = "PR 99", isViewerAuthor = true).copy(body = "Body 99")
        val repo = FakePrRepository(mutableMapOf(42 to pr1, 99 to pr2))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PrDetailViewModel.createForTest(repo, FakeAuthRepository(), scope)
        val uiJob = scope.launch { vm.uiState.collect {} }
        val dirtyJob = scope.launch { vm.hasUnsavedPrEdit.collect {} }
        try {
            vm.bind("acme/lithub", 42)
            vm.openEditPrSheet()
            vm.updateEditPrTitle("Unsaved 42 title")
            vm.updateEditPrBody("Unsaved 42 body")
            assertTrue(vm.hasUnsavedPrEdit.value)

            vm.bind("acme/lithub", 99)

            assertFalse(vm.uiState.value.isEditPrSheetOpen)
            assertFalse(vm.hasUnsavedPrEdit.value)
            assertEquals("", vm.editPrTitleDraft.value)
            assertEquals("", vm.editPrBodyDraft.value)
            assertEquals(
                "PR 99",
                vm.uiState.value.pr
                    ?.title,
            )
            assertEquals(
                "Body 99",
                vm.uiState.value.pr
                    ?.body,
            )
        } finally {
            dirtyJob.cancel()
            uiJob.cancel()
            scope.cancel()
        }
    }
}

private fun unimplementedRepo(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository

private fun unimplementedAuth(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected auth call: ${method.name}")
    } as AuthRepository
