package com.lithub.android.feature.inbox

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InboxFilter(val label: String) {
    ALL("All"),
    REVIEW("Review"),
    MENTIONS("Mentions"),
}

@Immutable
data class InboxUiState(
    val selectedFilter: InboxFilter = InboxFilter.ALL,
    val newNotifications: ImmutableList<NotificationItem> = persistentListOf(),
    val earlierNotifications: ImmutableList<NotificationItem> = persistentListOf(),
    val unreadCount: Int = 0,
    val totalActiveCount: Int = 0,
    val pendingUndoItem: NotificationItem? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && newNotifications.isEmpty() && earlierNotifications.isEmpty()
}

private data class InboxStatusState(
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(InboxFilter.ALL)
    private val pendingDoneIds = MutableStateFlow<Set<String>>(emptySet())
    private val pendingUndoItem = MutableStateFlow<NotificationItem?>(null)
    private val statusState = MutableStateFlow(InboxStatusState())

    val uiState: StateFlow<InboxUiState> = combine(
        repository.observeNotifications(),
        selectedFilter,
        pendingDoneIds,
        pendingUndoItem,
        statusState,
    ) { allItems, filter, hiddenIds, undoItem, status ->
        val activeItems = allItems.filter { !it.isDone && it.id !in hiddenIds }
        val filtered = when (filter) {
            InboxFilter.ALL -> activeItems
            InboxFilter.REVIEW -> activeItems.filter {
                it.reason == NotificationReason.REVIEW_REQUESTED ||
                    it.reason == NotificationReason.ASSIGN
            }
            InboxFilter.MENTIONS -> activeItems.filter {
                it.reason == NotificationReason.MENTION ||
                    it.reason == NotificationReason.COMMENT
            }
        }

        val (newItems, earlierItems) = filtered.partition {
            it.groupSection.equals("TODAY", ignoreCase = true) ||
                it.groupSection.equals("NEW", ignoreCase = true)
        }

        InboxUiState(
            selectedFilter = filter,
            newNotifications = newItems.toImmutableList(),
            earlierNotifications = earlierItems.toImmutableList(),
            unreadCount = activeItems.count { it.isUnread },
            totalActiveCount = activeItems.size,
            pendingUndoItem = undoItem,
            isLoading = false,
            isRefreshing = status.isRefreshing,
            errorMessage = status.errorMessage,
            snackbarMessage = status.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    fun refresh() {
        if (statusState.value.isRefreshing) return
        viewModelScope.launch {
            statusState.update { it.copy(isRefreshing = true, errorMessage = null) }
            repository.refreshAll()
                .onSuccess {
                    statusState.update { it.copy(isRefreshing = false, errorMessage = null) }
                }
                .onFailure { error ->
                    statusState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = error.message ?: "Unable to refresh notifications",
                            snackbarMessage = error.message ?: "Refresh failed",
                        )
                    }
                }
        }
    }

    fun selectFilter(filter: InboxFilter) {
        selectedFilter.value = filter
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationReadResult(notificationId)
                .onFailure { error ->
                    statusState.update {
                        it.copy(snackbarMessage = error.message ?: "Failed to mark notification read")
                    }
                }
        }
    }

    fun markAllRead() {
        if (uiState.value.unreadCount == 0) return
        viewModelScope.launch {
            repository.markAllNotificationsRead()
                .onSuccess {
                    statusState.update { it.copy(snackbarMessage = "All notifications marked read") }
                }
                .onFailure { error ->
                    statusState.update {
                        it.copy(snackbarMessage = error.message ?: "Failed to mark all notifications read")
                    }
                }
        }
    }

    fun requestMarkDone(item: NotificationItem) {
        val previous = pendingUndoItem.value
        if (previous != null && previous.id != item.id) {
            commitDone(previous.id)
        }
        pendingDoneIds.update { it + item.id }
        pendingUndoItem.value = item
    }

    fun undoMarkDone(notificationId: String) {
        pendingDoneIds.update { it - notificationId }
        if (pendingUndoItem.value?.id == notificationId) {
            pendingUndoItem.value = null
        }
    }

    fun commitDone(notificationId: String) {
        if (pendingUndoItem.value?.id == notificationId) {
            pendingUndoItem.value = null
        }
        viewModelScope.launch {
            repository.markNotificationDoneResult(notificationId)
                .onSuccess {
                    pendingDoneIds.update { it - notificationId }
                }
                .onFailure { error ->
                    pendingDoneIds.update { it - notificationId }
                    statusState.update {
                        it.copy(snackbarMessage = error.message ?: "Failed to mark notification done")
                    }
                }
        }
    }

    fun muteThread(item: NotificationItem) {
        pendingDoneIds.update { it + item.id }
        viewModelScope.launch {
            repository.muteNotificationThread(item.id)
                .onSuccess {
                    statusState.update { it.copy(snackbarMessage = "Muted notifications for this thread") }
                }
                .onFailure { error ->
                    pendingDoneIds.update { it - item.id }
                    statusState.update {
                        it.copy(snackbarMessage = error.message ?: "Failed to mute thread")
                    }
                }
        }
    }

    fun clearSnackbar() {
        statusState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        val remaining = pendingDoneIds.value
        if (remaining.isNotEmpty()) {
            // Note: viewModelScope is cancelled onCleared; normal dismissal commits via snackbar.
            pendingDoneIds.value = emptySet()
        }
        super.onCleared()
    }
}
