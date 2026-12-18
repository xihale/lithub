package com.lithub.android.feature.repo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

data class RepoActionsSheetState(
    val isOpen: Boolean = false,
    val runs: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val selectedRun: WorkflowRunItem? = null,
    val jobs: ImmutableList<WorkflowJobItem> = persistentListOf(),
    val isLoadingJobs: Boolean = false,
    val jobsError: String? = null,
    val selectedJob: WorkflowJobItem? = null,
    val jobLogs: String? = null,
    val isLoadingLogs: Boolean = false,
    val logsError: String? = null,
)

data class RepoCodeBrowserState(
    val isOpen: Boolean = false,
    val currentPath: String = "",
    val entries: ImmutableList<RepoContentItem> = persistentListOf(),
    val selectedFile: CodeFile? = null,
    val selectedFileSize: Long = 0L,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoBranchSheetState(
    val isOpen: Boolean = false,
    val selectedTab: Int = 0, // 0 = Branches, 1 = Tags
    val branches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val tags: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoadingBranches: Boolean = false,
    val isLoadingTags: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoIssuesSheetState(
    val isOpen: Boolean = false,
    val filterState: String = "open", // "open" | "closed"
    val issues: ImmutableList<IssueSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isComposerOpen: Boolean = false,
    val isCreatingIssue: Boolean = false,
)

data class RepoPullRequestsSheetState(
    val isOpen: Boolean = false,
    val filterState: String = "open", // "open" | "closed"
    val pullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoCommitsSheetState(
    val isOpen: Boolean = false,
    val loadedBranch: String? = null,
    val commits: ImmutableList<CommitSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedCommitSha: String? = null,
    val commitDetail: CommitDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: String? = null,
)

data class RepoReleasesSheetState(
    val isOpen: Boolean = false,
    val releases: ImmutableList<ReleaseItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoPeopleSheetState(
    val isOpen: Boolean = false,
    val selectedTab: Int = 0, // 0 = Contributors, 1 = Stargazers
    val contributors: ImmutableList<UserSummary> = persistentListOf(),
    val stargazers: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingContributors: Boolean = false,
    val isLoadingStargazers: Boolean = false,
    val errorMessage: String? = null,
)

data class RepoUiState(
    val repo: RepoSummary? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val activeBranch: String = "main",
    val readmeOverride: String? = null,
    val isLoadingReadme: Boolean = false,
    val isWatching: Boolean = false,
    val isTogglingWatch: Boolean = false,
    val isForking: Boolean = false,
    val extraForks: Int = 0,
    val hasForked: Boolean = false,
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val workflowRuns: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val codeBrowser: RepoCodeBrowserState = RepoCodeBrowserState(),
    val branchSheet: RepoBranchSheetState = RepoBranchSheetState(),
    val issuesSheet: RepoIssuesSheetState = RepoIssuesSheetState(),
    val pullRequestsSheet: RepoPullRequestsSheetState = RepoPullRequestsSheetState(),
    val commitsSheet: RepoCommitsSheetState = RepoCommitsSheetState(),
    val actionsSheet: RepoActionsSheetState = RepoActionsSheetState(),
    val releasesSheet: RepoReleasesSheetState = RepoReleasesSheetState(),
    val peopleSheet: RepoPeopleSheetState = RepoPeopleSheetState(),
) {
    val effectiveForksCount: Int
        get() = (repo?.forksCount ?: 0) + extraForks

    val effectiveReadme: String
        get() = readmeOverride ?: repo?.readmePreview.orEmpty()

    val effectiveLicenseName: String?
        get() = repo?.licenseName?.takeIf { it.isNotBlank() && !it.equals("NOASSERTION", ignoreCase = true) }

    val effectiveOpenPrsCount: Int
        get() = maxOf(repo?.openPrsCount ?: 0, activePullRequests.size)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RepoViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private data class RepoKey(val owner: String, val name: String)

    private data class LocalOverrides(
        val activeBranch: String? = null,
        val readmeOverride: String? = null,
        val isLoadingReadme: Boolean = false,
        val isWatchingOverride: Boolean? = null,
        val isTogglingWatch: Boolean = false,
        val isForking: Boolean = false,
        val extraForks: Int = 0,
        val hasForked: Boolean = false,
        val isRefreshing: Boolean = false,
        val errorMessage: String? = null,
    )

    private data class SheetStates(
        val codeBrowser: RepoCodeBrowserState = RepoCodeBrowserState(),
        val branchSheet: RepoBranchSheetState = RepoBranchSheetState(),
        val issuesSheet: RepoIssuesSheetState = RepoIssuesSheetState(),
        val pullRequestsSheet: RepoPullRequestsSheetState = RepoPullRequestsSheetState(),
        val commitsSheet: RepoCommitsSheetState = RepoCommitsSheetState(),
        val actionsSheet: RepoActionsSheetState = RepoActionsSheetState(),
        val releasesSheet: RepoReleasesSheetState = RepoReleasesSheetState(),
        val peopleSheet: RepoPeopleSheetState = RepoPeopleSheetState(),
    )

    private val repoKey = MutableStateFlow<RepoKey?>(null)
    private val isFetching = MutableStateFlow(true)
    private val localOverrides = MutableStateFlow(LocalOverrides())
    private val sheetStates = MutableStateFlow(SheetStates())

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
        sheetStates,
    ) { repo, pullRequests, overrides, fetching, sheets ->
        val repoPrs = if (repo != null) {
            pullRequests
                .filter { it.repoFullName.equals(repo.fullName, ignoreCase = true) }
                .toImmutableList()
        } else {
            persistentListOf()
        }

        val defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main"
        val resolvedBranch = overrides.activeBranch ?: defaultBranch
        val resolvedWatching = overrides.isWatchingOverride ?: repo?.isWatching ?: false

        RepoUiState(
            repo = repo,
            isLoading = fetching && repo == null,
            isRefreshing = overrides.isRefreshing,
            errorMessage = overrides.errorMessage,
            activeBranch = resolvedBranch,
            readmeOverride = overrides.readmeOverride,
            isLoadingReadme = overrides.isLoadingReadme,
            isWatching = resolvedWatching,
            isTogglingWatch = overrides.isTogglingWatch,
            isForking = overrides.isForking,
            extraForks = overrides.extraForks,
            hasForked = overrides.hasForked,
            activePullRequests = repoPrs,
            workflowRuns = sheets.actionsSheet.runs,
            codeBrowser = sheets.codeBrowser,
            branchSheet = sheets.branchSheet,
            issuesSheet = sheets.issuesSheet,
            pullRequestsSheet = sheets.pullRequestsSheet,
            commitsSheet = sheets.commitsSheet,
            actionsSheet = sheets.actionsSheet,
            releasesSheet = sheets.releasesSheet,
            peopleSheet = sheets.peopleSheet,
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
            sheetStates.value = SheetStates()
            viewModelScope.launch {
                isFetching.value = true
                val loaded = repository.getRepoOverview(next.owner, next.name)
                if (loaded == null) {
                    localOverrides.update { it.copy(errorMessage = "Could not load ${next.owner}/${next.name}") }
                }
                isFetching.value = false
            }
            loadWorkflowRuns()
        }
    }

    fun refresh() {
        val key = repoKey.value ?: return
        if (localOverrides.value.isRefreshing) return
        viewModelScope.launch {
            localOverrides.update { it.copy(isRefreshing = true, errorMessage = null) }
            val loaded = repository.getRepoOverview(key.owner, key.name)
            val activeBranch = localOverrides.value.activeBranch
            if (loaded != null && activeBranch != null && activeBranch != loaded.defaultBranch) {
                refreshReadmeForBranch(key.owner, key.name, activeBranch)
            }
            localOverrides.update {
                it.copy(
                    isRefreshing = false,
                    isWatchingOverride = null,
                    errorMessage = if (loaded == null) "Unable to refresh repository" else null,
                )
            }
        }
    }

    // --- Hero Actions ---

    fun toggleStar() {
        val repo = uiState.value.repo ?: return
        viewModelScope.launch {
            repository.toggleStar(repo.owner, repo.name)
        }
    }

    fun toggleWatch(onResult: (Result<Boolean>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isTogglingWatch) return
        val targetWatch = !uiState.value.isWatching
        localOverrides.update { it.copy(isWatchingOverride = targetWatch, isTogglingWatch = true) }
        viewModelScope.launch {
            val result = repository.setRepoWatching(key.owner, key.name, targetWatch)
            result.onSuccess { watching ->
                localOverrides.update {
                    it.copy(isWatchingOverride = watching, isTogglingWatch = false)
                }
            }.onFailure {
                localOverrides.update {
                    it.copy(isWatchingOverride = !targetWatch, isTogglingWatch = false)
                }
            }
            onResult(result)
        }
    }

    fun forkRepo(onResult: (Result<RepoSummary>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isForking) return
        localOverrides.update { it.copy(isForking = true) }
        viewModelScope.launch {
            val result = repository.forkRepository(key.owner, key.name)
            result.onSuccess {
                localOverrides.update { current ->
                    current.copy(
                        isForking = false,
                        hasForked = true,
                        extraForks = if (current.hasForked) current.extraForks else current.extraForks + 1,
                    )
                }
            }.onFailure {
                localOverrides.update { it.copy(isForking = false) }
            }
            onResult(result)
        }
    }

    // --- Branch & Tag Switcher ---

    fun openBranchSheet() {
        val current = sheetStates.value.branchSheet
        sheetStates.update { it.copy(branchSheet = current.copy(isOpen = true, errorMessage = null)) }
        if (current.branches.isEmpty() && !current.isLoadingBranches) {
            loadBranchesAndTags()
        }
    }

    fun dismissBranchSheet() {
        sheetStates.update { it.copy(branchSheet = it.branchSheet.copy(isOpen = false)) }
    }

    fun selectBranchSheetTab(tabIndex: Int) {
        sheetStates.update { it.copy(branchSheet = it.branchSheet.copy(selectedTab = tabIndex)) }
        val current = sheetStates.value.branchSheet
        if (tabIndex == 0 && current.branches.isEmpty() && !current.isLoadingBranches) {
            loadBranchesAndTags()
        } else if (tabIndex == 1 && current.tags.isEmpty() && !current.isLoadingTags) {
            loadBranchesAndTags()
        }
    }

    fun loadBranchesAndTags() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    branchSheet = it.branchSheet.copy(
                        isLoadingBranches = true,
                        isLoadingTags = true,
                        errorMessage = null,
                    ),
                )
            }
            coroutineScope {
                val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
                val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
                val branchesResult = branchesDeferred.await()
                val tagsResult = tagsDeferred.await()

                val error = (branchesResult.exceptionOrNull() ?: tagsResult.exceptionOrNull())?.let {
                    GitHubErrorFormatter.format(it)
                }

                sheetStates.update {
                    it.copy(
                        branchSheet = it.branchSheet.copy(
                            branches = branchesResult.getOrNull()?.toImmutableList() ?: it.branchSheet.branches,
                            tags = tagsResult.getOrNull()?.toImmutableList() ?: it.branchSheet.tags,
                            isLoadingBranches = false,
                            isLoadingTags = false,
                            errorMessage = if (branchesResult.isFailure && tagsResult.isFailure) error else null,
                        ),
                    )
                }
            }
        }
    }

    fun selectBranch(branchName: String) {
        val key = repoKey.value ?: return
        val trimmed = branchName.trim()
        if (trimmed.isBlank()) return
        val defaultBranch = uiState.value.repo?.defaultBranch?.ifBlank { "main" } ?: "main"
        localOverrides.update {
            it.copy(
                activeBranch = trimmed,
                readmeOverride = if (trimmed == defaultBranch) null else it.readmeOverride,
            )
        }
        sheetStates.update {
            it.copy(
                branchSheet = it.branchSheet.copy(isOpen = false),
                commitsSheet = it.commitsSheet.copy(loadedBranch = null, commits = persistentListOf()),
            )
        }
        if (trimmed != defaultBranch || uiState.value.repo?.readmePreview.isNullOrBlank()) {
            viewModelScope.launch {
                refreshReadmeForBranch(key.owner, key.name, trimmed)
            }
        }
    }

    private suspend fun refreshReadmeForBranch(owner: String, repo: String, branch: String) {
        localOverrides.update { it.copy(isLoadingReadme = true) }
        val result = repository.getRepoFileContent(owner, repo, "README.md", ref = branch)
            .recoverCatching {
                repository.getRepoFileContent(owner, repo, "readme.md", ref = branch).getOrThrow()
            }
        result.onSuccess { codeFile ->
            localOverrides.update {
                it.copy(
                    readmeOverride = codeFile.lines.joinToString("\n"),
                    isLoadingReadme = false,
                )
            }
        }.onFailure {
            localOverrides.update { it.copy(isLoadingReadme = false) }
        }
    }

    // --- Code Browser ---

    fun openCodeBrowser(initialPath: String = "") {
        sheetStates.update {
            it.copy(
                codeBrowser = it.codeBrowser.copy(
                    isOpen = true,
                    selectedFile = null,
                    selectedFileSize = 0L,
                    errorMessage = null,
                ),
            )
        }
        loadDirectory(initialPath)
    }

    fun dismissCodeBrowser() {
        sheetStates.update { it.copy(codeBrowser = it.codeBrowser.copy(isOpen = false)) }
    }

    fun loadDirectory(path: String) {
        val key = repoKey.value ?: return
        val branch = uiState.value.activeBranch.ifBlank { null }
        val cleanPath = path.trim().trim('/')
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    codeBrowser = it.codeBrowser.copy(
                        currentPath = cleanPath,
                        selectedFile = null,
                        selectedFileSize = 0L,
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            repository.getRepoDirectoryContents(
                owner = key.owner,
                repo = key.name,
                path = cleanPath,
                ref = branch,
            ).onSuccess { items ->
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            entries = items.toImmutableList(),
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.format(error),
                        ),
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
        val branch = uiState.value.activeBranch.ifBlank { null }
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    codeBrowser = it.codeBrowser.copy(
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            repository.getRepoFileContent(
                owner = key.owner,
                repo = key.name,
                path = item.path,
                ref = branch,
            ).onSuccess { codeFile ->
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            selectedFile = codeFile,
                            selectedFileSize = item.size,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.format(error),
                        ),
                    )
                }
            }
        }
    }

    fun navigateUpInCodeBrowser() {
        val browser = sheetStates.value.codeBrowser
        if (browser.selectedFile != null) {
            sheetStates.update {
                it.copy(
                    codeBrowser = it.codeBrowser.copy(
                        selectedFile = null,
                        selectedFileSize = 0L,
                        errorMessage = null,
                    ),
                )
            }
            return
        }
        if (browser.currentPath.isNotEmpty()) {
            val parent = browser.currentPath.substringBeforeLast('/', missingDelimiterValue = "")
            loadDirectory(parent)
            return
        }
        dismissCodeBrowser()
    }

    fun retryCodeBrowser() {
        val browser = sheetStates.value.codeBrowser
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

    // --- Issues Sheet ---

    fun openIssuesSheet() {
        val current = sheetStates.value.issuesSheet
        sheetStates.update {
            it.copy(issuesSheet = current.copy(isOpen = true, isComposerOpen = false, errorMessage = null))
        }
        loadIssues(current.filterState)
    }

    fun dismissIssuesSheet() {
        sheetStates.update {
            it.copy(issuesSheet = it.issuesSheet.copy(isOpen = false, isComposerOpen = false))
        }
    }

    fun setIssuesFilter(state: String) {
        if (sheetStates.value.issuesSheet.filterState == state && sheetStates.value.issuesSheet.issues.isNotEmpty()) return
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(filterState = state)) }
        loadIssues(state)
    }

    fun loadIssues(state: String = sheetStates.value.issuesSheet.filterState) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    issuesSheet = it.issuesSheet.copy(
                        filterState = state,
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            repository.getRepoIssues(
                owner = key.owner,
                repo = key.name,
                state = state,
                includePullRequests = false,
            ).onSuccess { issues ->
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            issues = issues.toImmutableList(),
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.format(error),
                        ),
                    )
                }
            }
        }
    }

    fun openIssueComposer() {
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isComposerOpen = true)) }
    }

    fun dismissIssueComposer() {
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isComposerOpen = false)) }
    }

    fun createIssue(
        title: String,
        body: String,
        onResult: (Result<Int>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || sheetStates.value.issuesSheet.isCreatingIssue) return
        viewModelScope.launch {
            sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isCreatingIssue = true)) }
            val result = repository.createIssue(
                owner = key.owner,
                repo = key.name,
                title = cleanTitle,
                body = body.trim(),
            )
            result.onSuccess { created ->
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            isCreatingIssue = false,
                            isComposerOpen = false,
                            filterState = "open",
                        ),
                    )
                }
                loadIssues("open")
                onResult(Result.success(created.number))
            }.onFailure { error ->
                sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isCreatingIssue = false)) }
                onResult(Result.failure(error))
            }
        }
    }

    // --- Pull Requests Sheet ---

    fun openPullRequestsSheet() {
        val current = sheetStates.value.pullRequestsSheet
        sheetStates.update {
            it.copy(pullRequestsSheet = current.copy(isOpen = true, errorMessage = null))
        }
        loadPullRequests(current.filterState)
    }

    fun dismissPullRequestsSheet() {
        sheetStates.update { it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(isOpen = false)) }
    }

    fun setPullRequestsFilter(state: String) {
        if (sheetStates.value.pullRequestsSheet.filterState == state &&
            sheetStates.value.pullRequestsSheet.pullRequests.isNotEmpty()
        ) return
        sheetStates.update { it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(filterState = state)) }
        loadPullRequests(state)
    }

    fun loadPullRequests(state: String = sheetStates.value.pullRequestsSheet.filterState) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    pullRequestsSheet = it.pullRequestsSheet.copy(
                        filterState = state,
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            repository.getRepoPullRequests(
                owner = key.owner,
                repo = key.name,
                state = state,
            ).onSuccess { prs ->
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            pullRequests = prs.toImmutableList(),
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.format(error),
                        ),
                    )
                }
            }
        }
    }

    // --- Commits Sheet & Detail ---

    fun openCommitsSheet() {
        val branch = uiState.value.activeBranch
        val current = sheetStates.value.commitsSheet
        sheetStates.update {
            it.copy(
                commitsSheet = current.copy(
                    isOpen = true,
                    selectedCommitSha = null,
                    commitDetail = null,
                    detailErrorMessage = null,
                ),
            )
        }
        if (current.loadedBranch != branch || current.commits.isEmpty()) {
            loadCommits(branch)
        }
    }

    fun dismissCommitsSheet() {
        sheetStates.update {
            it.copy(
                commitsSheet = it.commitsSheet.copy(
                    isOpen = false,
                    selectedCommitSha = null,
                    commitDetail = null,
                    detailErrorMessage = null,
                ),
            )
        }
    }

    fun loadCommits(branch: String = uiState.value.activeBranch) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    commitsSheet = it.commitsSheet.copy(
                        isLoading = true,
                        errorMessage = null,
                    ),
                )
            }
            repository.getRepoCommits(
                owner = key.owner,
                repo = key.name,
                branch = branch.ifBlank { null },
            ).onSuccess { commits ->
                sheetStates.update {
                    it.copy(
                        commitsSheet = it.commitsSheet.copy(
                            loadedBranch = branch,
                            commits = commits.toImmutableList(),
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        commitsSheet = it.commitsSheet.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.format(error),
                        ),
                    )
                }
            }
        }
    }

    fun openCommitDetail(sha: String) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    commitsSheet = it.commitsSheet.copy(
                        selectedCommitSha = sha,
                        commitDetail = null,
                        isLoadingDetail = true,
                        detailErrorMessage = null,
                    ),
                )
            }
            repository.getCommitDetail(key.owner, key.name, sha)
                .onSuccess { detail ->
                    sheetStates.update {
                        it.copy(
                            commitsSheet = it.commitsSheet.copy(
                                commitDetail = detail,
                                isLoadingDetail = false,
                                detailErrorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    sheetStates.update {
                        it.copy(
                            commitsSheet = it.commitsSheet.copy(
                                isLoadingDetail = false,
                                detailErrorMessage = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    fun closeCommitDetail() {
        sheetStates.update {
            it.copy(
                commitsSheet = it.commitsSheet.copy(
                    selectedCommitSha = null,
                    commitDetail = null,
                    isLoadingDetail = false,
                    detailErrorMessage = null,
                ),
            )
        }
    }

    // --- Actions Sheet ---

    fun openActionsSheet() {
        val current = sheetStates.value.actionsSheet
        sheetStates.update { it.copy(actionsSheet = current.copy(isOpen = true, errorMessage = null)) }
        if ((!current.hasLoaded || current.runs.isEmpty()) && !current.isLoading) {
            loadWorkflowRuns()
        }
    }

    fun dismissActionsSheet() {
        sheetStates.update {
            it.copy(
                actionsSheet = it.actionsSheet.copy(
                    isOpen = false,
                    selectedRun = null,
                    jobs = persistentListOf(),
                    isLoadingJobs = false,
                    jobsError = null,
                    selectedJob = null,
                    jobLogs = null,
                    isLoadingLogs = false,
                    logsError = null,
                ),
            )
        }
    }

    fun navigateUpInActions() {
        val current = sheetStates.value.actionsSheet
        when {
            current.selectedJob != null -> {
                sheetStates.update {
                    it.copy(
                        actionsSheet = it.actionsSheet.copy(
                            selectedJob = null,
                            jobLogs = null,
                            isLoadingLogs = false,
                            logsError = null,
                        ),
                    )
                }
            }
            current.selectedRun != null -> {
                sheetStates.update {
                    it.copy(
                        actionsSheet = it.actionsSheet.copy(
                            selectedRun = null,
                            jobs = persistentListOf(),
                            isLoadingJobs = false,
                            jobsError = null,
                            selectedJob = null,
                            jobLogs = null,
                            isLoadingLogs = false,
                            logsError = null,
                        ),
                    )
                }
            }
            else -> dismissActionsSheet()
        }
    }

    fun openWorkflowRun(run: WorkflowRunItem) {
        val key = repoKey.value ?: return
        val runId = run.id.toLongOrNull()
        if (runId == null) {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        selectedRun = run,
                        jobs = persistentListOf(),
                        isLoadingJobs = false,
                        jobsError = "Unable to load jobs for this workflow run.",
                        selectedJob = null,
                        jobLogs = null,
                        isLoadingLogs = false,
                        logsError = null,
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        selectedRun = run,
                        jobs = persistentListOf(),
                        isLoadingJobs = true,
                        jobsError = null,
                        selectedJob = null,
                        jobLogs = null,
                        isLoadingLogs = false,
                        logsError = null,
                    ),
                )
            }
            repository.getWorkflowRunJobs(key.owner, key.name, runId)
                .onSuccess { jobs ->
                    if (repoKey.value != key || sheetStates.value.actionsSheet.selectedRun?.id != run.id) {
                        return@onSuccess
                    }
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                jobs = jobs.distinctBy { job -> job.id }.toImmutableList(),
                                isLoadingJobs = false,
                                jobsError = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || sheetStates.value.actionsSheet.selectedRun?.id != run.id) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                isLoadingJobs = false,
                                jobsError = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    fun retryJobs() {
        val run = sheetStates.value.actionsSheet.selectedRun ?: return
        openWorkflowRun(run)
    }

    fun openWorkflowJobLogs(job: WorkflowJobItem) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        selectedJob = job,
                        jobLogs = null,
                        isLoadingLogs = true,
                        logsError = null,
                    ),
                )
            }
            repository.getWorkflowJobLogs(key.owner, key.name, job.id)
                .onSuccess { logs ->
                    if (repoKey.value != key || sheetStates.value.actionsSheet.selectedJob?.id != job.id) {
                        return@onSuccess
                    }
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                jobLogs = logs,
                                isLoadingLogs = false,
                                logsError = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || sheetStates.value.actionsSheet.selectedJob?.id != job.id) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                isLoadingLogs = false,
                                logsError = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    fun retryJobLogs() {
        val job = sheetStates.value.actionsSheet.selectedJob ?: return
        openWorkflowJobLogs(job)
    }

    fun loadWorkflowRuns() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(isLoading = true, errorMessage = null))
            }
            repository.getRepoWorkflowRuns(key.owner, key.name)
                .onSuccess { runs ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                runs = runs.distinctBy { run -> run.id }.toImmutableList(),
                                isLoading = false,
                                hasLoaded = true,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                isLoading = false,
                                errorMessage = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    // --- Releases Sheet ---

    fun openReleasesSheet() {
        val current = sheetStates.value.releasesSheet
        sheetStates.update { it.copy(releasesSheet = current.copy(isOpen = true, errorMessage = null)) }
        if (current.releases.isEmpty() && !current.isLoading) {
            loadReleases()
        }
    }

    fun dismissReleasesSheet() {
        sheetStates.update { it.copy(releasesSheet = it.releasesSheet.copy(isOpen = false)) }
    }

    fun loadReleases() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isLoading = true, errorMessage = null))
            }
            repository.getRepoReleases(key.owner, key.name)
                .onSuccess { releases ->
                    sheetStates.update {
                        it.copy(
                            releasesSheet = it.releasesSheet.copy(
                                releases = releases.toImmutableList(),
                                isLoading = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    sheetStates.update {
                        it.copy(
                            releasesSheet = it.releasesSheet.copy(
                                isLoading = false,
                                errorMessage = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    // --- People Sheet (Contributors & Stargazers) ---

    fun openPeopleSheet(initialTab: Int = 0) {
        val current = sheetStates.value.peopleSheet
        sheetStates.update {
            it.copy(
                peopleSheet = current.copy(
                    isOpen = true,
                    selectedTab = initialTab,
                    errorMessage = null,
                ),
            )
        }
        if (initialTab == 0 && current.contributors.isEmpty() && !current.isLoadingContributors) {
            loadContributors()
        } else if (initialTab == 1 && current.stargazers.isEmpty() && !current.isLoadingStargazers) {
            loadStargazers()
        }
    }

    fun dismissPeopleSheet() {
        sheetStates.update { it.copy(peopleSheet = it.peopleSheet.copy(isOpen = false)) }
    }

    fun selectPeopleTab(tabIndex: Int) {
        sheetStates.update { it.copy(peopleSheet = it.peopleSheet.copy(selectedTab = tabIndex, errorMessage = null)) }
        val current = sheetStates.value.peopleSheet
        if (tabIndex == 0 && current.contributors.isEmpty() && !current.isLoadingContributors) {
            loadContributors()
        } else if (tabIndex == 1 && current.stargazers.isEmpty() && !current.isLoadingStargazers) {
            loadStargazers()
        }
    }

    fun loadContributors() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(peopleSheet = it.peopleSheet.copy(isLoadingContributors = true, errorMessage = null))
            }
            repository.getRepoContributors(key.owner, key.name)
                .onSuccess { users ->
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                contributors = users.toImmutableList(),
                                isLoadingContributors = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                isLoadingContributors = false,
                                errorMessage = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }

    fun loadStargazers() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(peopleSheet = it.peopleSheet.copy(isLoadingStargazers = true, errorMessage = null))
            }
            repository.getRepoStargazers(key.owner, key.name)
                .onSuccess { users ->
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                stargazers = users.toImmutableList(),
                                isLoadingStargazers = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                isLoadingStargazers = false,
                                errorMessage = GitHubErrorFormatter.format(error),
                            ),
                        )
                    }
                }
        }
    }
}
