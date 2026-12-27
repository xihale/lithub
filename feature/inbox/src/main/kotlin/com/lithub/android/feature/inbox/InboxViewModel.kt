package com.lithub.android.feature.inbox

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.NotificationBatchResult
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.SavedInboxFilter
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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

private val INBOX_SEARCH_WHITESPACE_REGEX = Regex("\\s+")

/**
 * Splits a raw local search query into non-empty whitespace-delimited tokens.
 */
internal fun parseInboxSearchTokens(rawQuery: String): List<String> {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return emptyList()
    return trimmed.split(INBOX_SEARCH_WHITESPACE_REGEX).filter { it.isNotEmpty() }
}

/**
 * Matches a notification against pre-tokenized search terms across title,
 * repository full name, author login, and subject number (supporting `#123` or `123`).
 * Every token must match at least one field, case-insensitively.
 */
internal fun matchesInboxSearchTokens(
    item: NotificationItem,
    tokens: List<String>,
): Boolean {
    if (tokens.isEmpty()) return true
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

/**
 * Matches a notification against a user-entered local search query across title,
 * repository full name, author login, and subject number (supporting `#123` or `123`).
 * Every whitespace-separated token must match at least one field, case-insensitively.
 */
internal fun matchesInboxSearchQuery(
    item: NotificationItem,
    rawQuery: String,
): Boolean = matchesInboxSearchTokens(item, parseInboxSearchTokens(rawQuery))

enum class InboxFilter(
    val label: String,
) {
    ALL("All"),
    UNREAD("Unread"),
    REVIEW("Review"),
    MENTIONS("Mentions"),
    ASSIGNED("Assigned"),
    SAVED("Saved"),
    DONE("Done"),
    ;

    companion object {
        fun fromStorageKey(key: String?): InboxFilter =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) } ?: ALL
    }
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
    val savedFilters: ImmutableList<SavedInboxFilter> = persistentListOf(),
    val activePresetId: Long? = null,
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
    @param:StringRes val snackbarMessageRes: Int? = null,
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

    val activePreset: SavedInboxFilter?
        get() = activePresetId?.let { id -> savedFilters.firstOrNull { it.id == id } }
}

private data class InboxFilterState(
    val filter: InboxFilter = InboxFilter.ALL,
    val selectedRepo: String? = null,
    val selectedReason: NotificationReason? = null,
    val searchQuery: String = "",
    val activePresetId: Long? = null,
)

private fun SavedInboxFilter.toInboxFilterState(): InboxFilterState =
    InboxFilterState(
        filter = InboxFilter.fromStorageKey(baseFilterKey),
        selectedRepo = repoFullName?.takeIf(String::isNotBlank),
        selectedReason = reason,
        searchQuery = searchQuery,
        activePresetId = id,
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
    @param:StringRes val snackbarMessageRes: Int? = null,
    val snackbarActionLabel: String? = null,
    val snackbarEventId: Long = 0L,
    val snackbarError: GitHubError? = null,
)

private data class InboxVisibleCorpus(
    val visibleAll: List<NotificationItem>,
    val activeItems: List<NotificationItem>,
    val savedItems: List<NotificationItem>,
    val doneItems: List<NotificationItem>,
    val visibleIds: Set<String>,
    val baseAvailableRepos: ImmutableList<String>,
    val unreadCount: Int,
    val savedCount: Int,
    val doneCount: Int,
    val totalActiveCount: Int,
)

private data class InboxFilteredStage(
    val corpus: InboxVisibleCorpus,
    val filters: InboxFilterState,
    val availableRepos: ImmutableList<String>,
    val newNotifications: ImmutableList<NotificationItem>,
    val earlierNotifications: ImmutableList<NotificationItem>,
    val newNotificationIds: Set<String>,
)

private data class InboxAuxUiState(
    val pendingBatch: PendingInboxBatch?,
    val promptDismissed: Boolean,
    val pendingOfflineCount: Int,
    val failedOfflineCount: Int,
    val savedFilters: ImmutableList<SavedInboxFilter>,
)

private fun buildVisibleCorpus(
    allItems: List<NotificationItem>,
    hiddenIds: Set<String>,
): InboxVisibleCorpus {
    val visibleAll = if (hiddenIds.isEmpty()) allItems else allItems.filter { it.id !in hiddenIds }
    val activeItems = visibleAll.filter { !it.isDone }
    val savedItems = visibleAll.filter { it.isSaved }
    val doneItems = visibleAll.filter { it.isDone }
    val visibleIds = visibleAll.mapTo(HashSet(visibleAll.size)) { it.id }
    val baseAvailableRepos =
        visibleAll
            .mapNotNull { it.repoFullName.takeIf(String::isNotBlank) }
            .distinct()
            .sorted()
            .toImmutableList()
    return InboxVisibleCorpus(
        visibleAll = visibleAll,
        activeItems = activeItems,
        savedItems = savedItems,
        doneItems = doneItems,
        visibleIds = visibleIds,
        baseAvailableRepos = baseAvailableRepos,
        unreadCount = activeItems.count { it.isUnread },
        savedCount = savedItems.size,
        doneCount = doneItems.size,
        totalActiveCount = activeItems.size,
    )
}

private fun selectBaseFiltered(
    corpus: InboxVisibleCorpus,
    filter: InboxFilter,
): List<NotificationItem> =
    when (filter) {
        InboxFilter.ALL -> corpus.activeItems
        InboxFilter.UNREAD -> corpus.activeItems.filter { it.isUnread }
        InboxFilter.REVIEW ->
            corpus.activeItems.filter {
                it.reason == NotificationReason.REVIEW_REQUESTED
            }
        InboxFilter.MENTIONS ->
            corpus.activeItems.filter {
                it.reason == NotificationReason.MENTION ||
                    it.reason == NotificationReason.TEAM_MENTION ||
                    it.reason == NotificationReason.COMMENT
            }
        InboxFilter.ASSIGNED ->
            corpus.activeItems.filter {
                it.reason == NotificationReason.ASSIGN
            }
        InboxFilter.SAVED -> corpus.savedItems
        InboxFilter.DONE -> corpus.doneItems
    }

private fun buildFilteredStage(
    corpus: InboxVisibleCorpus,
    filters: InboxFilterState,
): InboxFilteredStage {
    val baseFiltered = selectBaseFiltered(corpus = corpus, filter = filters.filter)

    val activeRepo = filters.selectedRepo
    val availableRepos =
        if (!activeRepo.isNullOrBlank() && activeRepo !in corpus.baseAvailableRepos) {
            (corpus.baseAvailableRepos + activeRepo).toImmutableList()
        } else {
            corpus.baseAvailableRepos
        }

    val searchTokens = parseInboxSearchTokens(filters.searchQuery)
    val filtered =
        if (activeRepo == null && filters.selectedReason == null && searchTokens.isEmpty()) {
            baseFiltered
        } else {
            baseFiltered.filter { item ->
                val matchesRepo = activeRepo == null || item.repoFullName == activeRepo
                val matchesReason = filters.selectedReason == null || item.reason == filters.selectedReason
                val matchesSearch = matchesInboxSearchTokens(item, searchTokens)
                matchesRepo && matchesReason && matchesSearch
            }
        }

    val (newItems, earlierItems) = filtered.partition { it.isUnread }
    val newNotificationIds = newItems.mapTo(HashSet(newItems.size)) { it.id }

    return InboxFilteredStage(
        corpus = corpus,
        filters = filters,
        availableRepos = availableRepos,
        newNotifications = newItems.toImmutableList(),
        earlierNotifications = earlierItems.toImmutableList(),
        newNotificationIds = newNotificationIds,
    )
}

private fun resolveInboxLoadState(
    isLoading: Boolean,
    isVisibleEmpty: Boolean,
    isFilteredEmpty: Boolean,
    isRefreshing: Boolean,
    statusError: GitHubError?,
): LoadState<Unit> {
    val statusErrorMessage = statusError?.let { GitHubErrorFormatter.run { it.defaultEnglish() } }
    return when {
        isLoading -> LoadState.Loading
        isVisibleEmpty && statusError != null ->
            LoadState.Error(
                message = statusErrorMessage.orEmpty(),
                error = statusError,
            )
        isFilteredEmpty -> LoadState.Empty
        statusError != null ->
            LoadState.StaleContent(
                data = Unit,
                errorMessage = statusErrorMessage.orEmpty(),
                error = statusError,
                isRefreshing = isRefreshing,
            )
        else ->
            LoadState.Content(
                data = Unit,
                isRefreshing = isRefreshing,
            )
    }
}

private fun assembleInboxUiState(
    filtered: InboxFilteredStage,
    selection: InboxSelectionState,
    status: InboxStatusState,
    pagination: InboxPaginationState,
    aux: InboxAuxUiState,
): InboxUiState {
    val corpus = filtered.corpus
    val filters = filtered.filters
    val validSelectedIds = selection.selectedIds.filterTo(LinkedHashSet()) { it in corpus.visibleIds }
    val allSelectedRead =
        validSelectedIds.isNotEmpty() && validSelectedIds.none { it in filtered.newNotificationIds }

    val statusError = status.error
    val isVisibleEmpty = corpus.visibleIds.isEmpty()
    val isFilteredEmpty = filtered.newNotifications.isEmpty() && filtered.earlierNotifications.isEmpty()
    val isLoading = status.isRefreshing && isVisibleEmpty && statusError == null
    val loadState =
        resolveInboxLoadState(
            isLoading = isLoading,
            isVisibleEmpty = isVisibleEmpty,
            isFilteredEmpty = isFilteredEmpty,
            isRefreshing = status.isRefreshing,
            statusError = statusError,
        )

    return InboxUiState(
        selectedFilter = filters.filter,
        selectedRepo = filters.selectedRepo,
        selectedReason = filters.selectedReason,
        searchQuery = filters.searchQuery,
        savedFilters = aux.savedFilters,
        activePresetId = filters.activePresetId?.takeIf { id -> aux.savedFilters.any { it.id == id } },
        availableRepos = filtered.availableRepos,
        newNotifications = filtered.newNotifications,
        earlierNotifications = filtered.earlierNotifications,
        unreadCount = corpus.unreadCount,
        savedCount = corpus.savedCount,
        doneCount = corpus.doneCount,
        totalActiveCount = corpus.totalActiveCount,
        pendingBatch = aux.pendingBatch,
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
        snackbarMessageRes = status.snackbarMessageRes,
        snackbarError = status.snackbarError,
        snackbarActionLabel = status.snackbarActionLabel,
        snackbarEventId = status.snackbarEventId,
        notificationPromptDismissed = aux.promptDismissed,
        pendingOfflineCount = aux.pendingOfflineCount,
        failedOfflineCount = aux.failedOfflineCount,
    )
}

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

        @Volatile
        private var latestSavedFilters: List<SavedInboxFilter> = emptyList()
        private var hasRestoredInitialSelection: Boolean = false
        private var hasUserModifiedFilter: Boolean = false
        private var pendingCreatedPresetId: Long? = null

        init {
            scope.launch {
                combine(
                    repository.observeSavedInboxFilters(),
                    repository.observeLastSelectedInboxFilter(),
                ) { savedFilters, persistedSelection ->
                    savedFilters to persistedSelection
                }.collect { (savedFilters, persistedSelection) ->
                    latestSavedFilters = savedFilters
                    if (pendingCreatedPresetId != null && savedFilters.any { it.id == pendingCreatedPresetId }) {
                        pendingCreatedPresetId = null
                    }
                    val current = filterState.value
                    if (!hasRestoredInitialSelection && !hasUserModifiedFilter) {
                        hasRestoredInitialSelection = true
                        when (persistedSelection) {
                            is InboxFilterSelection.BuiltIn -> {
                                val resolved = InboxFilter.fromStorageKey(persistedSelection.filterKey)
                                filterState.value = InboxFilterState(filter = resolved)
                            }
                            is InboxFilterSelection.Preset -> {
                                val matched = savedFilters.firstOrNull { it.id == persistedSelection.presetId }
                                if (matched != null) {
                                    filterState.value = matched.toInboxFilterState()
                                } else {
                                    filterState.value = InboxFilterState()
                                    persistSelection(InboxFilterSelection.BuiltIn(InboxFilter.ALL.name))
                                }
                            }
                            null -> Unit
                        }
                    } else if (current.activePresetId != null) {
                        val matched = savedFilters.firstOrNull { it.id == current.activePresetId }
                        if (matched == null) {
                            if (current.activePresetId != pendingCreatedPresetId) {
                                filterState.value = InboxFilterState()
                                persistSelection(InboxFilterSelection.BuiltIn(InboxFilter.ALL.name))
                            }
                        } else {
                            val synced = matched.toInboxFilterState()
                            if (synced != current) {
                                filterState.value = synced
                            }
                        }
                    }
                }
            }
        }

        @VisibleForTesting
        @Volatile
        internal var stage1ComputeCount: Int = 0
            private set

        @VisibleForTesting
        @Volatile
        internal var stage2ComputeCount: Int = 0
            private set

        private val visibleCorpusFlow: Flow<InboxVisibleCorpus> =
            combine(
                repository
                    .observeNotifications()
                    .distinctUntilChanged()
                    .onEach { allItems -> latestItemsById = allItems.associateBy { it.id } },
                pendingState.map { it.hiddenIds }.distinctUntilChanged(),
            ) { allItems, hiddenIds ->
                stage1ComputeCount++
                buildVisibleCorpus(allItems = allItems, hiddenIds = hiddenIds)
            }

        private val filteredStageFlow: Flow<InboxFilteredStage> =
            combine(
                visibleCorpusFlow,
                filterState,
            ) { corpus, filters ->
                stage2ComputeCount++
                buildFilteredStage(corpus = corpus, filters = filters)
            }.flowOn(computeDispatcher)

        private val auxUiFlow: Flow<InboxAuxUiState> =
            combine(
                pendingState.map { it.pendingBatch }.distinctUntilChanged(),
                repository.observeInboxNotificationPromptDismissed().distinctUntilChanged(),
                offlineActionsFlow
                    .map { actions ->
                        actions.count { it.status == OfflinePendingAction.STATUS_PENDING } to
                            actions.count { it.status == OfflinePendingAction.STATUS_FAILED }
                    }.distinctUntilChanged(),
                repository.observeSavedInboxFilters().map { it.toImmutableList() }.distinctUntilChanged(),
            ) { pendingBatch, promptDismissed, (pendingOfflineCount, failedOfflineCount), savedFilters ->
                InboxAuxUiState(
                    pendingBatch = pendingBatch,
                    promptDismissed = promptDismissed,
                    pendingOfflineCount = pendingOfflineCount,
                    failedOfflineCount = failedOfflineCount,
                    savedFilters = savedFilters,
                )
            }

        val uiState: StateFlow<InboxUiState> =
            combine(
                filteredStageFlow,
                selectionState,
                statusState,
                paginationState,
                auxUiFlow,
            ) { filtered, selection, status, pagination, aux ->
                assembleInboxUiState(
                    filtered = filtered,
                    selection = selection,
                    status = status,
                    pagination = pagination,
                    aux = aux,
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
                                snackbarError = null,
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
            hasUserModifiedFilter = true
            val wasPreset = filterState.value.activePresetId != null
            filterState.update { it.copy(searchQuery = query, activePresetId = null) }
            if (wasPreset) {
                persistSelection(InboxFilterSelection.BuiltIn(filterState.value.filter.name))
            }
        }

        fun clearSearchQuery() {
            hasUserModifiedFilter = true
            val wasPreset = filterState.value.activePresetId != null
            filterState.update { it.copy(searchQuery = "", activePresetId = null) }
            if (wasPreset) {
                persistSelection(InboxFilterSelection.BuiltIn(filterState.value.filter.name))
            }
        }

        fun selectFilter(filter: InboxFilter) {
            hasUserModifiedFilter = true
            val current = filterState.value
            if (current.filter != filter || current.activePresetId != null) {
                commitPendingBatch()
            }
            if (current.activePresetId != null) {
                filterState.value = InboxFilterState(filter = filter)
            } else {
                filterState.update { it.copy(filter = filter, activePresetId = null) }
            }
            persistSelection(InboxFilterSelection.BuiltIn(filter.name))
        }

        fun selectSavedFilter(preset: SavedInboxFilter) {
            hasUserModifiedFilter = true
            val next = preset.toInboxFilterState()
            if (filterState.value != next) {
                commitPendingBatch()
            }
            filterState.value = next
            persistSelection(InboxFilterSelection.Preset(preset.id))
        }

        fun selectRepoFilter(repoFullName: String?) {
            hasUserModifiedFilter = true
            val wasPreset = filterState.value.activePresetId != null
            filterState.update {
                it.copy(
                    selectedRepo = repoFullName?.takeIf(String::isNotBlank),
                    activePresetId = null,
                )
            }
            if (wasPreset) {
                persistSelection(InboxFilterSelection.BuiltIn(filterState.value.filter.name))
            }
        }

        fun selectReasonFilter(reason: NotificationReason?) {
            hasUserModifiedFilter = true
            val wasPreset = filterState.value.activePresetId != null
            filterState.update { it.copy(selectedReason = reason, activePresetId = null) }
            if (wasPreset) {
                persistSelection(InboxFilterSelection.BuiltIn(filterState.value.filter.name))
            }
        }

        fun clearSecondaryFilters() {
            hasUserModifiedFilter = true
            val wasPreset = filterState.value.activePresetId != null
            filterState.update { it.copy(selectedRepo = null, selectedReason = null, activePresetId = null) }
            if (wasPreset) {
                persistSelection(InboxFilterSelection.BuiltIn(filterState.value.filter.name))
            }
        }

        fun clearAllFilters() {
            hasUserModifiedFilter = true
            filterState.value = InboxFilterState()
            persistSelection(InboxFilterSelection.BuiltIn(InboxFilter.ALL.name))
        }

        fun saveCurrentFilterAsPreset(name: String) {
            val current = filterState.value
            savePreset(
                name = name,
                baseFilter = current.filter,
                repoFullName = current.selectedRepo,
                reason = current.selectedReason,
                searchQuery = current.searchQuery,
                id = 0L,
            )
        }

        fun savePreset(
            name: String,
            baseFilter: InboxFilter,
            repoFullName: String?,
            reason: NotificationReason?,
            searchQuery: String,
            id: Long = 0L,
        ) {
            val cleanName = SavedInboxFilter.normalizeName(name)
            if (cleanName.isEmpty()) {
                emitTransientSnackbar("Enter a filter name")
                return
            }
            if (cleanName.length > SavedInboxFilter.MAX_NAME_LENGTH) {
                emitTransientSnackbar("Filter name must be ${SavedInboxFilter.MAX_NAME_LENGTH} characters or fewer")
                return
            }
            val cleanRepo = SavedInboxFilter.normalizeRepoFullName(repoFullName)
            val cleanQuery = SavedInboxFilter.normalizeSearchQuery(searchQuery)
            if (!SavedInboxFilter.hasActiveCriteria(baseFilter.name, cleanRepo, reason, cleanQuery)) {
                emitTransientSnackbar("Select at least one filter criterion before saving")
                return
            }
            hasUserModifiedFilter = true
            scope.launch {
                repository
                    .saveInboxFilter(
                        name = cleanName,
                        baseFilterKey = baseFilter.name,
                        repoFullName = cleanRepo,
                        reason = reason,
                        searchQuery = cleanQuery,
                        id = id,
                    ).onSuccess { saved ->
                        if (id <= 0L) {
                            pendingCreatedPresetId = saved.id
                            filterState.value = saved.toInboxFilterState()
                            persistSelection(InboxFilterSelection.Preset(saved.id))
                            emitTransientSnackbar("Saved filter \"${saved.name}\"")
                        } else {
                            if (filterState.value.activePresetId == saved.id) {
                                filterState.value = saved.toInboxFilterState()
                            }
                            emitTransientSnackbar("Updated filter \"${saved.name}\"")
                        }
                    }.onFailure { error ->
                        emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
                    }
            }
        }

        fun reorderSavedFilters(orderedIds: List<Long>) {
            if (orderedIds.size < 2) return
            scope.launch {
                repository
                    .reorderSavedInboxFilters(orderedIds)
                    .onFailure { error ->
                        emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
                    }
            }
        }

        fun moveSavedFilter(
            presetId: Long,
            moveUp: Boolean,
        ) {
            val currentIds = latestSavedFilters.map { it.id }.toMutableList()
            val index = currentIds.indexOf(presetId)
            if (index == -1) return
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (targetIndex !in currentIds.indices) return
            val moved = currentIds.removeAt(index)
            currentIds.add(targetIndex, moved)
            reorderSavedFilters(currentIds)
        }

        fun deleteSavedFilter(presetId: Long) {
            hasUserModifiedFilter = true
            val wasActive = filterState.value.activePresetId == presetId
            scope.launch {
                repository
                    .deleteSavedInboxFilter(presetId)
                    .onSuccess {
                        if (wasActive) {
                            filterState.value = InboxFilterState()
                            persistSelection(InboxFilterSelection.BuiltIn(InboxFilter.ALL.name))
                        }
                        emitTransientSnackbarRes(R.string.inbox_filter_deleted_feedback)
                    }.onFailure { error ->
                        emitTransientSnackbarError(GitHubErrorFormatter.classify(error))
                    }
            }
        }

        fun suggestPresetName(): String {
            val current = filterState.value
            val parts =
                buildList {
                    current.selectedRepo
                        ?.substringAfter('/')
                        ?.takeIf(String::isNotBlank)
                        ?.let(::add)
                    if (current.filter != InboxFilter.ALL) {
                        add(current.filter.label)
                    }
                    current.selectedReason?.let { reason ->
                        add(
                            when (reason) {
                                NotificationReason.REVIEW_REQUESTED -> "Reviews"
                                NotificationReason.APPROVAL_REQUESTED -> "Approvals"
                                NotificationReason.MENTION -> "Mentions"
                                NotificationReason.TEAM_MENTION -> "Team"
                                NotificationReason.ASSIGN -> "Assigned"
                                NotificationReason.COMMENT -> "Comments"
                                NotificationReason.CI_ACTIVITY -> "CI"
                                NotificationReason.STATE_CHANGE -> "Updates"
                                NotificationReason.SECURITY_ALERT -> "Security"
                                NotificationReason.AUTHOR -> "Author"
                                NotificationReason.SUBSCRIBED -> "Subscribed"
                                NotificationReason.MANUAL -> "Manual"
                                NotificationReason.INVITATION -> "Invites"
                                NotificationReason.OTHER -> "Other"
                            },
                        )
                    }
                    current.searchQuery
                        .trim()
                        .takeIf(String::isNotEmpty)
                        ?.let(::add)
                }
            val joined = parts.distinct().joinToString(" · ")
            return joined.take(SavedInboxFilter.MAX_NAME_LENGTH).trim()
        }

        private fun persistSelection(selection: InboxFilterSelection?) {
            scope.launch {
                repository.setLastSelectedInboxFilter(selection)
            }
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

        private fun stagePendingAction(
            item: NotificationItem,
            type: PendingInboxActionType,
        ) {
            stagePendingActions(items = listOf(item), type = type)
        }

        private fun stagePendingActions(
            items: List<NotificationItem>,
            type: PendingInboxActionType,
        ) {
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

        private fun schedulePendingCommit(
            batchId: Long,
            delayMs: Long,
            nowMs: Long,
        ) {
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
                                snackbarMessage =
                                    "Queued ${result.queuedCount} ${plural(result.queuedCount)} " +
                                        "to sync when online",
                                snackbarError = null,
                            )
                        }
                    result.failedCount == 0 && result.queuedCount > 0 ->
                        statusState.update {
                            it.copy(
                                snackbarMessage =
                                    "Marked ${result.succeededCount} read · " +
                                        "${result.queuedCount} queued for sync",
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
                                snackbarMessage =
                                    partialMessage(
                                        result.succeededCount + result.queuedCount,
                                        result.failedCount,
                                    ),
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
                    snackbarMessageRes = null,
                    snackbarError = null,
                    snackbarActionLabel = null,
                    snackbarEventId = nextSnackbarEventId++,
                )
            }
        }

        private fun emitTransientSnackbarRes(
            @StringRes messageRes: Int,
        ) {
            if (!isScreenActive) return
            pendingSnackbarRetryAction = null
            statusState.update {
                it.copy(
                    snackbarMessage = null,
                    snackbarMessageRes = messageRes,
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
                    snackbarMessageRes = null,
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
                    snackbarMessageRes = null,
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

        private fun plural(
            count: Int,
            singular: String = "notification",
            plural: String = "notifications",
        ): String =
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
