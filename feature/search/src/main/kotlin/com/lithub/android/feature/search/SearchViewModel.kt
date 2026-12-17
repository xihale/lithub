package com.lithub.android.feature.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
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
}

enum class RepoSortOption(val label: String, val apiValue: String?) {
    BEST_MATCH("Best match", null),
    STARS("Stars", "stars"),
    FORKS("Forks", "forks"),
    UPDATED("Updated", "updated"),
}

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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val users: ImmutableList<UserSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSearchItem> = persistentListOf(),
    val pullRequests: ImmutableList<PrSearchItem> = persistentListOf(),
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val recentSearches: ImmutableList<String> = persistentListOf(),
    val trendingRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isTrendingLoading: Boolean = true,
    val trendingError: String? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: LitHubRepository,
    private val apiService: GitHubApiService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var trendingJob: Job? = null

    init {
        loadTrendingRepos()
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { state ->
            if (newQuery.isBlank()) {
                state.copy(
                    query = newQuery,
                    isLoading = false,
                    errorMessage = null,
                    hasSearched = false,
                )
            } else {
                state.copy(query = newQuery, errorMessage = null)
            }
        }
        scheduleSearch(debounceMs = SEARCH_DEBOUNCE_MS)
    }

    fun submitQuery(rawQuery: String, forceReposScope: Boolean = false) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            clearQuery()
            return
        }
        recordRecentSearch(trimmed)
        _uiState.update { state ->
            state.copy(
                query = trimmed,
                activeScope = if (forceReposScope) SearchScope.REPOSITORIES else state.activeScope,
                errorMessage = null,
            )
        }
        scheduleSearch(debounceMs = 0L)
    }

    fun clearQuery() {
        searchJob?.cancel()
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
            )
        }
    }

    fun selectScope(scope: SearchScope) {
        if (_uiState.value.activeScope == scope) return
        _uiState.update { it.copy(activeScope = scope, errorMessage = null) }
        if (_uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun selectRepoSort(sort: RepoSortOption) {
        if (_uiState.value.repoSort == sort) return
        _uiState.update { it.copy(repoSort = sort, errorMessage = null) }
        if (_uiState.value.activeScope == SearchScope.REPOSITORIES && _uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun removeRecentSearch(term: String) {
        _uiState.update { state ->
            state.copy(
                recentSearches = state.recentSearches
                    .filterNot { it.equals(term, ignoreCase = true) }
                    .toImmutableList(),
            )
        }
    }

    fun clearRecentSearches() {
        _uiState.update { it.copy(recentSearches = persistentListOf()) }
    }

    fun retrySearch() {
        if (_uiState.value.query.isNotBlank()) {
            scheduleSearch(debounceMs = 0L)
        }
    }

    fun retryTrending() {
        loadTrendingRepos()
    }

    private fun recordRecentSearch(term: String) {
        val normalized = term.trim()
        if (normalized.length < 2) return
        _uiState.update { state ->
            val updated = buildList {
                add(normalized)
                state.recentSearches
                    .filterNot { it.equals(normalized, ignoreCase = true) }
                    .take(MAX_RECENT_SEARCHES - 1)
                    .forEach(::add)
            }.toImmutableList()
            state.copy(recentSearches = updated)
        }
    }

    private fun loadTrendingRepos() {
        trendingJob?.cancel()
        trendingJob = viewModelScope.launch {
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
                        trendingError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Unable to load trending repositories.",
                    )
                }
            }
        }
    }

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        val snapshot = _uiState.value
        val trimmed = snapshot.query.trim()
        if (trimmed.isEmpty()) return

        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val current = _uiState.value
            val activeQuery = current.query.trim()
            if (activeQuery.isEmpty()) return@launch

            val scope = current.activeScope
            val repoSort = current.repoSort

            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            recordRecentSearch(activeQuery)

            try {
                when (scope) {
                    SearchScope.REPOSITORIES -> {
                        val repos = repository.searchRepos(activeQuery, repoSort.apiValue).first()
                        _uiState.update {
                            it.copy(
                                repos = repos.toImmutableList(),
                                isLoading = false,
                                errorMessage = null,
                                hasSearched = true,
                            )
                        }
                    }
                    SearchScope.USERS -> {
                        val users = repository.searchUsers(activeQuery).first()
                        _uiState.update {
                            it.copy(
                                users = users.toImmutableList(),
                                isLoading = false,
                                errorMessage = null,
                                hasSearched = true,
                            )
                        }
                    }
                    SearchScope.ISSUES -> {
                        val response = apiService.searchIssues(
                            query = "$activeQuery is:issue",
                            perPage = 25,
                        )
                        val mapped = response.items.map { it.toIssueSearchItem() }.toImmutableList()
                        _uiState.update {
                            it.copy(
                                issues = mapped,
                                isLoading = false,
                                errorMessage = null,
                                hasSearched = true,
                            )
                        }
                    }
                    SearchScope.PULL_REQUESTS -> {
                        val response = apiService.searchIssues(
                            query = "$activeQuery is:pr",
                            perPage = 25,
                        )
                        val mapped = response.items.map { it.toPrSearchItem() }.toImmutableList()
                        _uiState.update {
                            it.copy(
                                pullRequests = mapped,
                                isLoading = false,
                                errorMessage = null,
                                hasSearched = true,
                            )
                        }
                    }
                    SearchScope.CODE -> {
                        val matches = repository.searchCode(activeQuery).first()
                        _uiState.update {
                            it.copy(
                                codeMatches = matches.toImmutableList(),
                                isLoading = false,
                                errorMessage = null,
                                hasSearched = true,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Search failed. Check your connection and try again.",
                    )
                }
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 320L
        const val MAX_RECENT_SEARCHES = 8
        const val TRENDING_QUERY = "stars:>10000"
    }
}

private fun GitHubSearchIssueItemDto.extractRepoParts(): Triple<String, String, String> {
    val fullName = repositoryUrl
        .substringAfter("/repos/", missingDelimiterValue = "")
        .trim('/')
    val parts = fullName.split("/")
    val owner = parts.getOrNull(0).orEmpty()
    val repo = parts.getOrNull(1).orEmpty()
    return Triple(owner, repo, fullName)
}

private fun GitHubSearchIssueItemDto.toIssueSearchItem(): IssueSearchItem {
    val (owner, repo, fullName) = extractRepoParts()
    return IssueSearchItem(
        id = if (id != 0L) "issue:$id" else "issue:$fullName#$number",
        owner = owner,
        repo = repo,
        repoFullName = fullName,
        number = number,
        title = title,
        authorLogin = user.login,
        authorAvatarUrl = user.avatarUrl,
        updatedAt = updatedAt.ifBlank { createdAt },
        isOpen = state.equals("open", ignoreCase = true),
        labels = labels
            .filter { it.name.isNotBlank() }
            .map { SearchLabel(name = it.name, colorHex = it.color.takeIf { c -> c.isNotBlank() }) }
            .toImmutableList(),
    )
}

private fun GitHubSearchIssueItemDto.toPrSearchItem(): PrSearchItem {
    val (owner, repo, fullName) = extractRepoParts()
    return PrSearchItem(
        id = if (id != 0L) "pr:$id" else "pr:$fullName#$number",
        owner = owner,
        repo = repo,
        repoFullName = fullName,
        number = number,
        title = title,
        authorLogin = user.login,
        authorAvatarUrl = user.avatarUrl,
        updatedAt = updatedAt.ifBlank { createdAt },
        isOpen = state.equals("open", ignoreCase = true),
        isDraft = draft,
        labels = labels
            .filter { it.name.isNotBlank() }
            .map { SearchLabel(name = it.name, colorHex = it.color.takeIf { c -> c.isNotBlank() }) }
            .toImmutableList(),
    )
}
