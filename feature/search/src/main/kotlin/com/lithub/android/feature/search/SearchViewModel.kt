package com.lithub.android.feature.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SearchHistoryEntry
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchScope(val label: String, val placeholder: String) {
    REPOSITORIES("Repos", "Search GitHub repositories…"),
    USERS("Users", "Search GitHub users & orgs…"),
    ISSUES("Issues", "Search GitHub issues…"),
    PULL_REQUESTS("PRs", "Search pull requests…"),
    CODE("Code", "Search code across GitHub…"),
    COMMITS("Commits", "Search commits across GitHub…"),
}

enum class RepoSortOption(val label: String, val apiValue: String?) {
    BEST_MATCH("Best match", null),
    STARS("Stars", "stars"),
    FORKS("Forks", "forks"),
    UPDATED("Updated", "updated"),
}

enum class IssuePrStateFilter(val label: String, val qualifier: String?) {
    ALL("All", null),
    OPEN("Open", "is:open"),
    CLOSED("Closed", "is:closed"),
}

enum class IssuePrSortOption(val label: String, val apiValue: String?) {
    BEST_MATCH("Best match", null),
    NEWEST("Newest", "created"),
    MOST_COMMENTED("Most commented", "comments"),
    RECENTLY_UPDATED("Recently updated", "updated"),
}

@Immutable
data class ScopePaginationState(
    val currentPage: Int = 0,
    val hasNextPage: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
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
    val query: String = "",
    val activeScope: SearchScope = SearchScope.REPOSITORIES,
    val repoSort: RepoSortOption = RepoSortOption.BEST_MATCH,
    val issuePrStateFilter: IssuePrStateFilter = IssuePrStateFilter.ALL,
    val issuePrSort: IssuePrSortOption = IssuePrSortOption.BEST_MATCH,
    val organizationsOnly: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val users: ImmutableList<UserSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSearchItem> = persistentListOf(),
    val pullRequests: ImmutableList<PrSearchItem> = persistentListOf(),
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val commits: ImmutableList<CommitSearchResult> = persistentListOf(),
    val paginationByScope: ImmutableMap<SearchScope, ScopePaginationState> = persistentMapOf(),
    val searchHistory: ImmutableList<SearchHistoryEntry> = persistentListOf(),
    val trendingRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isTrendingLoading: Boolean = true,
    val trendingError: String? = null,
) {
    val activePagination: ScopePaginationState
        get() = paginationByScope[activeScope] ?: ScopePaginationState()

    val currentPage: Int
        get() = activePagination.currentPage

    val hasNextPage: Boolean
        get() = activePagination.hasNextPage

    val isLoadingMore: Boolean
        get() = activePagination.isLoadingMore

    val loadMoreError: String?
        get() = activePagination.loadMoreError
}

@HiltViewModel
class SearchViewModel private constructor(
    private val repository: LitHubRepository,
    private val externalScope: CoroutineScope?,
    private val searchDebounceMs: Long,
) : ViewModel() {

    @Inject
    constructor(repository: LitHubRepository) : this(
        repository = repository,
        externalScope = null,
        searchDebounceMs = SEARCH_DEBOUNCE_MS,
    )

    private val vmScope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var trendingJob: Job? = null

    init {
        observeSearchHistory()
        loadTrendingRepos()
    }

    fun onQueryChange(newQuery: String) {
        loadMoreJob?.cancel()
        _uiState.update { state ->
            if (newQuery.isBlank()) {
                state.copy(
                    query = newQuery,
                    isLoading = false,
                    errorMessage = null,
                    hasSearched = false,
                    paginationByScope = persistentMapOf(),
                )
            } else {
                state.copy(query = newQuery, errorMessage = null)
            }
        }
        scheduleSearch(debounceMs = searchDebounceMs)
    }

    fun submitQuery(
        rawQuery: String,
        forceReposScope: Boolean = false,
        targetScope: SearchScope? = null,
    ) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            clearQuery()
            return
        }
        _uiState.update { state ->
            val resolvedScope = when {
                targetScope != null -> targetScope
                forceReposScope -> SearchScope.REPOSITORIES
                else -> state.activeScope
            }
            state.copy(
                query = trimmed,
                activeScope = resolvedScope,
                errorMessage = null,
            )
        }
        scheduleSearch(debounceMs = 0L)
    }

    fun selectHistoryEntry(entry: SearchHistoryEntry) {
        val parsedScope = SearchScope.entries.firstOrNull {
            it.name.equals(entry.scope, ignoreCase = true)
        }
        submitQuery(rawQuery = entry.query, targetScope = parsedScope)
    }

    fun clearQuery() {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                isLoading = false,
                errorMessage = null,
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
        _uiState.update { it.copy(activeScope = scope, errorMessage = null) }
        if (_uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectRepoSort(sort: RepoSortOption) {
        if (_uiState.value.repoSort == sort) return
        loadMoreJob?.cancel()
        _uiState.update { it.copy(repoSort = sort, errorMessage = null) }
        if (_uiState.value.activeScope == SearchScope.REPOSITORIES && _uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectIssuePrStateFilter(filter: IssuePrStateFilter) {
        if (_uiState.value.issuePrStateFilter == filter) return
        loadMoreJob?.cancel()
        _uiState.update { it.copy(issuePrStateFilter = filter, errorMessage = null) }
        val active = _uiState.value.activeScope
        if ((active == SearchScope.ISSUES || active == SearchScope.PULL_REQUESTS) &&
            _uiState.value.query.isNotBlank()
        ) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectIssuePrSort(sort: IssuePrSortOption) {
        if (_uiState.value.issuePrSort == sort) return
        loadMoreJob?.cancel()
        _uiState.update { it.copy(issuePrSort = sort, errorMessage = null) }
        val active = _uiState.value.activeScope
        if ((active == SearchScope.ISSUES || active == SearchScope.PULL_REQUESTS) &&
            _uiState.value.query.isNotBlank()
        ) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun toggleOrganizationsOnly() {
        loadMoreJob?.cancel()
        _uiState.update { it.copy(organizationsOnly = !it.organizationsOnly, errorMessage = null) }
        if (_uiState.value.activeScope == SearchScope.USERS && _uiState.value.query.isNotBlank()) {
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
        if (_uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun retryTrending() {
        loadTrendingRepos()
    }

    fun loadNextPage() {
        val current = _uiState.value
        val activeQuery = current.query.trim()
        val scope = current.activeScope
        val pagination = current.paginationByScope[scope] ?: ScopePaginationState()
        if (activeQuery.isEmpty() || current.isLoading || pagination.isLoadingMore || !pagination.hasNextPage) {
            return
        }

        val nextPage = pagination.currentPage.coerceAtLeast(1) + 1
        loadMoreJob?.cancel()
        loadMoreJob = vmScope.launch {
            updateScopePagination(scope) {
                it.copy(isLoadingMore = true, loadMoreError = null)
            }
            executePagedSearch(
                activeQuery = activeQuery,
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
            repository.observeSearchHistory(limit = SEARCH_HISTORY_LIMIT)
                .collect { entries ->
                    _uiState.update { it.copy(searchHistory = entries.toImmutableList()) }
                }
        }
    }

    private fun loadTrendingRepos() {
        trendingJob?.cancel()
        trendingJob = vmScope.launch {
            _uiState.update { it.copy(isTrendingLoading = true, trendingError = null) }
            try {
                val repos = repository.searchRepos(
                    query = TRENDING_QUERY,
                    sort = RepoSortOption.UPDATED.apiValue,
                ).first()
                _uiState.update {
                    it.copy(
                        trendingRepos = repos.take(15).toImmutableList(),
                        isTrendingLoading = false,
                        trendingError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isTrendingLoading = false,
                        trendingError = GitHubErrorFormatter.format(e),
                    )
                }
            }
        }
    }

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        val snapshot = _uiState.value
        val trimmed = snapshot.query.trim()
        if (trimmed.isEmpty()) return

        searchJob = vmScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val current = _uiState.value
            val activeQuery = current.query.trim()
            if (activeQuery.isEmpty()) return@launch

            val scope = current.activeScope
            _uiState.update { state ->
                state.copy(
                    isLoading = true,
                    errorMessage = null,
                    paginationByScope = state.paginationByScope.toMutableMap().apply {
                        put(scope, ScopePaginationState())
                    }.toImmutableMap(),
                )
            }

            if (activeQuery.length >= MIN_HISTORY_QUERY_LENGTH) {
                repository.recordSearchHistory(query = activeQuery, scope = scope.name)
            }

            executePagedSearch(
                activeQuery = activeQuery,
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
                    val paged = repository.searchReposPaged(
                        query = activeQuery,
                        sort = repoSort.apiValue,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.repos, paged.items) { it.id }
                        } else {
                            paged.items.toImmutableList()
                        }
                        state.copy(
                            repos = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
                SearchScope.USERS -> {
                    val qualified = buildQualifiedUserQuery(activeQuery, organizationsOnly)
                    val paged = repository.searchUsersPaged(
                        query = qualified,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.users, paged.items) { it.login }
                        } else {
                            paged.items.toImmutableList()
                        }
                        state.copy(
                            users = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
                SearchScope.ISSUES -> {
                    val qualified = buildQualifiedIssuePrQuery(activeQuery, issuePrStateFilter)
                    val paged = repository.searchIssuesPaged(
                        query = qualified,
                        sort = issuePrSort.apiValue,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    val mapped = paged.items.map { it.toIssueSearchItem() }
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.issues, mapped) { it.id }
                        } else {
                            mapped.toImmutableList()
                        }
                        state.copy(
                            issues = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
                SearchScope.PULL_REQUESTS -> {
                    val qualified = buildQualifiedIssuePrQuery(activeQuery, issuePrStateFilter)
                    val paged = repository.searchPullRequestsPaged(
                        query = qualified,
                        sort = issuePrSort.apiValue,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    val mapped = paged.items.map { it.toPrSearchItem() }
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.pullRequests, mapped) { it.id }
                        } else {
                            mapped.toImmutableList()
                        }
                        state.copy(
                            pullRequests = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
                SearchScope.CODE -> {
                    val paged = repository.searchCodePaged(
                        query = activeQuery,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.codeMatches, paged.items) { it.id }
                        } else {
                            paged.items.toImmutableList()
                        }
                        state.copy(
                            codeMatches = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
                SearchScope.COMMITS -> {
                    val paged = repository.searchCommitsPaged(
                        query = activeQuery,
                        page = page,
                        perPage = SEARCH_PAGE_SIZE,
                    ).getOrThrow()
                    _uiState.update { state ->
                        val merged = if (append) {
                            mergeDistinctBy(state.commits, paged.items) { "${it.repoFullName}@${it.sha}" }
                        } else {
                            paged.items.toImmutableList()
                        }
                        state.copy(
                            commits = merged,
                            isLoading = false,
                            errorMessage = null,
                            hasSearched = true,
                            paginationByScope = state.paginationByScope.withScopeState(
                                scope = scope,
                                value = ScopePaginationState(
                                    currentPage = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                ),
                            ),
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val formatted = GitHubErrorFormatter.format(e)
            if (append) {
                updateScopePagination(scope) {
                    it.copy(isLoadingMore = false, loadMoreError = formatted)
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = formatted,
                    )
                }
            }
        }
    }

    private fun updateScopePagination(
        scope: SearchScope,
        transform: (ScopePaginationState) -> ScopePaginationState,
    ) {
        _uiState.update { state ->
            val existing = state.paginationByScope[scope] ?: ScopePaginationState()
            state.copy(
                paginationByScope = state.paginationByScope.withScopeState(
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
        const val MIN_HISTORY_QUERY_LENGTH = 2
        const val TRENDING_QUERY = "stars:>10000"

        internal fun createForTest(
            repository: LitHubRepository,
            scope: CoroutineScope,
            searchDebounceMs: Long = 0L,
        ): SearchViewModel = SearchViewModel(
            repository = repository,
            externalScope = scope,
            searchDebounceMs = searchDebounceMs,
        )
    }
}

private val ISSUE_STATE_QUALIFIER_REGEX =
    Regex("""(?:^|\s)-?(?:is|state):(?:open|closed|merged)\b""", RegexOption.IGNORE_CASE)

private val USER_TYPE_QUALIFIER_REGEX =
    Regex("""(?:^|\s)-?type:(?:org|user)\b""", RegexOption.IGNORE_CASE)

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
): ImmutableMap<SearchScope, ScopePaginationState> =
    toMutableMap().apply { put(scope, value) }.toImmutableMap()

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
        labels = labels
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
        labels = labels
            .filter { it.isNotBlank() }
            .map { SearchLabel(name = it, colorHex = null) }
            .toImmutableList(),
    )
}
