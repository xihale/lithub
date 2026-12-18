package com.lithub.android.feature.inbox

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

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
    UNSUBSCRIBE,
}

@Immutable
data class PendingInboxAction(
    val item: NotificationItem,
    val type: PendingInboxActionType,
)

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
    val pendingAction: PendingInboxAction? = null,
    val selectedIds: ImmutableSet<String> = persistentSetOf(),
    val isSelectionMode: Boolean = false,
    val isBatchActionInProgress: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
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
    val pendingAction: PendingInboxAction? = null,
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
)

@HiltViewModel
class InboxViewModel @VisibleForTesting internal constructor(
    private val repository: LitHubRepository,
    private val customScope: CoroutineScope?,
    computeDispatcher: CoroutineDispatcher,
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

    @Volatile
    private var latestItemsById: Map<String, NotificationItem> = emptyMap()

    val uiState: StateFlow<InboxUiState> = combine(
        repository.observeNotifications(),
        filterState,
        pendingState,
        selectionState,
        statusState,
    ) { allItems, filters, pending, selection, status ->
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
            pendingAction = pending.pendingAction,
            selectedIds = validSelectedIds.toImmutableSet(),
            isSelectionMode = selection.isSelectionMode || validSelectedIds.isNotEmpty(),
            isBatchActionInProgress = selection.isBatchActionInProgress,
            isLoading = false,
            isRefreshing = status.isRefreshing,
            errorMessage = status.errorMessage,
            snackbarMessage = status.snackbarMessage,
        )
    }.flowOn(computeDispatcher).stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    fun refresh() {
        if (statusState.value.isRefreshing) return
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

    fun markAllRead() {
        if (uiState.value.unreadCount == 0) return
        scope.launch {
            repository.markAllNotificationsRead()
                .onSuccess {
                    statusState.update { it.copy(snackbarMessage = "All notifications marked read") }
                }
                .onFailure { error ->
                    statusState.update {
                        it.copy(snackbarMessage = GitHubErrorFormatter.format(error))
                    }
                }
        }
    }

    fun toggleSaved(notificationId: String) {
        val wasSaved = latestItemsById[notificationId]?.isSaved == true
        scope.launch {
            repository.toggleNotificationSaved(notificationId)
            statusState.update {
                it.copy(
                    snackbarMessage = if (wasSaved) {
                        "Removed from saved (this device)"
                    } else {
                        "Saved on this device"
                    },
                )
            }
        }
    }

    fun requestMarkDone(item: NotificationItem) {
        stagePendingAction(PendingInboxAction(item = item, type = PendingInboxActionType.DONE))
    }

    fun requestUnsubscribe(item: NotificationItem) {
        stagePendingAction(PendingInboxAction(item = item, type = PendingInboxActionType.UNSUBSCRIBE))
    }

    private fun stagePendingAction(next: PendingInboxAction) {
        val previous = pendingState.value.pendingAction
        if (previous != null && previous.item.id != next.item.id) {
            commitPendingAction(previous)
        }
        pendingState.update { state ->
            state.copy(
                hiddenIds = state.hiddenIds + next.item.id,
                pendingAction = next,
            )
        }
    }

    fun undoPendingAction(notificationId: String) {
        pendingState.update { state ->
            state.copy(
                hiddenIds = state.hiddenIds - notificationId,
                pendingAction = state.pendingAction?.takeUnless { it.item.id == notificationId },
            )
        }
    }

    fun commitPendingAction(action: PendingInboxAction) {
        val notificationId = action.item.id
        pendingState.update { state ->
            state.copy(
                pendingAction = state.pendingAction?.takeUnless { it.item.id == notificationId },
            )
        }
        scope.launch {
            val result = when (action.type) {
                PendingInboxActionType.DONE -> repository.markNotificationDoneRemote(notificationId)
                PendingInboxActionType.UNSUBSCRIBE -> repository.unsubscribeNotificationThread(notificationId)
            }
            result
                .onSuccess {
                    pendingState.update { it.copy(hiddenIds = it.hiddenIds - notificationId) }
                }
                .onFailure { error ->
                    pendingState.update { it.copy(hiddenIds = it.hiddenIds - notificationId) }
                    statusState.update {
                        it.copy(snackbarMessage = GitHubErrorFormatter.format(error))
                    }
                }
        }
    }

    fun muteThread(item: NotificationItem) {
        pendingState.update { it.copy(hiddenIds = it.hiddenIds + item.id) }
        scope.launch {
            repository.muteNotificationThread(item.id)
                .onSuccess {
                    pendingState.update { it.copy(hiddenIds = it.hiddenIds - item.id) }
                    statusState.update { it.copy(snackbarMessage = "Muted notifications for this thread") }
                }
                .onFailure { error ->
                    pendingState.update { it.copy(hiddenIds = it.hiddenIds - item.id) }
                    statusState.update {
                        it.copy(snackbarMessage = GitHubErrorFormatter.format(error))
                    }
                }
        }
    }

    // --- Multi-select Batch Mode ---

    fun enterSelectionMode(initialNotificationId: String? = null) {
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

    fun clearSnackbar() {
        statusState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        if (pendingState.value.hiddenIds.isNotEmpty()) {
            pendingState.value = InboxPendingState()
        }
        super.onCleared()
    }

    private fun plural(count: Int, singular: String = "notification", plural: String = "notifications"): String =
        if (count == 1) singular else plural
}
