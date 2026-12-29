package com.lithub.android.feature.inbox

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.NotificationBatchResult
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.UnknownHostException

class InboxViewModelTest {
    private fun sampleNotifications(): List<NotificationItem> =
        listOf(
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
        undoTimeoutMs: Long = 0L,
        searchDebounceMs: Long = 0L,
        clockMs: () -> Long = { 0L },
    ): TestHarness {
        val repo = FakeInboxRepository(initialItems)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            InboxViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
                timingConfig =
                    InboxTimingConfig(
                        undoTimeoutMs = undoTimeoutMs,
                        searchDebounceMs = searchDebounceMs,
                        clockMs = clockMs,
                    ),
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
            assertEquals(
                listOf("1", "3"),
                vm.uiState.value.newNotifications
                    .map { it.id },
            )
            assertEquals(
                listOf("2"),
                vm.uiState.value.earlierNotifications
                    .map { it.id },
            )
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
            assertEquals(
                PendingInboxActionType.DONE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertEquals(
                1,
                vm.uiState.value.pendingBatch
                    ?.count,
            )
            assertFalse("1" in vm.uiState.value.allVisibleIds())

            // Undo -> restored, no remote call
            vm.undoPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertTrue("1" in vm.uiState.value.allVisibleIds())
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())

            // Stage & commit -> calls markNotificationsDoneRemote
            vm.requestMarkDone(item1)
            vm.commitPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("1"), harness.repo.doneRemoteCalls)
            assertFalse("1" in vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun rapidMarkDone_coalescesIntoSingleBatch_andOnScreenDisposedCommitsImmediately() {
        var nowMs = 0L
        val harness = createHarness(clockMs = { nowMs })
        try {
            val vm = harness.viewModel
            val items = sampleNotifications()

            // Rapidly mark 3 items done
            vm.requestMarkDone(items[0])
            val firstBatchId =
                vm.uiState.value.pendingBatch
                    ?.batchId
            nowMs = 400L
            vm.requestMarkDone(items[1])
            nowMs = 800L
            vm.requestMarkDone(items[2])

            // Coalesced into one batch with same batchId, nothing committed yet
            val batch = vm.uiState.value.pendingBatch!!
            assertEquals(firstBatchId, batch.batchId)
            assertEquals(3, batch.count)
            assertEquals(listOf("1", "2", "3"), batch.items.map { it.id })
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())

            // Undo restores all 3 items at once
            vm.undoPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())

            // Stage 2 items and simulate leaving InboxScreen -> commits immediately & clears prompt
            vm.requestMarkDone(items[0])
            vm.requestMarkDone(items[1])
            vm.onScreenDisposed()
            assertNull(vm.uiState.value.pendingBatch)
            assertNull(vm.uiState.value.snackbarMessage)
            assertEquals(listOf("1", "2"), harness.repo.doneRemoteCalls)
        } finally {
            harness.close()
        }
    }

    @Test
    fun muteSupportsUndo_crossTypeCommitsPrevious_andFilterOrSelectionCommitsPending() {
        var nowMs = 1_000L
        val harness = createHarness(undoTimeoutMs = 4_000L, clockMs = { nowMs })
        try {
            val vm = harness.viewModel
            val items = sampleNotifications()

            // Stage Mute -> hidden optimistically with deadline
            vm.muteThread(items[0])
            val muteBatch = vm.uiState.value.pendingBatch!!
            assertEquals(PendingInboxActionType.MUTE, muteBatch.type)
            assertEquals(5_000L, muteBatch.deadlineMs)
            assertFalse("1" in vm.uiState.value.allVisibleIds())

            // Coalesce second Mute while plenty of time remains -> deadline does NOT reset
            nowMs = 2_000L
            vm.muteThread(items[1])
            val coalescedMute = vm.uiState.value.pendingBatch!!
            assertEquals(muteBatch.batchId, coalescedMute.batchId)
            assertEquals(2, coalescedMute.count)
            assertEquals(5_000L, coalescedMute.deadlineMs)

            // Cross-type action (DONE) commits previous MUTE batch immediately
            nowMs = 2_500L
            vm.requestMarkDone(items[2])
            assertEquals(listOf("1", "2"), harness.repo.muteCalls)
            val doneBatch = vm.uiState.value.pendingBatch!!
            assertEquals(PendingInboxActionType.DONE, doneBatch.type)
            assertEquals(6_500L, doneBatch.deadlineMs)

            // Switching filter commits pending DONE batch immediately
            vm.selectFilter(InboxFilter.DONE)
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("3"), harness.repo.doneRemoteCalls)
        } finally {
            harness.close()
        }
    }

    @Test
    fun enterSelectionMode_commitsPendingBatch_andNearExpiryExtendsGraceWindow() {
        var nowMs = 1_000L
        val harness = createHarness(undoTimeoutMs = 4_000L, clockMs = { nowMs })
        try {
            val vm = harness.viewModel
            val items = sampleNotifications()

            vm.requestMarkDone(items[0])
            assertEquals(
                5_000L,
                vm.uiState.value.pendingBatch
                    ?.deadlineMs,
            )

            // Action near expiry (< 1500ms remaining) extends deadline by grace window
            nowMs = 4_200L
            vm.requestMarkDone(items[1])
            assertEquals(
                5_700L,
                vm.uiState.value.pendingBatch
                    ?.deadlineMs,
            )

            // Entering selection mode commits pending batch cleanly
            vm.enterSelectionMode("3")
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("1", "2"), harness.repo.doneRemoteCalls)
            assertTrue(vm.uiState.value.isSelectionMode)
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
            assertEquals(
                PendingInboxActionType.UNSUBSCRIBE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertFalse("3" in vm.uiState.value.allVisibleIds())

            vm.commitPendingBatch()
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
            assertEquals(
                UiText.StringResource(R.string.inbox_snackbar_saved_device),
                vm.uiState.value.snackbarMessage,
            )
            assertEquals(3, vm.uiState.value.savedCount)

            vm.toggleSaved("1")
            assertEquals(
                UiText.StringResource(R.string.inbox_snackbar_removed_from_saved_device),
                vm.uiState.value.snackbarMessage,
            )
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
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_batch_marked_read, 2),
                vm.uiState.value.snackbarMessage,
            )

            // Batch Save (item 1 unsaved, item 2 already saved -> saves only item 1)
            vm.enterSelectionMode("1")
            vm.toggleSelection("2")
            vm.batchToggleSaved()
            assertEquals(listOf("1"), harness.repo.toggleSavedCalls)
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_batch_saved_device, 1),
                vm.uiState.value.snackbarMessage,
            )

            // Batch Done -> stages pending batch, clears selection, supports undo, commits when committed
            vm.enterSelectionMode("1")
            vm.toggleSelection("2")
            vm.batchMarkDone()
            assertFalse(vm.uiState.value.isSelectionMode)
            assertTrue(
                vm.uiState.value.selectedIds
                    .isEmpty(),
            )
            assertEquals(
                PendingInboxActionType.DONE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertEquals(
                2,
                vm.uiState.value.pendingBatch
                    ?.count,
            )
            assertEquals(
                listOf("1", "2"),
                vm.uiState.value.pendingBatch
                    ?.items
                    ?.map { it.id },
            )
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())
            assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

            // Undo cancels bulk Done without remote calls and restores items
            vm.undoPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())
            assertTrue("1" in vm.uiState.value.allVisibleIds())
            assertTrue("2" in vm.uiState.value.allVisibleIds())

            // Re-stage single-selected Batch Done and commit
            vm.enterSelectionMode("1")
            vm.batchMarkDone()
            assertEquals(
                PendingInboxActionType.DONE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertEquals(
                1,
                vm.uiState.value.pendingBatch
                    ?.count,
            )
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())
            vm.commitPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("1"), harness.repo.doneRemoteCalls)

            // Select All Visible & Batch Unsubscribe -> stages pending batch, clears selection, commits
            vm.selectAllVisible()
            assertEquals(setOf("2", "3"), vm.uiState.value.selectedIds)
            vm.batchUnsubscribe()
            assertFalse(vm.uiState.value.isSelectionMode)
            assertEquals(
                PendingInboxActionType.UNSUBSCRIBE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertEquals(
                2,
                vm.uiState.value.pendingBatch
                    ?.count,
            )
            assertTrue(harness.repo.unsubscribeCalls.isEmpty())
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )

            vm.commitPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("2", "3"), harness.repo.unsubscribeCalls)
        } finally {
            harness.close()
        }
    }

    @Test
    fun batchDoneAndUnsubscribe_commitAfterUndoTimer_andCrossTypeCommitsPreviousBatch() =
        runBlocking {
            val harness = createHarness(undoTimeoutMs = 40L, clockMs = { System.nanoTime() / 1_000_000L })
            try {
                val vm = harness.viewModel

                // Stage bulk Done and verify automatic timer commit
                vm.enterSelectionMode("1")
                vm.toggleSelection("2")
                vm.batchMarkDone()
                assertEquals(
                    PendingInboxActionType.DONE,
                    vm.uiState.value.pendingBatch
                        ?.type,
                )
                assertEquals(
                    2,
                    vm.uiState.value.pendingBatch
                        ?.count,
                )
                assertTrue(harness.repo.doneRemoteCalls.isEmpty())

                delay(120L)
                assertNull(vm.uiState.value.pendingBatch)
                assertEquals(listOf("1", "2"), harness.repo.doneRemoteCalls)
            } finally {
                harness.close()
            }
        }

    @Test
    fun batchUnsubscribe_withActiveDoneBatch_commitsPreviousBatchFirst() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val items = sampleNotifications()

            // Stage single Done, then switch to selection mode and bulk unsubscribe
            vm.requestMarkDone(items[0])
            assertEquals(
                PendingInboxActionType.DONE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertTrue(harness.repo.doneRemoteCalls.isEmpty())

            vm.enterSelectionMode("2")
            vm.toggleSelection("3")
            assertEquals(listOf("1"), harness.repo.doneRemoteCalls)

            vm.batchUnsubscribe()
            assertEquals(
                PendingInboxActionType.UNSUBSCRIBE,
                vm.uiState.value.pendingBatch
                    ?.type,
            )
            assertEquals(
                listOf("2", "3"),
                vm.uiState.value.pendingBatch
                    ?.items
                    ?.map { it.id },
            )
            assertTrue(harness.repo.unsubscribeCalls.isEmpty())

            // Undo restores both unsubscribed items
            vm.undoPendingBatch()
            assertNull(vm.uiState.value.pendingBatch)
            assertTrue(harness.repo.unsubscribeCalls.isEmpty())
            assertEquals(listOf("3", "2"), vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun moveToInbox_restoresDoneItemLocally_andShowsDeviceLocalSnackbar() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Item 4 starts in DONE
            vm.selectFilter(InboxFilter.DONE)
            assertEquals(listOf("4"), vm.uiState.value.allVisibleIds())
            assertEquals(1, vm.uiState.value.doneCount)

            vm.moveToInbox("4")
            assertEquals(listOf("4"), harness.repo.unmarkDoneCalls)
            assertEquals(0, vm.uiState.value.doneCount)
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
            assertEquals(
                UiText.StringResource(R.string.inbox_snackbar_moved_to_inbox_device),
                vm.uiState.value.snackbarMessage,
            )

            // Item 4 is now back in ALL inbox
            vm.selectFilter(InboxFilter.ALL)
            assertTrue("4" in vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun markUnread_and_batchMarkUnread_updateStateForReadItems() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Item 3 is initially unread -> mark read first
            vm.markRead("3")
            assertEquals(listOf("3"), harness.repo.markReadCalls)

            // When only read item 3 is selected, allSelectedRead is true
            vm.enterSelectionMode("3")
            assertTrue(vm.uiState.value.allSelectedRead)

            vm.batchMarkUnread()
            assertEquals(listOf("3"), harness.repo.markUnreadCalls)
            assertFalse(vm.uiState.value.isSelectionMode)
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_batch_marked_unread_device, 1),
                vm.uiState.value.snackbarMessage,
            )

            // Single markUnread
            vm.markUnread("2")
            assertEquals(listOf("3", "2"), harness.repo.markUnreadCalls)
            assertEquals(
                UiText.StringResource(R.string.inbox_snackbar_marked_unread_device),
                vm.uiState.value.snackbarMessage,
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun partitionFocusNotifications_splitsHighSignalDirectFromOtherUpdates_andPreservesOrder() {
        val items =
            listOf(
                NotificationItem(
                    id = "c1",
                    repoFullName = "acme/app",
                    title = "CI passed",
                    subjectType = "CheckSuite",
                    subjectNumber = null,
                    reason = NotificationReason.CI_ACTIVITY,
                    authorLogin = "ci",
                    updatedAtRelative = "1m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "r1",
                    repoFullName = "acme/app",
                    title = "Review PR #1",
                    subjectType = "PullRequest",
                    subjectNumber = 1,
                    reason = NotificationReason.REVIEW_REQUESTED,
                    authorLogin = "alice",
                    updatedAtRelative = "2m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "s1",
                    repoFullName = "acme/app",
                    title = "PR merged",
                    subjectType = "PullRequest",
                    subjectNumber = 2,
                    reason = NotificationReason.STATE_CHANGE,
                    authorLogin = "bob",
                    updatedAtRelative = "3m ago",
                    isUnread = false,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "a1",
                    repoFullName = "acme/app",
                    title = "Assigned #3",
                    subjectType = "Issue",
                    subjectNumber = 3,
                    reason = NotificationReason.ASSIGN,
                    authorLogin = "carol",
                    updatedAtRelative = "4m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "m1",
                    repoFullName = "acme/app",
                    title = "Mentioned in #4",
                    subjectType = "Issue",
                    subjectNumber = 4,
                    reason = NotificationReason.MENTION,
                    authorLogin = "dave",
                    updatedAtRelative = "5m ago",
                    isUnread = false,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "cm1",
                    repoFullName = "acme/app",
                    title = "Comment on #5",
                    subjectType = "Issue",
                    subjectNumber = 5,
                    reason = NotificationReason.COMMENT,
                    authorLogin = "eve",
                    updatedAtRelative = "6m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "sub1",
                    repoFullName = "acme/app",
                    title = "Watched repo update #6",
                    subjectType = "Issue",
                    subjectNumber = 6,
                    reason = NotificationReason.SUBSCRIBED,
                    authorLogin = "frank",
                    updatedAtRelative = "7m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "tm1",
                    repoFullName = "acme/app",
                    title = "Team mentioned in #7",
                    subjectType = "PullRequest",
                    subjectNumber = 7,
                    reason = NotificationReason.TEAM_MENTION,
                    authorLogin = "grace",
                    updatedAtRelative = "8m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "sec1",
                    repoFullName = "acme/app",
                    title = "Dependabot alert",
                    subjectType = "RepositoryVulnerabilityAlert",
                    subjectNumber = null,
                    reason = NotificationReason.SECURITY_ALERT,
                    authorLogin = "dependabot",
                    updatedAtRelative = "9m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "app1",
                    repoFullName = "acme/app",
                    title = "Deployment approval requested",
                    subjectType = "WorkflowRun",
                    subjectNumber = null,
                    reason = NotificationReason.APPROVAL_REQUESTED,
                    authorLogin = "heidi",
                    updatedAtRelative = "10m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "oth1",
                    repoFullName = "acme/app",
                    title = "Unknown reason update",
                    subjectType = "Issue",
                    subjectNumber = 8,
                    reason = NotificationReason.OTHER,
                    authorLogin = "ivan",
                    updatedAtRelative = "11m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
            )

        val (direct, other) = partitionFocusNotifications(items)
        assertEquals(listOf("r1", "a1", "m1", "tm1", "sec1", "app1"), direct.map { it.id })
        assertEquals(listOf("c1", "s1", "cm1", "sub1", "oth1"), other.map { it.id })
    }

    @Test
    fun mentionsFilter_includesMentionTeamMentionAndComment_andExcludesSubscribedSecurityAlertAndOther() {
        val items =
            listOf(
                NotificationItem(
                    id = "m1",
                    repoFullName = "acme/app",
                    title = "Direct mention",
                    subjectType = "Issue",
                    subjectNumber = 1,
                    reason = NotificationReason.MENTION,
                    authorLogin = "alice",
                    updatedAtRelative = "1m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "tm1",
                    repoFullName = "acme/app",
                    title = "Team mention",
                    subjectType = "PullRequest",
                    subjectNumber = 2,
                    reason = NotificationReason.TEAM_MENTION,
                    authorLogin = "bob",
                    updatedAtRelative = "2m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "cm1",
                    repoFullName = "acme/app",
                    title = "Comment on thread",
                    subjectType = "Issue",
                    subjectNumber = 3,
                    reason = NotificationReason.COMMENT,
                    authorLogin = "carol",
                    updatedAtRelative = "3m ago",
                    isUnread = false,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "sub1",
                    repoFullName = "acme/app",
                    title = "Passive subscribed update",
                    subjectType = "Issue",
                    subjectNumber = 4,
                    reason = NotificationReason.SUBSCRIBED,
                    authorLogin = "dave",
                    updatedAtRelative = "4m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "sec1",
                    repoFullName = "acme/app",
                    title = "Security alert",
                    subjectType = "RepositoryVulnerabilityAlert",
                    subjectNumber = null,
                    reason = NotificationReason.SECURITY_ALERT,
                    authorLogin = "dependabot",
                    updatedAtRelative = "5m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
                NotificationItem(
                    id = "oth1",
                    repoFullName = "acme/app",
                    title = "Unknown reason",
                    subjectType = "Issue",
                    subjectNumber = 5,
                    reason = NotificationReason.OTHER,
                    authorLogin = "eve",
                    updatedAtRelative = "6m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                ),
            )

        val harness = createHarness(initialItems = items)
        try {
            val vm = harness.viewModel
            vm.selectFilter(InboxFilter.MENTIONS)
            assertEquals(listOf("m1", "tm1", "cm1"), vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun commitBatchInternal_partialFailure_clearsHiddenIdsOnceAndRestoresFailedItems() {
        val fiveItems =
            (1..5).map { idx ->
                NotificationItem(
                    id = "$idx",
                    repoFullName = "octocat/hello-world",
                    title = "Notification #$idx",
                    subjectType = "Issue",
                    subjectNumber = idx,
                    reason = NotificationReason.MENTION,
                    authorLogin = "alice",
                    updatedAtRelative = "5m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                )
            }
        val harness = createHarness(initialItems = fiveItems)
        try {
            harness.repo.failingIds = setOf("2", "4")
            val vm = harness.viewModel

            fiveItems.forEach { vm.requestMarkDone(it) }
            assertEquals(emptyList<String>(), vm.uiState.value.allVisibleIds())

            vm.commitPendingBatch()

            assertEquals(1, harness.repo.doneRemoteBatchCallCount)
            assertNull(vm.uiState.value.pendingBatch)
            assertEquals(listOf("2", "4"), vm.uiState.value.allVisibleIds())
            assertEquals(3, vm.uiState.value.doneCount)
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_failed_to_update, 2),
                vm.uiState.value.snackbarMessage,
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun batchToggleSaved_and_batchMarkUnread_emitSingleObserveNotificationsUpdate() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            var emissions = 0
            val emissionCollector =
                harness.scope.launch {
                    harness.repo.observeNotifications().collect { emissions++ }
                }

            // Select items 1 and 3 (both unsaved) -> batchToggleSaved should emit once
            vm.enterSelectionMode("1")
            vm.toggleSelection("3")
            val beforeSaved = emissions
            vm.batchToggleSaved()
            assertEquals(1, emissions - beforeSaved)
            assertEquals(1, harness.repo.toggleSavedBatchCallCount)
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_batch_saved_device, 2),
                vm.uiState.value.snackbarMessage,
            )

            // Select items 1 and 2 -> batchMarkUnread should emit once
            vm.enterSelectionMode("1")
            vm.toggleSelection("2")
            val beforeUnread = emissions
            vm.batchMarkUnread()
            assertEquals(1, emissions - beforeUnread)
            assertEquals(1, harness.repo.markUnreadBatchCallCount)
            assertEquals(
                UiText.PluralResource(R.plurals.inbox_snackbar_batch_marked_unread_device, 2),
                vm.uiState.value.snackbarMessage,
            )

            emissionCollector.cancel()
        } finally {
            harness.close()
        }
    }

    @Test
    fun refreshFailure_whenEmpty_setsErrorMessage_marksNotEmpty_andDoesNotDuplicateSnackbar() {
        val harness = createHarness(initialItems = emptyList())
        try {
            harness.repo.nextRefreshResult = Result.failure(java.net.UnknownHostException("api.github.com"))
            harness.viewModel.refresh()

            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.NoInternet, state.error)
            assertNull(state.snackbarMessage)
            assertNull(state.snackbarError)
            assertFalse(state.isEmpty)
            assertFalse(state.isLoading)
        } finally {
            harness.close()
        }
    }

    @Test
    fun refreshFailure_withCachedItems_preservesItems_andDoesNotDuplicateSnackbar() {
        val harness = createHarness()
        try {
            harness.repo.nextRefreshResult = Result.failure(java.net.SocketTimeoutException("timeout"))
            harness.viewModel.refresh()

            val state = harness.viewModel.uiState.value
            assertEquals(GitHubError.Timeout, state.error)
            assertNull(state.snackbarMessage)
            assertNull(state.snackbarError)
            assertFalse(state.isEmpty)
            assertEquals(listOf("1", "3", "2"), state.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun unreadFilter_hidesReadAndDoneNotifications_andUpdatesEmptyState() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            vm.selectFilter(InboxFilter.UNREAD)
            assertEquals(listOf("1", "3"), vm.uiState.value.allVisibleIds())
            assertTrue(
                vm.uiState.value.earlierNotifications
                    .isEmpty(),
            )
            assertFalse(vm.uiState.value.isEmpty)

            // Marking both unread items read leaves UNREAD empty
            vm.markRead("1")
            vm.markRead("3")
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
            assertTrue(vm.uiState.value.isEmpty)
            assertEquals(0, vm.uiState.value.unreadCount)
        } finally {
            harness.close()
        }
    }

    @Test
    fun localSearch_filtersCaseInsensitivelyAcrossFields_andCombinesWithFilters() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // By title (case-insensitive)
            vm.updateSearchQuery("ASSIGNED BUG")
            assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

            // By repository full name
            vm.updateSearchQuery("octocat/hello")
            assertEquals(listOf("1", "2"), vm.uiState.value.allVisibleIds())

            // Combine with UNREAD filter
            vm.selectFilter(InboxFilter.UNREAD)
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

            // By author login
            vm.selectFilter(InboxFilter.ALL)
            vm.updateSearchQuery("BOB")
            assertEquals(listOf("2"), vm.uiState.value.allVisibleIds())

            // By subject number with and without '#'
            vm.updateSearchQuery("#10")
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

            vm.updateSearchQuery("30")
            assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

            // Combined repo + reason + search
            vm.selectRepoFilter("octocat/hello-world")
            vm.selectReasonFilter(NotificationReason.REVIEW_REQUESTED)
            vm.updateSearchQuery("review")
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())
            assertTrue(vm.uiState.value.hasActiveFilters)

            // One-tap clearAllFilters restores full active list
            vm.clearAllFilters()
            assertEquals("", vm.uiState.value.searchQuery)
            assertEquals(InboxFilter.ALL, vm.uiState.value.selectedFilter)
            assertNull(vm.uiState.value.selectedRepo)
            assertNull(vm.uiState.value.selectedReason)
            assertFalse(vm.uiState.value.hasActiveFilters)
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun pagination_loadsNextPages_handlesRetryOnFailure_stopsAtEnd_andResetsOnRefresh() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val page2Item =
                NotificationItem(
                    id = "5",
                    repoFullName = "acme/backend",
                    title = "Older unread review #50",
                    subjectType = "PullRequest",
                    subjectNumber = 50,
                    reason = NotificationReason.REVIEW_REQUESTED,
                    authorLogin = "erin",
                    updatedAtRelative = "2d ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                )
            val page3Item =
                NotificationItem(
                    id = "6",
                    repoFullName = "acme/backend",
                    title = "Oldest mention #60",
                    subjectType = "Issue",
                    subjectNumber = 60,
                    reason = NotificationReason.MENTION,
                    authorLogin = "frank",
                    updatedAtRelative = "5d ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                )

            // First attempt for page 2 fails -> cached rows remain visible, loadMoreError is set
            harness.repo.nextLoadMoreResult = { Result.failure(java.io.IOException("Offline")) }
            vm.loadMoreNotifications()
            assertEquals(listOf(2), harness.repo.loadMorePagesRequested)
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
            assertTrue(vm.uiState.value.loadMoreError != null)
            assertFalse(vm.uiState.value.isLoadingMore)

            // Passive scroll while in error state does not auto-spam network
            vm.loadMoreNotifications()
            assertEquals(listOf(2), harness.repo.loadMorePagesRequested)

            // Explicit retry re-requests page 2 and succeeds with hasNextPage = true
            harness.repo.nextLoadMoreResult = { page ->
                harness.repo.upsertNotifications(listOf(page2Item))
                Result.success(PagedResult(items = listOf(page2Item), page = page, hasNextPage = true))
            }
            vm.retryLoadMore()
            assertEquals(listOf(2, 2), harness.repo.loadMorePagesRequested)
            assertNull(vm.uiState.value.loadMoreError)
            assertTrue(vm.uiState.value.hasMorePages)
            assertTrue("5" in vm.uiState.value.allVisibleIds())

            // Local search matches newly loaded page 2 item
            vm.updateSearchQuery("#50")
            assertEquals(listOf("5"), vm.uiState.value.allVisibleIds())
            vm.clearSearchQuery()

            // Page 3 succeeds with hasNextPage = false -> stops further requests
            harness.repo.nextLoadMoreResult = { page ->
                harness.repo.upsertNotifications(listOf(page3Item))
                Result.success(PagedResult(items = listOf(page3Item), page = page, hasNextPage = false))
            }
            vm.loadMoreNotifications()
            assertEquals(listOf(2, 2, 3), harness.repo.loadMorePagesRequested)
            assertFalse(vm.uiState.value.hasMorePages)
            assertTrue(vm.uiState.value.hasLoadedAdditionalPage)
            assertTrue("6" in vm.uiState.value.allVisibleIds())

            // Additional loadMore call is a no-op once end is reached
            vm.loadMoreNotifications()
            assertEquals(listOf(2, 2, 3), harness.repo.loadMorePagesRequested)

            // Pull-to-refresh resets pagination so page 2 can be fetched again
            vm.refresh()
            assertTrue(vm.uiState.value.hasMorePages)
            assertNull(vm.uiState.value.loadMoreError)
            harness.repo.nextLoadMoreResult = { page ->
                Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
            }
            vm.loadMoreNotifications()
            assertEquals(listOf(2, 2, 3, 2), harness.repo.loadMorePagesRequested)
        } finally {
            harness.close()
        }
    }

    @Test
    fun refreshFailure_withCachedNotifications_setsStaleContentAndEmitsNoDuplicateSnackbar() {
        val harness = createHarness()
        try {
            harness.repo.refreshResult = Result.failure(UnknownHostException("api.github.com"))
            val vm = harness.viewModel

            vm.refresh()

            val state = vm.uiState.value
            assertEquals(GitHubError.NoInternet, state.error)
            assertEquals(
                LoadState.StaleContent(
                    data = Unit,
                    errorMessage = "No internet connection.",
                    isRefreshing = false,
                    error = GitHubError.NoInternet,
                ),
                state.loadState,
            )
            assertNull(state.snackbarMessage)
            assertNull(state.snackbarError)
            assertEquals(listOf("1", "3", "2"), state.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun refreshFailure_withoutCachedNotifications_setsErrorLoadStateAndEmitsNoDuplicateSnackbar() {
        val harness = createHarness(initialItems = emptyList())
        try {
            harness.repo.refreshResult = Result.failure(UnknownHostException("api.github.com"))
            val vm = harness.viewModel

            vm.refresh()

            val state = vm.uiState.value
            assertEquals(GitHubError.NoInternet, state.error)
            assertEquals(LoadState.Error("No internet connection.", GitHubError.NoInternet), state.loadState)
            assertNull(state.snackbarMessage)
            assertNull(state.snackbarError)
        } finally {
            harness.close()
        }
    }

    @Test
    fun zeroMatchFilterOrSearch_withCachedNotifications_emitsEmptyLoadState_andKeepsRefreshError() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Non-empty cache with zero-match search emits LoadState.Empty
            vm.updateSearchQuery("no-such-notification-match")
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
            assertEquals(LoadState.Empty, vm.uiState.value.loadState)

            // Refresh failure while filtered result is empty keeps LoadState.Empty + non-null error
            harness.repo.refreshResult = Result.failure(UnknownHostException("api.github.com"))
            vm.refresh()
            val failedFilteredState = vm.uiState.value
            assertEquals(LoadState.Empty, failedFilteredState.loadState)
            assertEquals(GitHubError.NoInternet, failedFilteredState.error)
            assertNull(failedFilteredState.snackbarError)
            assertNull(failedFilteredState.snackbarMessage)

            // Clearing search reveals cached items with StaleContent
            vm.clearSearchQuery()
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
            assertTrue(vm.uiState.value.loadState is LoadState.StaleContent)

            // Zero-match filter (mark all unread read, then filter UNREAD) emits LoadState.Empty
            vm.markRead("1")
            vm.markRead("3")
            vm.selectFilter(InboxFilter.UNREAD)
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
            assertEquals(LoadState.Empty, vm.uiState.value.loadState)
        } finally {
            harness.close()
        }
    }

    @Test
    fun loadState_isEmpty_whenActiveFilterTabHasZeroMatchesDespiteCachedNotifications() {
        val items = sampleNotifications().filter { it.reason != NotificationReason.REVIEW_REQUESTED }
        val harness = createHarness(initialItems = items)
        try {
            val vm = harness.viewModel
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)

            vm.selectFilter(InboxFilter.REVIEW)

            val state = vm.uiState.value
            assertEquals(LoadState.Empty, state.loadState)
            assertTrue(state.allVisibleIds().isEmpty())
            assertTrue(state.totalActiveCount > 0)

            vm.clearAllFilters()
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)
        } finally {
            harness.close()
        }
    }

    @Test
    fun loadState_isEmpty_whenSearchQueryHasZeroMatches() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)

            vm.updateSearchQuery("nonexistent-query-xyz")

            val state = vm.uiState.value
            assertEquals(LoadState.Empty, state.loadState)
            assertTrue(state.allVisibleIds().isEmpty())
            assertTrue(state.totalActiveCount > 0)

            vm.clearSearchQuery()
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)
        } finally {
            harness.close()
        }
    }

    @Test
    fun loadState_isEmpty_whenSecondaryRepoOrReasonFilterHasZeroMatches() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Repo + reason combination with no matches
            vm.selectRepoFilter("acme/mobile")
            vm.selectReasonFilter(NotificationReason.REVIEW_REQUESTED)
            assertEquals(LoadState.Empty, vm.uiState.value.loadState)
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
            assertTrue(vm.uiState.value.totalActiveCount > 0)

            // Clearing reason restores content for acme/mobile
            vm.selectReasonFilter(null)
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)

            // Secondary repo filter with no active matches (only exists on done or absent repo)
            vm.selectRepoFilter("unknown/repo")
            assertEquals(LoadState.Empty, vm.uiState.value.loadState)
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )

            // Reason filter alone with no matches
            vm.selectRepoFilter(null)
            vm.selectReasonFilter(NotificationReason.SECURITY_ALERT)
            assertEquals(LoadState.Empty, vm.uiState.value.loadState)
            assertTrue(
                vm.uiState.value
                    .allVisibleIds()
                    .isEmpty(),
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun loadState_isEmpty_onAllTab_whenAllCachedNotificationsAreDone() {
        val doneOnlyItems = sampleNotifications().map { it.copy(isDone = true, isUnread = false) }
        val harness = createHarness(initialItems = doneOnlyItems)
        try {
            val vm = harness.viewModel

            val allState = vm.uiState.value
            assertEquals(InboxFilter.ALL, allState.selectedFilter)
            assertEquals(LoadState.Empty, allState.loadState)
            assertEquals(0, allState.totalActiveCount)
            assertEquals(doneOnlyItems.size, allState.doneCount)
            assertTrue(allState.allVisibleIds().isEmpty())

            vm.selectFilter(InboxFilter.DONE)
            assertEquals(LoadState.Content(data = Unit, isRefreshing = false), vm.uiState.value.loadState)
            assertEquals(
                doneOnlyItems.size,
                vm.uiState.value
                    .allVisibleIds()
                    .size,
            )
        } finally {
            harness.close()
        }
    }

    @Test
    fun refreshFailure_withCachedNotificationsAndZeroFilteredMatches_setsEmptyLoadStateAndRetainsError() {
        val harness = createHarness()
        try {
            harness.repo.refreshResult = Result.failure(UnknownHostException("api.github.com"))
            val vm = harness.viewModel

            vm.updateSearchQuery("no-match-query")
            vm.refresh()

            val emptyErrorState = vm.uiState.value
            assertEquals(GitHubError.NoInternet, emptyErrorState.error)
            assertEquals(LoadState.Empty, emptyErrorState.loadState)
            assertTrue(emptyErrorState.allVisibleIds().isEmpty())
            assertTrue(emptyErrorState.totalActiveCount > 0)

            // Clearing the filter restores StaleContent with the retained refresh error
            vm.clearSearchQuery()
            val staleState = vm.uiState.value
            assertEquals(GitHubError.NoInternet, staleState.error)
            assertEquals(
                LoadState.StaleContent(
                    data = Unit,
                    errorMessage = "No internet connection.",
                    isRefreshing = false,
                    error = GitHubError.NoInternet,
                ),
                staleState.loadState,
            )
            assertEquals(listOf("1", "3", "2"), staleState.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun dismissNotificationPrompt_persistsDismissalState() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            assertFalse(vm.uiState.value.notificationPromptDismissed)

            vm.dismissNotificationPrompt()

            assertTrue(vm.uiState.value.notificationPromptDismissed)
            assertNull(vm.uiState.value.snackbarMessage)
        } finally {
            harness.close()
        }
    }

    @Test
    fun dismissNotificationPrompt_onFailure_showsRetrySnackbar_andRetriesSuccessfully() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            harness.repo.failNextPromptDismissal = true

            vm.dismissNotificationPrompt()

            assertFalse(vm.uiState.value.notificationPromptDismissed)
            assertEquals(
                UiText.StringResource(R.string.inbox_snackbar_notification_pref_save_failed),
                vm.uiState.value.snackbarMessage,
            )
            assertEquals(
                UiText.StringResource(R.string.inbox_action_retry),
                vm.uiState.value.snackbarActionLabel,
            )

            // Retry succeeds once transient DataStore failure resolves
            vm.onSnackbarAction()

            assertTrue(vm.uiState.value.notificationPromptDismissed)
            assertNull(vm.uiState.value.snackbarMessage)
            assertNull(vm.uiState.value.snackbarActionLabel)
        } finally {
            harness.close()
        }
    }

    private fun InboxUiState.allVisibleIds(): List<String> = (newNotifications + earlierNotifications).map { it.id }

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
        private val promptDismissedFlow = MutableStateFlow(false)
        private val savedFiltersFlow = MutableStateFlow<List<SavedInboxFilter>>(emptyList())
        private val lastSelectedFilterFlow = MutableStateFlow<InboxFilterSelection?>(null)
        private var nextPresetId: Long = 1L
        var failNextPromptDismissal: Boolean = false

        val doneRemoteCalls = mutableListOf<String>()
        val unmarkDoneCalls = mutableListOf<String>()
        val unsubscribeCalls = mutableListOf<String>()
        val toggleSavedCalls = mutableListOf<String>()
        val markReadCalls = mutableListOf<String>()
        val markUnreadCalls = mutableListOf<String>()
        val muteCalls = mutableListOf<String>()
        var nextRefreshResult: Result<Unit> = Result.success(Unit)
        var refreshAllCallCount: Int = 0
        val refreshNotificationsCalls = mutableListOf<Boolean>()

        var doneRemoteBatchCallCount: Int = 0
        var unsubscribeBatchCallCount: Int = 0
        var toggleSavedBatchCallCount: Int = 0
        var markReadBatchCallCount: Int = 0
        var markUnreadBatchCallCount: Int = 0
        var muteBatchCallCount: Int = 0
        var failingIds: Set<String> = emptySet()

        val loadMorePagesRequested = mutableListOf<Int>()
        var nextLoadMoreResult: suspend (Int) -> Result<PagedResult<NotificationItem>> = { page ->
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }

        fun upsertNotifications(items: List<NotificationItem>) {
            itemsFlow.update { current ->
                val byId = current.associateBy { it.id }.toMutableMap()
                items.forEach { byId[it.id] = it }
                byId.values.toList()
            }
        }

        override fun observeNotifications(): Flow<List<NotificationItem>> = itemsFlow

        override fun observeInboxNotificationPromptDismissed(): Flow<Boolean> = promptDismissedFlow

        override fun observeSavedInboxFilters(): Flow<List<SavedInboxFilter>> = savedFiltersFlow

        override suspend fun saveInboxFilter(
            name: String,
            baseFilterKey: String,
            repoFullName: String?,
            reason: NotificationReason?,
            searchQuery: String,
            id: Long,
        ): Result<SavedInboxFilter> {
            val cleanName = SavedInboxFilter.normalizeName(name)
            if (cleanName.isEmpty() || cleanName.length > SavedInboxFilter.MAX_NAME_LENGTH) {
                return Result.failure(IllegalArgumentException("Invalid preset name"))
            }
            val cleanBase = SavedInboxFilter.normalizeBaseFilterKey(baseFilterKey)
            val cleanRepo = SavedInboxFilter.normalizeRepoFullName(repoFullName)
            val cleanQuery = SavedInboxFilter.normalizeSearchQuery(searchQuery)
            if (!SavedInboxFilter.hasActiveCriteria(cleanBase, cleanRepo, reason, cleanQuery)) {
                return Result.failure(IllegalArgumentException("No active criteria"))
            }
            val current = savedFiltersFlow.value
            val existing = if (id > 0L) current.firstOrNull { it.id == id } else null
            val saved =
                SavedInboxFilter(
                    id = existing?.id ?: nextPresetId++,
                    name = cleanName,
                    baseFilterKey = cleanBase,
                    repoFullName = cleanRepo,
                    reason = reason,
                    searchQuery = cleanQuery,
                    sortOrder = existing?.sortOrder ?: ((current.maxOfOrNull { it.sortOrder } ?: -1) + 1),
                )
            savedFiltersFlow.value =
                (current.filterNot { it.id == saved.id } + saved)
                    .sortedWith(compareBy<SavedInboxFilter> { it.sortOrder }.thenBy { it.id })
            return Result.success(saved)
        }

        override suspend fun reorderSavedInboxFilters(orderedIds: List<Long>): Result<Unit> {
            val orderMap = orderedIds.distinct().withIndex().associate { it.value to it.index }
            savedFiltersFlow.update { list ->
                list
                    .map { item ->
                        orderMap[item.id]?.let { newOrder -> item.copy(sortOrder = newOrder) } ?: item
                    }.sortedWith(compareBy<SavedInboxFilter> { it.sortOrder }.thenBy { it.id })
            }
            return Result.success(Unit)
        }

        override suspend fun deleteSavedInboxFilter(id: Long): Result<Unit> {
            savedFiltersFlow.update { list -> list.filterNot { it.id == id } }
            return Result.success(Unit)
        }

        override fun observeLastSelectedInboxFilter(): Flow<InboxFilterSelection?> = lastSelectedFilterFlow

        override suspend fun setLastSelectedInboxFilter(selection: InboxFilterSelection?) {
            lastSelectedFilterFlow.value = selection
        }

        override suspend fun clearLocalData() {
            itemsFlow.value = emptyList()
            savedFiltersFlow.value = emptyList()
            lastSelectedFilterFlow.value = null
        }

        override suspend fun setInboxNotificationPromptDismissed(dismissed: Boolean) {
            if (failNextPromptDismissal) {
                failNextPromptDismissal = false
                throw IllegalStateException("Simulated DataStore write failure")
            }
            promptDismissedFlow.value = dismissed
        }

        override suspend fun markNotificationsDoneRemote(threadIds: List<String>): NotificationBatchResult {
            doneRemoteBatchCallCount++
            return runFakeBatch(threadIds, doneRemoteCalls) { item ->
                item.copy(isDone = true, isUnread = false)
            }
        }

        override suspend fun unmarkNotificationDone(notificationId: String): Result<Unit> {
            unmarkDoneCalls += notificationId
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isDone = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun unsubscribeNotificationThreads(threadIds: List<String>): NotificationBatchResult {
            unsubscribeBatchCallCount++
            return runFakeBatch(threadIds, unsubscribeCalls) { item ->
                item.copy(isDone = true, isUnread = false)
            }
        }

        override suspend fun toggleNotificationSaved(notificationId: String) {
            toggleSavedCalls += notificationId
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isSaved = !it.isSaved) else it }
            }
        }

        override suspend fun toggleNotificationsSaved(notificationIds: List<String>) {
            toggleSavedBatchCallCount++
            val uniqueIds = notificationIds.distinct()
            toggleSavedCalls += uniqueIds
            val idSet = uniqueIds.toSet()
            itemsFlow.update { list ->
                list.map { if (it.id in idSet) it.copy(isSaved = !it.isSaved) else it }
            }
        }

        override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> {
            markReadCalls += notificationId
            if (notificationId in failingIds) {
                return Result.failure(IllegalStateException("Failed $notificationId"))
            }
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isUnread = false) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun markNotificationsReadResult(notificationIds: List<String>): NotificationBatchResult {
            markReadBatchCallCount++
            return runFakeBatch(notificationIds, markReadCalls) { item ->
                item.copy(isUnread = false)
            }
        }

        override suspend fun markNotificationUnreadResult(notificationId: String): Result<Unit> {
            markUnreadCalls += notificationId
            if (notificationId in failingIds) {
                return Result.failure(IllegalStateException("Failed $notificationId"))
            }
            itemsFlow.update { list ->
                list.map { if (it.id == notificationId) it.copy(isUnread = true) else it }
            }
            return Result.success(Unit)
        }

        override suspend fun markNotificationsUnreadResult(notificationIds: List<String>): NotificationBatchResult {
            markUnreadBatchCallCount++
            return runFakeBatch(notificationIds, markUnreadCalls) { item ->
                item.copy(isUnread = true)
            }
        }

        override suspend fun muteNotificationThreads(threadIds: List<String>): NotificationBatchResult {
            muteBatchCallCount++
            return runFakeBatch(threadIds, muteCalls) { item ->
                item.copy(isDone = true, isUnread = false)
            }
        }

        private fun runFakeBatch(
            ids: List<String>,
            recordedCalls: MutableList<String>,
            transform: (NotificationItem) -> NotificationItem,
        ): NotificationBatchResult {
            val uniqueIds = ids.distinct()
            recordedCalls += uniqueIds
            val succeeded = uniqueIds.filter { it !in failingIds }
            val failed = uniqueIds.filter { it in failingIds }
            if (succeeded.isNotEmpty()) {
                val succeededSet = succeeded.toSet()
                itemsFlow.update { list ->
                    list.map { if (it.id in succeededSet) transform(it) else it }
                }
            }
            return NotificationBatchResult(
                succeededIds = succeeded,
                failedCount = failed.size,
                lastError = failed.lastOrNull()?.let { IllegalStateException("Failed $it") },
            )
        }

        override suspend fun refreshAll(): Result<Unit> {
            refreshAllCallCount++
            return nextRefreshResult
        }

        override suspend fun refreshAll(force: Boolean): Result<Unit> {
            refreshAllCallCount++
            return nextRefreshResult
        }

        override suspend fun refreshNotifications(force: Boolean): Result<Unit> {
            refreshNotificationsCalls += force
            return nextRefreshResult
        }

        override suspend fun loadMoreNotifications(
            page: Int,
            perPage: Int,
        ): Result<PagedResult<NotificationItem>> {
            loadMorePagesRequested += page
            return nextLoadMoreResult(page)
        }

        var refreshResult: Result<Unit>
            get() = nextRefreshResult
            set(value) {
                nextRefreshResult = value
            }
    }

    @Test
    fun savedFilterPreset_createSelectFilterMatchAndSecondaryChipsSync() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel

            // Configure combined filters: UNREAD + octocat/hello-world + REVIEW_REQUESTED + "PR"
            vm.selectFilter(InboxFilter.UNREAD)
            vm.selectRepoFilter("octocat/hello-world")
            vm.selectReasonFilter(NotificationReason.REVIEW_REQUESTED)
            vm.updateSearchQuery("PR")
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

            // Save as named preset -> becomes active preset
            vm.savePreset(
                name = "Morning Reviews",
                baseFilter = InboxFilter.UNREAD,
                repoFullName = "octocat/hello-world",
                reason = NotificationReason.REVIEW_REQUESTED,
                searchQuery = "PR",
            )
            assertEquals(1, vm.uiState.value.savedFilters.size)
            val saved =
                vm.uiState.value.savedFilters
                    .first()
            assertEquals("Morning Reviews", saved.name)
            assertEquals(saved.id, vm.uiState.value.activePresetId)
            assertEquals(InboxFilter.UNREAD, vm.uiState.value.selectedFilter)
            assertEquals("octocat/hello-world", vm.uiState.value.selectedRepo)
            assertEquals(NotificationReason.REVIEW_REQUESTED, vm.uiState.value.selectedReason)
            assertEquals("PR", vm.uiState.value.searchQuery)
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

            // Switch to built-in ALL tab -> clears preset's secondary criteria
            vm.selectFilter(InboxFilter.ALL)
            assertNull(vm.uiState.value.activePresetId)
            assertNull(vm.uiState.value.selectedRepo)
            assertNull(vm.uiState.value.selectedReason)
            assertEquals("", vm.uiState.value.searchQuery)
            assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())

            // Tap saved preset again -> re-applies all criteria and filters notifications
            vm.selectSavedFilter(saved)
            assertEquals(saved.id, vm.uiState.value.activePresetId)
            assertEquals(InboxFilter.UNREAD, vm.uiState.value.selectedFilter)
            assertEquals("octocat/hello-world", vm.uiState.value.selectedRepo)
            assertEquals(NotificationReason.REVIEW_REQUESTED, vm.uiState.value.selectedReason)
            assertEquals("PR", vm.uiState.value.searchQuery)
            assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())
        } finally {
            harness.close()
        }
    }

    @Test
    fun savedFilterPreset_restoresAcrossViewModelRecreation_andFallsBackToAllWhenDeleted() {
        val repo = FakeInboxRepository(sampleNotifications())
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm1 =
            InboxViewModel(
                repository = repo,
                customScope = scope1,
                computeDispatcher = Dispatchers.Unconfined,
                timingConfig = InboxTimingConfig(undoTimeoutMs = 0L),
            )
        val collector1 = scope1.launch { vm1.uiState.collect {} }

        try {
            vm1.savePreset(
                name = "Acme Assigned",
                baseFilter = InboxFilter.UNREAD,
                repoFullName = "acme/mobile",
                reason = NotificationReason.ASSIGN,
                searchQuery = "bug",
            )
            val preset =
                vm1.uiState.value.savedFilters
                    .first()
            assertEquals(preset.id, vm1.uiState.value.activePresetId)
            assertEquals(listOf("3"), vm1.uiState.value.allVisibleIds())
        } finally {
            collector1.cancel()
            scope1.cancel()
        }

        // Recreate ViewModel with same repository -> restores last selected custom preset
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm2 =
            InboxViewModel(
                repository = repo,
                customScope = scope2,
                computeDispatcher = Dispatchers.Unconfined,
                timingConfig = InboxTimingConfig(undoTimeoutMs = 0L),
            )
        val collector2 = scope2.launch { vm2.uiState.collect {} }
        try {
            val preset =
                vm2.uiState.value.savedFilters
                    .first()
            assertEquals(preset.id, vm2.uiState.value.activePresetId)
            assertEquals(InboxFilter.UNREAD, vm2.uiState.value.selectedFilter)
            assertEquals("acme/mobile", vm2.uiState.value.selectedRepo)
            assertEquals(NotificationReason.ASSIGN, vm2.uiState.value.selectedReason)
            assertEquals("bug", vm2.uiState.value.searchQuery)
            assertEquals(listOf("3"), vm2.uiState.value.allVisibleIds())

            // Deleting the active preset falls back cleanly to InboxFilter.ALL
            vm2.deleteSavedFilter(preset.id)
            assertTrue(
                vm2.uiState.value.savedFilters
                    .isEmpty(),
            )
            assertNull(vm2.uiState.value.activePresetId)
            assertEquals(
                UiText.StringResource(R.string.inbox_filter_deleted_feedback),
                vm2.uiState.value.snackbarMessage,
            )
            assertEquals(InboxFilter.ALL, vm2.uiState.value.selectedFilter)
            assertNull(vm2.uiState.value.selectedRepo)
            assertNull(vm2.uiState.value.selectedReason)
            assertEquals("", vm2.uiState.value.searchQuery)
            assertEquals(listOf("1", "3", "2"), vm2.uiState.value.allVisibleIds())
        } finally {
            collector2.cancel()
            scope2.cancel()
        }
    }

    @Test
    fun savedFilterPreset_editReorderAndClearOnSignOut() =
        runBlocking {
            val harness = createHarness()
            try {
                val vm = harness.viewModel

                vm.savePreset(
                    name = "First",
                    baseFilter = InboxFilter.REVIEW,
                    repoFullName = null,
                    reason = null,
                    searchQuery = "",
                )
                vm.savePreset(
                    name = "Second",
                    baseFilter = InboxFilter.ASSIGNED,
                    repoFullName = "acme/mobile",
                    reason = null,
                    searchQuery = "",
                )
                val first = vm.uiState.value.savedFilters[0]
                val second = vm.uiState.value.savedFilters[1]
                assertEquals(
                    listOf("First", "Second"),
                    vm.uiState.value.savedFilters
                        .map { it.name },
                )

                // Move second preset up
                vm.moveSavedFilter(second.id, moveUp = true)
                assertEquals(
                    listOf("Second", "First"),
                    vm.uiState.value.savedFilters
                        .map { it.name },
                )

                // Edit active preset updates active filter state in place
                vm.selectSavedFilter(first)
                vm.savePreset(
                    name = "Renamed Mentions",
                    baseFilter = InboxFilter.MENTIONS,
                    repoFullName = "octocat/hello-world",
                    reason = null,
                    searchQuery = "",
                    id = first.id,
                )
                assertEquals(first.id, vm.uiState.value.activePresetId)
                assertEquals(InboxFilter.MENTIONS, vm.uiState.value.selectedFilter)
                assertEquals("octocat/hello-world", vm.uiState.value.selectedRepo)
                assertEquals(listOf("2"), vm.uiState.value.allVisibleIds())

                // Full sign-out clears saved presets and resets active selection to ALL
                harness.repo.clearLocalData()
                assertTrue(
                    vm.uiState.value.savedFilters
                        .isEmpty(),
                )
                assertNull(vm.uiState.value.activePresetId)
                assertEquals(InboxFilter.ALL, vm.uiState.value.selectedFilter)
            } finally {
                harness.close()
            }
        }

    @Test
    fun transientUiUpdates_preserveImmutableListReferences_andSkipStage1AndStage2() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val initialState = vm.uiState.value
            val initialNew = initialState.newNotifications
            val initialEarlier = initialState.earlierNotifications
            val initialRepos = initialState.availableRepos
            val initialStage1 = vm.stage1ComputeCount
            val initialStage2 = vm.stage2ComputeCount

            fun assertStagesUnchanged() {
                val state = vm.uiState.value
                assertSame(initialNew, state.newNotifications)
                assertSame(initialEarlier, state.earlierNotifications)
                assertSame(initialRepos, state.availableRepos)
                assertEquals(initialStage1, vm.stage1ComputeCount)
                assertEquals(initialStage2, vm.stage2ComputeCount)
            }

            // Selection mode + toggles + selectAllVisible + clearSelection
            vm.enterSelectionMode("2")
            assertTrue(vm.uiState.value.allSelectedRead)
            assertStagesUnchanged()

            vm.toggleSelection("1")
            assertFalse(vm.uiState.value.allSelectedRead)
            assertStagesUnchanged()

            vm.selectAllVisible()
            assertEquals(setOf("1", "2", "3"), vm.uiState.value.selectedIds)
            assertStagesUnchanged()

            vm.clearSelection()
            assertFalse(vm.uiState.value.isSelectionMode)
            assertStagesUnchanged()

            // Pagination loading toggle (in-flight and completion with no new items)
            val deferredPage = CompletableDeferred<Result<PagedResult<NotificationItem>>>()
            harness.repo.nextLoadMoreResult = { deferredPage.await() }
            vm.loadMoreNotifications()
            assertTrue(vm.uiState.value.isLoadingMore)
            assertStagesUnchanged()

            deferredPage.complete(Result.success(PagedResult(items = emptyList(), page = 2, hasNextPage = false)))
            assertFalse(vm.uiState.value.isLoadingMore)
            assertStagesUnchanged()

            // Transient snackbar emission + clearSnackbar
            vm.savePreset(
                name = "   ",
                baseFilter = InboxFilter.ALL,
                repoFullName = null,
                reason = null,
                searchQuery = "",
            )
            assertEquals(
                UiText.StringResource(R.string.inbox_filter_validation_name_required),
                vm.uiState.value.snackbarMessage,
            )
            assertStagesUnchanged()

            vm.clearSnackbar()
            assertNull(vm.uiState.value.snackbarMessage)
            assertStagesUnchanged()

            // Search query updates run Stage 2 only (Stage 1 stays cached)
            vm.updateSearchQuery("review")
            assertEquals(initialStage1, vm.stage1ComputeCount)
            assertEquals(initialStage2 + 1, vm.stage2ComputeCount)
        } finally {
            harness.close()
        }
    }

    @Test
    fun preTokenizedSearch_matchesMultiTokenQueriesEquivalently_acrossWhitespaceCaseAndHashPrefix() {
        assertEquals(emptyList<String>(), parseInboxSearchTokens(""))
        assertEquals(emptyList<String>(), parseInboxSearchTokens("   \t\n  "))
        assertEquals(listOf("Review", "PR", "#10"), parseInboxSearchTokens("  Review\t\nPR   #10  "))

        val noNumberItem =
            NotificationItem(
                id = "5",
                repoFullName = "acme/ci",
                title = "Workflow run failed",
                subjectType = "CheckSuite",
                subjectNumber = null,
                reason = NotificationReason.CI_ACTIVITY,
                authorLogin = "bot",
                updatedAtRelative = "1m ago",
                isUnread = true,
                isSaved = false,
                isDone = false,
            )
        val item1 = sampleNotifications()[0]
        assertTrue(matchesInboxSearchTokens(item1, parseInboxSearchTokens("  review  OCTOCAT  #10 ")))
        assertTrue(matchesInboxSearchTokens(item1, parseInboxSearchTokens("alice 10")))
        assertFalse(matchesInboxSearchTokens(noNumberItem, parseInboxSearchTokens("#")))
        assertFalse(matchesInboxSearchTokens(noNumberItem, parseInboxSearchTokens("#10")))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun rapidSearchTyping_updatesSearchQueryImmediately_andDebouncesStage2AndUiState() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val repo = FakeInboxRepository(sampleNotifications())
            val vm =
                InboxViewModel(
                    repository = repo,
                    customScope = scope,
                    computeDispatcher = dispatcher,
                    timingConfig =
                        InboxTimingConfig(
                            undoTimeoutMs = 0L,
                            searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                        ),
                )
            val emissions = mutableListOf<InboxUiState>()
            val collector = scope.launch { vm.uiState.collect { emissions += it } }

            try {
                runCurrent()
                val stage2Before = vm.stage2ComputeCount
                val emissionsBefore = emissions.size

                val keystrokes = listOf("r", "re", "rev", "revi", "revie", "review")
                keystrokes.forEachIndexed { index, query ->
                    vm.updateSearchQuery(query)
                    assertEquals(query, vm.searchQuery.value)
                    assertEquals(query, vm.suggestPresetName())
                    if (index < keystrokes.lastIndex) {
                        advanceTimeBy(25L)
                        runCurrent()
                        assertEquals(stage2Before, vm.stage2ComputeCount)
                        assertEquals(emissionsBefore, emissions.size)
                        assertEquals("", vm.uiState.value.searchQuery)
                        assertFalse(vm.uiState.value.hasSearchQuery)
                    }
                }

                // Just before debounce completes -> still not applied
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS - 1L)
                runCurrent()
                assertEquals(stage2Before, vm.stage2ComputeCount)
                assertEquals(emissionsBefore, emissions.size)

                // Debounce elapses -> single Stage 2 compute and single uiState emission
                advanceTimeBy(1L)
                runCurrent()
                assertEquals(stage2Before + 1, vm.stage2ComputeCount)
                assertEquals(emissionsBefore + 1, emissions.size)
                assertEquals("review", vm.uiState.value.searchQuery)
                assertTrue(vm.uiState.value.hasSearchQuery)
                assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun clearSearchQueryAndBlankTyping_bypassDebounce_andCancelPendingDebounce() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val repo = FakeInboxRepository(sampleNotifications())
            val vm =
                InboxViewModel(
                    repository = repo,
                    customScope = scope,
                    computeDispatcher = dispatcher,
                    timingConfig =
                        InboxTimingConfig(
                            undoTimeoutMs = 0L,
                            searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                        ),
                )
            val collector = scope.launch { vm.uiState.collect {} }

            try {
                runCurrent()

                // Apply an initial search query
                vm.updateSearchQuery("bug")
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS)
                runCurrent()
                assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())
                assertTrue(vm.uiState.value.hasSearchQuery)

                // Start typing a new query, then clear before debounce fires
                vm.updateSearchQuery("review")
                assertEquals("review", vm.searchQuery.value)
                vm.clearSearchQuery()
                runCurrent()

                assertEquals("", vm.searchQuery.value)
                assertEquals("", vm.uiState.value.searchQuery)
                assertFalse(vm.uiState.value.hasSearchQuery)
                assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())

                // Advancing past original debounce must not resurrect cancelled "review" query
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS * 2)
                runCurrent()
                assertEquals("", vm.searchQuery.value)
                assertEquals("", vm.uiState.value.searchQuery)
                assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())

                // Backspacing to blank via updateSearchQuery("") also bypasses debounce immediately
                vm.updateSearchQuery("alice")
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS)
                runCurrent()
                assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

                vm.updateSearchQuery("   ")
                runCurrent()
                assertEquals("   ", vm.searchQuery.value)
                assertEquals("", vm.uiState.value.searchQuery)
                assertFalse(vm.uiState.value.hasSearchQuery)
                assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun selectSavedFilter_bypassesDebounce_andCancelsPendingTypedQuery() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val vm =
                InboxViewModel(
                    repository = FakeInboxRepository(sampleNotifications()),
                    customScope = scope,
                    computeDispatcher = dispatcher,
                    timingConfig =
                        InboxTimingConfig(
                            undoTimeoutMs = 0L,
                            searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                        ),
                )
            val collector = scope.launch { vm.uiState.collect {} }

            try {
                runCurrent()
                vm.savePreset(
                    name = "Bug triage",
                    baseFilter = InboxFilter.ALL,
                    repoFullName = null,
                    reason = null,
                    searchQuery = "bug",
                )
                runCurrent()
                val preset =
                    vm.uiState.value.savedFilters
                        .first()
                assertEquals("bug", vm.searchQuery.value)
                assertEquals("bug", vm.uiState.value.searchQuery)
                assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

                // Switch to built-in filter -> clears preset query immediately
                vm.selectFilter(InboxFilter.ALL)
                runCurrent()
                assertEquals("", vm.searchQuery.value)
                assertEquals("", vm.uiState.value.searchQuery)
                assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())

                // Start typing an un-debounced query, then tap saved preset -> bypasses debounce immediately
                vm.updateSearchQuery("alice")
                assertEquals("alice", vm.searchQuery.value)
                vm.selectSavedFilter(preset)
                runCurrent()

                assertEquals(preset.id, vm.uiState.value.activePresetId)
                assertEquals("bug", vm.searchQuery.value)
                assertEquals("bug", vm.uiState.value.searchQuery)
                assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())

                // Pending "alice" debounce was cancelled and does not overwrite preset
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS * 2)
                runCurrent()
                assertEquals("bug", vm.searchQuery.value)
                assertEquals("bug", vm.uiState.value.searchQuery)
                assertEquals(listOf("3"), vm.uiState.value.allVisibleIds())
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun presetEditAndDelete_keepSearchQuerySynchronizedImmediately() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val vm =
                InboxViewModel(
                    repository = FakeInboxRepository(sampleNotifications()),
                    customScope = scope,
                    computeDispatcher = dispatcher,
                    timingConfig =
                        InboxTimingConfig(
                            undoTimeoutMs = 0L,
                            searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                        ),
                )
            val collector = scope.launch { vm.uiState.collect {} }

            try {
                runCurrent()
                vm.savePreset(
                    name = "Bug triage",
                    baseFilter = InboxFilter.ALL,
                    repoFullName = null,
                    reason = null,
                    searchQuery = "bug",
                )
                runCurrent()
                val preset =
                    vm.uiState.value.savedFilters
                        .first()

                // Editing the active preset's searchQuery syncs immediately
                vm.savePreset(
                    name = "Bug triage",
                    baseFilter = InboxFilter.ALL,
                    repoFullName = null,
                    reason = null,
                    searchQuery = "alice",
                    id = preset.id,
                )
                runCurrent()
                assertEquals("alice", vm.searchQuery.value)
                assertEquals("alice", vm.uiState.value.searchQuery)
                assertEquals(listOf("1"), vm.uiState.value.allVisibleIds())

                // Deleting the active preset clears searchQuery immediately
                vm.deleteSavedFilter(preset.id)
                runCurrent()
                assertEquals("", vm.searchQuery.value)
                assertEquals("", vm.uiState.value.searchQuery)
                assertEquals(listOf("1", "3", "2"), vm.uiState.value.allVisibleIds())
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    @Test
    fun refresh_callsRefreshNotificationsForceTrue_andNeverCallsRefreshAll() {
        val harness = createHarness()
        try {
            val vm = harness.viewModel
            val item = sampleNotifications().first()

            vm.requestMarkDone(item)
            vm.refresh()

            assertEquals(listOf(true), harness.repo.refreshNotificationsCalls)
            assertEquals(0, harness.repo.refreshAllCallCount)
            assertEquals(listOf(item.id), harness.repo.doneRemoteCalls)
            assertFalse(vm.uiState.value.isRefreshing)
            assertNull(vm.uiState.value.error)
        } finally {
            harness.close()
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
