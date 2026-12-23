package com.lithub.android.feature.inbox

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.isHighSignalFocus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Splits notifications into high-signal direct items ([NotificationReason.isHighSignalFocus])
 * and lower-priority other updates, preserving relative ordering within each partition.
 */
internal fun partitionFocusNotifications(
    items: List<NotificationItem>,
): Pair<List<NotificationItem>, List<NotificationItem>> {
    return items.partition { it.reason.isHighSignalFocus }
}

enum class InboxFilter(val label: String) {
    ALL("All"),
    REVIEW("Review"),
    MENTIONS("Mentions"),
    ASSIGNED("Assigned"),
    SAVED("Saved"),
    DONE("Done"),
}

enum class PendingInboxActionType {
    DONE,
    MUTE,
    UNSUBSCRIBE,
}

@Immutable
data class PendingInboxBatch(
    val items: ImmutableList<NotificationItem>,
    val type: PendingInboxActionType,
    val batchId: Long,
    val deadlineMs: Long = 0L,
    val totalDurationMs: Long = InboxViewModel.DEFAULT_UNDO_TIMEOUT_MS,
) {
    val count: Int
        get() = items.size
}

@Immutable
data class InboxUiState(
    val selectedFilter: InboxFilter = InboxFilter.ALL,
    val selectedRepo: String? = null,
    val selectedReason: NotificationReason? = null,
    val availableRepos: ImmutableList<String> = persistentListOf(),
    val newNotifications: ImmutableList<NotificationItem> = persistentListOf(),
    val earlierNotifications: ImmutableList<NotificationItem> = persistentListOf(),
    val unreadCount: Int = 0,
    val savedCount: Int = 0,
    val doneCount: Int = 0,
    val totalActiveCount: Int = 0,
    val pendingBatch: PendingInboxBatch? = null,
    val selectedIds: ImmutableSet<String> = persistentSetOf(),
    val allSelectedRead: Boolean = false,
    val isSelectionMode: Boolean = false,
    val isBatchActionInProgress: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val snackbarActionLabel: String? = null,
    val snackbarEventId: Long = 0L,
    val notificationPromptDismissed: Boolean = false,
) {
    val isEmpty: Boolean
        get() = !isLoading && newNotifications.isEmpty() && earlierNotifications.isEmpty()

    val selectedCount: Int
        get() = selectedIds.size

    val visibleCount: Int
        get() = newNotifications.size + earlierNotifications.size

    val hasSecondaryFilters: Boolean
        get() = selectedRepo != null || selectedReason != null
}

private data class InboxFilterState(
    val filter: InboxFilter = InboxFilter.ALL,
    val selectedRepo: String? = null,
    val selectedReason: NotificationReason? = null,
)

private data class InboxPendingState(
    val hiddenIds: Set<String> = emptySet(),
    val pendingBatch: PendingInboxBatch? = null,
)

private data class InboxSelectionState(
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val isBatchActionInProgress: Boolean = false,
)

private data class InboxStatusState(
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val snackbarActionLabel: String? = null,
    val snackbarEventId: Long = 0L,
)

@HiltViewModel
class InboxViewModel @VisibleForTesting internal constructor(
    private val repository: LitHubRepository,
    private val customScope: CoroutineScope?,
    computeDispatcher: CoroutineDispatcher,
    private val undoTimeoutMs: Long = DEFAULT_UNDO_TIMEOUT_MS,
    private val minExtensionWindowMs: Long = MIN_EXTENSION_WINDOW_MS,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) : ViewModel() {

    @Inject
    constructor(repository: LitHubRepository) : this(
        repository = repository,
        customScope = null,
        computeDispatcher = Dispatchers.Default,
    )

    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val filterState = MutableStateFlow(InboxFilterState())
    private val pendingState = MutableStateFlow(InboxPendingState())
    private val selectionState = MutableStateFlow(InboxSelectionState())
    private val statusState = MutableStateFlow(InboxStatusState())

    private var nextBatchId: Long = 1L
    private var nextSnackbarEventId: Long = 1L
    private var pendingSnackbarRetryAction: (() -> Unit)? = null
    private var pendingCommitJob: Job? = null
    private var pendingDeadlineMs: Long = 0L
    private var isScreenActive: Boolean = true

    @Volatile
    private var latestItemsById: Map<String, NotificationItem> = emptyMap()

    val uiState: StateFlow<InboxUiState> = combine(
        combine(
            repository.observeNotifications(),
            repository.observeInboxNotificationPromptDismissed(),
        ) { items, promptDismissed -> items to promptDismissed },
        filterState,
        pendingState,
        selectionState,
        statusState,
    ) { (allItems, promptDismissed), filters, pending, selection, status ->
        latestItemsById = allItems.associateBy { it.id }

        val visibleAll = allItems.filter { it.id !in pending.hiddenIds }
        val activeItems = visibleAll.filter { !it.isDone }
        val savedItems = visibleAll.filter { it.isSaved }
        val doneItems = visibleAll.filter { it.isDone }

        val baseFiltered = when (filters.filter) {
            InboxFilter.ALL -> activeItems
            InboxFilter.REVIEW -> activeItems.filter {
                it.reason == NotificationReason.REVIEW_REQUESTED
            }
            InboxFilter.MENTIONS -> activeItems.filter {
                it.reason == NotificationReason.MENTION ||
                    it.reason == NotificationReason.COMMENT
            }
            InboxFilter.ASSIGNED -> activeItems.filter {
                it.reason == NotificationReason.ASSIGN
            }
            InboxFilter.SAVED -> savedItems
            InboxFilter.DONE -> doneItems
        }

        val availableRepos = buildList {
            visibleAll.mapNotNull { it.repoFullName.takeIf(String::isNotBlank) }
                .distinct()
                .sorted()
                .forEach(::add)
            val activeRepo = filters.selectedRepo
            if (!activeRepo.isNullOrBlank() && activeRepo !in this) {
                add(activeRepo)
            }
        }

        val filtered = baseFiltered.filter { item ->
            val matchesRepo = filters.selectedRepo == null || item.repoFullName == filters.selectedRepo
            val matchesReason = filters.selectedReason == null || item.reason == filters.selectedReason
            matchesRepo && matchesReason
        }

        val (newItems, earlierItems) = filtered.partition { it.isUnread }

        val visibleIds = visibleAll.mapTo(HashSet()) { it.id }
        val validSelectedIds = selection.selectedIds.filterTo(LinkedHashSet()) { it in visibleIds }
        val allSelectedRead = validSelectedIds.isNotEmpty() && newItems.none { it.id in validSelectedIds }

        InboxUiState(
            selectedFilter = filters.filter,
            selectedRepo = filters.selectedRepo,
            selectedReason = filters.selectedReason,
            availableRepos = availableRepos.toImmutableList(),
            newNotifications = newItems.toImmutableList(),
            earlierNotifications = earlierItems.toImmutableList(),
            unreadCount = activeItems.count { it.isUnread },
            savedCount = savedItems.size,
            doneCount = doneItems.size,
            totalActiveCount = activeItems.size,
            pendingBatch = pending.pendingBatch,
            selectedIds = validSelectedIds.toImmutableSet(),
            allSelectedRead = allSelectedRead,
            isSelectionMode = selection.isSelectionMode || validSelectedIds.isNotEmpty(),
            isBatchActionInProgress = selection.isBatchActionInProgress,
            isLoading = status.isRefreshing && visibleAll.isEmpty() && status.errorMessage == null,
            isRefreshing = status.isRefreshing,
            errorMessage = status.errorMessage,
            snackbarMessage = status.snackbarMessage,
            snackbarActionLabel = status.snackbarActionLabel,
            snackbarEventId = status.snackbarEventId,
            notificationPromptDismissed = promptDismissed,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    fun refresh() {
        if (statusState.value.isRefreshing) return
        commitPendingBatch()
        scope.launch {
            statusState.update { it.copy(isRefreshing = true, errorMessage = null) }
            repository.refreshAll()
                .onSuccess {
                    statusState.update { it.copy(isRefreshing = false, errorMessage = null) }
                }
                .onFailure { error ->
                    val message = GitHubErrorFormatter.format(error)
                    statusState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = message,
                            snackbarMessage = message,
                        )
                    }
                }
        }
    }

    fun selectFilter(filter: InboxFilter) {
        if (filterState.value.filter != filter) {
            commitPendingBatch()
        }
        filterState.update { it.copy(filter = filter) }
    }

    fun selectRepoFilter(repoFullName: String?) {
        filterState.update { it.copy(selectedRepo = repoFullName?.takeIf(String::isNotBlank)) }
    }

    fun selectReasonFilter(reason: NotificationReason?) {
        filterState.update { it.copy(selectedReason = reason) }
    }

    fun clearSecondaryFilters() {
        filterState.update { it.copy(selectedRepo = null, selectedReason = null) }
    }

    fun clearAllFilters() {
        filterState.value = InboxFilterState()
    }

    fun markRead(notificationId: String) {
        scope.launch {
            repository.markNotificationReadResult(notificationId)
                .onFailure { error ->
                    statusState.update {
                        it.copy(snackbarMessage = GitHubErrorFormatter.format(error))
                    }
                }
        }
    }

    fun markUnread(notificationId: String) {
        scope.launch {
            repository.markNotificationUnreadResult(notificationId)
                .onSuccess {
                    emitTransientSnackbar("Marked as unread (this device)")
                }
                .onFailure { error ->
                    emitTransientSnackbar(GitHubErrorFormatter.format(error))
                }
        }
    }

    fun markAllRead() {
        if (uiState.value.unreadCount == 0) return
        commitPendingBatch()
        scope.launch {
            repository.markAllNotificationsRead()
                .onSuccess {
                    emitTransientSnackbar("All notifications marked read")
                }
                .onFailure { error ->
                    emitTransientSnackbar(GitHubErrorFormatter.format(error))
                }
        }
    }

    fun toggleSaved(notificationId: String) {
        val wasSaved = latestItemsById[notificationId]?.isSaved == true
        scope.launch {
            repository.toggleNotificationSaved(notificationId)
            emitTransientSnackbar(
                if (wasSaved) {
                    "Removed from saved (this device)"
                } else {
                    "Saved on this device"
                },
            )
        }
    }

    fun requestMarkDone(item: NotificationItem) {
        stagePendingAction(item = item, type = PendingInboxActionType.DONE)
    }

    fun requestMute(item: NotificationItem) {
        stagePendingAction(item = item, type = PendingInboxActionType.MUTE)
    }

    fun requestUnsubscribe(item: NotificationItem) {
        stagePendingAction(item = item, type = PendingInboxActionType.UNSUBSCRIBE)
    }

    private fun stagePendingAction(item: NotificationItem, type: PendingInboxActionType) {
        val currentState = pendingState.value
        if (item.id in currentState.hiddenIds) return

        val previousBatch = currentState.pendingBatch
        val coalescing = previousBatch != null && previousBatch.type == type
        if (previousBatch != null && !coalescing) {
            commitBatchInternal(previousBatch)
        }

        val nowMs = clockMs()
        val effectiveDelayMs: Long?
        val nextDeadlineMs: Long
        val nextTotalDurationMs: Long

        if (!coalescing) {
            effectiveDelayMs = undoTimeoutMs
            nextDeadlineMs = if (undoTimeoutMs > 0L) nowMs + undoTimeoutMs else nowMs
            nextTotalDurationMs = undoTimeoutMs
        } else {
            val remainingMs = pendingDeadlineMs - nowMs
            if (undoTimeoutMs > 0L && remainingMs < minExtensionWindowMs) {
                effectiveDelayMs = minExtensionWindowMs
                nextDeadlineMs = nowMs + minExtensionWindowMs
                nextTotalDurationMs = previousBatch.totalDurationMs.coerceAtLeast(minExtensionWindowMs)
            } else {
                effectiveDelayMs = null
                nextDeadlineMs = pendingDeadlineMs
                nextTotalDurationMs = previousBatch.totalDurationMs
            }
        }

        val updatedBatch = if (coalescing) {
            previousBatch.copy(
                items = (previousBatch.items + item).toImmutableList(),
                deadlineMs = nextDeadlineMs,
                totalDurationMs = nextTotalDurationMs,
            )
        } else {
            PendingInboxBatch(
                items = persistentListOf(item),
                type = type,
                batchId = nextBatchId++,
                deadlineMs = nextDeadlineMs,
                totalDurationMs = nextTotalDurationMs,
            )
        }

        pendingState.update { state ->
            state.copy(
                hiddenIds = state.hiddenIds + item.id,
                pendingBatch = updatedBatch,
            )
        }

        if (effectiveDelayMs != null) {
            schedulePendingCommit(
                batchId = updatedBatch.batchId,
                delayMs = effectiveDelayMs,
                nowMs = nowMs,
            )
        }
    }

    private fun schedulePendingCommit(batchId: Long, delayMs: Long, nowMs: Long) {
        pendingCommitJob?.cancel()
        if (delayMs <= 0L) {
            pendingDeadlineMs = nowMs
            return
        }
        pendingDeadlineMs = nowMs + delayMs
        pendingCommitJob = scope.launch {
            delay(delayMs)
            val active = pendingState.value.pendingBatch
            if (active != null && active.batchId == batchId) {
                commitBatchInternal(active)
            }
        }
    }

    fun undoPendingBatch() {
        pendingCommitJob?.cancel()
        pendingCommitJob = null
        pendingDeadlineMs = 0L
        pendingState.update { state ->
            val batch = state.pendingBatch ?: return@update state
            val restoredIds = batch.items.mapTo(HashSet()) { it.id }
            state.copy(
                hiddenIds = state.hiddenIds - restoredIds,
                pendingBatch = null,
            )
        }
    }

    fun commitPendingBatch() {
        val active = pendingState.value.pendingBatch ?: return
        commitBatchInternal(active)
    }

    fun onScreenResumed() {
        isScreenActive = true
    }

    fun onScreenDisposed() {
        isScreenActive = false
        commitPendingBatch()
        clearSnackbar()
    }

    fun currentClockMs(): Long = clockMs()

    private fun commitBatchInternal(batch: PendingInboxBatch) {
        if (pendingState.value.pendingBatch?.batchId == batch.batchId) {
            pendingCommitJob?.cancel()
            pendingCommitJob = null
            pendingDeadlineMs = 0L
            pendingState.update { state ->
                if (state.pendingBatch?.batchId == batch.batchId) {
                    state.copy(pendingBatch = null)
                } else {
                    state
                }
            }
        }

        val ids = batch.items.map { it.id }
        if (ids.isEmpty()) return

        scope.launch {
            var failedCount = 0
            var lastError: Throwable? = null
            ids.forEach { notificationId ->
                val result = when (batch.type) {
                    PendingInboxActionType.DONE -> repository.markNotificationDoneRemote(notificationId)
                    PendingInboxActionType.MUTE -> repository.muteNotificationThread(notificationId)
                    PendingInboxActionType.UNSUBSCRIBE -> repository.unsubscribeNotificationThread(notificationId)
                }
                result
                    .onSuccess {
                        pendingState.update { it.copy(hiddenIds = it.hiddenIds - notificationId) }
                    }
                    .onFailure { error ->
                        failedCount++
                        lastError = error
                        pendingState.update { it.copy(hiddenIds = it.hiddenIds - notificationId) }
                    }
            }
            if (failedCount > 0) {
                val message = if (failedCount == 1) {
                    lastError?.let(GitHubErrorFormatter::format) ?: "Action failed"
                } else {
                    "$failedCount ${plural(failedCount)} failed to update"
                }
                emitTransientSnackbar(message)
            }
        }
    }

    fun muteThread(item: NotificationItem) {
        requestMute(item)
    }

    // --- Multi-select Batch Mode ---

    fun enterSelectionMode(initialNotificationId: String? = null) {
        commitPendingBatch()
        selectionState.update { state ->
            val updatedIds = if (initialNotificationId != null) {
                state.selectedIds + initialNotificationId
            } else {
                state.selectedIds
            }
            state.copy(
                isSelectionMode = true,
                selectedIds = updatedIds,
            )
        }
    }

    fun toggleSelection(notificationId: String) {
        selectionState.update { state ->
            val updatedIds = if (notificationId in state.selectedIds) {
                state.selectedIds - notificationId
            } else {
                state.selectedIds + notificationId
            }
            state.copy(
                isSelectionMode = updatedIds.isNotEmpty(),
                selectedIds = updatedIds,
            )
        }
    }

    fun selectAllVisible() {
        val visibleIds = buildSet {
            uiState.value.newNotifications.forEach { add(it.id) }
            uiState.value.earlierNotifications.forEach { add(it.id) }
        }
        if (visibleIds.isEmpty()) return
        selectionState.update { state ->
            state.copy(
                isSelectionMode = true,
                selectedIds = visibleIds,
            )
        }
    }

    fun clearSelection() {
        selectionState.value = InboxSelectionState()
    }

    fun batchMarkRead() {
        runBatchAction(
            action = { id -> repository.markNotificationReadResult(id) },
            successMessage = { count -> "Marked $count ${plural(count)} read" },
            partialMessage = { ok, failed -> "Marked $ok read; $failed failed" },
        )
    }

    fun batchMarkUnread() {
        runBatchAction(
            action = { id -> repository.markNotificationUnreadResult(id) },
            successMessage = { count -> "Marked $count ${plural(count)} unread (this device)" },
            partialMessage = { ok, failed -> "Marked $ok unread; $failed failed" },
        )
    }

    fun batchMarkDone() {
        runBatchAction(
            action = { id -> repository.markNotificationDoneRemote(id) },
            successMessage = { count -> "Marked $count ${plural(count)} done" },
            partialMessage = { ok, failed -> "Marked $ok done; $failed failed" },
        )
    }

    fun batchUnsubscribe() {
        runBatchAction(
            action = { id -> repository.unsubscribeNotificationThread(id) },
            successMessage = { count -> "Unsubscribed from $count ${plural(count, "thread", "threads")}" },
            partialMessage = { ok, failed -> "Unsubscribed from $ok; $failed failed" },
        )
    }

    fun batchToggleSaved() {
        val ids = selectionState.value.selectedIds.toList()
        if (ids.isEmpty() || selectionState.value.isBatchActionInProgress) return

        val items = ids.mapNotNull { latestItemsById[it] }
        val unsavedIds = items.filter { !it.isSaved }.map { it.id }
        val targetIds = unsavedIds.ifEmpty { ids }
        val saving = unsavedIds.isNotEmpty()

        scope.launch {
            selectionState.update { it.copy(isBatchActionInProgress = true) }
            targetIds.forEach { id ->
                repository.toggleNotificationSaved(id)
            }
            selectionState.value = InboxSelectionState()
            statusState.update {
                it.copy(
                    snackbarMessage = if (saving) {
                        "Saved ${targetIds.size} ${plural(targetIds.size)} on this device"
                    } else {
                        "Removed ${targetIds.size} local ${plural(targetIds.size, "save", "saves")}"
                    },
                )
            }
        }
    }

    private fun runBatchAction(
        action: suspend (String) -> Result<Unit>,
        successMessage: (Int) -> String,
        partialMessage: (Int, Int) -> String,
    ) {
        val ids = selectionState.value.selectedIds.toList()
        if (ids.isEmpty() || selectionState.value.isBatchActionInProgress) return

        scope.launch {
            selectionState.update { it.copy(isBatchActionInProgress = true) }
            var succeeded = 0
            var failed = 0
            var lastError: Throwable? = null
            ids.forEach { id ->
                action(id)
                    .onSuccess { succeeded++ }
                    .onFailure { error ->
                        failed++
                        lastError = error
                    }
            }
            selectionState.value = InboxSelectionState()
            val message = when {
                failed == 0 -> successMessage(succeeded)
                succeeded == 0 -> lastError?.let(GitHubErrorFormatter::format) ?: "Action failed"
                else -> partialMessage(succeeded, failed)
            }
            statusState.update { it.copy(snackbarMessage = message) }
        }
    }

    fun dismissNotificationPrompt() {
        scope.launch {
            runCatching {
                repository.setInboxNotificationPromptDismissed(true)
            }.onFailure {
                pendingSnackbarRetryAction = { dismissNotificationPrompt() }
                statusState.update {
                    it.copy(
                        snackbarMessage = "Couldn't save notification preference",
                        snackbarActionLabel = "Retry",
                        snackbarEventId = nextSnackbarEventId++,
                    )
                }
            }
        }
    }

    fun onSnackbarAction() {
        val action = pendingSnackbarRetryAction
        pendingSnackbarRetryAction = null
        clearSnackbar()
        action?.invoke()
    }

    private fun emitTransientSnackbar(message: String) {
        if (!isScreenActive) return
        pendingSnackbarRetryAction = null
        statusState.update {
            it.copy(
                snackbarMessage = message,
                snackbarActionLabel = null,
                snackbarEventId = nextSnackbarEventId++,
            )
        }
    }

    fun clearSnackbar() {
        pendingSnackbarRetryAction = null
        statusState.update {
            it.copy(
                snackbarMessage = null,
                snackbarActionLabel = null,
            )
        }
    }

    override fun onCleared() {
        pendingCommitJob?.cancel()
        pendingCommitJob = null
        if (pendingState.value.hiddenIds.isNotEmpty() || pendingState.value.pendingBatch != null) {
            pendingState.value = InboxPendingState()
        }
        super.onCleared()
    }

    private fun plural(count: Int, singular: String = "notification", plural: String = "notifications"): String =
        if (count == 1) singular else plural

    companion object {
        internal const val DEFAULT_UNDO_TIMEOUT_MS = 4_000L
        internal const val MIN_EXTENSION_WINDOW_MS = 1_500L
    }
}
