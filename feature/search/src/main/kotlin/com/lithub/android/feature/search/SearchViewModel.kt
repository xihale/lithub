package com.lithub.android.feature.search

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.TopicSearchItem
import com.lithub.android.core.model.UserSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ExploreTopicCategory(
    @param:StringRes val labelRes: Int,
) {
    LANGUAGES(R.string.search_topic_category_languages),
    PLATFORMS(R.string.search_topic_category_platforms),
    AI_AND_DATA(R.string.search_topic_category_ai_data),
    TOOLS_AND_INFRA(R.string.search_topic_category_tools_infra),
}

@Immutable
data class ExploreTopic(
    val id: String,
    val label: UiText,
    val subtitle: UiText,
    val query: String,
    val category: ExploreTopicCategory,
    val language: String? = null,
    val featured: Boolean = false,
)

object ExploreTopicsCatalog {
    val all: List<ExploreTopic> =
        listOf(
            // Featured & Languages
            ExploreTopic(
                id = "kotlin",
                label = UiText.StringResource(R.string.search_topic_kotlin_label),
                subtitle = UiText.StringResource(R.string.search_topic_kotlin_subtitle),
                query = "language:kotlin",
                category = ExploreTopicCategory.LANGUAGES,
                language = "Kotlin",
                featured = true,
            ),
            ExploreTopic(
                id = "android",
                label = UiText.StringResource(R.string.search_topic_android_label),
                subtitle = UiText.StringResource(R.string.search_topic_android_subtitle),
                query = "topic:android",
                category = ExploreTopicCategory.PLATFORMS,
                featured = true,
            ),
            ExploreTopic(
                id = "compose",
                label = UiText.StringResource(R.string.search_topic_compose_label),
                subtitle = UiText.StringResource(R.string.search_topic_compose_subtitle),
                query = "topic:jetpack-compose",
                category = ExploreTopicCategory.PLATFORMS,
                featured = true,
            ),
            ExploreTopic(
                id = "llm",
                label = UiText.StringResource(R.string.search_topic_llm_label),
                subtitle = UiText.StringResource(R.string.search_topic_llm_subtitle),
                query = "topic:llm",
                category = ExploreTopicCategory.AI_AND_DATA,
                featured = true,
            ),
            ExploreTopic(
                id = "rust",
                label = UiText.StringResource(R.string.search_topic_rust_label),
                subtitle = UiText.StringResource(R.string.search_topic_rust_subtitle),
                query = "language:rust",
                category = ExploreTopicCategory.LANGUAGES,
                language = "Rust",
                featured = true,
            ),
            ExploreTopic(
                id = "typescript",
                label = UiText.StringResource(R.string.search_topic_typescript_label),
                subtitle = UiText.StringResource(R.string.search_topic_typescript_subtitle),
                query = "language:typescript",
                category = ExploreTopicCategory.LANGUAGES,
                language = "TypeScript",
                featured = true,
            ),
            ExploreTopic(
                id = "python",
                label = UiText.StringResource(R.string.search_topic_python_label),
                subtitle = UiText.StringResource(R.string.search_topic_python_subtitle),
                query = "language:python",
                category = ExploreTopicCategory.LANGUAGES,
                language = "Python",
                featured = true,
            ),
            ExploreTopic(
                id = "go",
                label = UiText.StringResource(R.string.search_topic_go_label),
                subtitle = UiText.StringResource(R.string.search_topic_go_subtitle),
                query = "language:go",
                category = ExploreTopicCategory.LANGUAGES,
                language = "Go",
                featured = true,
            ),
            // Additional Languages
            ExploreTopic(
                id = "swift",
                label = UiText.StringResource(R.string.search_topic_swift_label),
                subtitle = UiText.StringResource(R.string.search_topic_swift_subtitle),
                query = "language:swift",
                category = ExploreTopicCategory.LANGUAGES,
                language = "Swift",
            ),
            ExploreTopic(
                id = "cpp",
                label = UiText.StringResource(R.string.search_topic_cpp_label),
                subtitle = UiText.StringResource(R.string.search_topic_cpp_subtitle),
                query = "language:c++",
                category = ExploreTopicCategory.LANGUAGES,
                language = "C++",
            ),
            // Additional Platforms & UI
            ExploreTopic(
                id = "react",
                label = UiText.StringResource(R.string.search_topic_react_label),
                subtitle = UiText.StringResource(R.string.search_topic_react_subtitle),
                query = "topic:react",
                category = ExploreTopicCategory.PLATFORMS,
            ),
            ExploreTopic(
                id = "flutter",
                label = UiText.StringResource(R.string.search_topic_flutter_label),
                subtitle = UiText.StringResource(R.string.search_topic_flutter_subtitle),
                query = "topic:flutter",
                category = ExploreTopicCategory.PLATFORMS,
                language = "Dart",
            ),
            // Additional AI & Data
            ExploreTopic(
                id = "machine-learning",
                label = UiText.StringResource(R.string.search_topic_ml_label),
                subtitle = UiText.StringResource(R.string.search_topic_ml_subtitle),
                query = "topic:machine-learning",
                category = ExploreTopicCategory.AI_AND_DATA,
            ),
            // Tools & Infra
            ExploreTopic(
                id = "cli",
                label = UiText.StringResource(R.string.search_topic_cli_label),
                subtitle = UiText.StringResource(R.string.search_topic_cli_subtitle),
                query = "topic:cli",
                category = ExploreTopicCategory.TOOLS_AND_INFRA,
            ),
            ExploreTopic(
                id = "devops",
                label = UiText.StringResource(R.string.search_topic_devops_label),
                subtitle = UiText.StringResource(R.string.search_topic_devops_subtitle),
                query = "topic:devops",
                category = ExploreTopicCategory.TOOLS_AND_INFRA,
            ),
            ExploreTopic(
                id = "self-hosted",
                label = UiText.StringResource(R.string.search_topic_self_hosted_label),
                subtitle = UiText.StringResource(R.string.search_topic_self_hosted_subtitle),
                query = "topic:self-hosted",
                category = ExploreTopicCategory.TOOLS_AND_INFRA,
            ),
        )

    val featured: List<ExploreTopic> = all.filter { it.featured }
}

enum class TrendingSortOption(
    @param:StringRes val labelRes: Int,
    val apiValue: String,
) {
    ACTIVE(R.string.search_trending_sort_active, "updated"),
    TOP_STARRED(R.string.search_trending_sort_top_starred, "stars"),
}

enum class RepoSortOption(
    @param:StringRes val labelRes: Int,
    val apiValue: String?,
) {
    BEST_MATCH(R.string.search_repo_sort_best_match, null),
    STARS(R.string.search_repo_sort_stars, "stars"),
    FORKS(R.string.search_repo_sort_forks, "forks"),
    UPDATED(R.string.search_repo_sort_updated, "updated"),
}

@Immutable
data class ScopePaginationState(
    val currentPage: Int = 0,
    val hasNextPage: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
)

@Immutable
data class SearchLabel(
    val name: String,
    val colorHex: String? = null,
)

@Immutable
data class IssueSearchItem(
    val id: String,
    val owner: String,
    val repo: String,
    val repoFullName: String,
    val number: Int,
    val title: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val updatedAt: String,
    val isOpen: Boolean,
    val labels: ImmutableList<SearchLabel> = persistentListOf(),
)

@Immutable
data class PrSearchItem(
    val id: String,
    val owner: String,
    val repo: String,
    val repoFullName: String,
    val number: Int,
    val title: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val updatedAt: String,
    val isOpen: Boolean,
    val isDraft: Boolean,
    val labels: ImmutableList<SearchLabel> = persistentListOf(),
)

@Immutable
data class SearchUiState(
    val hasQuery: Boolean = false,
    val isSearchableQuery: Boolean = false,
    val incompleteQualifierPrompt: IncompleteQualifierPrompt? = null,
    val lastExecutedQuery: String = "",
    val activeScope: SearchScope = SearchScope.REPOSITORIES,
    val repoSort: RepoSortOption = RepoSortOption.BEST_MATCH,
    val issuePrStateFilter: IssuePrStateFilter = IssuePrStateFilter.ALL,
    val issuePrStateInlineOverride: String? = null,
    val issuePrSort: IssuePrSortOption = IssuePrSortOption.BEST_MATCH,
    val organizationsOnly: Boolean = false,
    val userTypeInlineOverride: String? = null,
    val isLoading: Boolean = false,
    val error: GitHubError? = null,
    val hasSearched: Boolean = false,
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val users: ImmutableList<UserSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSearchItem> = persistentListOf(),
    val pullRequests: ImmutableList<PrSearchItem> = persistentListOf(),
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val commits: ImmutableList<CommitSearchResult> = persistentListOf(),
    val paginationByScope: ImmutableMap<SearchScope, ScopePaginationState> = persistentMapOf(),
    val searchHistory: ImmutableList<SearchHistoryEntry> = persistentListOf(),
    val savedSearches: ImmutableList<SavedSearch> = persistentListOf(),
    val selectedExploreTopic: ExploreTopic? = null,
    val featuredTopics: ImmutableList<ExploreTopic> = ExploreTopicsCatalog.featured.toImmutableList(),
    val topicCatalogItems: ImmutableList<ExploreTopic> = ExploreTopicsCatalog.all.toImmutableList(),
    val isTopicsLoading: Boolean = false,
    val isLoadingMoreTopics: Boolean = false,
    val hasMoreTopics: Boolean = false,
    val topicsError: GitHubError? = null,
    val trendingSort: TrendingSortOption = TrendingSortOption.ACTIVE,
    val trendingRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isTrendingLoading: Boolean = true,
    val trendingError: GitHubError? = null,
    val trendingPagination: ScopePaginationState = ScopePaginationState(),
) {
    val activePagination: ScopePaginationState
        get() = paginationByScope[activeScope] ?: ScopePaginationState()

    val currentPage: Int
        get() = activePagination.currentPage

    val hasNextPage: Boolean
        get() = activePagination.hasNextPage

    val isLoadingMore: Boolean
        get() = activePagination.isLoadingMore

    val loadMoreError: GitHubError?
        get() = activePagination.loadMoreError
}

@HiltViewModel
class SearchViewModel private constructor(
    private val repository: LitHubRepository,
    private val externalScope: CoroutineScope?,
    private val searchDebounceMs: Long,
    autoLoadDiscovery: Boolean,
    private val nowMs: () -> Long,
) : ViewModel() {
    @Inject
    constructor(repository: LitHubRepository) : this(
        repository = repository,
        externalScope = null,
        searchDebounceMs = SEARCH_DEBOUNCE_MS,
        autoLoadDiscovery = false,
        nowMs = System::currentTimeMillis,
    )

    private data class TrendingCacheKey(
        val topicId: String?,
        val sort: TrendingSortOption,
    )

    private data class TrendingCacheEntry(
        val items: ImmutableList<RepoSummary>,
        val pagination: ScopePaginationState,
        val timestampMs: Long,
    )

    private val vmScope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _topicSearchQuery = MutableStateFlow("")
    val topicSearchQuery: StateFlow<String> = _topicSearchQuery.asStateFlow()

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var trendingJob: Job? = null
    private var loadMoreTrendingJob: Job? = null
    private var topicSearchJob: Job? = null
    private var loadMoreTopicsJob: Job? = null
    private var topicCatalogPage: Int = 1
    private var lastFailedTopicsAppend: Boolean = false
    private var discoveryStarted: Boolean = false
    private var hasInlineIssuePrStateQualifier: Boolean = false
    private var hasInlineUserTypeQualifier: Boolean = false
    private var cachedFeaturedTopics: ImmutableList<ExploreTopic> = ExploreTopicsCatalog.featured.toImmutableList()
    private var cachedFeaturedHasNext: Boolean = false
    private val trendingCache =
        object : LinkedHashMap<TrendingCacheKey, TrendingCacheEntry>(
            TRENDING_CACHE_MAX_ENTRIES,
            0.75f,
            true,
        ) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<TrendingCacheKey, TrendingCacheEntry>?,
            ): Boolean = size > TRENDING_CACHE_MAX_ENTRIES
        }

    init {
        observeSearchHistory()
        observeSavedSearches()
        if (autoLoadDiscovery) {
            ensureDiscoveryLoaded()
        }
    }

    fun ensureDiscoveryLoaded() {
        if (discoveryStarted) return
        discoveryStarted = true
        loadTrendingRepos()
        loadFeaturedTopics()
    }

    fun onQueryChange(newQuery: String) {
        loadMoreJob?.cancel()
        _query.value = newQuery
        _uiState.update { state ->
            if (newQuery.isBlank()) {
                val resetIssuePr = hasInlineIssuePrStateQualifier
                val resetUserType = hasInlineUserTypeQualifier
                hasInlineIssuePrStateQualifier = false
                hasInlineUserTypeQualifier = false
                state.copy(
                    hasQuery = false,
                    isSearchableQuery = false,
                    incompleteQualifierPrompt = null,
                    lastExecutedQuery = "",
                    issuePrStateFilter = if (resetIssuePr) IssuePrStateFilter.ALL else state.issuePrStateFilter,
                    issuePrStateInlineOverride = null,
                    organizationsOnly = if (resetUserType) false else state.organizationsOnly,
                    userTypeInlineOverride = null,
                    isLoading = false,
                    error = null,
                    hasSearched = false,
                    paginationByScope = persistentMapOf(),
                )
            } else {
                syncQueryDrivenState(state = state, rawQuery = newQuery)
            }
        }
        scheduleSearch(debounceMs = searchDebounceMs)
    }

    fun submitQuery(
        rawQuery: String = _query.value,
        forceReposScope: Boolean = false,
        targetScope: SearchScope? = null,
    ) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            clearQuery()
            return
        }
        val resolvedScope =
            when {
                targetScope != null -> targetScope
                forceReposScope -> SearchScope.REPOSITORIES
                else -> _uiState.value.activeScope
            }
        _query.value = trimmed
        _uiState.update { state ->
            syncQueryDrivenState(
                state = state.copy(activeScope = resolvedScope),
                rawQuery = trimmed,
            )
        }
        scheduleSearch(debounceMs = 0L, recordHistory = true)
    }

    fun recordCurrentSearchHistory() {
        val snapshot = _uiState.value
        val trimmed = _query.value.trim()
        if (!isSearchableQuery(trimmed)) return
        val effectiveQuery = SearchQueryParser.parse(trimmed).normalizedQuery.ifBlank { trimmed }
        if (effectiveQuery.length < MIN_HISTORY_QUERY_LENGTH) return
        vmScope.launch {
            repository.recordSearchHistory(query = effectiveQuery, scope = snapshot.activeScope.name)
        }
    }

    fun selectHistoryEntry(entry: SearchHistoryEntry) {
        val parsedScope =
            SearchScope.entries.firstOrNull {
                it.name.equals(entry.scope, ignoreCase = true)
            }
        submitQuery(rawQuery = entry.query, targetScope = parsedScope)
    }

    fun applySavedSearch(savedSearch: SavedSearch) {
        applyInitialSearch(
            query = savedSearch.query,
            scope = savedSearch.scope,
            issuePrStateFilter = savedSearch.issuePrStateFilter,
            issuePrSort = savedSearch.issuePrSort,
        )
    }

    fun applyInitialSearch(
        query: String,
        scope: SearchScope? = null,
        issuePrStateFilter: IssuePrStateFilter? = null,
        issuePrSort: IssuePrSortOption? = null,
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearQuery()
            return
        }
        loadMoreJob?.cancel()
        _query.value = trimmed
        _uiState.update { state ->
            val resolvedScope = scope ?: state.activeScope
            val supportsIssuePr = SavedSearch.supportsIssuePrFilters(resolvedScope)
            val baseState =
                state.copy(
                    activeScope = resolvedScope,
                    issuePrStateFilter =
                        if (supportsIssuePr) {
                            issuePrStateFilter ?: IssuePrStateFilter.ALL
                        } else {
                            state.issuePrStateFilter
                        },
                    issuePrSort =
                        if (supportsIssuePr) {
                            issuePrSort ?: IssuePrSortOption.BEST_MATCH
                        } else {
                            state.issuePrSort
                        },
                    error = null,
                )
            syncQueryDrivenState(state = baseState, rawQuery = trimmed)
        }
        scheduleSearch(debounceMs = 0L, recordHistory = true)
    }

    fun saveSearch(
        name: String,
        query: String,
        scope: SearchScope,
        issuePrStateFilter: IssuePrStateFilter? = null,
        issuePrSort: IssuePrSortOption? = null,
        pinnedToHome: Boolean = false,
        id: Long = 0L,
        onComplete: (Result<SavedSearch>) -> Unit = {},
    ) {
        vmScope.launch {
            val result =
                repository.saveSearch(
                    name = name,
                    query = query,
                    scope = scope,
                    issuePrStateFilter = issuePrStateFilter,
                    issuePrSort = issuePrSort,
                    pinnedToHome = pinnedToHome,
                    id = id,
                )
            onComplete(result)
        }
    }

    fun moveSavedSearch(
        id: Long,
        direction: Int,
    ) {
        val current = _uiState.value.savedSearches
        val index = current.indexOfFirst { it.id == id }
        val targetIndex = index + direction
        if (index < 0 || targetIndex !in current.indices) return
        val reordered =
            current.toMutableList().apply {
                val moved = removeAt(index)
                add(targetIndex, moved)
            }
        reorderSavedSearches(reordered.map { it.id })
    }

    fun reorderSavedSearches(orderedIds: List<Long>) {
        if (orderedIds.isEmpty()) return
        vmScope.launch {
            repository.reorderSavedSearches(orderedIds)
        }
    }

    fun deleteSavedSearch(id: Long) {
        vmScope.launch {
            repository.deleteSavedSearch(id)
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        _query.value = ""
        val resetIssuePr = hasInlineIssuePrStateQualifier
        val resetUserType = hasInlineUserTypeQualifier
        hasInlineIssuePrStateQualifier = false
        hasInlineUserTypeQualifier = false
        _uiState.update {
            it.copy(
                hasQuery = false,
                isSearchableQuery = false,
                incompleteQualifierPrompt = null,
                lastExecutedQuery = "",
                issuePrStateFilter = if (resetIssuePr) IssuePrStateFilter.ALL else it.issuePrStateFilter,
                issuePrStateInlineOverride = null,
                organizationsOnly = if (resetUserType) false else it.organizationsOnly,
                userTypeInlineOverride = null,
                isLoading = false,
                error = null,
                hasSearched = false,
                repos = persistentListOf(),
                users = persistentListOf(),
                issues = persistentListOf(),
                pullRequests = persistentListOf(),
                codeMatches = persistentListOf(),
                commits = persistentListOf(),
                paginationByScope = persistentMapOf(),
            )
        }
    }

    fun selectScope(scope: SearchScope) {
        if (_uiState.value.activeScope == scope) return
        loadMoreJob?.cancel()
        val hasSearchableQuery = isSearchableQuery(_query.value.trim())
        _uiState.update {
            it.copy(
                activeScope = scope,
                error = null,
                isLoading = if (hasSearchableQuery) true else false,
            )
        }
        if (hasSearchableQuery) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun applySuggestion(suggestion: SearchSuggestionItem) {
        val current = _query.value
        val safeStart = suggestion.replaceStart.coerceIn(0, current.length)
        val safeEnd = suggestion.replaceEnd.coerceIn(safeStart, current.length)
        val suffix = if (suggestion.appendSpace) " " else ""
        val updated =
            buildString {
                append(current.substring(0, safeStart))
                append(suggestion.insertText)
                append(suffix)
                val tail = current.substring(safeEnd)
                if (tail.isNotEmpty() && !tail.startsWith(" ") && suffix.isEmpty()) {
                    append(tail)
                } else if (tail.isNotBlank()) {
                    append(tail.trimStart())
                }
            }
        onQueryChange(updated)
    }

    fun removeQualifier(qualifier: ParsedSearchQualifier) {
        val updated = SearchQueryParser.removeQualifier(_query.value, qualifier)
        if (updated.isBlank()) {
            clearQuery()
        } else {
            onQueryChange(updated)
        }
    }

    fun selectExploreTopic(topic: ExploreTopic?) {
        val nextTopic =
            if (topic != null && _uiState.value.selectedExploreTopic?.id == topic.id) {
                null
            } else {
                topic
            }
        if (nextTopic?.id == _uiState.value.selectedExploreTopic?.id) return
        _uiState.update { it.copy(selectedExploreTopic = nextTopic) }
        loadTrendingRepos(nextTopic, _uiState.value.trendingSort)
    }

    fun selectTrendingSort(sort: TrendingSortOption) {
        if (_uiState.value.trendingSort == sort) return
        _uiState.update { it.copy(trendingSort = sort) }
        loadTrendingRepos(_uiState.value.selectedExploreTopic, sort)
    }

    fun onTopicSearchQueryChange(newQuery: String) {
        loadMoreTopicsJob?.cancel()
        _topicSearchQuery.value = newQuery
        val trimmed = newQuery.trim()
        lastFailedTopicsAppend = false
        if (trimmed.isEmpty()) {
            topicSearchJob?.cancel()
            topicCatalogPage = 1
            _uiState.update {
                it.copy(
                    topicCatalogItems = cachedFeaturedTopics,
                    isTopicsLoading = false,
                    isLoadingMoreTopics = false,
                    hasMoreTopics = cachedFeaturedHasNext,
                    topicsError = null,
                )
            }
            return
        }
        _uiState.update { state ->
            if (state.topicsError == null) state else state.copy(topicsError = null)
        }
        topicSearchJob?.cancel()
        topicSearchJob =
            vmScope.launch {
                if (searchDebounceMs > 0L) {
                    delay(searchDebounceMs)
                }
                fetchTopicsPage(query = trimmed, page = 1, append = false, isFeaturedFeed = false)
            }
    }

    fun retryTopics() {
        val state = _uiState.value
        if (lastFailedTopicsAppend && state.hasMoreTopics) {
            loadMoreTopics()
            return
        }
        loadMoreTopicsJob?.cancel()
        val trimmed = _topicSearchQuery.value.trim()
        if (trimmed.isEmpty()) {
            loadFeaturedTopics()
        } else {
            topicSearchJob?.cancel()
            topicSearchJob =
                vmScope.launch {
                    fetchTopicsPage(query = trimmed, page = 1, append = false, isFeaturedFeed = false)
                }
        }
    }

    fun loadMoreTopics() {
        val state = _uiState.value
        if (state.isTopicsLoading || state.isLoadingMoreTopics || !state.hasMoreTopics) return
        val trimmed = _topicSearchQuery.value.trim()
        val isFeatured = trimmed.isEmpty()
        val effectiveQuery = if (isFeatured) FEATURED_TOPICS_QUERY else trimmed
        val nextPage = topicCatalogPage + 1
        loadMoreTopicsJob?.cancel()
        loadMoreTopicsJob =
            vmScope.launch {
                fetchTopicsPage(
                    query = effectiveQuery,
                    page = nextPage,
                    append = true,
                    isFeaturedFeed = isFeatured,
                )
            }
    }

    fun selectCustomTopicSlug(rawSlug: String) {
        val normalized = normalizeTopicSlug(rawSlug)
        if (normalized.isEmpty()) return
        val custom =
            ExploreTopic(
                id = normalized,
                label = UiText.DynamicString(normalized),
                subtitle = UiText.StringResource(R.string.search_topic_custom_subtitle, normalized),
                query = "topic:$normalized",
                category = ExploreTopicCategory.TOOLS_AND_INFRA,
                language = detectKnownLanguage(normalized),
                featured = false,
            )
        selectExploreTopic(custom)
    }

    private fun loadFeaturedTopics() {
        topicSearchJob?.cancel()
        loadMoreTopicsJob?.cancel()
        topicSearchJob =
            vmScope.launch {
                fetchTopicsPage(
                    query = FEATURED_TOPICS_QUERY,
                    page = 1,
                    append = false,
                    isFeaturedFeed = true,
                )
            }
    }

    private suspend fun fetchTopicsPage(
        query: String,
        page: Int,
        append: Boolean,
        isFeaturedFeed: Boolean,
    ) {
        if (append) {
            _uiState.update { it.copy(isLoadingMoreTopics = true, topicsError = null) }
        } else {
            _uiState.update { it.copy(isTopicsLoading = true, topicsError = null) }
        }
        val result =
            repository.searchTopicsPaged(
                query = query,
                page = page,
                perPage = TOPICS_PAGE_SIZE,
            )
        result.fold(
            onSuccess = { paged ->
                val mapped = paged.items.map { it.toExploreTopic() }
                topicCatalogPage = paged.page
                lastFailedTopicsAppend = false
                _uiState.update { state ->
                    val merged =
                        if (append) {
                            mergeDistinctBy(state.topicCatalogItems, mapped) { it.id }
                        } else if (mapped.isNotEmpty()) {
                            mapped.toImmutableList()
                        } else if (isFeaturedFeed) {
                            ExploreTopicsCatalog.all.toImmutableList()
                        } else {
                            persistentListOf()
                        }
                    if (isFeaturedFeed && merged.isNotEmpty()) {
                        cachedFeaturedTopics = merged
                        cachedFeaturedHasNext = paged.hasNextPage
                    }
                    state.copy(
                        featuredTopics =
                            if (isFeaturedFeed && mapped.isNotEmpty() && !append) {
                                mapped.take(12).toImmutableList()
                            } else {
                                state.featuredTopics
                            },
                        topicCatalogItems = merged,
                        isTopicsLoading = false,
                        isLoadingMoreTopics = false,
                        hasMoreTopics = paged.hasNextPage,
                        topicsError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                lastFailedTopicsAppend = append
                _uiState.update { state ->
                    state.copy(
                        isTopicsLoading = false,
                        isLoadingMoreTopics = false,
                        topicsError = GitHubErrorFormatter.classify(error),
                    )
                }
            },
        )
    }

    fun selectRepoSort(sort: RepoSortOption) {
        if (_uiState.value.repoSort == sort) return
        loadMoreJob?.cancel()
        _uiState.update { it.copy(repoSort = sort, error = null) }
        if (_uiState.value.activeScope == SearchScope.REPOSITORIES && _query.value.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectIssuePrStateFilter(filter: IssuePrStateFilter) {
        if (_uiState.value.issuePrStateFilter == filter && _uiState.value.issuePrStateInlineOverride == null) return
        loadMoreJob?.cancel()
        val currentQuery = _query.value
        val rewrittenQuery = SearchQueryParser.rewriteInlineIssuePrState(currentQuery, filter)
        if (rewrittenQuery != currentQuery) {
            _query.value = rewrittenQuery
        }
        val trimmed = rewrittenQuery.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            hasInlineIssuePrStateQualifier = false
            _uiState.update {
                it.copy(
                    hasQuery = false,
                    isSearchableQuery = false,
                    incompleteQualifierPrompt = null,
                    lastExecutedQuery = "",
                    issuePrStateFilter = filter,
                    issuePrStateInlineOverride = null,
                    isLoading = false,
                    error = null,
                    hasSearched = false,
                    paginationByScope = persistentMapOf(),
                )
            }
            return
        }
        hasInlineIssuePrStateQualifier =
            SearchQueryParser.resolveInlineIssuePrState(trimmed) !is InlineIssuePrStateMatch.Absent
        val searchable = isSearchableQuery(trimmed)
        val prompt = SearchQueryParser.resolveIncompleteTrailingQualifier(trimmed)
        _uiState.update {
            it.copy(
                hasQuery = true,
                isSearchableQuery = searchable,
                incompleteQualifierPrompt = prompt,
                issuePrStateFilter = filter,
                issuePrStateInlineOverride = null,
                error = null,
            )
        }
        val active = _uiState.value.activeScope
        if ((active == SearchScope.ISSUES || active == SearchScope.PULL_REQUESTS) && searchable) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectIssuePrSort(sort: IssuePrSortOption) {
        if (_uiState.value.issuePrSort == sort) return
        loadMoreJob?.cancel()
        _uiState.update { it.copy(issuePrSort = sort, error = null) }
        val active = _uiState.value.activeScope
        if ((active == SearchScope.ISSUES || active == SearchScope.PULL_REQUESTS) &&
            _query.value.isNotBlank()
        ) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun toggleOrganizationsOnly() {
        loadMoreJob?.cancel()
        val currentState = _uiState.value
        val nextOrganizationsOnly =
            if (currentState.userTypeInlineOverride != null) {
                true
            } else {
                !currentState.organizationsOnly
            }
        val currentQuery = _query.value
        val rewrittenQuery = SearchQueryParser.rewriteInlineUserType(currentQuery, nextOrganizationsOnly)
        if (rewrittenQuery != currentQuery) {
            _query.value = rewrittenQuery
        }
        val trimmed = rewrittenQuery.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            hasInlineUserTypeQualifier = false
            _uiState.update {
                it.copy(
                    hasQuery = false,
                    isSearchableQuery = false,
                    incompleteQualifierPrompt = null,
                    lastExecutedQuery = "",
                    organizationsOnly = nextOrganizationsOnly,
                    userTypeInlineOverride = null,
                    isLoading = false,
                    error = null,
                    hasSearched = false,
                    paginationByScope = persistentMapOf(),
                )
            }
            return
        }
        hasInlineUserTypeQualifier =
            SearchQueryParser.resolveInlineUserType(trimmed) !is InlineUserTypeMatch.Absent
        val searchable = isSearchableQuery(trimmed)
        val prompt = SearchQueryParser.resolveIncompleteTrailingQualifier(trimmed)
        _uiState.update {
            it.copy(
                hasQuery = true,
                isSearchableQuery = searchable,
                incompleteQualifierPrompt = prompt,
                organizationsOnly = nextOrganizationsOnly,
                userTypeInlineOverride = null,
                error = null,
            )
        }
        if (_uiState.value.activeScope == SearchScope.USERS && searchable) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun deleteSearchHistory(id: Long) {
        vmScope.launch {
            repository.deleteSearchHistory(id)
        }
    }

    fun clearSearchHistory() {
        vmScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun retrySearch() {
        if (_query.value.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun retryTrending() {
        loadTrendingRepos(
            topic = _uiState.value.selectedExploreTopic,
            sort = _uiState.value.trendingSort,
            forceRefresh = true,
        )
    }

    fun loadNextPage() {
        val current = _uiState.value
        val activeQuery = _query.value.trim()
        val scope = current.activeScope
        val pagination = current.paginationByScope[scope] ?: ScopePaginationState()
        if (!isSearchableQuery(activeQuery) ||
            current.isLoading ||
            pagination.isLoadingMore ||
            !pagination.hasNextPage
        ) {
            return
        }

        val nextPage = pagination.currentPage.coerceAtLeast(1) + 1
        loadMoreJob?.cancel()
        loadMoreJob =
            vmScope.launch {
                updateScopePagination(scope) {
                    it.copy(isLoadingMore = true, loadMoreError = null)
                }
                val effectiveQuery = SearchQueryParser.parse(activeQuery).normalizedQuery.ifBlank { activeQuery }
                executePagedSearch(
                    activeQuery = effectiveQuery,
                    scope = scope,
                    repoSort = current.repoSort,
                    issuePrStateFilter = current.issuePrStateFilter,
                    issuePrSort = current.issuePrSort,
                    organizationsOnly = current.organizationsOnly,
                    page = nextPage,
                    append = true,
                )
            }
    }

    private fun observeSearchHistory() {
        vmScope.launch {
            repository
                .observeSearchHistory(limit = SEARCH_HISTORY_LIMIT)
                .collect { entries ->
                    _uiState.update { it.copy(searchHistory = entries.toImmutableList()) }
                }
        }
    }

    private fun observeSavedSearches() {
        vmScope.launch {
            repository
                .observeSavedSearches()
                .collect { entries ->
                    _uiState.update { it.copy(savedSearches = entries.toImmutableList()) }
                }
        }
    }

    fun loadMoreTrendingRepos() {
        val current = _uiState.value
        val pagination = current.trendingPagination
        if (current.isTrendingLoading || pagination.isLoadingMore || !pagination.hasNextPage) {
            return
        }
        val nextPage = pagination.currentPage.coerceAtLeast(1) + 1
        val topic = current.selectedExploreTopic
        val sort = current.trendingSort
        loadMoreTrendingJob?.cancel()
        loadMoreTrendingJob =
            vmScope.launch {
                _uiState.update { state ->
                    state.copy(
                        trendingPagination =
                            state.trendingPagination.copy(
                                isLoadingMore = true,
                                loadMoreError = null,
                            ),
                    )
                }
                try {
                    val paged =
                        repository
                            .searchReposPaged(
                                query = buildTrendingQuery(topic),
                                sort = sort.apiValue,
                                page = nextPage,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    _uiState.update { state ->
                        val merged = mergeDistinctBy(state.trendingRepos, paged.items) { it.id }
                        val updatedPagination =
                            ScopePaginationState(
                                currentPage = paged.page,
                                hasNextPage = paged.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                            )
                        val cacheKey = TrendingCacheKey(topic?.id, sort)
                        val timestamp = trendingCache[cacheKey]?.timestampMs ?: nowMs()
                        trendingCache[cacheKey] =
                            TrendingCacheEntry(
                                items = merged,
                                pagination = updatedPagination,
                                timestampMs = timestamp,
                            )
                        state.copy(
                            trendingRepos = merged,
                            trendingPagination = updatedPagination,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { state ->
                        state.copy(
                            trendingPagination =
                                state.trendingPagination.copy(
                                    isLoadingMore = false,
                                    loadMoreError = GitHubErrorFormatter.classify(e),
                                ),
                        )
                    }
                }
            }
    }

    private fun loadTrendingRepos(
        topic: ExploreTopic? = _uiState.value.selectedExploreTopic,
        sort: TrendingSortOption = _uiState.value.trendingSort,
        forceRefresh: Boolean = false,
    ) {
        trendingJob?.cancel()
        loadMoreTrendingJob?.cancel()
        val cacheKey = TrendingCacheKey(topicId = topic?.id, sort = sort)
        val cached = trendingCache[cacheKey]
        val keepExistingItems: Boolean
        if (!forceRefresh && cached != null) {
            val isFresh = (nowMs() - cached.timestampMs) < TRENDING_CACHE_TTL_MS
            _uiState.update {
                it.copy(
                    trendingRepos = cached.items,
                    isTrendingLoading = false,
                    trendingError = null,
                    trendingPagination = cached.pagination,
                )
            }
            if (isFresh) return
            keepExistingItems = true
        } else {
            keepExistingItems = forceRefresh && _uiState.value.trendingRepos.isNotEmpty()
        }

        trendingJob =
            vmScope.launch {
                if (!keepExistingItems) {
                    _uiState.update {
                        it.copy(
                            isTrendingLoading = true,
                            trendingError = null,
                            trendingPagination = ScopePaginationState(),
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(trendingError = null)
                    }
                }
                try {
                    val paged =
                        repository
                            .searchReposPaged(
                                query = buildTrendingQuery(topic),
                                sort = sort.apiValue,
                                page = 1,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    val items = paged.items.toImmutableList()
                    val pagination =
                        ScopePaginationState(
                            currentPage = paged.page,
                            hasNextPage = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        )
                    trendingCache[cacheKey] =
                        TrendingCacheEntry(
                            items = items,
                            pagination = pagination,
                            timestampMs = nowMs(),
                        )
                    _uiState.update {
                        if (it.selectedExploreTopic?.id != topic?.id || it.trendingSort != sort) {
                            return@update it
                        }
                        it.copy(
                            trendingRepos = items,
                            isTrendingLoading = false,
                            trendingError = null,
                            trendingPagination = pagination,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        if (it.selectedExploreTopic?.id != topic?.id || it.trendingSort != sort) {
                            return@update it
                        }
                        it.copy(
                            isTrendingLoading = false,
                            trendingError = GitHubErrorFormatter.classify(e),
                        )
                    }
                }
            }
    }

    private fun syncQueryDrivenState(
        state: SearchUiState,
        rawQuery: String,
    ): SearchUiState {
        val trimmed = rawQuery.trim()
        val searchable = isSearchableQuery(trimmed)
        val prompt = SearchQueryParser.resolveIncompleteTrailingQualifier(trimmed)
        val (nextIssuePrFilter, nextIssuePrOverride) = resolveIssuePrSync(state.issuePrStateFilter, trimmed)
        val (nextOrgsOnly, nextUserTypeOverride) = resolveUserTypeSync(state.organizationsOnly, trimmed)
        val nextState =
            state.copy(
                hasQuery = true,
                isSearchableQuery = searchable,
                incompleteQualifierPrompt = prompt,
                issuePrStateFilter = nextIssuePrFilter,
                issuePrStateInlineOverride = nextIssuePrOverride,
                organizationsOnly = nextOrgsOnly,
                userTypeInlineOverride = nextUserTypeOverride,
                error = null,
            )
        return if (nextState == state) state else nextState
    }

    private fun resolveIssuePrSync(
        currentFilter: IssuePrStateFilter,
        trimmed: String,
    ): Pair<IssuePrStateFilter, String?> =
        when (val match = SearchQueryParser.resolveInlineIssuePrState(trimmed)) {
            is InlineIssuePrStateMatch.Mapped -> {
                hasInlineIssuePrStateQualifier = true
                match.filter to null
            }
            is InlineIssuePrStateMatch.Unmappable -> {
                hasInlineIssuePrStateQualifier = true
                IssuePrStateFilter.ALL to match.rawQualifier
            }
            InlineIssuePrStateMatch.Absent -> {
                val resetToAll = hasInlineIssuePrStateQualifier
                hasInlineIssuePrStateQualifier = false
                (if (resetToAll) IssuePrStateFilter.ALL else currentFilter) to null
            }
        }

    private fun resolveUserTypeSync(
        currentOrganizationsOnly: Boolean,
        trimmed: String,
    ): Pair<Boolean, String?> =
        when (val match = SearchQueryParser.resolveInlineUserType(trimmed)) {
            is InlineUserTypeMatch.Mapped -> {
                hasInlineUserTypeQualifier = true
                match.organizationsOnly to null
            }
            is InlineUserTypeMatch.Unmappable -> {
                hasInlineUserTypeQualifier = true
                false to match.rawQualifier
            }
            InlineUserTypeMatch.Absent -> {
                val reset = hasInlineUserTypeQualifier
                hasInlineUserTypeQualifier = false
                (if (reset) false else currentOrganizationsOnly) to null
            }
        }

    internal fun isSearchableQuery(trimmed: String): Boolean {
        if (trimmed.isEmpty()) return false
        if (SearchQueryParser.hasIncompleteTrailingQualifier(trimmed)) return false
        if ((trimmed.endsWith(":") || trimmed.endsWith("：")) && !trimmed.contains(" ")) return false
        return true
    }

    private fun scheduleSearch(
        debounceMs: Long,
        recordHistory: Boolean = false,
    ) {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        val trimmed = _query.value.trim()
        // Avoid firing an empty query or incomplete lone qualifier like "repo:" before a value is entered
        if (!isSearchableQuery(trimmed)) return

        searchJob =
            vmScope.launch {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                val current = _uiState.value
                val activeQuery = _query.value.trim()
                if (!isSearchableQuery(activeQuery)) return@launch
                val effectiveQuery = SearchQueryParser.parse(activeQuery).normalizedQuery.ifBlank { activeQuery }

                val scope = current.activeScope
                _uiState.update { state ->
                    state.copy(
                        isLoading = true,
                        error = null,
                        lastExecutedQuery = activeQuery,
                        paginationByScope =
                            state.paginationByScope
                                .toMutableMap()
                                .apply {
                                    put(scope, ScopePaginationState())
                                }.toImmutableMap(),
                    )
                }

                if (recordHistory && effectiveQuery.length >= MIN_HISTORY_QUERY_LENGTH) {
                    repository.recordSearchHistory(query = effectiveQuery, scope = scope.name)
                }

                executePagedSearch(
                    activeQuery = effectiveQuery,
                    scope = scope,
                    repoSort = current.repoSort,
                    issuePrStateFilter = current.issuePrStateFilter,
                    issuePrSort = current.issuePrSort,
                    organizationsOnly = current.organizationsOnly,
                    page = 1,
                    append = false,
                )
            }
    }

    private suspend fun executePagedSearch(
        activeQuery: String,
        scope: SearchScope,
        repoSort: RepoSortOption,
        issuePrStateFilter: IssuePrStateFilter,
        issuePrSort: IssuePrSortOption,
        organizationsOnly: Boolean,
        page: Int,
        append: Boolean,
    ) {
        try {
            when (scope) {
                SearchScope.REPOSITORIES -> {
                    val paged =
                        repository
                            .searchReposPaged(
                                query = activeQuery,
                                sort = repoSort.apiValue,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = paged.items,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.repos },
                        keySelector = { it.id },
                        updateItems = { state, items -> state.copy(repos = items) },
                    )
                }
                SearchScope.USERS -> {
                    val qualified = buildQualifiedUserQuery(activeQuery, organizationsOnly)
                    val paged =
                        repository
                            .searchUsersPaged(
                                query = qualified,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = paged.items,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.users },
                        keySelector = { it.login },
                        updateItems = { state, items -> state.copy(users = items) },
                    )
                }
                SearchScope.ISSUES -> {
                    val qualified = buildQualifiedIssuePrQuery(activeQuery, issuePrStateFilter)
                    val paged =
                        repository
                            .searchIssuesPaged(
                                query = qualified,
                                sort = issuePrSort.apiValue,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    val mapped = paged.items.map { it.toIssueSearchItem() }
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = mapped,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.issues },
                        keySelector = { it.id },
                        updateItems = { state, items -> state.copy(issues = items) },
                    )
                }
                SearchScope.PULL_REQUESTS -> {
                    val qualified = buildQualifiedIssuePrQuery(activeQuery, issuePrStateFilter)
                    val paged =
                        repository
                            .searchPullRequestsPaged(
                                query = qualified,
                                sort = issuePrSort.apiValue,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    val mapped = paged.items.map { it.toPrSearchItem() }
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = mapped,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.pullRequests },
                        keySelector = { it.id },
                        updateItems = { state, items -> state.copy(pullRequests = items) },
                    )
                }
                SearchScope.CODE -> {
                    val paged =
                        repository
                            .searchCodePaged(
                                query = activeQuery,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = paged.items,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.codeMatches },
                        keySelector = { it.id },
                        updateItems = { state, items -> state.copy(codeMatches = items) },
                    )
                }
                SearchScope.COMMITS -> {
                    val paged =
                        repository
                            .searchCommitsPaged(
                                query = activeQuery,
                                page = page,
                                perPage = SEARCH_PAGE_SIZE,
                            ).getOrThrow()
                    applyPagedScopeResult(
                        scope = scope,
                        incoming = paged.items,
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                        append = append,
                        existingItems = { it.commits },
                        keySelector = { "${it.repoFullName}@${it.sha}" },
                        updateItems = { state, items -> state.copy(commits = items) },
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val formatted = GitHubErrorFormatter.classify(e)
            if (append) {
                updateScopePagination(scope) {
                    it.copy(isLoadingMore = false, loadMoreError = formatted)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        error = formatted,
                    )
                }
            }
        }
    }

    private fun <T, K> applyPagedScopeResult(
        scope: SearchScope,
        incoming: List<T>,
        page: Int,
        hasNextPage: Boolean,
        append: Boolean,
        existingItems: (SearchUiState) -> List<T>,
        keySelector: (T) -> K,
        updateItems: (SearchUiState, ImmutableList<T>) -> SearchUiState,
    ) {
        _uiState.update { state ->
            val merged =
                if (append) {
                    mergeDistinctBy(existingItems(state), incoming, keySelector)
                } else {
                    incoming.toImmutableList()
                }
            updateItems(state, merged).copy(
                isLoading = false,
                error = null,
                hasSearched = true,
                paginationByScope =
                    state.paginationByScope.withScopeState(
                        scope = scope,
                        value =
                            ScopePaginationState(
                                currentPage = page,
                                hasNextPage = hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                    ),
            )
        }
    }

    private fun updateScopePagination(
        scope: SearchScope,
        transform: (ScopePaginationState) -> ScopePaginationState,
    ) {
        _uiState.update { state ->
            val existing = state.paginationByScope[scope] ?: ScopePaginationState()
            state.copy(
                paginationByScope =
                    state.paginationByScope.withScopeState(
                        scope = scope,
                        value = transform(existing),
                    ),
            )
        }
    }

    internal companion object {
        const val SEARCH_DEBOUNCE_MS = 320L
        const val SEARCH_HISTORY_LIMIT = 20
        const val SEARCH_PAGE_SIZE = 20
        const val TOPICS_PAGE_SIZE = 30
        const val MIN_HISTORY_QUERY_LENGTH = 2
        const val TRENDING_QUERY = "stars:>10000"
        const val FEATURED_TOPICS_QUERY = "is:featured"
        const val TRENDING_CACHE_TTL_MS = 3 * 60 * 1000L
        const val TRENDING_CACHE_MAX_ENTRIES = 24

        internal fun createForTest(
            repository: LitHubRepository,
            scope: CoroutineScope,
            searchDebounceMs: Long = 0L,
            autoLoadDiscovery: Boolean = true,
            nowMs: () -> Long = System::currentTimeMillis,
        ): SearchViewModel =
            SearchViewModel(
                repository = repository,
                externalScope = scope,
                searchDebounceMs = searchDebounceMs,
                autoLoadDiscovery = autoLoadDiscovery,
                nowMs = nowMs,
            )
    }
}

private val ISSUE_STATE_QUALIFIER_REGEX =
    Regex("""(?:^|\s)-?(?:is|state):(?:open|closed|merged)\b""", RegexOption.IGNORE_CASE)

private val USER_TYPE_QUALIFIER_REGEX =
    Regex("""(?:^|\s)-?type:(?:org|user)\b""", RegexOption.IGNORE_CASE)

private val KNOWN_LANGUAGE_TOPICS: Map<String, String> =
    mapOf(
        "kotlin" to "Kotlin",
        "java" to "Java",
        "javascript" to "JavaScript",
        "typescript" to "TypeScript",
        "python" to "Python",
        "rust" to "Rust",
        "go" to "Go",
        "golang" to "Go",
        "c" to "C",
        "cpp" to "C++",
        "c-plus-plus" to "C++",
        "csharp" to "C#",
        "swift" to "Swift",
        "dart" to "Dart",
        "ruby" to "Ruby",
        "php" to "PHP",
        "shell" to "Shell",
        "bash" to "Bash",
        "html" to "HTML",
        "css" to "CSS",
        "vue" to "Vue",
        "svelte" to "Svelte",
        "scala" to "Scala",
        "elixir" to "Elixir",
        "haskell" to "Haskell",
        "lua" to "Lua",
        "zig" to "Zig",
        "sql" to "SQL",
        "nix" to "Nix",
        "dockerfile" to "Dockerfile",
        "docker" to "Dockerfile",
        "solidity" to "Solidity",
    )

internal fun detectKnownLanguage(topicName: String): String? = KNOWN_LANGUAGE_TOPICS[topicName.trim().lowercase()]

internal fun TopicSearchItem.toExploreTopic(): ExploreTopic {
    val slug = name.trim().lowercase()
    val detectedLang = detectKnownLanguage(slug)
    val conciseDesc =
        shortDescription
            .ifBlank {
                description
                    .lineSequence()
                    .firstOrNull()
                    .orEmpty()
                    .trim()
            }.ifBlank { "#$slug" }
    return ExploreTopic(
        id = slug,
        label = UiText.DynamicString(effectiveTitle),
        subtitle = UiText.DynamicString(conciseDesc),
        query = "topic:$slug",
        category =
            if (detectedLang != null) {
                ExploreTopicCategory.LANGUAGES
            } else {
                ExploreTopicCategory.TOOLS_AND_INFRA
            },
        language = detectedLang,
        featured = featured,
    )
}

internal fun buildTrendingQuery(topic: ExploreTopic?): String =
    if (topic == null) {
        SearchViewModel.TRENDING_QUERY
    } else {
        "${topic.query} stars:>300"
    }

internal fun buildQualifiedIssuePrQuery(
    rawQuery: String,
    stateFilter: IssuePrStateFilter,
): String {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return ""
    val qualifier = stateFilter.qualifier ?: return trimmed
    if (ISSUE_STATE_QUALIFIER_REGEX.containsMatchIn(trimmed)) return trimmed
    return "$trimmed $qualifier"
}

internal fun buildQualifiedUserQuery(
    rawQuery: String,
    organizationsOnly: Boolean,
): String {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return ""
    if (!organizationsOnly) return trimmed
    if (USER_TYPE_QUALIFIER_REGEX.containsMatchIn(trimmed)) return trimmed
    return "$trimmed type:org"
}

private fun <T, K> mergeDistinctBy(
    existing: List<T>,
    incoming: List<T>,
    keySelector: (T) -> K,
): ImmutableList<T> {
    if (incoming.isEmpty()) return existing.toImmutableList()
    val seen = LinkedHashSet<K>(existing.size + incoming.size)
    val merged = ArrayList<T>(existing.size + incoming.size)
    for (item in existing) {
        if (seen.add(keySelector(item))) {
            merged.add(item)
        }
    }
    for (item in incoming) {
        if (seen.add(keySelector(item))) {
            merged.add(item)
        }
    }
    return merged.toImmutableList()
}

private fun ImmutableMap<SearchScope, ScopePaginationState>.withScopeState(
    scope: SearchScope,
    value: ScopePaginationState,
): ImmutableMap<SearchScope, ScopePaginationState> = toMutableMap().apply { put(scope, value) }.toImmutableMap()

internal fun IssueSummary.toIssueSearchItem(): IssueSearchItem {
    val fullName = if (owner.isNotBlank() && repo.isNotBlank()) "$owner/$repo" else ""
    return IssueSearchItem(
        id = id.ifBlank { "issue:$fullName#$number" },
        owner = owner,
        repo = repo,
        repoFullName = fullName,
        number = number,
        title = title,
        authorLogin = author,
        authorAvatarUrl = authorAvatarUrl,
        updatedAt = updatedAt,
        isOpen = state.equals("OPEN", ignoreCase = true),
        labels =
            labels
                .filter { it.isNotBlank() }
                .map { SearchLabel(name = it, colorHex = null) }
                .toImmutableList(),
    )
}

internal fun IssueSummary.toPrSearchItem(): PrSearchItem {
    val fullName = if (owner.isNotBlank() && repo.isNotBlank()) "$owner/$repo" else ""
    return PrSearchItem(
        id = id.ifBlank { "pr:$fullName#$number" },
        owner = owner,
        repo = repo,
        repoFullName = fullName,
        number = number,
        title = title,
        authorLogin = author,
        authorAvatarUrl = authorAvatarUrl,
        updatedAt = updatedAt,
        isOpen = state.equals("OPEN", ignoreCase = true),
        isDraft = false,
        labels =
            labels
                .filter { it.isNotBlank() }
                .map { SearchLabel(name = it, colorHex = null) }
                .toImmutableList(),
    )
}

private val TOPIC_WHITESPACE_REGEX = Regex("""\s+""")
private val TOPIC_INVALID_CHARS_REGEX = Regex("""[^a-z0-9-]""")

internal fun normalizeTopicSlug(raw: String): String =
    raw
        .trim()
        .lowercase()
        .replace(TOPIC_WHITESPACE_REGEX, "-")
        .replace(TOPIC_INVALID_CHARS_REGEX, "")
        .trim('-')
