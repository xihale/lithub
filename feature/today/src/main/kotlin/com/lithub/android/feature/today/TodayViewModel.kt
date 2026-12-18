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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class TodayUiState(
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val showAllPrs: Boolean = false,
    val pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val allRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val recentActivity: ImmutableList<ActivityEvent> = persistentListOf(),
    val followingEvents: ImmutableList<GitHubEventItem> = persistentListOf(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val isQuickActionSheetOpen: Boolean = false,
    val isNewIssueSheetOpen: Boolean = false,
    val selectedIssueRepoFullName: String = "",
    val issueTitleDraft: String = "",
    val issueBodyDraft: String = "",
    val isSubmittingIssue: Boolean = false,
    val isCreateRepoSheetOpen: Boolean = false,
    val repoNameDraft: String = "",
    val repoDescriptionDraft: String = "",
    val repoIsPrivate: Boolean = false,
    val repoAutoInit: Boolean = true,
    val isCreatingRepo: Boolean = false,
    val quickFeedbackMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
) {
    val openPrCount: Int get() = activePullRequests.size
}

private data class TodayLocalState(
    val showAllPrs: Boolean = false,
    val followingEvents: List<GitHubEventItem> = emptyList(),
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
    val quickFeedbackMessage: String? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val localState = MutableStateFlow(TodayLocalState())

    private val repoPairFlow = combine(
        repository.observePinnedRepos(),
        repository.observeAllRepos(),
    ) { pinned, all -> pinned to all }

    val uiState: StateFlow<TodayUiState> = combine(
        repository.observeActivePullRequests(),
        repoPairFlow,
        repository.observeActivityEvents(),
        repository.observeThemeMode(),
        localState,
    ) { prs, (pinnedRepos, allRepos), activity, themeMode, local ->
        val openPrs = prs.filter { it.state == PrState.OPEN || it.state == PrState.DRAFT }
        val availableRepos = allRepos.ifEmpty { pinnedRepos }
        val resolvedRepo = local.selectedIssueRepoFullName
            ?.takeIf { sel -> availableRepos.any { it.fullName.equals(sel, ignoreCase = true) } }
            ?: availableRepos.firstOrNull()?.fullName.orEmpty()
        TodayUiState(
            activePullRequests = openPrs.toImmutableList(),
            showAllPrs = local.showAllPrs,
            pinnedRepos = pinnedRepos.toImmutableList(),
            allRepos = availableRepos.toImmutableList(),
            recentActivity = activity.toImmutableList(),
            followingEvents = local.followingEvents.toImmutableList(),
            themeMode = themeMode,
            isQuickActionSheetOpen = local.isQuickActionSheetOpen,
            isNewIssueSheetOpen = local.isNewIssueSheetOpen,
            selectedIssueRepoFullName = resolvedRepo,
            issueTitleDraft = local.issueTitleDraft,
            issueBodyDraft = local.issueBodyDraft,
            isSubmittingIssue = local.isSubmittingIssue,
            isCreateRepoSheetOpen = local.isCreateRepoSheetOpen,
            repoNameDraft = local.repoNameDraft,
            repoDescriptionDraft = local.repoDescriptionDraft,
            repoIsPrivate = local.repoIsPrivate,
            repoAutoInit = local.repoAutoInit,
            isCreatingRepo = local.isCreatingRepo,
            quickFeedbackMessage = local.quickFeedbackMessage,
            isLoading = false,
            isRefreshing = local.isRefreshing,
            errorMessage = local.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(),
    )

    init {
        loadFollowingEvents()
    }

    private fun loadFollowingEvents() {
        viewModelScope.launch {
            repository.getReceivedEvents()
                .onSuccess { events ->
                    localState.update { it.copy(followingEvents = events.take(15)) }
                }
        }
    }

    fun refresh() {
        if (localState.value.isRefreshing) return
        viewModelScope.launch {
            localState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val refreshResult = repository.refreshAll()
            repository.getReceivedEvents()
                .onSuccess { events ->
                    localState.update { it.copy(followingEvents = events.take(15)) }
                }
            refreshResult
                .onSuccess {
                    localState.update { it.copy(isRefreshing = false, errorMessage = null) }
                }
                .onFailure { error ->
                    val message = GitHubErrorFormatter.format(error)
                    localState.update {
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
        localState.update { it.copy(showAllPrs = !it.showAllPrs) }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            val nextMode = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
            repository.setThemeMode(nextMode)
        }
    }

    fun openQuickActions() {
        localState.update { it.copy(isQuickActionSheetOpen = true) }
    }

    fun dismissQuickActions() {
        localState.update { it.copy(isQuickActionSheetOpen = false) }
    }

    fun onNewIssueSelected() {
        val available = uiState.value.allRepos
        if (available.isEmpty()) {
            localState.update {
                it.copy(
                    isQuickActionSheetOpen = false,
                    quickFeedbackMessage = "No repositories available. Pull to refresh first.",
                )
            }
            return
        }
        localState.update {
            it.copy(
                isQuickActionSheetOpen = false,
                isNewIssueSheetOpen = true,
                selectedIssueRepoFullName = it.selectedIssueRepoFullName ?: available.first().fullName,
            )
        }
    }

    fun dismissNewIssueSheet() {
        localState.update { it.copy(isNewIssueSheetOpen = false) }
    }

    fun selectIssueRepo(fullName: String) {
        localState.update { it.copy(selectedIssueRepoFullName = fullName) }
    }

    fun updateIssueTitle(title: String) {
        localState.update { it.copy(issueTitleDraft = title) }
    }

    fun updateIssueBody(body: String) {
        localState.update { it.copy(issueBodyDraft = body) }
    }

    fun submitNewIssue() {
        val current = uiState.value
        val repoFullName = current.selectedIssueRepoFullName
        val title = current.issueTitleDraft.trim()
        val body = current.issueBodyDraft.trim()
        if (repoFullName.isBlank() || title.isEmpty() || current.isSubmittingIssue) return

        val parts = repoFullName.split("/")
        if (parts.size != 2) return

        viewModelScope.launch {
            localState.update { it.copy(isSubmittingIssue = true) }
            repository.createIssue(
                owner = parts[0],
                repo = parts[1],
                title = title,
                body = body,
            ).onSuccess { created ->
                localState.update {
                    it.copy(
                        isSubmittingIssue = false,
                        isNewIssueSheetOpen = false,
                        issueTitleDraft = "",
                        issueBodyDraft = "",
                        quickFeedbackMessage = "Created issue #${created.number} in $repoFullName",
                    )
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isSubmittingIssue = false,
                        quickFeedbackMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun onCreateRepoSelected() {
        localState.update {
            it.copy(
                isQuickActionSheetOpen = false,
                isCreateRepoSheetOpen = true,
            )
        }
    }

    fun dismissCreateRepoSheet() {
        localState.update { it.copy(isCreateRepoSheetOpen = false) }
    }

    fun updateRepoNameDraft(name: String) {
        localState.update { it.copy(repoNameDraft = name) }
    }

    fun updateRepoDescriptionDraft(description: String) {
        localState.update { it.copy(repoDescriptionDraft = description) }
    }

    fun updateRepoIsPrivate(isPrivate: Boolean) {
        localState.update { it.copy(repoIsPrivate = isPrivate) }
    }

    fun updateRepoAutoInit(autoInit: Boolean) {
        localState.update { it.copy(repoAutoInit = autoInit) }
    }

    fun submitCreateRepo(onCreated: (owner: String, name: String) -> Unit = { _, _ -> }) {
        val state = localState.value
        val name = state.repoNameDraft.trim()
        if (name.isEmpty() || state.isCreatingRepo) return

        viewModelScope.launch {
            localState.update { it.copy(isCreatingRepo = true) }
            repository.createRepository(
                CreateRepoRequest(
                    name = name,
                    description = state.repoDescriptionDraft.trim(),
                    isPrivate = state.repoIsPrivate,
                    autoInit = state.repoAutoInit,
                ),
            ).onSuccess { created ->
                localState.update {
                    it.copy(
                        isCreatingRepo = false,
                        isCreateRepoSheetOpen = false,
                        repoNameDraft = "",
                        repoDescriptionDraft = "",
                        repoIsPrivate = false,
                        repoAutoInit = true,
                        quickFeedbackMessage = "Created repository ${created.fullName}",
                    )
                }
                if (created.owner.isNotBlank() && created.name.isNotBlank()) {
                    onCreated(created.owner, created.name)
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isCreatingRepo = false,
                        quickFeedbackMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun clearQuickFeedback() {
        localState.update { it.copy(quickFeedbackMessage = null) }
    }
}
