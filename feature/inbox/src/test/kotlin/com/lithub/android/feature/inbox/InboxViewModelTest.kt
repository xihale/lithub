package com.lithub.android.feature.inbox

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class InboxViewModelTest {

    private fun sampleNotifications(): List<NotificationItem> = listOf(
        NotificationItem(
            id = "1",
            repoFullName = "octocat/hello-world",
            title = "Review PR #10",
            subjectType = "PullRequest",
            subjectNumber = 10,
            reason = NotificationReason.REVIEW_REQUESTED,
            authorLogin = "alice",
            updatedAtRelative = "2m ago",
            isUnread = true,
            isSaved = false,
            isDone = false,
        ),
        NotificationItem(
            id = "2",
            repoFullName = "octocat/hello-world",
            title = "Mentioned in issue #20",
            subjectType = "Issue",
            subjectNumber = 20,
            reason = NotificationReason.MENTION,
            authorLogin = "bob",
            updatedAtRelative = "10m ago",
            isUnread = false,
            isSaved = true,
            isDone = false,
        ),
        NotificationItem(
            id = "3",
            repoFullName = "acme/mobile",
            title = "Assigned bug #30",
            subjectType = "Issue",
            subjectNumber = 30,
            reason = NotificationReason.ASSIGN,
            authorLogin = "carol",
            updatedAtRelative = "1h ago",
            isUnread = true,
            isSaved = false,
            isDone = false,
        ),
        NotificationItem(
            id = "4",
            repoFullName = "acme/mobile",
            title = "Completed thread #40",
            subjectType = "PullRequest",
            subjectNumber = 40,
            reason = NotificationReason.COMMENT,
            authorLogin = "dave",
            updatedAtRelative = "3h ago",
            isUnread = false,
            isSaved = true,
            isDone = true,
        ),
    )

    private fun createHarness(
        initialItems: List<NotificationItem> = sampleNotifications(),
    ): TestHarness {
        val repo = FakeInboxRepository(initialItems)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = InboxViewModel(
            repository = repo,
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
        val collector = scope.launch { vm.uiState.collect {} }
        return TestHarness(repo = repo, viewModel = vm, scope = scope, collector = collector)
    }

    @Test
    fun filters_coverAllReviewMentionsAssignedSavedDone_andRepoAndReason() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // ALL: active (non-done) items -> 1, 2, 3
            assertEquals(listOf("1", "3"), vm.uiState.value.newNotifications.map { it.id })
            assertEquals(listOf("2"), vm.uiState.value.earlierNotifications.map { it.id })
            assertEquals(listOf("acme/mobile", "octocat/hello-world"), vm.uiState.value.availableRepos)

            // REVIEW -> 1
            vm.selectFilter(InboxFilter.REVIEW)
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

            // MENTIONS -> 2
            vm.selectFilter(InboxFilter.MENTIONS)
            assertEquals(listOf("2"), vm.uiState.value.allVisibleIds())

            // ASSIGNED -> 3
            vm.selectFilter(InboxFilter.ASSIGNED)
            assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

            // SAVED (local) -> 2 and 4
            vm.selectFilter(InboxFilter.SAVED)
            assertEquals(listOf("2", "4"), vm.uiState.value.allVisibleIds())
            assertEquals(2, vm.uiState.value.savedCount)

            // DONE -> 4
            vm.selectFilter(InboxFilter.DONE)
            assertEquals(listOf("4"), vm.uiState.value.allVisibleIds())
            assertEquals(1, vm.uiState.value.doneCount)

            // Secondary filters: Repo + Reason on ALL
            vm.selectFilter(InboxFilter.ALL)
            vm.selectRepoFilter("octocat/hello-world")
            assertEquals(listOf("1", "2"), vm.uiState.value.allVisibleIds())

            vm.selectReasonFilter(NotificationReason.MENTION)
            assertEquals(listOf("2"), vm.uiState.value.allVisibleIds())

            vm.clearSecondaryFilters()
            assertNull(vm.uiState.value.selectedRepo)
            assertNull(vm.uiState.value.selectedReason)
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun requestMarkDone_andCommit_callsMarkNotificationDoneRemote_andSupportsUndo() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val item1 = sampleNotifications()[0]

            // Stage Done -> hidden optimistically
            vm.requestMarkDone(item1)
            assertEquals(PendingInboxActionType.DONE, vm.uiState.value.pendingAction?.type)
            assertFalse("1" in vm.uiState.value.allVisibleIds())

            // Undo -> restored, no remote call
            vm.undoPendingAction("1")
            assertNull(vm.uiState.value.pendingAction)
            assertTrue("1" in vm.uiState.value.allVisibleIds())
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())

            // Stage & commit -> calls markNotificationDoneRemote
            vm.requestMarkDone(item1)
            val action = vm.uiState.value.pendingAction!!
            vm.commitPendingAction(action)
            assertEquals(listOf("1"), harness.repo.doneRemoteCalls)
            assertFalse("1" in vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun requestUnsubscribe_andCommit_callsUnsubscribeNotificationThread() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val item3 = sampleNotifications()[2]

            vm.requestUnsubscribe(item3)
            assertEquals(PendingInboxActionType.UNSUBSCRIBE, vm.uiState.value.pendingAction?.type)
            assertFalse("3" in vm.uiState.value.allVisibleIds())

            val action = vm.uiState.value.pendingAction!!
            vm.commitPendingAction(action)
            assertEquals(listOf("3"), harness.repo.unsubscribeCalls)
            assertFalse("3" in vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun toggleSaved_updatesLocalSavedState_andReportsDeviceLocalMessage() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            vm.toggleSaved("1")
            assertEquals(listOf("1"), harness.repo.toggleSavedCalls)
            assertEquals("Saved on this device", vm.uiState.value.snackbarMessage)
            assertEquals(3, vm.uiState.value.savedCount)

            vm.toggleSaved("1")
            assertEquals("Removed from saved (this device)", vm.uiState.value.snackbarMessage)
            assertEquals(2, vm.uiState.value.savedCount)
        } finally {
            harness.close()
        }
    }

    @Test
    fun multiSelectBatchActions_executeReadDoneSaveUnsubscribe_andClearSelection() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Enter selection mode via long press
            vm.enterSelectionMode("1")
            assertTrue(vm.uiState.value.isSelectionMode)
            assertEquals(setOf("1"), vm.uiState.value.selectedIds)

            vm.toggleSelection("3")
            assertEquals(setOf("1", "3"), vm.uiState.value.selectedIds)

            // Batch Mark Read
            vm.batchMarkRead()
            assertEquals(listOf("1", "3"), harness.repo.markReadCalls)
            assertFalse(vm.uiState.value.isSelectionMode)
            assertEquals("Marked 2 notifications read", vm.uiState.value.snackbarMessage)

            // Batch Save (item 1 unsaved, item 2 already saved -> saves only item 1)
            vm.enterSelectionMode("1")
            vm.toggleSelection("2")
            vm.batchToggleSaved()
            assertEquals(listOf("1"), harness.repo.toggleSavedCalls)
            assertEquals("Saved 1 notification on this device", vm.uiState.value.snackbarMessage)

            // Batch Done
            vm.enterSelectionMode("1")
            vm.batchMarkDone()
            assertEquals(listOf("1"), harness.repo.doneRemoteCalls)
            assertEquals("Marked 1 notification done", vm.uiState.value.snackbarMessage)

            // Select All Visible & Batch Unsubscribe
            vm.selectAllVisible()
            assertEquals(setOf("2", "3"), vm.uiState.value.selectedIds)
            vm.batchUnsubscribe()
            assertEquals(listOf("2", "3"), harness.repo.unsubscribeCalls)
            assertEquals("Unsubscribed from 2 threads", vm.uiState.value.snackbarMessage)
            assertFalse(vm.uiState.value.isSelectionMode)
        } finally {
            harness.close()
        }
    }

    private fun InboxUiState.allVisibleIds(): List<String> =
        (newNotifications + earlierNotifications).map { it.id }

    private class TestHarness(
        val repo: FakeInboxRepository,
        val viewModel: InboxViewModel,
        val scope: CoroutineScope,
        val collector: kotlinx.coroutines.Job,
    ) {
        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    private class FakeInboxRepository(
        initialItems: List<NotificationItem>,
    ) : LitHubRepository by unimplementedRepo {
        private val itemsFlow = MutableStateFlow(initialItems)

        val doneRemoteCalls = mutableListOf<String>()
        val unsubscribeCalls = mutableListOf<String>()
        val toggleSavedCalls = mutableListOf<String>()
        val markReadCalls = mutableListOf<String>()
        val muteCalls = mutableListOf<String>()

        override fun observeNotifications(): Flow<List<NotificationItem>> = itemsFlow

        override suspend fun markNotificationDoneRemote(threadId: String): Result<Unit> {
            doneRemoteCalls += threadId
            itemsFlow.update { list ->
                list.map { if (it.id == threadId) it.copy(isDone = true, isUnread = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun unsubscribeNotificationThread(threadId: String): Result<Unit> {
            unsubscribeCalls += threadId
            itemsFlow.update { list ->
                list.map { if (it.id == threadId) it.copy(isDone = true, isUnread = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun toggleNotificationSaved(notificationId: String) {
            toggleSavedCalls += notificationId
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isSaved = !it.isSaved) else it }
            }
        }

        override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> {
            markReadCalls += notificationId
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isUnread = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun muteNotificationThread(threadId: String): Result<Unit> {
            muteCalls += threadId
            itemsFlow.update { list ->
                list.map { if (it.id == threadId) it.copy(isDone = true, isUnread = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun refreshAll(): Result<Unit> = Result.success(Unit)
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
