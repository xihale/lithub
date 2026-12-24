package com.lithub.android.feature.inbox

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.NotificationBatchResult
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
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
import kotlinx.coroutines.flow.flowOf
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
): Pair<List<NotificationItem>, List<NotificationItem>> = items.partition { it.reason.isHighSignalFocus }

/**
 * Matches a notification against a user-entered local search query across title,
 * repository full name, author login, and subject number (supporting `#123` or `123`).
 * Every whitespace-separated token must match at least one field, case-insensitively.
 */
internal fun matchesInboxSearchQuery(item: NotificationItem, rawQuery: String): Boolean {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return true
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val subjectNumberText = item.subjectNumber?.toString()
    return tokens.all { token ->
        val numberToken = token.removePrefix("#")
        item.title.contains(token, ignoreCase = true) ||
            item.repoFullName.contains(token, ignoreCase = true) ||
            item.authorLogin.contains(token, ignoreCase = true) ||
            (
                subjectNumberText != null &&
                    numberToken.isNotEmpty() &&
                    subjectNumberText.contains(numberToken, ignoreCase = true)
                )
    }
}

enum class InboxFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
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
    val searchQuery: String = "",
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
    val isLoadingMore: Boolean = false,
    val hasMorePages: Boolean = true,
    val loadMoreError: GitHubError? = null,
    val hasLoadedAdditionalPage: Boolean = false,
    val error: GitHubError? = null,
    val loadState: LoadState<Unit> = LoadState.Loading,
    val snackbarMessage: String? = null,
    val snackbarError: GitHubError? = null,
    val snackbarActionLabel: String? = null,
    val snackbarEventId: Long = 0L,
    val notificationPromptDismissed: Boolean = false,
    val pendingOfflineCount: Int = 0,
    val failedOfflineCount: Int = 0,
) {
    val isEmpty: Boolean
        get() = !isLoading && error == null && newNotifications.isEmpty() && earlierNotifications.isEmpty()

    val selectedCount: Int
        get() = selectedIds.size

    val visibleCount: Int
        get() = newNotifications.size + earlierNotifications.size

    val hasSecondaryFilters: Boolean
        get() = selectedRepo != null || selectedReason != null

    val hasSearchQuery: Boolean
        get() = searchQuery.isNotBlank()

    val hasActiveFilters: Boolean
        get() = selectedFilter != InboxFilter.ALL || hasSecondaryFilters || hasSearchQuery
}

private data class InboxFilterState(
    val filter: InboxFilter = InboxFilter.ALL,
    val selectedRepo: String? = null,
    val selectedReason: NotificationReason? = null,
    val searchQuery: String = "",
)

private data class InboxPaginationState(
    val currentPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val loadMoreError: GitHubError? = null,
    val hasLoadedAdditionalPage: Boolean = false,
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
    val error: GitHubError? = null,
    val snackbarMessage: String? = null,
    val snackbarActionLabel: String? = null,
    val snackbarEventId: Long = 0L,
    val snackbarError: GitHubError? = null,
)

@HiltViewModel
class InboxViewModel
@VisibleForTesting
internal constructor(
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
    private val paginationState = MutableStateFlow(InboxPaginationState())

    private var nextBatchId: Long = 1L
    private var nextSnackbarEventId: Long = 1L
    private var pendingSnackbarRetryAction: (() -> Unit)? = null
    private var pendingCommitJob: Job? = null
    private var loadMoreJob: Job? = null
    private var pendingDeadlineMs: Long = 0L
    private var isScreenActive: Boolean = true

    @Volatile
    private var latestItemsById: Map<String, NotificationItem> = emptyMap()

    private val offlineActionsFlow =
        runCatching { repository.observePendingActions() }.getOrElse { flowOf(emptyList()) }

    val uiState: StateFlow<InboxUiState> =
        combine(
            combine(
                repository.observeNotifications(),
                repository.observeInboxNotificationPromptDismissed(),
                offlineActionsFlow,
            ) { items, promptDismissed, offlineActions ->
                Triple(items, promptDismissed, offlineActions)
            },
            filterState,
            pendingState,
            selectionState,
            combine(statusState, paginationState, ::Pair),
        ) { (allItems, promptDismissed, offlineActions), filters, pending, selection, (status, pagination) ->
            latestItemsById = allItems.associateBy { it.id }

            val visibleAll = allItems.filter { it.id !in pending.hiddenIds }
            val activeItems = visibleAll.filter { !it.isDone }
            val savedItems = visibleAll.filter { it.isSaved }
            val doneItems = visibleAll.filter { it.isDone }

            val baseFiltered =
                when (filters.filter) {
                    InboxFilter.ALL -> activeItems
                    InboxFilter.UNREAD -> activeItems.filter { it.isUnread }
                    InboxFilter.REVIEW ->
                        activeItems.filter {
                            it.reason == NotificationReason.REVIEW_REQUESTED
                        }
                    InboxFilter.MENTIONS ->
                        activeItems.filter {
                            it.reason == NotificationReason.MENTION ||
                                it.reason == NotificationReason.TEAM_MENTION ||
                                it.reason == NotificationReason.COMMENT
                        }
                    InboxFilter.ASSIGNED ->
                        activeItems.filter {
                            it.reason == NotificationReason.ASSIGN
                        }
                    InboxFilter.SAVED -> savedItems
                    InboxFilter.DONE -> doneItems
                }

            val availableRepos =
                buildList {
                    visibleAll
                        .mapNotNull { it.repoFullName.takeIf(String::isNotBlank) }
                        .distinct()
                        .sorted()
                        .forEach(::add)
                    val activeRepo = filters.selectedRepo
                    if (!activeRepo.isNullOrBlank() && activeRepo !in this) {
                        add(activeRepo)
                    }
                }

            val filtered =
                baseFiltered.filter { item ->
                    val matchesRepo = filters.selectedRepo == null || item.repoFullName == filters.selectedRepo
                    val matchesReason = filters.selectedReason == null || item.reason == filters.selectedReason
                    val matchesSearch = matchesInboxSearchQuery(item, filters.searchQuery)
                    matchesRepo && matchesReason && matchesSearch
                }

            val (newItems, earlierItems) = filtered.partition { it.isUnread }

            val visibleIds = visibleAll.mapTo(HashSet()) { it.id }
            val validSelectedIds = selection.selectedIds.filterTo(LinkedHashSet()) { it in visibleIds }
            val allSelectedRead = validSelectedIds.isNotEmpty() && newItems.none { it.id in validSelectedIds }

            val statusError = status.error
            val statusErrorMessage = statusError?.let { GitHubErrorFormatter.run { it.defaultEnglish() } }
            val isLoading = status.isRefreshing && visibleAll.isEmpty() && statusError == null
            val loadState: LoadState<Unit> =
                when {
                    isLoading -> LoadState.Loading
                    visibleAll.isEmpty() && statusError != null ->
                        LoadState.Error(
                            message = statusErrorMessage.orEmpty(),
                            error = statusError,
                        )
                    visibleAll.isEmpty() -> LoadState.Empty
                    statusError != null ->
                        LoadState.StaleContent(
                            data = Unit,
                            errorMessage = statusErrorMessage.orEmpty(),
                            error = statusError,
                            isRefreshing = status.isRefreshing,
                        )
                    else ->
                        LoadState.Content(
                            data = Unit,
                            isRefreshing = status.isRefreshing,
                        )
                }

            InboxUiState(
                selectedFilter = filters.filter,
                selectedRepo = filters.selectedRepo,
                selectedReason = filters.selectedReason,
                searchQuery = filters.searchQuery,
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
                isLoading = isLoading,
                isRefreshing = status.isRefreshing,
                isLoadingMore = pagination.isLoadingMore,
                hasMorePages = pagination.hasMore,
                loadMoreError = pagination.loadMoreError,
                hasLoadedAdditionalPage = pagination.hasLoadedAdditionalPage,
                error = statusError,
                loadState = loadState,
                snackbarMessage = status.snackbarMessage,
                snackbarError = status.snackbarError,
                snackbarActionLabel = status.snackbarActionLabel,
                snackbarEventId = status.snackbarEventId,
                notificationPromptDismissed = promptDismissed,
                pendingOfflineCount = offlineActions.count { it.status == OfflinePendingAction.STATUS_PENDING },
                failedOfflineCount = offlineActions.count { it.status == OfflinePendingAction.STATUS_FAILED },
            )
        }.flowOn(computeDispatcher)
            .distinctUntilChanged()
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = InboxUiState(),
            )

    fun refresh() {
        if (statusState.value.isRefreshing) return
        commitPendingBatch()
        loadMoreJob?.cancel()
        loadMoreJob = null
        scope.launch {
            statusState.update { it.copy(isRefreshing = true, error = null) }
            paginationState.update { it.copy(isLoadingMore = false) }
            repository
                .refreshAll()
                .onSuccess {
                    paginationState.value = InboxPaginationState()
                    statusState.update { it.copy(isRefreshing = false, error = null) }
                }.onFailure { error ->
                    val classified = GitHubErrorFormatter.classify(error)
                    statusState.update {
                        it.copy(
                            isRefreshing = false,
                            error = classified,
                            snackbarError = classified,
                            snackbarMessage = null,
                        )
                    }
                }
        }
    }

    fun loadMoreNotifications() {
        loadMoreNotificationsInternal(forceRetry = false)
    }

    fun retryLoadMore() {
        loadMoreNotificationsInternal(forceRetry = true)
    }

    private fun loadMoreNotificationsInternal(forceRetry: Boolean) {
        if (statusState.value.isRefreshing) return
        val current = paginationState.value
        if (current.isLoadingMore || !current.hasMore) return
        if (!forceRetry && current.loadMoreError != null) return

        val nextPage = current.currentPage + 1
        loadMoreJob?.cancel()
        loadMoreJob =
            scope.launch {
                paginationState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
                repository
                    .loadMoreNotifications(page = nextPage, perPage = DEFAULT_PAGE_SIZE)
                    .onSuccess { paged ->
                        paginationState.update { state ->
                            state.copy(
                                currentPage = if (paged.items.isNotEmpty()) paged.page else state.currentPage,
                                isLoadingMore = false,
                                hasMore = paged.hasNextPage,
                                loadMoreError = null,
                                hasLoadedAdditionalPage = true,
                            )
                        }
                    }.onFailure { error ->
                        paginationState.update { state ->
                            state.copy(
                                isLoadingMore = false,
                                loadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
    }

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun clearSearchQuery() {
        filterState.update { it.copy(searchQuery = "") }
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
            repository
                .markNotificationReadResult(notificationId)
                .onFailure { error ->
                    if (error is OfflineActionQueuedException) {
                        emitTransientSnackbar("Marked read locally · queued to sync when online")
                    } else {
                        statusState.update {
                            it.copy(snackbarError = GitHubErrorFormatter.classify(error), snackbarMessage = null)
                        }
                    }
                }
        }
    }

    fun markUnread(notificationId: String) {
        scope.launch {
            repository
                .markNotificationUnreadResult(notificationId)
                .onSuccess {
                    emitTransientSnackbar("Marked as unread (this device)")
                }.onFailure { error ->
                    emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
                }
        }
    }

    fun markAllRead() {
        if (uiState.value.unreadCount == 0) return
        commitPendingBatch()
        scope.launch {
            repository
                .markAllNotificationsRead()
                .onSuccess {
                    emitTransientSnackbar("All notifications marked read")
                }.onFailure { error ->
                    emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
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

    fun moveToInbox(notificationId: String) {
        scope.launch {
            repository
                .unmarkNotificationDone(notificationId)
                .onSuccess {
                    emitTransientSnackbar("Moved to inbox (this device)")
                }.onFailure { error ->
                    emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
                }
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
        stagePendingActions(items = listOf(item), type = type)
    }

    private fun stagePendingActions(items: List<NotificationItem>, type: PendingInboxActionType) {
        val currentState = pendingState.value
        val newItems =
            items
                .distinctBy { it.id }
                .filter { it.id !in currentState.hiddenIds }
        if (newItems.isEmpty()) return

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

        val updatedBatch =
            if (coalescing) {
                previousBatch.copy(
                    items = (previousBatch.items + newItems).toImmutableList(),
                    deadlineMs = nextDeadlineMs,
                    totalDurationMs = nextTotalDurationMs,
                )
            } else {
                PendingInboxBatch(
                    items = newItems.toImmutableList(),
                    type = type,
                    batchId = nextBatchId++,
                    deadlineMs = nextDeadlineMs,
                    totalDurationMs = nextTotalDurationMs,
                )
            }

        val newIds = newItems.map { it.id }
        pendingState.update { state ->
            state.copy(
                hiddenIds = state.hiddenIds + newIds,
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
        pendingCommitJob =
            scope.launch {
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
            val result =
                when (batch.type) {
                    PendingInboxActionType.DONE -> repository.markNotificationsDoneRemote(ids)
                    PendingInboxActionType.MUTE -> repository.muteNotificationThreads(ids)
                    PendingInboxActionType.UNSUBSCRIBE -> repository.unsubscribeNotificationThreads(ids)
                }
            pendingState.update { it.copy(hiddenIds = it.hiddenIds - ids.toSet()) }
            if (result.failedCount > 0) {
                if (result.failedCount == 1) {
                    emitTransientSnackbarError(GitHubErrorFormatter.classify(result.lastError))
                } else {
                    emitTransientSnackbar("${result.failedCount} ${plural(result.failedCount)} failed to update")
                }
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
            val updatedIds =
                if (initialNotificationId != null) {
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
            val updatedIds =
                if (notificationId in state.selectedIds) {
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
        val visibleIds =
            buildSet {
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
            action = { ids -> repository.markNotificationsReadResult(ids) },
            successMessage = { count -> "Marked $count ${plural(count)} read" },
            partialMessage = { ok, failed -> "Marked $ok read; $failed failed" },
        )
    }

    fun batchMarkUnread() {
        runBatchAction(
            action = { ids -> repository.markNotificationsUnreadResult(ids) },
            successMessage = { count -> "Marked $count ${plural(count)} unread (this device)" },
            partialMessage = { ok, failed -> "Marked $ok unread; $failed failed" },
        )
    }

    fun batchMarkDone() {
        stageSelectedBatchAction(PendingInboxActionType.DONE)
    }

    fun batchUnsubscribe() {
        stageSelectedBatchAction(PendingInboxActionType.UNSUBSCRIBE)
    }

    private fun stageSelectedBatchAction(type: PendingInboxActionType) {
        val currentSelection = selectionState.value
        if (currentSelection.selectedIds.isEmpty() || currentSelection.isBatchActionInProgress) return

        val items = currentSelection.selectedIds.mapNotNull { latestItemsById[it] }
        selectionState.value = InboxSelectionState()
        if (items.isNotEmpty()) {
            stagePendingActions(items = items, type = type)
        }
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
            repository.toggleNotificationsSaved(targetIds)
            selectionState.value = InboxSelectionState()
            statusState.update {
                it.copy(
                    snackbarMessage =
                    if (saving) {
                        "Saved ${targetIds.size} ${plural(targetIds.size)} on this device"
                    } else {
                        "Removed ${targetIds.size} local ${plural(targetIds.size, "save", "saves")}"
                    },
                    snackbarError = null,
                )
            }
        }
    }

    private fun runBatchAction(
        action: suspend (List<String>) -> NotificationBatchResult,
        successMessage: (Int) -> String,
        partialMessage: (Int, Int) -> String,
    ) {
        val ids = selectionState.value.selectedIds.toList()
        if (ids.isEmpty() || selectionState.value.isBatchActionInProgress) return

        scope.launch {
            selectionState.update { it.copy(isBatchActionInProgress = true) }
            val result = action(ids)
            selectionState.value = InboxSelectionState()
            when {
                result.failedCount == 0 && result.queuedCount == 0 ->
                    statusState.update {
                        it.copy(snackbarMessage = successMessage(result.succeededCount), snackbarError = null)
                    }
                result.failedCount == 0 && result.succeededCount == 0 && result.queuedCount > 0 ->
                    statusState.update {
                        it.copy(
                            snackbarMessage = "Queued ${result.queuedCount} ${plural(result.queuedCount)} to sync when online",
                            snackbarError = null,
                        )
                    }
                result.failedCount == 0 && result.queuedCount > 0 ->
                    statusState.update {
                        it.copy(
                            snackbarMessage = "Marked ${result.succeededCount} read · ${result.queuedCount} queued for sync",
                            snackbarError = null,
                        )
                    }
                result.succeededCount == 0 && result.queuedCount == 0 ->
                    statusState.update {
                        it.copy(
                            snackbarError = GitHubErrorFormatter.classify(result.lastError),
                            snackbarMessage = null,
                        )
                    }
                else ->
                    statusState.update {
                        it.copy(
                            snackbarMessage = partialMessage(result.succeededCount + result.queuedCount, result.failedCount),
                            snackbarError = null,
                        )
                    }
            }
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
                        snackbarError = null,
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
                snackbarError = null,
                snackbarActionLabel = null,
                snackbarEventId = nextSnackbarEventId++,
            )
        }
    }

    private fun emitTransientSnackbarError(error: GitHubError) {
        if (!isScreenActive) return
        pendingSnackbarRetryAction = null
        statusState.update {
            it.copy(
                snackbarMessage = null,
                snackbarError = error,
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
                snackbarError = null,
                snackbarActionLabel = null,
            )
        }
    }

    override fun onCleared() {
        pendingCommitJob?.cancel()
        pendingCommitJob = null
        loadMoreJob?.cancel()
        loadMoreJob = null
        if (pendingState.value.hiddenIds.isNotEmpty() || pendingState.value.pendingBatch != null) {
            pendingState.value = InboxPendingState()
        }
        super.onCleared()
    }

    private fun plural(count: Int, singular: String = "notification", plural: String = "notifications"): String =
        if (count ==
            1
        ) {
            singular
        } else {
            plural
        }

    companion object {
        internal const val DEFAULT_UNDO_TIMEOUT_MS = 4_000L
        internal const val MIN_EXTENSION_WINDOW_MS = 1_500L
        internal const val DEFAULT_PAGE_SIZE = 50
    }
}
