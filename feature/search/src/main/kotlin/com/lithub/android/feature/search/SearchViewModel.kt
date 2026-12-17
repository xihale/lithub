package com.lithub.android.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class SearchScope(val label: String) {
    REPOS("Repos"),
    CODE("Code"),
    ISSUES("Issues"),
    PRS("PRs"),
}

data class IssueSearchItem(
    val number: Int,
    val repoFullName: String,
    val title: String,
    val authorLogin: String,
    val updatedAtRelative: String,
    val isOpen: Boolean,
    val label: String,
)

data class SearchUiState(
    val query: String = "",
    val activeScope: SearchScope = SearchScope.REPOS,
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSearchItem> = persistentListOf(),
    val pullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private data class ControlsState(
        val query: String = "",
        val activeScope: SearchScope = SearchScope.REPOS,
    )

    private val controls = MutableStateFlow(ControlsState())

    private val debouncedQuery = controls
        .map { it.query.trim() }
        .distinctUntilChanged()
        .debounce(300L)

    private val reposFlow = debouncedQuery.flatMapLatest { query ->
        repository.searchRepositories(query)
    }

    private val codeMatchesFlow = debouncedQuery.flatMapLatest { query ->
        repository.searchCode(query)
    }

    val uiState: StateFlow<SearchUiState> = combine(
        controls,
        reposFlow,
        codeMatchesFlow,
        repository.observeActivePullRequests(),
    ) { ctrl, repos, codeMatches, prs ->
        val trimmedQuery = ctrl.query.trim()
        val filteredPrs = if (trimmedQuery.isEmpty()) {
            persistentListOf()
        } else {
            prs.filter { pr ->
                pr.title.contains(trimmedQuery, ignoreCase = true) ||
                    pr.repoFullName.contains(trimmedQuery, ignoreCase = true) ||
                    pr.authorLogin.contains(trimmedQuery, ignoreCase = true) ||
                    pr.labels.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                    "#${pr.number}".contains(trimmedQuery, ignoreCase = true)
            }.toImmutableList()
        }

        SearchUiState(
            query = ctrl.query,
            activeScope = ctrl.activeScope,
            codeMatches = codeMatches.toImmutableList(),
            repos = repos.toImmutableList(),
            issues = persistentListOf(),
            pullRequests = filteredPrs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(newQuery: String) {
        controls.update { it.copy(query = newQuery) }
    }

    fun clearQuery() {
        controls.update { it.copy(query = "") }
    }

    fun selectScope(scope: SearchScope) {
        controls.update { it.copy(activeScope = scope) }
    }
}
