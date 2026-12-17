package com.lithub.android.feature.repo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RepoBranch(
    val name: String,
    val commitsCount: Int,
    val updatedRelative: String,
    val isDefault: Boolean = false,
)

data class RepoWorkflowRun(
    val id: String,
    val name: String,
    val branch: String,
    val duration: String,
    val status: CheckStatus,
)

data class RepoUiState(
    val repo: RepoSummary? = null,
    val isLoading: Boolean = true,
    val licenseName: String = "Apache-2.0",
    val selectedBranch: String = "main",
    val branches: ImmutableList<RepoBranch> = DefaultBranches,
    val isWatching: Boolean = false,
    val extraForks: Int = 0,
    val hasForked: Boolean = false,
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val workflowRuns: ImmutableList<RepoWorkflowRun> = DefaultWorkflowRuns,
    val selectedStarList: String = "Starred",
) {
    val selectedBranchInfo: RepoBranch
        get() = branches.firstOrNull { it.name == selectedBranch } ?: branches.first()

    val effectiveForksCount: Int
        get() = (repo?.forksCount ?: 0) + extraForks

    val primaryPrNumber: Int
        get() = activePullRequests.firstOrNull()?.number ?: 418
}

private val DefaultBranches: ImmutableList<RepoBranch> = persistentListOf(
    RepoBranch(name = "main", commitsCount = 1284, updatedRelative = "14m ago", isDefault = true),
    RepoBranch(name = "feat/md3e-floating-toolbar", commitsCount = 1289, updatedRelative = "38m ago"),
    RepoBranch(name = "feat/offline-outbox", commitsCount = 1286, updatedRelative = "3h ago"),
    RepoBranch(name = "release/1.2.0", commitsCount = 1270, updatedRelative = "2d ago"),
)

private val DefaultWorkflowRuns: ImmutableList<RepoWorkflowRun> = persistentListOf(
    RepoWorkflowRun(
        id = "run-1",
        name = "Android CI / assembleDebug",
        branch = "main",
        duration = "2m 14s",
        status = CheckStatus.PASSING,
    ),
    RepoWorkflowRun(
        id = "run-2",
        name = "Android CI / screenshotVerify",
        branch = "main",
        duration = "1m 48s",
        status = CheckStatus.PASSING,
    ),
    RepoWorkflowRun(
        id = "run-3",
        name = "Android CI / unitTest",
        branch = "main",
        duration = "52s",
        status = CheckStatus.PASSING,
    ),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RepoViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private data class RepoKey(val owner: String, val name: String)

    private data class LocalOverrides(
        val selectedBranch: String? = null,
        val isWatching: Boolean = false,
        val extraForks: Int = 0,
        val hasForked: Boolean = false,
        val selectedStarList: String = "Starred",
    )

    private val repoKey = MutableStateFlow(RepoKey(owner = "lithub", name = "core"))
    private val localOverrides = MutableStateFlow(LocalOverrides())

    private val repoFlow = repoKey.flatMapLatest { key ->
        repository.observeRepo(key.owner, key.name)
    }

    val uiState: StateFlow<RepoUiState> = combine(
        repoKey,
        repoFlow,
        repository.observeActivePullRequests(),
        localOverrides,
    ) { key, repo, pullRequests, overrides ->
        val resolvedRepo = repo ?: RepoSummary(
            id = "repo-${key.owner}-${key.name}",
            owner = key.owner,
            name = key.name,
            description = "Calm, offline-first native Android GitHub client crafted with Jetpack Compose and Material 3 Expressive.",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 4812,
            forksCount = 312,
            openIssuesCount = 14,
            openPrsCount = 5,
            defaultBranch = "main",
            isStarred = true,
            isPinned = true,
            updatedAtRelative = "14m ago",
            readmePreview = "Configure the expressive theme at your application root to enable spring-driven transitions and tonal surface layering.",
        )
        val repoPrs = pullRequests
            .filter { it.repoFullName.equals(resolvedRepo.fullName, ignoreCase = true) }
            .ifEmpty { pullRequests }
            .toImmutableList()

        RepoUiState(
            repo = resolvedRepo,
            isLoading = false,
            selectedBranch = overrides.selectedBranch ?: resolvedRepo.defaultBranch,
            branches = DefaultBranches,
            isWatching = overrides.isWatching,
            extraForks = overrides.extraForks,
            hasForked = overrides.hasForked,
            activePullRequests = repoPrs,
            workflowRuns = DefaultWorkflowRuns,
            selectedStarList = overrides.selectedStarList,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RepoUiState(),
    )

    fun loadRepo(owner: String, name: String) {
        val next = RepoKey(owner = owner.ifBlank { "lithub" }, name = name.ifBlank { "core" })
        if (repoKey.value != next) {
            repoKey.value = next
            localOverrides.value = LocalOverrides()
        }
    }

    fun toggleStar() {
        val repoId = uiState.value.repo?.id ?: return
        viewModelScope.launch {
            repository.toggleRepoStar(repoId)
        }
    }

    fun toggleWatch() {
        localOverrides.update { it.copy(isWatching = !it.isWatching) }
    }

    fun forkRepo() {
        localOverrides.update { current ->
            if (current.hasForked) {
                current
            } else {
                current.copy(hasForked = true, extraForks = current.extraForks + 1)
            }
        }
    }

    fun selectBranch(branchName: String) {
        localOverrides.update { it.copy(selectedBranch = branchName) }
    }

    fun selectStarList(listName: String) {
        localOverrides.update { it.copy(selectedStarList = listName) }
    }
}
