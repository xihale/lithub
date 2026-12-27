package com.lithub.android.core.data

import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.ComposerSuggestionKind
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.UserSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ComposerAutocompleteUiState(
    val suggestions: List<ComposerSuggestion> = emptyList(),
    val isLoading: Boolean = false,
)

/**
 * Repository-scoped autocomplete provider for `@mention` and `#reference` composer triggers.
 *
 * Seeds `@` suggestions from thread participants, repository assignees, and repository contributors,
 * falling back to debounced [LitHubRepository.searchUsersPaged].
 * Seeds `#` suggestions from cached repository issues and pull requests, falling back to debounced
 * [LitHubRepository.searchRepoIssuesPaged].
 */
class ComposerAutocompleteController(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) {
    private val _state = MutableStateFlow(ComposerAutocompleteUiState())
    val state: StateFlow<ComposerAutocompleteUiState> = _state.asStateFlow()

    private var boundOwner: String = ""
    private var boundRepo: String = ""

    private var participantSeeds: List<SimpleUser> = emptyList()
    private var assigneeCache: List<SimpleUser> = emptyList()
    private var contributorCache: List<UserSummary> = emptyList()
    private var hasLoadedRepoPeople: Boolean = false
    private var repoPeopleJob: Job? = null

    private var issueReferenceSeeds: List<IssueSummary> = emptyList()
    private var prReferenceSeeds: List<PullRequestDetail> = emptyList()
    private var repoIssuesCache: List<IssueSummary> = emptyList()
    private var hasLoadedRepoIssues: Boolean = false
    private var repoIssuesJob: Job? = null

    private var activeQueryJob: Job? = null
    private var activeKind: ComposerTriggerKind? = null
    private var activeQuery: String = ""

    fun bindRepo(
        owner: String,
        repo: String,
    ) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        if (cleanOwner.equals(boundOwner, ignoreCase = true) && cleanRepo.equals(boundRepo, ignoreCase = true)) {
            return
        }
        boundOwner = cleanOwner
        boundRepo = cleanRepo
        activeQueryJob?.cancel()
        repoPeopleJob?.cancel()
        repoIssuesJob?.cancel()
        participantSeeds = emptyList()
        assigneeCache = emptyList()
        contributorCache = emptyList()
        hasLoadedRepoPeople = false
        issueReferenceSeeds = emptyList()
        prReferenceSeeds = emptyList()
        repoIssuesCache = emptyList()
        hasLoadedRepoIssues = false
        activeKind = null
        activeQuery = ""
        _state.value = ComposerAutocompleteUiState()
    }

    fun seedParticipants(users: Collection<SimpleUser>) {
        participantSeeds =
            users
                .filter { it.login.isNotBlank() }
                .distinctBy { it.login.lowercase() }
        if (activeKind == ComposerTriggerKind.MENTION) {
            refreshLocalOnly()
        }
    }

    fun seedAssignees(users: Collection<SimpleUser>) {
        val cleaned = users.filter { it.login.isNotBlank() }.distinctBy { it.login.lowercase() }
        if (cleaned.isNotEmpty()) {
            assigneeCache = cleaned
            if (activeKind == ComposerTriggerKind.MENTION) {
                refreshLocalOnly()
            }
        }
    }

    fun seedReferences(
        issues: Collection<IssueSummary> = emptyList(),
        pullRequests: Collection<PullRequestDetail> = emptyList(),
    ) {
        if (issues.isNotEmpty()) {
            issueReferenceSeeds = issues.distinctBy { it.number }
        }
        if (pullRequests.isNotEmpty()) {
            prReferenceSeeds = pullRequests.distinctBy { it.number }
        }
        if (activeKind == ComposerTriggerKind.REFERENCE) {
            refreshLocalOnly()
        }
    }

    fun clear() {
        activeQueryJob?.cancel()
        activeKind = null
        activeQuery = ""
        _state.value = ComposerAutocompleteUiState()
    }

    fun onTriggerChanged(
        kind: ComposerTriggerKind?,
        query: String,
    ) {
        if (kind == null) {
            clear()
            return
        }
        val cleanQuery = query.trim()
        if (kind == activeKind && cleanQuery == activeQuery && activeQueryJob?.isActive == true) {
            return
        }
        activeKind = kind
        activeQuery = cleanQuery
        activeQueryJob?.cancel()

        when (kind) {
            ComposerTriggerKind.MENTION -> handleMentionTrigger(cleanQuery)
            ComposerTriggerKind.REFERENCE -> handleReferenceTrigger(cleanQuery)
        }
    }

    private fun handleMentionTrigger(query: String) {
        ensureRepoPeopleLoaded()
        val local = filterLocalMentions(query)
        val shouldSearchRemote = query.length >= MIN_REMOTE_QUERY_LENGTH && local.size < REMOTE_FALLBACK_THRESHOLD
        _state.value =
            ComposerAutocompleteUiState(
                suggestions = local,
                isLoading = shouldSearchRemote || (!hasLoadedRepoPeople && local.isEmpty()),
            )
        if (!shouldSearchRemote) return

        activeQueryJob =
            scope.launch {
                delay(debounceMs.coerceAtLeast(MIN_DEBOUNCE_MS))
                val remote =
                    repository
                        .searchUsersPaged(query = query, page = 1, perPage = MAX_SUGGESTIONS)
                        .getOrNull()
                        ?.items
                        .orEmpty()
                        .map { it.toMentionSuggestion() }
                if (activeKind != ComposerTriggerKind.MENTION || activeQuery != query) return@launch
                val merged = mergeSuggestions(filterLocalMentions(query), remote)
                _state.value = ComposerAutocompleteUiState(suggestions = merged, isLoading = false)
            }
    }

    private fun handleReferenceTrigger(query: String) {
        ensureRepoIssuesLoaded()
        val local = filterLocalReferences(query)
        val hasRepo = boundOwner.isNotBlank() && boundRepo.isNotBlank()
        val shouldSearchRemote =
            hasRepo &&
                query.isNotEmpty() &&
                local.size < REMOTE_FALLBACK_THRESHOLD
        _state.value =
            ComposerAutocompleteUiState(
                suggestions = local,
                isLoading = shouldSearchRemote || (!hasLoadedRepoIssues && local.isEmpty()),
            )
        if (!shouldSearchRemote) return

        val owner = boundOwner
        val repo = boundRepo
        activeQueryJob =
            scope.launch {
                delay(debounceMs.coerceAtLeast(MIN_DEBOUNCE_MS))
                val remote = fetchRemoteReferences(owner = owner, repo = repo, query = query)
                if (!isCurrentReferenceRequest(owner = owner, repo = repo, query = query)) return@launch
                val merged = mergeSuggestions(filterLocalReferences(query), remote)
                _state.value = ComposerAutocompleteUiState(suggestions = merged, isLoading = false)
            }
    }

    private suspend fun fetchRemoteReferences(
        owner: String,
        repo: String,
        query: String,
    ): List<ComposerSuggestion> =
        coroutineScope {
            val issuesDeferred =
                async {
                    repository
                        .searchRepoIssuesPaged(
                            owner = owner,
                            repo = repo,
                            isPullRequest = false,
                            query = query,
                            page = 1,
                        ).getOrNull()
                        ?.items
                        .orEmpty()
                }
            val prsDeferred =
                async {
                    repository
                        .searchRepoIssuesPaged(
                            owner = owner,
                            repo = repo,
                            isPullRequest = true,
                            query = query,
                            page = 1,
                        ).getOrNull()
                        ?.items
                        .orEmpty()
                }
            (issuesDeferred.await() + prsDeferred.await()).map { it.toReferenceSuggestion() }
        }

    private fun isCurrentReferenceRequest(
        owner: String,
        repo: String,
        query: String,
    ): Boolean = isBoundRepo(owner, repo) && activeKind == ComposerTriggerKind.REFERENCE && activeQuery == query

    private fun isBoundRepo(
        owner: String,
        repo: String,
    ): Boolean = owner == boundOwner && repo == boundRepo

    private fun ensureRepoPeopleLoaded() {
        if (hasLoadedRepoPeople || repoPeopleJob?.isActive == true) return
        val owner = boundOwner
        val repo = boundRepo
        if (owner.isBlank() || repo.isBlank()) return
        repoPeopleJob =
            scope.launch {
                val (assigneesResult, contributorsResult) =
                    coroutineScope {
                        val assigneesDeferred =
                            if (assigneeCache.isEmpty()) {
                                async { repository.getRepoAssignees(owner, repo) }
                            } else {
                                null
                            }
                        val contributorsDeferred =
                            async { repository.getRepoContributors(owner, repo) }
                        assigneesDeferred?.await() to contributorsDeferred.await()
                    }
                if (owner == boundOwner && repo == boundRepo) {
                    assigneesResult?.onSuccess { assignees ->
                        assigneeCache = assignees.filter { it.login.isNotBlank() }
                    }
                    contributorsResult.onSuccess { contributors ->
                        contributorCache = contributors.filter { it.login.isNotBlank() }
                    }
                    hasLoadedRepoPeople = true
                    if (activeKind == ComposerTriggerKind.MENTION) {
                        refreshLocalOnly()
                    }
                }
            }
    }

    private fun ensureRepoIssuesLoaded() {
        if (hasLoadedRepoIssues || repoIssuesJob?.isActive == true) return
        val owner = boundOwner
        val repo = boundRepo
        if (owner.isBlank() || repo.isBlank()) return
        repoIssuesJob =
            scope.launch {
                repository
                    .getRepoIssues(
                        owner = owner,
                        repo = repo,
                        state = "all",
                        includePullRequests = true,
                    ).onSuccess { issues ->
                        if (owner == boundOwner && repo == boundRepo) {
                            repoIssuesCache = issues
                        }
                    }
                if (owner == boundOwner && repo == boundRepo) {
                    hasLoadedRepoIssues = true
                    if (activeKind == ComposerTriggerKind.REFERENCE) {
                        refreshLocalOnly()
                    }
                }
            }
    }

    private fun refreshLocalOnly() {
        val kind = activeKind ?: return
        val local =
            when (kind) {
                ComposerTriggerKind.MENTION -> filterLocalMentions(activeQuery)
                ComposerTriggerKind.REFERENCE -> filterLocalReferences(activeQuery)
            }
        _state.update { current ->
            val merged = mergeSuggestions(local, current.suggestions)
            current.copy(
                suggestions = merged,
                isLoading = activeQueryJob?.isActive == true,
            )
        }
    }

    private fun filterLocalMentions(query: String): List<ComposerSuggestion> {
        val candidates =
            buildList {
                participantSeeds.forEach { add(it.toMentionSuggestion()) }
                assigneeCache.forEach { add(it.toMentionSuggestion()) }
                contributorCache.forEach { add(it.toMentionSuggestion()) }
            }
        val filtered =
            if (query.isEmpty()) {
                candidates
            } else {
                candidates
                    .filter { suggestion ->
                        val login = suggestion.primaryText.removePrefix("@")
                        login.contains(query, ignoreCase = true) ||
                            suggestion.secondaryText.contains(query, ignoreCase = true)
                    }.sortedByDescending { suggestion ->
                        suggestion.primaryText.removePrefix("@").startsWith(query, ignoreCase = true)
                    }
            }
        return dedupeSuggestions(filtered)
    }

    private fun filterLocalReferences(query: String): List<ComposerSuggestion> {
        val candidates =
            buildList {
                issueReferenceSeeds.forEach { add(it.toReferenceSuggestion()) }
                prReferenceSeeds.forEach { add(it.toReferenceSuggestion()) }
                repoIssuesCache.forEach { add(it.toReferenceSuggestion()) }
            }
        val filtered =
            if (query.isEmpty()) {
                candidates
            } else {
                candidates
                    .filter { suggestion ->
                        val numberText = suggestion.insertToken.removePrefix("#")
                        numberText.startsWith(query, ignoreCase = true) ||
                            suggestion.secondaryText.contains(query, ignoreCase = true)
                    }.sortedByDescending { suggestion ->
                        suggestion.insertToken.removePrefix("#").startsWith(query, ignoreCase = true)
                    }
            }
        return dedupeSuggestions(filtered)
    }

    private fun mergeSuggestions(
        primary: List<ComposerSuggestion>,
        secondary: List<ComposerSuggestion>,
    ): List<ComposerSuggestion> = dedupeSuggestions(primary + secondary)

    private fun dedupeSuggestions(items: List<ComposerSuggestion>): List<ComposerSuggestion> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<ComposerSuggestion>(minOf(items.size, MAX_SUGGESTIONS))
        for (item in items) {
            if (seen.add(item.insertToken.lowercase())) {
                result.add(item)
                if (result.size >= MAX_SUGGESTIONS) break
            }
        }
        return result
    }

    companion object {
        const val MIN_DEBOUNCE_MS = 300L
        const val DEFAULT_DEBOUNCE_MS = 350L
        private const val MIN_REMOTE_QUERY_LENGTH = 2
        private const val REMOTE_FALLBACK_THRESHOLD = 5
        private const val MAX_SUGGESTIONS = 8
    }
}

private fun SimpleUser.toMentionSuggestion(): ComposerSuggestion =
    ComposerSuggestion(
        kind = ComposerSuggestionKind.USER,
        insertToken = "@$login",
        primaryText = "@$login",
        avatarUrl = avatarUrl,
    )

private fun UserSummary.toMentionSuggestion(): ComposerSuggestion =
    ComposerSuggestion(
        kind = ComposerSuggestionKind.USER,
        insertToken = "@$login",
        primaryText = "@$login",
        secondaryText = name.orEmpty(),
        avatarUrl = avatarUrl,
    )

private fun IssueSummary.toReferenceSuggestion(): ComposerSuggestion =
    ComposerSuggestion(
        kind = if (isPullRequest) ComposerSuggestionKind.PULL_REQUEST else ComposerSuggestionKind.ISSUE,
        insertToken = "#$number",
        primaryText = "#$number",
        secondaryText = title,
        badgeText = state.lowercase(),
    )

private fun PullRequestDetail.toReferenceSuggestion(): ComposerSuggestion =
    ComposerSuggestion(
        kind = ComposerSuggestionKind.PULL_REQUEST,
        insertToken = "#$number",
        primaryText = "#$number",
        secondaryText = title,
        badgeText = state.name.lowercase(),
    )
