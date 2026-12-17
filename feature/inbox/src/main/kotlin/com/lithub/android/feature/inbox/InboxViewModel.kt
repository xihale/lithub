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
) {
    val isEmpty: Boolean
        get() = !isLoading && newNotifications.isEmpty() && earlierNotifications.isEmpty()
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(InboxFilter.ALL)
    private val pendingDoneIds = MutableStateFlow<Set<String>>(emptySet())
    private val pendingUndoItem = MutableStateFlow<NotificationItem?>(null)

    val uiState: StateFlow<InboxUiState> = combine(
        repository.observeNotifications(),
        selectedFilter,
        pendingDoneIds,
        pendingUndoItem,
    ) { allItems, filter, hiddenIds, undoItem ->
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
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(),
    )

    fun selectFilter(filter: InboxFilter) {
        selectedFilter.value = filter
    }

    fun markRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllRead() {
        val currentUnreadIds = (uiState.value.newNotifications + uiState.value.earlierNotifications)
            .filter { it.isUnread }
            .map { it.id }
        if (currentUnreadIds.isEmpty()) return
        viewModelScope.launch {
            currentUnreadIds.forEach { id ->
                repository.markNotificationRead(id)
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
            repository.markNotificationDone(notificationId)
            pendingDoneIds.update { it - notificationId }
        }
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
