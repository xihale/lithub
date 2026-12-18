package com.lithub.android.feature.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class TodayUiState(
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val visiblePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val showAllPrs: Boolean = false,
    val pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val displayRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isUsingPinnedRepos: Boolean = false,
    val allRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val recentActivity: ImmutableList<ActivityEvent> = persistentListOf(),
    val followingEvents: ImmutableList<GitHubEventItem> = persistentListOf(),
    val quickFeedbackMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
) {
    val openPrCount: Int get() = activePullRequests.size
}

@Immutable
data class TodaySheetState(
    val isQuickActionSheetOpen: Boolean = false,
    val isNewIssueSheetOpen: Boolean = false,
    val selectedIssueRepoFullName: String? = null,
    val issueTitleDraft: String = "",
    val issueBodyDraft: String = "",
    val isSubmittingIssue: Boolean = false,
    val isCreateRepoSheetOpen: Boolean = false,
    val repoNameDraft: String = "",
    val repoDescriptionDraft: String = "",
    val repoIsPrivate: Boolean = false,
    val repoAutoInit: Boolean = true,
    val isCreatingRepo: Boolean = false,
)

@Immutable
data class FollowingFeedState(
    val isOpen: Boolean = false,
    val events: ImmutableList<GitHubEventItem> = persistentListOf(),
    val currentPage: Int = 0,
    val hasNextPage: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreError: String? = null,
)

private data class TodayFeedLocalState(
    val showAllPrs: Boolean = false,
    val followingEvents: List<GitHubEventItem> = emptyList(),
    val quickFeedbackMessage: String? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val feedLocalState = MutableStateFlow(TodayFeedLocalState())
    private val _sheetState = MutableStateFlow(TodaySheetState())
    val sheetState: StateFlow<TodaySheetState> = _sheetState.asStateFlow()
    private val _followingFeedState = MutableStateFlow(FollowingFeedState())
    val followingFeedState: StateFlow<FollowingFeedState> = _followingFeedState.asStateFlow()
    private var followingFeedJob: Job? = null
    private var loadMoreFollowingJob: Job? = null

    private val repoPairFlow = combine(
        repository.observePinnedRepos(),
        repository.observeAllRepos(),
    ) { pinned, all -> pinned to all }

    private val activityPairFlow = combine(
        repository.observeActivityEvents(),
        repository.observeFollowingEvents(),
    ) { activity, following -> activity to following }

    val uiState: StateFlow<TodayUiState> = combine(
        repository.observeActivePullRequests(),
        repoPairFlow,
        activityPairFlow,
        feedLocalState,
    ) { prs, (pinnedRepos, allRepos), (activity, persistedFollowing), local ->
        val openPrs = prs.filter { it.state == PrState.OPEN || it.state == PrState.DRAFT }
        val visiblePrs = if (local.showAllPrs || openPrs.size <= 4) openPrs else openPrs.take(4)
        val availableRepos = allRepos.ifEmpty { pinnedRepos }
        val isUsingPinned = pinnedRepos.isNotEmpty()
        val displayRepos = if (isUsingPinned) pinnedRepos else availableRepos.take(5)
        val resolvedFollowing = local.followingEvents.ifEmpty { persistedFollowing.take(15) }
        TodayUiState(
            activePullRequests = openPrs.toImmutableList(),
            visiblePullRequests = visiblePrs.toImmutableList(),
            showAllPrs = local.showAllPrs,
            pinnedRepos = pinnedRepos.toImmutableList(),
            displayRepos = displayRepos.toImmutableList(),
            isUsingPinnedRepos = isUsingPinned,
            allRepos = availableRepos.toImmutableList(),
            recentActivity = activity.toImmutableList(),
            followingEvents = resolvedFollowing.toImmutableList(),
            quickFeedbackMessage = local.quickFeedbackMessage,
            isLoading = false,
            isRefreshing = local.isRefreshing,
            errorMessage = local.errorMessage,
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TodayUiState(),
        )

    init {
        // Defer network fetch past cold-start first frame so OkHttp/Auth init
        // never competes with first-frame composition or local DB cache emission.
        loadFollowingEventsDeferred()
    }

    private fun loadFollowingEventsDeferred() {
        viewModelScope.launch(Dispatchers.IO) {
            delay(450)
            repository.getReceivedEvents()
                .onSuccess { events ->
                    val topEvents = events.take(15)
                    feedLocalState.update { current ->
                        if (current.followingEvents == topEvents) current
                        else current.copy(followingEvents = topEvents)
                    }
                }
        }
    }

    fun refresh() {
        if (feedLocalState.value.isRefreshing) return
        viewModelScope.launch {
            feedLocalState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val refreshResult = repository.refreshAll(force = true)
            repository.withForceRefresh {
                repository.getReceivedEvents()
            }.onSuccess { events ->
                feedLocalState.update { it.copy(followingEvents = events.take(15)) }
            }
            refreshResult
                .onSuccess {
                    feedLocalState.update { it.copy(isRefreshing = false, errorMessage = null) }
                }
                .onFailure { error ->
                    val message = GitHubErrorFormatter.format(error)
                    feedLocalState.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = message,
                            quickFeedbackMessage = message,
                        )
                    }
                }
        }
    }

    fun toggleShowAllPrs() {
        feedLocalState.update { it.copy(showAllPrs = !it.showAllPrs) }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            val nextMode = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            repository.setThemeMode(nextMode)
        }
    }

    fun openQuickActions() {
        _sheetState.update { it.copy(isQuickActionSheetOpen = true) }
    }

    fun dismissQuickActions() {
        _sheetState.update { it.copy(isQuickActionSheetOpen = false) }
    }

    fun onNewIssueSelected() {
        val available = uiState.value.allRepos
        if (available.isEmpty()) {
            _sheetState.update { it.copy(isQuickActionSheetOpen = false) }
            feedLocalState.update {
                it.copy(
                    quickFeedbackMessage = "No repositories available. Pull to refresh first.",
                )
            }
            return
        }
        _sheetState.update {
            val resolved = it.selectedIssueRepoFullName
                ?.takeIf { sel -> available.any { repo -> repo.fullName.equals(sel, ignoreCase = true) } }
                ?: available.first().fullName
            it.copy(
                isQuickActionSheetOpen = false,
                isNewIssueSheetOpen = true,
                selectedIssueRepoFullName = resolved,
            )
        }
    }

    fun dismissNewIssueSheet() {
        _sheetState.update { it.copy(isNewIssueSheetOpen = false) }
    }

    fun selectIssueRepo(fullName: String) {
        _sheetState.update { it.copy(selectedIssueRepoFullName = fullName) }
    }

    fun updateIssueTitle(title: String) {
        _sheetState.update { it.copy(issueTitleDraft = title) }
    }

    fun updateIssueBody(body: String) {
        _sheetState.update { it.copy(issueBodyDraft = body) }
    }

    fun submitNewIssue() {
        val sheet = _sheetState.value
        val availableRepos = uiState.value.allRepos
        val repoFullName = sheet.selectedIssueRepoFullName
            ?.takeIf { sel -> availableRepos.any { it.fullName.equals(sel, ignoreCase = true) } }
            ?: availableRepos.firstOrNull()?.fullName.orEmpty()
        val title = sheet.issueTitleDraft.trim()
        val body = sheet.issueBodyDraft.trim()
        if (repoFullName.isBlank() || title.isEmpty() || sheet.isSubmittingIssue) return

        val parts = repoFullName.split("/")
        if (parts.size != 2) return

        viewModelScope.launch {
            _sheetState.update { it.copy(isSubmittingIssue = true) }
            repository.createIssue(
                owner = parts[0],
                repo = parts[1],
                title = title,
                body = body,
            ).onSuccess { created ->
                _sheetState.update {
                    it.copy(
                        isSubmittingIssue = false,
                        isNewIssueSheetOpen = false,
                        issueTitleDraft = "",
                        issueBodyDraft = "",
                    )
                }
                feedLocalState.update {
                    it.copy(
                        quickFeedbackMessage = "Created issue #${created.number} in $repoFullName",
                    )
                }
            }.onFailure { error ->
                _sheetState.update { it.copy(isSubmittingIssue = false) }
                feedLocalState.update {
                    it.copy(
                        quickFeedbackMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun onCreateRepoSelected() {
        _sheetState.update {
            it.copy(
                isQuickActionSheetOpen = false,
                isCreateRepoSheetOpen = true,
            )
        }
    }

    fun dismissCreateRepoSheet() {
        _sheetState.update { it.copy(isCreateRepoSheetOpen = false) }
    }

    fun updateRepoNameDraft(name: String) {
        _sheetState.update { it.copy(repoNameDraft = name) }
    }

    fun updateRepoDescriptionDraft(description: String) {
        _sheetState.update { it.copy(repoDescriptionDraft = description) }
    }

    fun updateRepoIsPrivate(isPrivate: Boolean) {
        _sheetState.update { it.copy(repoIsPrivate = isPrivate) }
    }

    fun updateRepoAutoInit(autoInit: Boolean) {
        _sheetState.update { it.copy(repoAutoInit = autoInit) }
    }

    fun submitCreateRepo(onCreated: (owner: String, name: String) -> Unit = { _, _ -> }) {
        val state = _sheetState.value
        val name = state.repoNameDraft.trim()
        if (name.isEmpty() || state.isCreatingRepo) return

        viewModelScope.launch {
            _sheetState.update { it.copy(isCreatingRepo = true) }
            repository.createRepository(
                CreateRepoRequest(
                    name = name,
                    description = state.repoDescriptionDraft.trim(),
                    isPrivate = state.repoIsPrivate,
                    autoInit = state.repoAutoInit,
                ),
            ).onSuccess { created ->
                _sheetState.update {
                    it.copy(
                        isCreatingRepo = false,
                        isCreateRepoSheetOpen = false,
                        repoNameDraft = "",
                        repoDescriptionDraft = "",
                        repoIsPrivate = false,
                        repoAutoInit = true,
                    )
                }
                feedLocalState.update {
                    it.copy(
                        quickFeedbackMessage = "Created repository ${created.fullName}",
                    )
                }
                if (created.owner.isNotBlank() && created.name.isNotBlank()) {
                    onCreated(created.owner, created.name)
                }
            }.onFailure { error ->
                _sheetState.update { it.copy(isCreatingRepo = false) }
                feedLocalState.update {
                    it.copy(
                        quickFeedbackMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun clearQuickFeedback() {
        feedLocalState.update { it.copy(quickFeedbackMessage = null) }
    }

    fun openFollowingFeed() {
        val current = _followingFeedState.value
        val seedEvents = if (current.events.isNotEmpty()) {
            current.events
        } else {
            uiState.value.followingEvents
        }
        _followingFeedState.update {
            it.copy(
                isOpen = true,
                events = seedEvents,
                errorMessage = null,
            )
        }
        if (current.currentPage == 0 && !current.isLoading) {
            loadFollowingFeedPage1(forceRefresh = false)
        }
    }

    fun closeFollowingFeed() {
        _followingFeedState.update { it.copy(isOpen = false) }
    }

    fun refreshFollowingFeed() {
        if (_followingFeedState.value.isRefreshing) return
        loadFollowingFeedPage1(forceRefresh = true)
    }

    fun retryFollowingFeed() {
        loadFollowingFeedPage1(forceRefresh = true)
    }

    fun loadMoreFollowingEvents() {
        val current = _followingFeedState.value
        if (current.isLoading || current.isRefreshing || current.isLoadingMore || !current.hasNextPage) {
            return
        }
        val nextPage = current.currentPage.coerceAtLeast(1) + 1
        loadMoreFollowingJob?.cancel()
        loadMoreFollowingJob = viewModelScope.launch {
            _followingFeedState.update {
                it.copy(isLoadingMore = true, loadMoreError = null)
            }
            val result = repository.getReceivedEventsPaged(
                page = nextPage,
                perPage = FOLLOWING_FEED_PAGE_SIZE,
            )
            result.fold(
                onSuccess = { paged ->
                    _followingFeedState.update { state ->
                        val seen = HashSet<String>(state.events.size + paged.items.size)
                        val merged = ArrayList<GitHubEventItem>(state.events.size + paged.items.size)
                        for (item in state.events) {
                            if (seen.add(item.id)) merged.add(item)
                        }
                        for (item in paged.items) {
                            if (seen.add(item.id)) merged.add(item)
                        }
                        state.copy(
                            events = merged.toImmutableList(),
                            currentPage = paged.page,
                            hasNextPage = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _followingFeedState.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.format(error),
                        )
                    }
                },
            )
        }
    }

    private fun loadFollowingFeedPage1(forceRefresh: Boolean) {
        followingFeedJob?.cancel()
        loadMoreFollowingJob?.cancel()
        followingFeedJob = viewModelScope.launch {
            _followingFeedState.update { state ->
                state.copy(
                    isLoading = !forceRefresh && state.events.isEmpty(),
                    isRefreshing = forceRefresh,
                    isLoadingMore = false,
                    errorMessage = null,
                    loadMoreError = null,
                )
            }
            val result = if (forceRefresh) {
                repository.withForceRefresh {
                    repository.getReceivedEventsPaged(page = 1, perPage = FOLLOWING_FEED_PAGE_SIZE)
                }
            } else {
                repository.getReceivedEventsPaged(page = 1, perPage = FOLLOWING_FEED_PAGE_SIZE)
            }
            result.fold(
                onSuccess = { paged ->
                    _followingFeedState.update { state ->
                        state.copy(
                            events = paged.items.toImmutableList(),
                            currentPage = paged.page,
                            hasNextPage = paged.hasNextPage,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            loadMoreError = null,
                        )
                    }
                    val topEvents = paged.items.take(15)
                    feedLocalState.update { current ->
                        if (current.followingEvents == topEvents) current
                        else current.copy(followingEvents = topEvents)
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    val message = GitHubErrorFormatter.format(error)
                    _followingFeedState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = if (state.events.isEmpty()) message else null,
                            loadMoreError = if (state.events.isNotEmpty()) message else null,
                        )
                    }
                },
            )
        }
    }

    private companion object {
        const val FOLLOWING_FEED_PAGE_SIZE = 30
    }
}
