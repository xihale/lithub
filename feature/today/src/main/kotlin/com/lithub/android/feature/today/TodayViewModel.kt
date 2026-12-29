package com.lithub.android.feature.today

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.FollowingEventDisplayItem
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.FollowingFeedProcessor
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

/**
 * Splits open PRs into high-signal focus PRs (review requested or authored by the viewer,
 * with review-requested PRs floated first) and other open PRs.
 */
internal fun partitionFocusPullRequests(
    prs: List<PullRequestDetail>,
): Pair<List<PullRequestDetail>, List<PullRequestDetail>> {
    val (focus, other) = prs.partition { it.isReviewRequested || it.isViewerAuthor }
    val sortedFocus = focus.sortedByDescending { it.isReviewRequested }
    return sortedFocus to other
}

/**
 * Parses an `owner/repo` slug or GitHub repository URL into canonical `owner/repo` form,
 * returning null if the input does not match a valid repository identifier.
 */
internal fun normalizeWatchedRepoInput(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val urlMatch = GITHUB_REPO_URL_REGEX.matchEntire(trimmed)
    val rawOwner: String
    val rawRepo: String
    if (urlMatch != null) {
        rawOwner = urlMatch.groupValues[1]
        rawRepo = urlMatch.groupValues[2]
    } else {
        val slug = trimmed.trim('/')
        val parts = slug.split('/')
        if (parts.size != 2) return null
        rawOwner = parts[0].trim()
        rawRepo = parts[1].trim()
    }
    val cleanedRepo = rawRepo.removeSuffix(".git")
    if (!REPO_SEGMENT_REGEX.matches(rawOwner) || !REPO_SEGMENT_REGEX.matches(cleanedRepo)) {
        return null
    }
    return "$rawOwner/$cleanedRepo"
}

private val REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")
private val GITHUB_REPO_URL_REGEX =
    Regex(
        "^(?:https?://)?(?:www\\.)?github\\.com/([^/\\s?#]+)/([^/\\s?#]+)(?:[/?#].*)?$",
        RegexOption.IGNORE_CASE,
    )

@Immutable
data class TodayUiState(
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val visiblePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val showAllPrs: Boolean = false,
    val pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val displayRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isUsingPinnedRepos: Boolean = false,
    val allRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val pinnedShortcuts: ImmutableList<SavedSearch> = persistentListOf(),
    val allSavedSearches: ImmutableList<SavedSearch> = persistentListOf(),
    val recentActivity: ImmutableList<ActivityEvent> = persistentListOf(),
    val followingEvents: ImmutableList<FollowingEventDisplayItem> = persistentListOf(),
    val rawFollowingEventCount: Int = 0,
    val followingFeedPreferences: FollowingFeedPreferences = FollowingFeedPreferences(),
    val followingEventsError: GitHubError? = null,
    val trackedFilter: TrackedFilter = TrackedFilter.ASSIGNED,
    val trackedKind: TrackedItemKind = TrackedItemKind.ALL,
    val trackedItems: ImmutableList<TrackedItemSummary> = persistentListOf(),
    val trackedWatchedRepos: ImmutableList<String> = persistentListOf(),
    val maintainedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isLoadingMaintainedRepos: Boolean = false,
    val maintainedReposError: GitHubError? = null,
    val isLoadingTracked: Boolean = false,
    val isRefreshingTracked: Boolean = false,
    val trackedError: GitHubError? = null,
    val trackedLoadState: LoadState<ImmutableList<TrackedItemSummary>> = LoadState.Loading,
    val quickFeedbackMessage: String? = null,
    val quickFeedbackError: GitHubError? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: GitHubError? = null,
    val feedLoadState: LoadState<Unit> = LoadState.Loading,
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
    val issueSubmitError: GitHubError? = null,
    val isCreateRepoSheetOpen: Boolean = false,
    val repoNameDraft: String = "",
    val repoDescriptionDraft: String = "",
    val repoIsPrivate: Boolean = false,
    val repoAutoInit: Boolean = true,
    val isCreatingRepo: Boolean = false,
    val createRepoError: GitHubError? = null,
    val isFollowingFilterSheetOpen: Boolean = false,
    val isPinnedReposSheetOpen: Boolean = false,
    val isShortcutsSheetOpen: Boolean = false,
    val isTrackedMaintainedReposSheetOpen: Boolean = false,
    val muteSheetEvent: GitHubEventItem? = null,
)

@Immutable
data class FollowingFeedState(
    val isOpen: Boolean = false,
    val events: ImmutableList<FollowingEventDisplayItem> = persistentListOf(),
    val rawEventCount: Int = 0,
    val preferences: FollowingFeedPreferences = FollowingFeedPreferences(),
    val currentPage: Int = 0,
    val hasNextPage: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: GitHubError? = null,
    val loadMoreError: GitHubError? = null,
)

private const val TRACKED_ITEMS_PER_PAGE = 15

private data class TrackedQuerySnapshot(
    val filter: TrackedFilter,
    val kind: TrackedItemKind,
    val watchedRepos: List<String>,
    val cachedSnapshot: TrackedItemsCacheSnapshot?,
)

private data class PullRequestsUiSlice(
    val activePullRequests: ImmutableList<PullRequestDetail>,
    val visiblePullRequests: ImmutableList<PullRequestDetail>,
    val showAllPrs: Boolean,
)

private data class RepoUiSlice(
    val pinnedRepos: ImmutableList<RepoSummary>,
    val displayRepos: ImmutableList<RepoSummary>,
    val isUsingPinnedRepos: Boolean,
    val allRepos: ImmutableList<RepoSummary>,
)

private data class SavedSearchesUiSlice(
    val pinnedShortcuts: ImmutableList<SavedSearch>,
    val allSavedSearches: ImmutableList<SavedSearch>,
)

private data class ProcessedFollowingSlice(
    val events: ImmutableList<FollowingEventDisplayItem>,
    val rawCount: Int,
    val preferences: FollowingFeedPreferences,
)

private data class FeedStatusSlice(
    val quickFeedbackMessage: String? = null,
    val quickFeedbackError: GitHubError? = null,
    val followingEventsError: GitHubError? = null,
    val hasResolvedInitialFollowing: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: GitHubError? = null,
)

private data class TrackedUiSlice(
    val filter: TrackedFilter,
    val kind: TrackedItemKind,
    val items: ImmutableList<TrackedItemSummary>,
    val watchedRepos: ImmutableList<String>,
    val maintainedRepos: ImmutableList<RepoSummary>,
    val isLoadingMaintainedRepos: Boolean,
    val maintainedReposError: GitHubError?,
    val isLoading: Boolean,
    val isRefreshing: Boolean,
    val error: GitHubError?,
    val loadState: LoadState<ImmutableList<TrackedItemSummary>>,
)

private data class TrackedLocalState(
    val items: List<TrackedItemSummary>? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: GitHubError? = null,
    val maintainedRepos: List<RepoSummary> = emptyList(),
    val isLoadingMaintainedRepos: Boolean = false,
    val maintainedReposError: GitHubError? = null,
)

internal enum class TrackedCacheAction {
    SHOW_FRESH_SKIP_NETWORK,
    SHOW_STALE_AND_REVALIDATE,
    COLD_MISS_LOAD,
    FORCE_REFRESH_KEEP_VISIBLE,
}

internal data class TrackedTransitionState(
    val items: List<TrackedItemSummary>?,
    val isLoading: Boolean,
    val isRefreshing: Boolean,
    val shouldFetch: Boolean,
    val action: TrackedCacheAction,
)

internal fun resolveTrackedCacheTransition(
    snapshot: TrackedItemsCacheSnapshot?,
    currentVisibleItems: List<TrackedItemSummary>?,
    forceRefresh: Boolean,
): TrackedTransitionState =
    when {
        forceRefresh ->
            TrackedTransitionState(
                items = currentVisibleItems ?: snapshot?.items,
                isLoading = false,
                isRefreshing = true,
                shouldFetch = true,
                action = TrackedCacheAction.FORCE_REFRESH_KEEP_VISIBLE,
            )
        snapshot != null && snapshot.isFresh ->
            TrackedTransitionState(
                items = snapshot.items,
                isLoading = false,
                isRefreshing = false,
                shouldFetch = false,
                action = TrackedCacheAction.SHOW_FRESH_SKIP_NETWORK,
            )
        snapshot != null ->
            TrackedTransitionState(
                items = snapshot.items,
                isLoading = false,
                isRefreshing = true,
                shouldFetch = true,
                action = TrackedCacheAction.SHOW_STALE_AND_REVALIDATE,
            )
        else ->
            TrackedTransitionState(
                items = null,
                isLoading = true,
                isRefreshing = false,
                shouldFetch = true,
                action = TrackedCacheAction.COLD_MISS_LOAD,
            )
    }

private data class TodayFeedLocalState(
    val showAllPrs: Boolean = false,
    val followingEvents: List<GitHubEventItem> = emptyList(),
    val followingEventsError: GitHubError? = null,
    val quickFeedbackMessage: String? = null,
    val quickFeedbackError: GitHubError? = null,
    val hasResolvedInitialFollowing: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: GitHubError? = null,
)

@HiltViewModel
class TodayViewModel
    @VisibleForTesting
    internal constructor(
        private val repository: LitHubRepository,
        private val customScope: CoroutineScope? = null,
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
        private val initialTrackedDelayMs: Long = 350L,
        private val initialFollowingDelayMs: Long = 450L,
        private val followingFeedProcessor: (
            List<GitHubEventItem>,
            FollowingFeedPreferences,
        ) -> List<FollowingEventDisplayItem> =
            FollowingFeedProcessor::process,
    ) : ViewModel() {
        @Inject
        constructor(repository: LitHubRepository) : this(
            repository = repository,
            customScope = null,
            ioDispatcher = Dispatchers.IO,
            computeDispatcher = Dispatchers.Default,
        )

        private val scope: CoroutineScope
            get() = customScope ?: viewModelScope

        private val feedLocalState = MutableStateFlow(TodayFeedLocalState())
        private val trackedLocalState = MutableStateFlow(TrackedLocalState())
        private val localWatchedReposOverride = MutableStateFlow<List<String>?>(null)
        private var trackedFetchJob: Job? = null
        private var maintainedReposFetchJob: Job? = null
        private var currentTrackedFilter: TrackedFilter = TrackedFilter.ASSIGNED
        private var currentTrackedKind: TrackedItemKind = TrackedItemKind.ALL
        internal var currentTrackedWatchedRepos: List<String> = emptyList()
            private set
        private var watchedReposMutationVersion: Long = 0L
        private var hasStartedInitialTrackedLoad: Boolean = false
        private val _sheetState = MutableStateFlow(TodaySheetState())
        val sheetState: StateFlow<TodaySheetState> = _sheetState.asStateFlow()
        private val _followingFeedState = MutableStateFlow(FollowingFeedState())
        val followingFeedState: StateFlow<FollowingFeedState> = _followingFeedState.asStateFlow()
        private val rawFollowingFeedEvents = MutableStateFlow<List<GitHubEventItem>>(emptyList())
        private val followingFeedPrefsState = MutableStateFlow(FollowingFeedPreferences())
        private var followingFeedJob: Job? = null
        private var loadMoreFollowingJob: Job? = null
        private var followingEventsRetryJob: Job? = null
        private var deferredFollowingJob: Job? = null
        private var shortcutCountsRefreshJob: Job? = null
        private val followingEventsGeneration = AtomicLong(0L)

        private val openPullRequestsFlow: Flow<ImmutableList<PullRequestDetail>> =
            repository
                .observeActivePullRequests()
                .distinctUntilChanged()
                .map { prs ->
                    prs
                        .filter { it.state == PrState.OPEN || it.state == PrState.DRAFT }
                        .toImmutableList()
                }.distinctUntilChanged()

        private val pullRequestsSliceFlow: Flow<PullRequestsUiSlice> =
            combine(
                openPullRequestsFlow,
                feedLocalState.map { it.showAllPrs }.distinctUntilChanged(),
            ) { openPrs, showAllPrs ->
                val visiblePrs =
                    if (showAllPrs || openPrs.size <= 4) {
                        openPrs
                    } else {
                        openPrs.take(4).toImmutableList()
                    }
                PullRequestsUiSlice(
                    activePullRequests = openPrs,
                    visiblePullRequests = visiblePrs,
                    showAllPrs = showAllPrs,
                )
            }

        private val repoPairFlow: Flow<RepoUiSlice> =
            combine(
                repository.observeAllRepos().distinctUntilChanged(),
                repository.observePinnedRepoIds().distinctUntilChanged(),
            ) { allRepos, pinnedIds ->
                val pinnedRepos =
                    if (pinnedIds.isEmpty()) {
                        persistentListOf()
                    } else {
                        val byId = allRepos.associateBy { it.id }
                        pinnedIds.mapNotNull { id -> byId[id]?.copy(isPinned = true) }.toImmutableList()
                    }
                val availableRepos = if (allRepos.isEmpty()) pinnedRepos else allRepos.toImmutableList()
                val isUsingPinned = pinnedRepos.isNotEmpty()
                val displayRepos =
                    when {
                        isUsingPinned -> pinnedRepos
                        availableRepos.size <= 5 -> availableRepos
                        else -> availableRepos.take(5).toImmutableList()
                    }
                RepoUiSlice(
                    pinnedRepos = pinnedRepos,
                    displayRepos = displayRepos,
                    isUsingPinnedRepos = isUsingPinned,
                    allRepos = availableRepos,
                )
            }

        private val recentActivityFlow: Flow<ImmutableList<ActivityEvent>> =
            repository
                .observeActivityEvents()
                .distinctUntilChanged()
                .map { it.toImmutableList() }

        private val savedSearchesSliceFlow: Flow<SavedSearchesUiSlice> =
            repository
                .observeSavedSearches()
                .distinctUntilChanged()
                .map { saved ->
                    SavedSearchesUiSlice(
                        pinnedShortcuts = saved.filter { it.pinnedToHome }.toImmutableList(),
                        allSavedSearches = saved.toImmutableList(),
                    )
                }.distinctUntilChanged()

        private val repoAndActivityFlow: Flow<Triple<RepoUiSlice, ImmutableList<ActivityEvent>, SavedSearchesUiSlice>> =
            combine(repoPairFlow, recentActivityFlow, savedSearchesSliceFlow) { repos, activity, savedSearches ->
                Triple(repos, activity, savedSearches)
            }

        private val followingFeedSliceFlow: Flow<ProcessedFollowingSlice> =
            combine(
                repository.observeFollowingEvents().distinctUntilChanged(),
                feedLocalState.map { it.followingEvents }.distinctUntilChanged(),
                repository.observeFollowingFeedPreferences().distinctUntilChanged(),
            ) { persistedFollowing, localFollowing, feedPrefs ->
                val rawFollowing = localFollowing.ifEmpty { persistedFollowing }
                rawFollowing to feedPrefs
            }.distinctUntilChanged()
                .map { (rawFollowing, feedPrefs) ->
                    ProcessedFollowingSlice(
                        events =
                            followingFeedProcessor(rawFollowing, feedPrefs)
                                .take(15)
                                .toImmutableList(),
                        rawCount = rawFollowing.size,
                        preferences = feedPrefs,
                    )
                }

        private val feedStatusFlow: Flow<FeedStatusSlice> =
            feedLocalState
                .map { local ->
                    FeedStatusSlice(
                        quickFeedbackMessage = local.quickFeedbackMessage,
                        quickFeedbackError = local.quickFeedbackError,
                        followingEventsError = local.followingEventsError,
                        hasResolvedInitialFollowing = local.hasResolvedInitialFollowing,
                        isRefreshing = local.isRefreshing,
                        error = local.error,
                    )
                }.distinctUntilChanged()

        private val trackedWatchedReposSharedFlow: SharedFlow<List<String>> =
            repository
                .observeTrackedWatchedRepos()
                .shareIn(
                    scope = scope,
                    started = SharingStarted.Eagerly,
                    replay = 1,
                )

        private val effectiveWatchedReposFlow =
            combine(
                trackedWatchedReposSharedFlow,
                localWatchedReposOverride,
            ) { persisted, override ->
                override ?: persisted
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        private val trackedQueryAndCacheFlow =
            combine(
                repository.observeTrackedFilter(),
                repository.observeTrackedKind(),
                effectiveWatchedReposFlow,
            ) { filter, kind, watchedRepos ->
                Triple(filter, kind, watchedRepos)
            }.distinctUntilChanged()
                .flatMapLatest { (filter, kind, watchedRepos) ->
                    val watchedForCache = if (filter == TrackedFilter.MAINTAINED) watchedRepos else emptyList()
                    repository
                        .observeCachedTrackedItemsSnapshot(
                            filter = filter,
                            kind = kind,
                            watchedReposOverride = watchedForCache.takeIf { it.isNotEmpty() },
                            perPage = TRACKED_ITEMS_PER_PAGE,
                        ).map { snapshot ->
                            TrackedQuerySnapshot(
                                filter = filter,
                                kind = kind,
                                watchedRepos = watchedRepos,
                                cachedSnapshot = snapshot,
                            )
                        }
                }

        private val trackedCombinedFlow: Flow<TrackedUiSlice> =
            combine(
                trackedQueryAndCacheFlow,
                trackedLocalState,
            ) { query, local ->
                val trackedImmutable = (local.items ?: query.cachedSnapshot?.items.orEmpty()).toImmutableList()
                val trackedError = local.error
                val trackedLoadState: LoadState<ImmutableList<TrackedItemSummary>> =
                    when {
                        local.isLoading && trackedImmutable.isEmpty() -> LoadState.Loading
                        trackedImmutable.isEmpty() && trackedError != null ->
                            LoadState.Error(
                                message = GitHubErrorFormatter.run { trackedError.defaultEnglish() },
                                error = trackedError,
                            )
                        trackedImmutable.isEmpty() -> LoadState.Empty
                        trackedError != null ->
                            LoadState.StaleContent(
                                data = trackedImmutable,
                                errorMessage = GitHubErrorFormatter.run { trackedError.defaultEnglish() },
                                error = trackedError,
                                isRefreshing = local.isRefreshing,
                            )
                        else ->
                            LoadState.Content(
                                data = trackedImmutable,
                                isRefreshing = local.isRefreshing,
                            )
                    }
                TrackedUiSlice(
                    filter = query.filter,
                    kind = query.kind,
                    items = trackedImmutable,
                    watchedRepos = query.watchedRepos.toImmutableList(),
                    maintainedRepos = local.maintainedRepos.toImmutableList(),
                    isLoadingMaintainedRepos = local.isLoadingMaintainedRepos,
                    maintainedReposError = local.maintainedReposError,
                    isLoading = local.isLoading,
                    isRefreshing = local.isRefreshing,
                    error = trackedError,
                    loadState = trackedLoadState,
                )
            }

        val uiState: StateFlow<TodayUiState> =
            combine(
                pullRequestsSliceFlow,
                repoAndActivityFlow,
                followingFeedSliceFlow,
                feedStatusFlow,
                trackedCombinedFlow,
            ) { prs, (repos, activity, savedSearches), following, feedStatus, tracked ->
                val hasAnyContent =
                    prs.activePullRequests.isNotEmpty() ||
                        repos.allRepos.isNotEmpty() ||
                        activity.isNotEmpty() ||
                        following.rawCount > 0 ||
                        tracked.items.isNotEmpty() ||
                        savedSearches.pinnedShortcuts.isNotEmpty() ||
                        savedSearches.allSavedSearches.isNotEmpty()
                val feedError = feedStatus.error ?: if (!hasAnyContent) feedStatus.followingEventsError else null
                val isLoading =
                    !hasAnyContent &&
                        (feedStatus.isRefreshing || !feedStatus.hasResolvedInitialFollowing) &&
                        feedError == null
                val feedLoadState: LoadState<Unit> =
                    when {
                        isLoading -> LoadState.Loading
                        !hasAnyContent && feedError != null ->
                            LoadState.Error(
                                message = GitHubErrorFormatter.run { feedError.defaultEnglish() },
                                error = feedError,
                            )
                        !hasAnyContent -> LoadState.Empty
                        feedError != null ->
                            LoadState.StaleContent(
                                data = Unit,
                                errorMessage = GitHubErrorFormatter.run { feedError.defaultEnglish() },
                                error = feedError,
                                isRefreshing = feedStatus.isRefreshing,
                            )
                        else ->
                            LoadState.Content(
                                data = Unit,
                                isRefreshing = feedStatus.isRefreshing,
                            )
                    }
                TodayUiState(
                    activePullRequests = prs.activePullRequests,
                    visiblePullRequests = prs.visiblePullRequests,
                    showAllPrs = prs.showAllPrs,
                    pinnedRepos = repos.pinnedRepos,
                    displayRepos = repos.displayRepos,
                    isUsingPinnedRepos = repos.isUsingPinnedRepos,
                    allRepos = repos.allRepos,
                    pinnedShortcuts = savedSearches.pinnedShortcuts,
                    allSavedSearches = savedSearches.allSavedSearches,
                    recentActivity = activity,
                    followingEvents = following.events,
                    rawFollowingEventCount = following.rawCount,
                    followingFeedPreferences = following.preferences,
                    followingEventsError = feedStatus.followingEventsError,
                    trackedFilter = tracked.filter,
                    trackedKind = tracked.kind,
                    trackedItems = tracked.items,
                    trackedWatchedRepos = tracked.watchedRepos,
                    maintainedRepos = tracked.maintainedRepos,
                    isLoadingMaintainedRepos = tracked.isLoadingMaintainedRepos,
                    maintainedReposError = tracked.maintainedReposError,
                    isLoadingTracked = tracked.isLoading,
                    isRefreshingTracked = tracked.isRefreshing,
                    trackedError = tracked.error,
                    trackedLoadState = tracked.loadState,
                    quickFeedbackMessage = feedStatus.quickFeedbackMessage,
                    quickFeedbackError = feedStatus.quickFeedbackError,
                    isLoading = isLoading,
                    isRefreshing = feedStatus.isRefreshing,
                    error = feedError,
                    feedLoadState = feedLoadState,
                )
            }.distinctUntilChanged()
                .flowOn(computeDispatcher)
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = TodayUiState(),
                )

        init {
            scope.launch {
                repository.observeFollowingFeedPreferences().collect { prefs ->
                    followingFeedPrefsState.value = prefs
                    recomputeFollowingFeedEvents(prefs = prefs)
                }
            }
            // Defer network fetch past cold-start first frame so OkHttp/Auth init
            // never competes with first-frame composition or local DB cache emission.
            loadFollowingEventsDeferred()
            scope.launch {
                repository
                    .observePinnedSavedSearches()
                    .map { pinned -> pinned.map { Triple(it.id, it.query, it.scope) } }
                    .distinctUntilChanged()
                    .collect { pinnedKeys ->
                        if (pinnedKeys.isNotEmpty()) {
                            refreshShortcutCounts(forceRefresh = false)
                        }
                    }
            }
            scope.launch {
                trackedWatchedReposSharedFlow.collect { watchedRepos ->
                    if (localWatchedReposOverride.value == null) {
                        currentTrackedWatchedRepos = watchedRepos
                    }
                }
            }
            scope.launch {
                combine(
                    repository.observeTrackedFilter(),
                    repository.observeTrackedKind(),
                ) { filter, kind -> filter to kind }
                    .distinctUntilChanged()
                    .collect { (filter, kind) ->
                        currentTrackedFilter = filter
                        currentTrackedKind = kind
                        val isInitial = !hasStartedInitialTrackedLoad
                        hasStartedInitialTrackedLoad = true
                        loadTrackedItems(
                            filter = filter,
                            kind = kind,
                            delayMs = if (isInitial) initialTrackedDelayMs else 0L,
                        )
                    }
            }
        }

        private fun isCurrentTrackedQuery(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedRepos: List<String>,
        ): Boolean {
            if (filter != currentTrackedFilter || kind != currentTrackedKind) return false
            if (filter == TrackedFilter.MAINTAINED) {
                return watchedRepos == currentTrackedWatchedRepos
            }
            return true
        }

        private fun loadTrackedItems(
            filter: TrackedFilter = currentTrackedFilter,
            kind: TrackedItemKind = currentTrackedKind,
            delayMs: Long = 0L,
            forceRefresh: Boolean = false,
            watchedReposOverride: List<String>? = null,
        ) {
            val targetWatchedRepos =
                if (filter == TrackedFilter.MAINTAINED) {
                    watchedReposOverride ?: currentTrackedWatchedRepos
                } else {
                    emptyList()
                }
            trackedFetchJob?.cancel()
            trackedFetchJob =
                scope.launch(ioDispatcher) {
                    val snapshot =
                        repository.getCachedTrackedItemsSnapshot(
                            filter = filter,
                            kind = kind,
                            watchedReposOverride = targetWatchedRepos.takeIf { it.isNotEmpty() },
                            perPage = TRACKED_ITEMS_PER_PAGE,
                        )
                    if (!isCurrentTrackedQuery(filter, kind, targetWatchedRepos)) return@launch
                    val currentVisibleItems =
                        if (forceRefresh) {
                            trackedLocalState.value.items ?: snapshot?.items
                        } else {
                            null
                        }
                    val transition =
                        resolveTrackedCacheTransition(
                            snapshot = snapshot,
                            currentVisibleItems = currentVisibleItems,
                            forceRefresh = forceRefresh,
                        )
                    trackedLocalState.update { current ->
                        current.copy(
                            items = transition.items,
                            isLoading = transition.isLoading,
                            isRefreshing = transition.isRefreshing,
                            error = null,
                        )
                    }
                    if (!transition.shouldFetch) return@launch
                    if (delayMs > 0L) delay(delayMs)
                    if (!isCurrentTrackedQuery(filter, kind, targetWatchedRepos)) return@launch
                    val fetchResult =
                        repository.fetchTrackedItems(
                            filter = filter,
                            kind = kind,
                            perPage = TRACKED_ITEMS_PER_PAGE,
                            persistCache = true,
                            watchedReposOverride = targetWatchedRepos.takeIf { it.isNotEmpty() },
                            forceRefresh = forceRefresh,
                        )
                    fetchResult
                        .onSuccess { items ->
                            if (!isCurrentTrackedQuery(filter, kind, targetWatchedRepos)) return@onSuccess
                            trackedLocalState.update { current ->
                                current.copy(
                                    items = items,
                                    isLoading = false,
                                    isRefreshing = false,
                                    error = null,
                                )
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (!isCurrentTrackedQuery(filter, kind, targetWatchedRepos)) return@onFailure
                            trackedLocalState.update { current ->
                                current.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    error = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        fun retryTrackedItems() {
            loadTrackedItems(
                filter = currentTrackedFilter,
                kind = currentTrackedKind,
                delayMs = 0L,
                forceRefresh = true,
            )
        }

        fun selectTrackedFilter(filter: TrackedFilter) {
            if (filter == currentTrackedFilter) return
            currentTrackedFilter = filter
            scope.launch {
                repository.setTrackedFilter(filter)
            }
        }

        fun selectTrackedKind(kind: TrackedItemKind) {
            if (kind == currentTrackedKind) return
            currentTrackedKind = kind
            scope.launch {
                repository.setTrackedKind(kind)
            }
        }

        fun cycleTrackedKind() {
            val next =
                when (currentTrackedKind) {
                    TrackedItemKind.ALL -> TrackedItemKind.PR
                    TrackedItemKind.PR -> TrackedItemKind.ISSUE
                    TrackedItemKind.ISSUE -> TrackedItemKind.ALL
                }
            selectTrackedKind(next)
        }

        fun openTrackedMaintainedReposSheet() {
            _sheetState.update { it.copy(isTrackedMaintainedReposSheetOpen = true) }
        }

        fun dismissTrackedMaintainedReposSheet() {
            _sheetState.update { it.copy(isTrackedMaintainedReposSheetOpen = false) }
        }

        fun loadMaintainedRepos(forceRefresh: Boolean = false) {
            if (trackedLocalState.value.isLoadingMaintainedRepos && !forceRefresh) return
            maintainedReposFetchJob?.cancel()
            val hasCachedRepos = trackedLocalState.value.maintainedRepos.isNotEmpty()
            if (!hasCachedRepos) {
                trackedLocalState.update {
                    it.copy(
                        isLoadingMaintainedRepos = true,
                        maintainedReposError = null,
                    )
                }
            }
            maintainedReposFetchJob =
                scope.launch(ioDispatcher) {
                    val result = repository.fetchMaintainedRepos(forceRefresh = forceRefresh)
                    result
                        .onSuccess { repos ->
                            trackedLocalState.update {
                                it.copy(
                                    maintainedRepos = repos,
                                    isLoadingMaintainedRepos = false,
                                    maintainedReposError = null,
                                )
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            trackedLocalState.update {
                                it.copy(
                                    isLoadingMaintainedRepos = false,
                                    maintainedReposError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        fun toggleWatchedRepo(fullName: String) {
            val normalized = normalizeWatchedRepoInput(fullName) ?: return
            val current = currentTrackedWatchedRepos
            val exists = current.any { it.equals(normalized, ignoreCase = true) }
            val updated =
                if (exists) {
                    current.filterNot { it.equals(normalized, ignoreCase = true) }
                } else {
                    current + normalized
                }
            saveWatchedRepos(updated)
        }

        fun addCustomWatchedRepo(input: String): Boolean {
            val normalized = normalizeWatchedRepoInput(input)
            if (normalized == null) {
                feedLocalState.update {
                    it.copy(quickFeedbackMessage = "Enter owner/repo or a GitHub repository URL")
                }
                return false
            }
            val current = currentTrackedWatchedRepos
            if (current.any { it.equals(normalized, ignoreCase = true) }) {
                feedLocalState.update {
                    it.copy(quickFeedbackMessage = "Already watching $normalized")
                }
                return true
            }
            saveWatchedRepos(current + normalized)
            feedLocalState.update {
                it.copy(quickFeedbackMessage = "Watching $normalized")
            }
            return true
        }

        fun saveWatchedRepos(repos: List<String>) {
            val normalized =
                repos
                    .mapNotNull(::normalizeWatchedRepoInput)
                    .distinctBy { it.lowercase() }
            val version = ++watchedReposMutationVersion
            currentTrackedWatchedRepos = normalized
            localWatchedReposOverride.value = normalized
            scope.launch {
                repository.saveTrackedWatchedRepos(normalized)
                if (version == watchedReposMutationVersion) {
                    localWatchedReposOverride.value = null
                    if (currentTrackedFilter == TrackedFilter.MAINTAINED) {
                        loadTrackedItems(
                            filter = currentTrackedFilter,
                            kind = currentTrackedKind,
                            forceRefresh = true,
                            watchedReposOverride = normalized,
                        )
                    }
                }
            }
        }

        fun togglePinTrackedItem(item: TrackedItemSummary) {
            scope.launch {
                val nowPinned = repository.toggleManualTrackedItem(item.toKey())
                trackedLocalState.update { current ->
                    val list = current.items ?: return@update current
                    val updated =
                        if (currentTrackedFilter == TrackedFilter.PINNED && !nowPinned) {
                            list.filterNot { it.stableKey == item.stableKey }
                        } else {
                            list.map {
                                if (it.stableKey == item.stableKey) it.copy(isPinnedManual = nowPinned) else it
                            }
                        }
                    current.copy(items = updated)
                }
                feedLocalState.update {
                    it.copy(
                        quickFeedbackMessage =
                            if (nowPinned) {
                                "Tracking ${item.repo}#${item.number}"
                            } else {
                                "Stopped tracking ${item.repo}#${item.number}"
                            },
                    )
                }
            }
        }

        private fun loadFollowingEventsDeferred() {
            deferredFollowingJob?.cancel()
            val generation = followingEventsGeneration.incrementAndGet()
            deferredFollowingJob =
                scope.launch(ioDispatcher) {
                    if (initialFollowingDelayMs > 0L) delay(initialFollowingDelayMs)
                    if (!isActive || followingEventsGeneration.get() != generation) return@launch
                    val result =
                        try {
                            repository.getReceivedEvents()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            Result.failure(t)
                        }
                    result
                        .onSuccess { events ->
                            if (!isActive || followingEventsGeneration.get() != generation) return@onSuccess
                            feedLocalState.update { current ->
                                if (
                                    current.followingEvents == events &&
                                    current.hasResolvedInitialFollowing &&
                                    current.followingEventsError == null
                                ) {
                                    current
                                } else {
                                    current.copy(
                                        followingEvents = events,
                                        followingEventsError = null,
                                        hasResolvedInitialFollowing = true,
                                    )
                                }
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (!isActive || followingEventsGeneration.get() != generation) return@onFailure
                            val classified = GitHubErrorFormatter.classify(error)
                            feedLocalState.update { current ->
                                current.copy(
                                    followingEventsError = classified,
                                    hasResolvedInitialFollowing = true,
                                )
                            }
                        }
                }
        }

        fun retryFollowingEvents() {
            deferredFollowingJob?.cancel()
            followingEventsRetryJob?.cancel()
            val generation = followingEventsGeneration.incrementAndGet()
            followingEventsRetryJob =
                scope.launch(ioDispatcher) {
                    feedLocalState.update { it.copy(followingEventsError = null) }
                    val result =
                        try {
                            repository.withForceRefresh {
                                repository.getReceivedEvents()
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            Result.failure(t)
                        }
                    result
                        .onSuccess { events ->
                            if (!isActive || followingEventsGeneration.get() != generation) return@onSuccess
                            feedLocalState.update {
                                it.copy(
                                    followingEvents = events,
                                    followingEventsError = null,
                                    hasResolvedInitialFollowing = true,
                                )
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (!isActive || followingEventsGeneration.get() != generation) return@onFailure
                            val classified = GitHubErrorFormatter.classify(error)
                            feedLocalState.update {
                                it.copy(
                                    followingEventsError = classified,
                                    hasResolvedInitialFollowing = true,
                                )
                            }
                        }
                }
        }

        fun refresh() {
            if (feedLocalState.value.isRefreshing) return
            deferredFollowingJob?.cancel()
            val generation = followingEventsGeneration.incrementAndGet()
            scope.launch {
                feedLocalState.update { it.copy(isRefreshing = true, error = null, followingEventsError = null) }
                loadTrackedItems(
                    filter = currentTrackedFilter,
                    kind = currentTrackedKind,
                    delayMs = 0L,
                    forceRefresh = true,
                )
                refreshShortcutCounts(forceRefresh = true)
                val refreshResult =
                    coroutineScope {
                        val refreshDeferred =
                            async {
                                try {
                                    repository.refreshAll(force = true)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (t: Throwable) {
                                    Result.failure(t)
                                }
                            }
                        launch {
                            refreshFollowingEvents(generation)
                        }
                        refreshDeferred.await()
                    }
                refreshResult
                    .onSuccess {
                        feedLocalState.update {
                            it.copy(
                                isRefreshing = false,
                                hasResolvedInitialFollowing = true,
                                error = null,
                            )
                        }
                    }.onFailure { error ->
                        val classified = GitHubErrorFormatter.classify(error)
                        feedLocalState.update {
                            it.copy(
                                isRefreshing = false,
                                hasResolvedInitialFollowing = true,
                                error = classified,
                            )
                        }
                    }
            }
        }

        private suspend fun refreshFollowingEvents(generation: Long) {
            val eventsResult =
                try {
                    repository.withForceRefresh {
                        repository.getReceivedEvents()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            eventsResult
                .onSuccess { events ->
                    if (followingEventsGeneration.get() != generation) return@onSuccess
                    feedLocalState.update {
                        it.copy(
                            followingEvents = events,
                            followingEventsError = null,
                            hasResolvedInitialFollowing = true,
                        )
                    }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    if (followingEventsGeneration.get() != generation) return@onFailure
                    val classified = GitHubErrorFormatter.classify(error)
                    feedLocalState.update {
                        it.copy(
                            followingEventsError = classified,
                            hasResolvedInitialFollowing = true,
                        )
                    }
                }
        }

        fun toggleShowAllPrs() {
            feedLocalState.update { it.copy(showAllPrs = !it.showAllPrs) }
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
                val resolved =
                    it.selectedIssueRepoFullName
                        ?.takeIf { sel -> available.any { repo -> repo.fullName.equals(sel, ignoreCase = true) } }
                        ?: available.first().fullName
                it.copy(
                    isQuickActionSheetOpen = false,
                    isNewIssueSheetOpen = true,
                    selectedIssueRepoFullName = resolved,
                    issueSubmitError = null,
                )
            }
        }

        fun dismissNewIssueSheet() {
            _sheetState.update {
                it.copy(
                    isNewIssueSheetOpen = false,
                    issueTitleDraft = "",
                    issueBodyDraft = "",
                    issueSubmitError = null,
                )
            }
        }

        fun selectIssueRepo(fullName: String) {
            _sheetState.update { it.copy(selectedIssueRepoFullName = fullName, issueSubmitError = null) }
        }

        fun updateIssueTitle(title: String) {
            _sheetState.update { it.copy(issueTitleDraft = title, issueSubmitError = null) }
        }

        fun updateIssueBody(body: String) {
            _sheetState.update { it.copy(issueBodyDraft = body, issueSubmitError = null) }
        }

        fun submitNewIssue() {
            val sheet = _sheetState.value
            val availableRepos = uiState.value.allRepos
            val repoFullName =
                sheet.selectedIssueRepoFullName
                    ?.takeIf { sel -> availableRepos.any { it.fullName.equals(sel, ignoreCase = true) } }
                    ?: availableRepos.firstOrNull()?.fullName.orEmpty()
            val title = sheet.issueTitleDraft.trim()
            val body = sheet.issueBodyDraft.trim()
            if (repoFullName.isBlank() || title.isEmpty() || sheet.isSubmittingIssue) return

            val parts = repoFullName.split("/")
            if (parts.size != 2) return

            scope.launch {
                _sheetState.update { it.copy(isSubmittingIssue = true, issueSubmitError = null) }
                repository
                    .createIssue(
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
                                issueSubmitError = null,
                            )
                        }
                        feedLocalState.update {
                            it.copy(
                                quickFeedbackMessage = "Created issue #${created.number} in $repoFullName",
                            )
                        }
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        _sheetState.update {
                            it.copy(
                                isSubmittingIssue = false,
                                issueSubmitError = GitHubErrorFormatter.classify(error),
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
                    createRepoError = null,
                )
            }
        }

        fun dismissCreateRepoSheet() {
            _sheetState.update {
                it.copy(
                    isCreateRepoSheetOpen = false,
                    repoNameDraft = "",
                    repoDescriptionDraft = "",
                    repoIsPrivate = false,
                    repoAutoInit = true,
                    createRepoError = null,
                )
            }
        }

        fun updateRepoNameDraft(name: String) {
            _sheetState.update { it.copy(repoNameDraft = name, createRepoError = null) }
        }

        fun updateRepoDescriptionDraft(description: String) {
            _sheetState.update { it.copy(repoDescriptionDraft = description, createRepoError = null) }
        }

        fun updateRepoIsPrivate(isPrivate: Boolean) {
            _sheetState.update { it.copy(repoIsPrivate = isPrivate, createRepoError = null) }
        }

        fun updateRepoAutoInit(autoInit: Boolean) {
            _sheetState.update { it.copy(repoAutoInit = autoInit, createRepoError = null) }
        }

        fun submitCreateRepo(onCreated: (owner: String, name: String) -> Unit = { _, _ -> }) {
            val state = _sheetState.value
            val name = state.repoNameDraft.trim()
            if (name.isEmpty() || state.isCreatingRepo) return

            scope.launch {
                _sheetState.update { it.copy(isCreatingRepo = true, createRepoError = null) }
                repository
                    .createRepository(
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
                                createRepoError = null,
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
                        if (error is CancellationException) throw error
                        _sheetState.update {
                            it.copy(
                                isCreatingRepo = false,
                                createRepoError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
        }

        fun clearQuickFeedback() {
            feedLocalState.update { it.copy(quickFeedbackMessage = null, quickFeedbackError = null) }
        }

        fun openFollowingFilterSheet() {
            _sheetState.update { it.copy(isFollowingFilterSheetOpen = true) }
        }

        fun dismissFollowingFilterSheet() {
            _sheetState.update { it.copy(isFollowingFilterSheetOpen = false) }
        }

        fun openPinnedReposSheet() {
            _sheetState.update { it.copy(isPinnedReposSheetOpen = true) }
        }

        fun dismissPinnedReposSheet() {
            _sheetState.update { it.copy(isPinnedReposSheetOpen = false) }
        }

        fun openShortcutsSheet() {
            _sheetState.update { it.copy(isShortcutsSheetOpen = true) }
        }

        fun dismissShortcutsSheet() {
            _sheetState.update { it.copy(isShortcutsSheetOpen = false) }
        }

        fun setShortcutPinned(
            id: Long,
            pinnedToHome: Boolean,
        ) {
            scope.launch {
                repository.setSavedSearchPinnedToHome(id = id, pinnedToHome = pinnedToHome)
            }
        }

        fun moveShortcutUp(id: Long) {
            moveShortcut(id = id, direction = -1)
        }

        fun moveShortcutDown(id: Long) {
            moveShortcut(id = id, direction = 1)
        }

        private fun moveShortcut(
            id: Long,
            direction: Int,
        ) {
            val all = uiState.value.allSavedSearches
            val pinned = all.filter { it.pinnedToHome }.toMutableList()
            val index = pinned.indexOfFirst { it.id == id }
            val targetIndex = index + direction
            if (index < 0 || targetIndex !in pinned.indices) return
            val item = pinned.removeAt(index)
            pinned.add(targetIndex, item)
            val unpinned = all.filterNot { it.pinnedToHome }
            val orderedIds = (pinned + unpinned).map { it.id }
            scope.launch {
                repository.reorderSavedSearches(orderedIds)
            }
        }

        private fun refreshShortcutCounts(forceRefresh: Boolean) {
            shortcutCountsRefreshJob?.cancel()
            shortcutCountsRefreshJob =
                scope.launch(ioDispatcher) {
                    try {
                        repository.refreshPinnedSavedSearchCounts(forceRefresh = forceRefresh)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Best-effort refresh; retain cached count or omit gracefully.
                    }
                }
        }

        fun pinRepo(repoId: String) {
            val current = uiState.value.pinnedRepos.map { it.id }
            if (repoId in current) return
            scope.launch {
                repository.setPinnedRepoIds(current + repoId)
            }
        }

        fun unpinRepo(repoId: String) {
            val current = uiState.value.pinnedRepos.map { it.id }
            if (repoId !in current) return
            scope.launch {
                repository.setPinnedRepoIds(current.filterNot { it == repoId })
            }
        }

        fun movePinnedRepoUp(repoId: String) {
            val current =
                uiState.value.pinnedRepos
                    .map { it.id }
                    .toMutableList()
            val index = current.indexOf(repoId)
            if (index <= 0) return
            val tmp = current[index - 1]
            current[index - 1] = current[index]
            current[index] = tmp
            scope.launch {
                repository.setPinnedRepoIds(current)
            }
        }

        fun movePinnedRepoDown(repoId: String) {
            val current =
                uiState.value.pinnedRepos
                    .map { it.id }
                    .toMutableList()
            val index = current.indexOf(repoId)
            if (index < 0 || index >= current.lastIndex) return
            val tmp = current[index + 1]
            current[index + 1] = current[index]
            current[index] = tmp
            scope.launch {
                repository.setPinnedRepoIds(current)
            }
        }

        fun clearPinnedRepos() {
            if (uiState.value.pinnedRepos.isEmpty()) return
            scope.launch {
                repository.setPinnedRepoIds(emptyList())
            }
        }

        fun openEventMuteSheet(event: GitHubEventItem) {
            _sheetState.update { it.copy(muteSheetEvent = event) }
        }

        fun dismissEventMuteSheet() {
            _sheetState.update { it.copy(muteSheetEvent = null) }
        }

        fun setHideStarForkNoise(enabled: Boolean) {
            updateFollowingPrefs { it.copy(hideStarForkNoise = enabled) }
        }

        fun setCollapseRepeatedEvents(enabled: Boolean) {
            updateFollowingPrefs { it.copy(collapseRepeatedEvents = enabled) }
        }

        fun muteOrg(org: String) {
            val clean = org.trim().lowercase()
            if (clean.isEmpty()) return
            updateFollowingPrefs { it.copy(mutedOrgs = it.mutedOrgs + clean) }
            _sheetState.update { it.copy(muteSheetEvent = null) }
            feedLocalState.update { it.copy(quickFeedbackMessage = "Muted org $org") }
        }

        fun unmuteOrg(org: String) {
            val clean = org.trim().lowercase()
            updateFollowingPrefs { it.copy(mutedOrgs = it.mutedOrgs - clean) }
        }

        fun muteRepo(repoFullName: String) {
            val clean = repoFullName.trim().lowercase()
            if (clean.isEmpty()) return
            updateFollowingPrefs { it.copy(mutedRepos = it.mutedRepos + clean) }
            _sheetState.update { it.copy(muteSheetEvent = null) }
            feedLocalState.update { it.copy(quickFeedbackMessage = "Muted $repoFullName") }
        }

        fun unmuteRepo(repoFullName: String) {
            val clean = repoFullName.trim().lowercase()
            updateFollowingPrefs { it.copy(mutedRepos = it.mutedRepos - clean) }
        }

        fun muteActor(actorLogin: String) {
            val clean = actorLogin.trim().lowercase()
            if (clean.isEmpty()) return
            updateFollowingPrefs { it.copy(mutedActors = it.mutedActors + clean) }
            _sheetState.update { it.copy(muteSheetEvent = null) }
            feedLocalState.update { it.copy(quickFeedbackMessage = "Muted @$actorLogin") }
        }

        fun unmuteActor(actorLogin: String) {
            val clean = actorLogin.trim().lowercase()
            updateFollowingPrefs { it.copy(mutedActors = it.mutedActors - clean) }
        }

        fun clearAllMutes() {
            updateFollowingPrefs {
                it.copy(
                    mutedOrgs = emptySet(),
                    mutedRepos = emptySet(),
                    mutedActors = emptySet(),
                )
            }
            feedLocalState.update { it.copy(quickFeedbackMessage = "Cleared muted entries") }
        }

        private fun updateFollowingPrefs(transform: (FollowingFeedPreferences) -> FollowingFeedPreferences) {
            val next = transform(followingFeedPrefsState.value).normalized()
            followingFeedPrefsState.value = next
            recomputeFollowingFeedEvents(prefs = next)
            scope.launch {
                repository.setFollowingFeedPreferences(next)
            }
        }

        private fun recomputeFollowingFeedEvents(
            raw: List<GitHubEventItem> = rawFollowingFeedEvents.value,
            prefs: FollowingFeedPreferences = followingFeedPrefsState.value,
        ) {
            val processed = FollowingFeedProcessor.process(raw, prefs).toImmutableList()
            _followingFeedState.update { state ->
                state.copy(
                    events = processed,
                    rawEventCount = raw.size,
                    preferences = prefs,
                )
            }
        }

        fun openFollowingFeed() {
            val current = _followingFeedState.value
            val seedRaw =
                if (rawFollowingFeedEvents.value.isNotEmpty()) {
                    rawFollowingFeedEvents.value
                } else {
                    feedLocalState.value.followingEvents
                }
            rawFollowingFeedEvents.value = seedRaw
            val prefs = followingFeedPrefsState.value
            val seedProcessed = FollowingFeedProcessor.process(seedRaw, prefs).toImmutableList()
            _followingFeedState.update {
                it.copy(
                    isOpen = true,
                    events = seedProcessed,
                    rawEventCount = seedRaw.size,
                    preferences = prefs,
                    error = null,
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
            loadMoreFollowingJob =
                scope.launch {
                    _followingFeedState.update {
                        it.copy(isLoadingMore = true, loadMoreError = null)
                    }
                    val result =
                        repository.getReceivedEventsPaged(
                            page = nextPage,
                            perPage = FOLLOWING_FEED_PAGE_SIZE,
                        )
                    result.fold(
                        onSuccess = { paged ->
                            val existing = rawFollowingFeedEvents.value
                            val seen = HashSet<String>(existing.size + paged.items.size)
                            val merged = ArrayList<GitHubEventItem>(existing.size + paged.items.size)
                            for (item in existing) {
                                if (seen.add(item.id)) merged.add(item)
                            }
                            for (item in paged.items) {
                                if (seen.add(item.id)) merged.add(item)
                            }
                            rawFollowingFeedEvents.value = merged
                            val prefs = followingFeedPrefsState.value
                            val processed = FollowingFeedProcessor.process(merged, prefs).toImmutableList()
                            _followingFeedState.update { state ->
                                state.copy(
                                    events = processed,
                                    rawEventCount = merged.size,
                                    preferences = prefs,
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
                                    loadMoreError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        },
                    )
                }
        }

        private fun loadFollowingFeedPage1(forceRefresh: Boolean) {
            deferredFollowingJob?.cancel()
            followingFeedJob?.cancel()
            loadMoreFollowingJob?.cancel()
            val generation = followingEventsGeneration.incrementAndGet()
            followingFeedJob =
                scope.launch {
                    _followingFeedState.update { state ->
                        state.copy(
                            isLoading = !forceRefresh && state.events.isEmpty(),
                            isRefreshing = forceRefresh,
                            isLoadingMore = false,
                            error = null,
                            loadMoreError = null,
                        )
                    }
                    val result =
                        if (forceRefresh) {
                            repository.withForceRefresh {
                                repository.getReceivedEventsPaged(page = 1, perPage = FOLLOWING_FEED_PAGE_SIZE)
                            }
                        } else {
                            repository.getReceivedEventsPaged(page = 1, perPage = FOLLOWING_FEED_PAGE_SIZE)
                        }
                    result.fold(
                        onSuccess = { paged ->
                            if (!isActive) return@fold
                            rawFollowingFeedEvents.value = paged.items
                            val prefs = followingFeedPrefsState.value
                            val processed = FollowingFeedProcessor.process(paged.items, prefs).toImmutableList()
                            _followingFeedState.update { state ->
                                state.copy(
                                    events = processed,
                                    rawEventCount = paged.items.size,
                                    preferences = prefs,
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoading = false,
                                    isRefreshing = false,
                                    isLoadingMore = false,
                                    error = null,
                                    loadMoreError = null,
                                )
                            }
                            if (followingEventsGeneration.get() == generation) {
                                feedLocalState.update { current ->
                                    if (
                                        current.followingEvents == paged.items &&
                                        current.hasResolvedInitialFollowing &&
                                        current.followingEventsError == null
                                    ) {
                                        current
                                    } else {
                                        current.copy(
                                            followingEvents = paged.items,
                                            followingEventsError = null,
                                            hasResolvedInitialFollowing = true,
                                        )
                                    }
                                }
                            }
                        },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            if (!isActive) return@fold
                            val classified = GitHubErrorFormatter.classify(error)
                            _followingFeedState.update { state ->
                                state.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    error = classified,
                                    loadMoreError = null,
                                )
                            }
                            if (followingEventsGeneration.get() == generation) {
                                feedLocalState.update { current ->
                                    if (current.hasResolvedInitialFollowing) {
                                        current
                                    } else {
                                        current.copy(hasResolvedInitialFollowing = true)
                                    }
                                }
                            }
                        },
                    )
                }
        }

        private companion object {
            const val FOLLOWING_FEED_PAGE_SIZE = 30
        }
    }
