package com.lithub.android.feature.repo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoContentItem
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
import kotlinx.coroutines.flow.filterNotNull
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

data class RepoCodeBrowserState(
    val isOpen: Boolean = false,
    val currentPath: String = "",
    val entries: ImmutableList<RepoContentItem> = persistentListOf(),
    val selectedFile: CodeFile? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoUiState(
    val repo: RepoSummary? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val licenseName: String = "",
    val selectedBranch: String = "main",
    val branches: ImmutableList<RepoBranch> = persistentListOf(),
    val isWatching: Boolean = false,
    val extraForks: Int = 0,
    val hasForked: Boolean = false,
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val workflowRuns: ImmutableList<RepoWorkflowRun> = persistentListOf(),
    val selectedStarList: String = "Starred",
    val codeBrowser: RepoCodeBrowserState = RepoCodeBrowserState(),
) {
    val selectedBranchInfo: RepoBranch?
        get() = branches.firstOrNull { it.name == selectedBranch } ?: branches.firstOrNull()

    val effectiveForksCount: Int
        get() = (repo?.forksCount ?: 0) + extraForks

    val primaryPrNumber: Int?
        get() = activePullRequests.firstOrNull()?.number
}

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
        val isRefreshing: Boolean = false,
        val errorMessage: String? = null,
    )

    private val repoKey = MutableStateFlow<RepoKey?>(null)
    private val isFetching = MutableStateFlow(true)
    private val localOverrides = MutableStateFlow(LocalOverrides())
    private val codeBrowserState = MutableStateFlow(RepoCodeBrowserState())

    private val repoFlow = repoKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observeRepo(key.owner, key.name)
        }

    val uiState: StateFlow<RepoUiState> = combine(
        repoFlow,
        repository.observeActivePullRequests(),
        localOverrides,
        isFetching,
        codeBrowserState,
    ) { repo, pullRequests, overrides, fetching, browser ->
        val repoPrs = if (repo != null) {
            pullRequests
                .filter { it.repoFullName.equals(repo.fullName, ignoreCase = true) }
                .toImmutableList()
        } else {
            persistentListOf()
        }

        val branchList = if (repo != null) {
            persistentListOf(
                RepoBranch(
                    name = repo.defaultBranch.ifBlank { "main" },
                    commitsCount = 0,
                    updatedRelative = repo.updatedAtRelative,
                    isDefault = true,
                ),
            )
        } else {
            persistentListOf()
        }

        RepoUiState(
            repo = repo,
            isLoading = fetching && repo == null,
            isRefreshing = overrides.isRefreshing,
            errorMessage = overrides.errorMessage,
            licenseName = "",
            selectedBranch = overrides.selectedBranch ?: repo?.defaultBranch?.ifBlank { "main" } ?: "main",
            branches = branchList,
            isWatching = overrides.isWatching,
            extraForks = overrides.extraForks,
            hasForked = overrides.hasForked,
            activePullRequests = repoPrs,
            workflowRuns = persistentListOf(),
            selectedStarList = overrides.selectedStarList,
            codeBrowser = browser,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RepoUiState(),
    )

    fun loadRepo(owner: String, name: String) {
        if (owner.isBlank() || name.isBlank()) return
        val next = RepoKey(owner = owner.trim(), name = name.trim())
        if (repoKey.value != next) {
            repoKey.value = next
            localOverrides.value = LocalOverrides()
            codeBrowserState.value = RepoCodeBrowserState()
            viewModelScope.launch {
                isFetching.value = true
                val loaded = repository.getRepoOverview(next.owner, next.name)
                if (loaded == null) {
                    localOverrides.update { it.copy(errorMessage = "Could not load ${next.owner}/${next.name}") }
                }
                isFetching.value = false
            }
        }
    }

    fun refresh() {
        val key = repoKey.value ?: return
        if (localOverrides.value.isRefreshing) return
        viewModelScope.launch {
            localOverrides.update { it.copy(isRefreshing = true, errorMessage = null) }
            val loaded = repository.getRepoOverview(key.owner, key.name)
            localOverrides.update {
                it.copy(
                    isRefreshing = false,
                    errorMessage = if (loaded == null) "Unable to refresh repository" else null,
                )
            }
        }
    }

    fun openCodeBrowser(initialPath: String = "") {
        codeBrowserState.update {
            it.copy(
                isOpen = true,
                selectedFile = null,
                errorMessage = null,
            )
        }
        loadDirectory(initialPath)
    }

    fun dismissCodeBrowser() {
        codeBrowserState.update { it.copy(isOpen = false) }
    }

    fun loadDirectory(path: String) {
        val key = repoKey.value ?: return
        val branch = uiState.value.selectedBranch.ifBlank { null }
        val cleanPath = path.trim().trim('/')
        viewModelScope.launch {
            codeBrowserState.update {
                it.copy(
                    currentPath = cleanPath,
                    selectedFile = null,
                    isLoading = true,
                    errorMessage = null,
                )
            }
            repository.getRepoDirectoryContents(
                owner = key.owner,
                repo = key.name,
                path = cleanPath,
                ref = branch,
            ).onSuccess { items ->
                codeBrowserState.update {
                    it.copy(
                        entries = items.toImmutableList(),
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error ->
                codeBrowserState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to load directory",
                    )
                }
            }
        }
    }

    fun openContentItem(item: RepoContentItem) {
        if (item.isDirectory) {
            loadDirectory(item.path)
            return
        }
        val key = repoKey.value ?: return
        val branch = uiState.value.selectedBranch.ifBlank { null }
        viewModelScope.launch {
            codeBrowserState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            }
            repository.getRepoFileContent(
                owner = key.owner,
                repo = key.name,
                path = item.path,
                ref = branch,
            ).onSuccess { codeFile ->
                codeBrowserState.update {
                    it.copy(
                        selectedFile = codeFile,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error ->
                codeBrowserState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to load file",
                    )
                }
            }
        }
    }

    fun navigateUpInCodeBrowser() {
        val browser = codeBrowserState.value
        if (browser.selectedFile != null) {
            codeBrowserState.update { it.copy(selectedFile = null, errorMessage = null) }
            return
        }
        if (browser.currentPath.isNotEmpty()) {
            val parent = browser.currentPath.substringBeforeLast('/', missingDelimiterValue = "")
            loadDirectory(parent)
        }
    }

    fun retryCodeBrowser() {
        val browser = codeBrowserState.value
        val selectedFile = browser.selectedFile
        if (selectedFile != null) {
            openContentItem(
                RepoContentItem(
                    name = selectedFile.path.substringAfterLast('/'),
                    path = selectedFile.path,
                    type = "file",
                ),
            )
        } else {
            loadDirectory(browser.currentPath)
        }
    }

    fun toggleStar() {
        val repo = uiState.value.repo ?: return
        viewModelScope.launch {
            repository.toggleStar(repo.owner, repo.name)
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
