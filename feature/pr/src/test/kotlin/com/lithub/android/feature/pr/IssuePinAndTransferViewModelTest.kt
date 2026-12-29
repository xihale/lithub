package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TransferableRepo
import com.lithub.android.core.model.TransferredIssue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class IssuePinAndTransferViewModelTest {
    @Test
    fun pinAndUnpinIssue_togglePinnedStateAndSetSnackbar() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo = FakePinTransferRepository(currentIssue = sampleIssue(isPinned = false))
        val vm = IssueDetailViewModel(repository = repo, authRepository = FakeAuthRepository(), externalScope = scope)
        try {
            vm.bind("xihale", "lithub", 412)
            assertFalse(
                vm.uiState.value.issue!!
                    .isPinned,
            )

            vm.pinIssue()
            assertEquals(1, repo.pinCalls)
            assertTrue(
                vm.uiState.value.issue!!
                    .isPinned,
            )
            assertNotNull(vm.uiState.value.snackbar)

            vm.unpinIssue()
            assertEquals(1, repo.unpinCalls)
            assertFalse(
                vm.uiState.value.issue!!
                    .isPinned,
            )
            assertNotNull(vm.uiState.value.snackbar)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pinIssue_surfacesSnackbarErrorWhenPinLimitReached() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo =
            FakePinTransferRepository(
                currentIssue = sampleIssue(isPinned = false),
                pinResult =
                    Result.failure(
                        GitHubErrorException(
                            GitHubError.ValidationFailed,
                            "Maximum of 3 pinned issues allowed",
                        ),
                    ),
            )
        val vm = IssueDetailViewModel(repository = repo, authRepository = FakeAuthRepository(), externalScope = scope)
        try {
            vm.bind("xihale", "lithub", 412)

            vm.pinIssue()

            assertFalse(
                vm.uiState.value.issue!!
                    .isPinned,
            )
            assertFalse(vm.uiState.value.isUpdatingPin)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun transferIssue_loadsReposConfirmsAndEmitsTransferredCoordinates() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val target = TransferableRepo(id = "R_core", owner = "xihale", name = "lithub-core", description = "Core")
        val repo =
            FakePinTransferRepository(
                currentIssue = sampleIssue(state = "OPEN", viewerCanEdit = true),
                transferableRepos = listOf(target),
                transferResult = Result.success(TransferredIssue(owner = "xihale", repo = "lithub-core", number = 77)),
            )
        val vm = IssueDetailViewModel(repository = repo, authRepository = FakeAuthRepository(), externalScope = scope)
        try {
            vm.bind("xihale", "lithub", 412)

            vm.openTransferSheet()
            assertTrue(vm.uiState.value.isTransferSheetOpen)
            assertEquals(listOf(target), vm.uiState.value.transferableRepos)

            vm.selectTransferRepo("R_core")
            vm.setTransferCreateMissingLabels(false)
            vm.confirmTransferIssue()

            assertEquals("R_core", repo.lastTransferRepoId)
            assertEquals(false, repo.lastTransferCreateLabels)
            assertFalse(vm.uiState.value.isTransferSheetOpen)
            assertEquals(
                TransferredIssue(owner = "xihale", repo = "lithub-core", number = 77),
                vm.uiState.value.transferredIssue,
            )

            vm.consumeTransferredIssue()
            assertNull(vm.uiState.value.transferredIssue)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun transferIssue_blocksDismissWhileTransferringAndResetsOnFailure() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val target = TransferableRepo(id = "R_core", owner = "xihale", name = "lithub-core", description = "Core")
        val transferGate = CompletableDeferred<Result<TransferredIssue>>()
        val repo =
            FakePinTransferRepository(
                currentIssue = sampleIssue(state = "OPEN", viewerCanEdit = true),
                transferableRepos = listOf(target),
                transferHandler = { transferGate.await() },
            )
        val vm = IssueDetailViewModel(repository = repo, authRepository = FakeAuthRepository(), externalScope = scope)
        try {
            vm.bind("xihale", "lithub", 412)
            vm.openTransferSheet()
            vm.selectTransferRepo("R_core")

            vm.confirmTransferIssue()
            assertTrue(vm.uiState.value.isTransferring)
            assertTrue(vm.uiState.value.isTransferSheetOpen)

            // Dismissing while transfer is in flight is blocked
            vm.dismissTransferSheet()
            assertTrue(vm.uiState.value.isTransferSheetOpen)

            transferGate.complete(
                Result.failure(
                    GitHubErrorException(GitHubError.ValidationFailed, "Transfer rejected"),
                ),
            )

            assertFalse(vm.uiState.value.isTransferring)
            assertTrue(vm.uiState.value.isTransferSheetOpen)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun openTransferSheet_blockedForClosedIssueOrReadOnlyUser() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val closedRepo = FakePinTransferRepository(currentIssue = sampleIssue(state = "CLOSED", viewerCanEdit = true))
        val closedVm =
            IssueDetailViewModel(repository = closedRepo, authRepository = FakeAuthRepository(), externalScope = scope)
        val readOnlyRepo = FakePinTransferRepository(currentIssue = sampleIssue(state = "OPEN", viewerCanEdit = false))
        val readOnlyVm =
            IssueDetailViewModel(
                repository = readOnlyRepo,
                authRepository = FakeAuthRepository(),
                externalScope = scope,
            )
        try {
            closedVm.bind("xihale", "lithub", 412)
            closedVm.openTransferSheet()
            assertFalse(closedVm.uiState.value.isTransferSheetOpen)

            readOnlyVm.bind("xihale", "lithub", 412)
            readOnlyVm.openTransferSheet()
            assertFalse(readOnlyVm.uiState.value.isTransferSheetOpen)
            readOnlyVm.pinIssue()
            assertEquals(0, readOnlyRepo.pinCalls)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun filterTransferableRepos_matchesFullNameAndDescriptionCaseInsensitively() {
        val repos =
            listOf(
                TransferableRepo(id = "1", owner = "xihale", name = "lithub-core", description = "Sync engine"),
                TransferableRepo(id = "2", owner = "xihale", name = "lithub-docs", description = "User guides"),
            )
        assertEquals(listOf(repos[0]), filterTransferableRepos(repos, "SYNC"))
        assertEquals(listOf(repos[1]), filterTransferableRepos(repos, "docs"))
        assertEquals(repos, filterTransferableRepos(repos, "   "))
    }

    private fun sampleIssue(
        state: String = "OPEN",
        viewerCanEdit: Boolean = true,
        isPinned: Boolean = false,
    ): IssueDetail =
        IssueDetail(
            owner = "xihale",
            repo = "lithub",
            number = 412,
            title = "Sync offline comments",
            body = "Details",
            state = state,
            author = "xihale",
            viewerCanEdit = viewerCanEdit,
            nodeId = "I_412",
            isPinned = isPinned,
        )

    private class FakeAuthRepository : AuthRepository by unimplementedAuthRepo() {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(AuthState.SignedIn(GitHubUser(login = "xihale", name = "xihale", avatarUrl = "")))
    }

    companion object {
        private fun unimplementedAuthRepo(): AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected AuthRepository.${method.name}")
            } as AuthRepository
    }

    private class FakePinTransferRepository(
        private var currentIssue: IssueDetail,
        private val pinResult: Result<Unit> = Result.success(Unit),
        private val unpinResult: Result<Unit> = Result.success(Unit),
        private val transferableRepos: List<TransferableRepo> = emptyList(),
        private val transferResult: Result<TransferredIssue> =
            Result.success(TransferredIssue(owner = "xihale", repo = "lithub-core", number = 1)),
        private val transferHandler: (suspend () -> Result<TransferredIssue>)? = null,
    ) : PrTestRepositoryBase() {
        var pinCalls = 0
        var unpinCalls = 0
        var lastTransferRepoId: String? = null
        var lastTransferCreateLabels: Boolean? = null

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePendingActions() = flowOf(emptyList<com.lithub.android.core.model.OfflinePendingAction>())

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = Result.success(currentIssue)

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = 1))

        override suspend fun pinIssue(
            owner: String,
            repo: String,
            number: Int,
            issueNodeId: String?,
        ): Result<Unit> {
            pinCalls++
            if (pinResult.isSuccess) {
                currentIssue = currentIssue.copy(isPinned = true)
            }
            return pinResult
        }

        override suspend fun unpinIssue(
            owner: String,
            repo: String,
            number: Int,
            issueNodeId: String?,
        ): Result<Unit> {
            unpinCalls++
            if (unpinResult.isSuccess) {
                currentIssue = currentIssue.copy(isPinned = false)
            }
            return unpinResult
        }

        override suspend fun getTransferableRepos(
            owner: String,
            currentRepo: String,
        ): Result<List<TransferableRepo>> = Result.success(transferableRepos)

        override suspend fun transferIssue(
            owner: String,
            repo: String,
            number: Int,
            issueNodeId: String?,
            targetRepositoryId: String,
            createLabelsIfMissing: Boolean,
        ): Result<TransferredIssue> {
            lastTransferRepoId = targetRepositoryId
            lastTransferCreateLabels = createLabelsIfMissing
            return transferHandler?.invoke() ?: transferResult
        }
    }
}
