package com.lithub.android.feature.repo

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoComparison
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.UserStarList
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import javax.inject.Inject

enum class RepoActiveSubpage {
    NONE,
    CODE,
    ISSUES,
    PULL_REQUESTS,
    COMMITS,
    COMPARE,
    ACTIONS,
    RELEASES,
    PEOPLE,
    FORKS,
    SETTINGS,
    DISCUSSIONS,
    SECURITY,
}

enum class RepoForksSort(val apiValue: String, val label: String) {
    NEWEST("newest", "Newest"),
    STARGAZERS("stargazers", "Stars"),
    OLDEST("oldest", "Oldest"),
}

@Immutable
data class RepoActionsSheetState(
    val runs: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: GitHubError? = null,
    val selectedRun: WorkflowRunItem? = null,
    val jobs: ImmutableList<WorkflowJobItem> = persistentListOf(),
    val isLoadingJobs: Boolean = false,
    val jobsError: GitHubError? = null,
    val selectedJob: WorkflowJobItem? = null,
    val jobLogs: String? = null,
    val isLoadingLogs: Boolean = false,
    val logsError: GitHubError? = null,
    val isPerformingRunAction: Boolean = false,
    val activeRunActionId: String? = null,
    val isDispatchSheetOpen: Boolean = false,
    val workflows: ImmutableList<WorkflowSummary> = persistentListOf(),
    val isLoadingWorkflows: Boolean = false,
    val workflowsError: GitHubError? = null,
    val dispatchBranches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoadingDispatchBranches: Boolean = false,
    val isDispatchingWorkflow: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val artifacts: ImmutableList<WorkflowArtifact> = persistentListOf(),
    val isLoadingArtifacts: Boolean = false,
    val artifactsError: GitHubError? = null,
    val downloadingArtifactId: Long? = null,
    val workflowIdFilter: Long? = null,
    val branchFilter: String? = null,
    val statusFilter: String? = null,
    val eventFilter: String? = null,
    val actorFilter: String? = null,
) {
    val hasActiveFilters: Boolean
        get() = workflowIdFilter != null ||
            !branchFilter.isNullOrBlank() ||
            !statusFilter.isNullOrBlank() ||
            !eventFilter.isNullOrBlank() ||
            !actorFilter.isNullOrBlank()

    internal fun matchesFilters(other: RepoActionsSheetState): Boolean = workflowIdFilter == other.workflowIdFilter &&
        branchFilter == other.branchFilter &&
        statusFilter == other.statusFilter &&
        eventFilter == other.eventFilter &&
        actorFilter == other.actorFilter
}

@Immutable
data class RepoCodeBrowserState(
    val currentPath: String = "",
    val entries: ImmutableList<RepoContentItem> = persistentListOf(),
    val selectedFile: CodeFile? = null,
    val selectedFileSize: Long = 0L,
    val targetStartLine: Int? = null,
    val targetEndLine: Int? = null,
    val targetLineRequestId: Int = 0,
    val resolvedInitialPath: String? = null,
    val fallbackExternalUrl: String? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
)

@Immutable
data class RepoBranchSheetState(
    val isOpen: Boolean = false,
    val selectedTab: Int = 0, // 0 = Branches, 1 = Tags
    val branches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val tags: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoadingBranches: Boolean = false,
    val isLoadingTags: Boolean = false,
    val isMutatingBranch: Boolean = false,
    val deletingBranchName: String? = null,
    val errorMessage: GitHubError? = null,
)

enum class RepoIssueSort(val label: String, val apiValue: String) {
    UPDATED(label = "Updated", apiValue = "updated"),
    CREATED(label = "Newest", apiValue = "created"),
    COMMENTS(label = "Comments", apiValue = "comments"),
}

enum class IssueComposerTriageKind(val title: String) {
    LABELS("Labels"),
    ASSIGNEES("Assignees"),
    MILESTONE("Milestone"),
}

@Immutable
data class RepoIssuesSheetState(
    val filterState: String = "open", // "open" | "closed"
    val searchQuery: String = "",
    val labelFilter: String? = null,
    val authorFilter: String? = null,
    val sortOption: RepoIssueSort = RepoIssueSort.UPDATED,
    val availableLabels: ImmutableList<RepoLabel> = persistentListOf(),
    val isLoadingLabels: Boolean = false,
    val labelsError: GitHubError? = null,
    val availableAssignees: ImmutableList<SimpleUser> = persistentListOf(),
    val isLoadingAssignees: Boolean = false,
    val assigneesError: GitHubError? = null,
    val availableMilestones: ImmutableList<RepoMilestone> = persistentListOf(),
    val isLoadingMilestones: Boolean = false,
    val milestonesError: GitHubError? = null,
    val issueTemplates: ImmutableList<IssueTemplate> = persistentListOf(),
    val issueTemplateConfig: IssueTemplateConfig = IssueTemplateConfig(),
    val isLoadingTemplates: Boolean = false,
    val hasLoadedTemplates: Boolean = false,
    val issues: ImmutableList<IssueSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val isComposerOpen: Boolean = false,
    val isCreatingIssue: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            !labelFilter.isNullOrBlank() ||
            !authorFilter.isNullOrBlank() ||
            sortOption != RepoIssueSort.UPDATED
}

@Immutable
data class RepoPullRequestsSheetState(
    val filterState: String = "open", // "open" | "closed"
    val searchQuery: String = "",
    val labelFilter: String? = null,
    val authorFilter: String? = null,
    val sortOption: RepoIssueSort = RepoIssueSort.UPDATED,
    val availableLabels: ImmutableList<RepoLabel> = persistentListOf(),
    val isLoadingLabels: Boolean = false,
    val pullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val commentCounts: ImmutableMap<Int, Int> = persistentMapOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val isComposerOpen: Boolean = false,
    val isCreatingPr: Boolean = false,
    val branches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoadingBranches: Boolean = false,
    val branchesError: GitHubError? = null,
    val initialBaseBranch: String? = null,
    val initialHeadBranch: String? = null,
    val composerReturnSubpage: RepoActiveSubpage? = null,
    val prTemplates: ImmutableList<PullRequestTemplate> = persistentListOf(),
    val prTemplatesBranch: String? = null,
    val isLoadingPrTemplates: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            !labelFilter.isNullOrBlank() ||
            !authorFilter.isNullOrBlank() ||
            sortOption != RepoIssueSort.UPDATED
}

@Immutable
data class RepoCommitsSheetState(
    val loadedBranch: String? = null,
    val commits: ImmutableList<CommitSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val selectedCommitSha: String? = null,
    val commitDetail: CommitDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: GitHubError? = null,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val returnSubpage: RepoActiveSubpage? = null,
)

@Immutable
data class RepoCompareSheetState(
    val baseRef: String = "",
    val headRef: String = "",
    val selectedTab: Int = 0, // 0 = Commits, 1 = Files Changed
    val comparison: RepoComparison? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val branches: ImmutableList<RepoBranchItem> = persistentListOf(),
    val tags: ImmutableList<RepoBranchItem> = persistentListOf(),
    val isLoadingRefs: Boolean = false,
    val returnSubpage: RepoActiveSubpage? = null,
)

@Immutable
data class RepoReleasesSheetState(
    val releases: ImmutableList<ReleaseItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val highlightedTag: String? = null,
    val pendingReleaseId: Long? = null,
    val selectLatestPending: Boolean = false,
    val autoSelectedLatestReleaseId: String? = null,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val selectedRelease: ReleaseItem? = null,
    val isComposerOpen: Boolean = false,
    val editingRelease: ReleaseItem? = null,
    val isSavingRelease: Boolean = false,
    val isDeletingRelease: Boolean = false,
    val isGeneratingNotes: Boolean = false,
)

@Immutable
data class RepoPeopleSheetState(
    val selectedTab: Int = 0, // 0 = Contributors, 1 = Stargazers
    val contributors: ImmutableList<UserSummary> = persistentListOf(),
    val contributorStats: ImmutableList<RepoContributor> = persistentListOf(),
    val stargazers: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingContributors: Boolean = false,
    val isLoadingStargazers: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
)

@Immutable
data class RepoForksSheetState(
    val selectedSort: RepoForksSort = RepoForksSort.NEWEST,
    val forks: ImmutableList<RepoSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val hasLoaded: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val errorMessage: GitHubError? = null,
)

@Immutable
data class RepoStarListsSheetState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isCreatingList: Boolean = false,
    val deletingListId: String? = null,
    val repoNodeId: String = "",
    val lists: ImmutableList<UserStarList> = persistentListOf(),
    val selectedListIds: ImmutableSet<String> = persistentSetOf(),
    val initialListIds: ImmutableSet<String> = persistentSetOf(),
    val errorMessage: GitHubError? = null,
    val errorCanRetry: Boolean = true,
    val errorFromSave: Boolean = false,
) {
    val hasListChanges: Boolean get() = selectedListIds != initialListIds
    val requiresUnstarConfirmation: Boolean get() = isLoading || initialListIds.isNotEmpty()
}

@Immutable
data class RepoUiState(
    val repo: RepoSummary? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val activeBranch: String = "main",
    val readmeOverride: String? = null,
    val isLoadingReadme: Boolean = false,
    val watchState: RepoWatchState = RepoWatchState.NOT_WATCHING,
    val watchersCount: Int = 0,
    val isTogglingWatch: Boolean = false,
    val isWatchSheetOpen: Boolean = false,
    val starSheet: RepoStarListsSheetState = RepoStarListsSheetState(),
    val isForking: Boolean = false,
    val extraForks: Int = 0,
    val hasForked: Boolean = false,
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val workflowRuns: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val canManageActions: Boolean = false,
    val canManageSettings: Boolean = false,
    val canTriageIssues: Boolean = false,
    val activeSubpage: RepoActiveSubpage = RepoActiveSubpage.NONE,
    val codeBrowser: RepoCodeBrowserState = RepoCodeBrowserState(),
    val branchSheet: RepoBranchSheetState = RepoBranchSheetState(),
    val issuesSheet: RepoIssuesSheetState = RepoIssuesSheetState(),
    val pullRequestsSheet: RepoPullRequestsSheetState = RepoPullRequestsSheetState(),
    val commitsSheet: RepoCommitsSheetState = RepoCommitsSheetState(),
    val compareSheet: RepoCompareSheetState = RepoCompareSheetState(),
    val actionsSheet: RepoActionsSheetState = RepoActionsSheetState(),
    val releasesSheet: RepoReleasesSheetState = RepoReleasesSheetState(),
    val peopleSheet: RepoPeopleSheetState = RepoPeopleSheetState(),
    val forksSheet: RepoForksSheetState = RepoForksSheetState(),
    val topics: ImmutableList<String> = persistentListOf(),
    val isUpdatingTopics: Boolean = false,
    val transientNotice: String? = null,
) {
    val effectiveForksCount: Int
        get() = (repo?.forksCount ?: 0) + extraForks

    val effectiveReadme: String
        get() = when {
            repo?.readmeError != null -> ""
            readmeOverride != null -> readmeOverride
            repo != null && activeBranch != repo.defaultBranch.ifBlank { "main" } -> ""
            else -> repo?.readmePreview.orEmpty()
        }

    val effectiveLicenseName: String?
        get() = repo?.licenseName?.takeIf { it.isNotBlank() && !it.equals("NOASSERTION", ignoreCase = true) }

    val effectiveOpenPrsCount: Int
        get() = maxOf(repo?.openPrsCount ?: 0, activePullRequests.size)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RepoViewModel internal constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val downloadController: FileDownloadController,
    viewModelScope: CoroutineScope,
) : ViewModel(viewModelScope) {

    @Inject
    constructor(
        repository: LitHubRepository,
        authRepository: AuthRepository,
        downloadController: FileDownloadController,
    ) : this(
        repository = repository,
        authRepository = authRepository,
        downloadController = downloadController,
        viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    val downloadsByUrl: StateFlow<ImmutableMap<String, DownloadTask>> = downloadController.observeDownloads()
        .map { tasks ->
            buildMap {
                tasks.forEach { task ->
                    if (!containsKey(task.url)) {
                        put(task.url, task)
                    }
                }
            }.toImmutableMap()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = persistentMapOf(),
        )

    private data class RepoKey(val owner: String, val name: String)

    private data class FetchedRepoMetadata(
        val ownerAvatarUrl: String = "",
        val licenseName: String? = null,
        val homepage: String? = null,
        val readmeError: GitHubError? = null,
        val viewerCanPush: Boolean? = null,
        val viewerIsAdmin: Boolean? = null,
        val viewerCanTriage: Boolean? = null,
        val isArchived: Boolean = false,
    )

    private data class LocalOverrides(
        val activeBranch: String? = null,
        val readmeOverride: String? = null,
        val branchReadmeError: GitHubError? = null,
        val isLoadingReadme: Boolean = false,
        val loadedRepo: RepoSummary? = null,
        val fetchedMetadata: FetchedRepoMetadata? = null,
        val watchStateOverride: RepoWatchState? = null,
        val watchersCountOverride: Int? = null,
        val isStarredOverride: Boolean? = null,
        val starsCountOverride: Int? = null,
        val isTogglingStar: Boolean = false,
        val isTogglingWatch: Boolean = false,
        val isWatchSheetOpen: Boolean = false,
        val isForking: Boolean = false,
        val extraForks: Int = 0,
        val hasForked: Boolean = false,
        val isRefreshing: Boolean = false,
        val errorMessage: GitHubError? = null,
        val topics: ImmutableList<String> = persistentListOf(),
        val isUpdatingTopics: Boolean = false,
        val transientNotice: String? = null,
    )

    private data class SheetStates(
        val activeSubpage: RepoActiveSubpage = RepoActiveSubpage.NONE,
        val starSheet: RepoStarListsSheetState = RepoStarListsSheetState(),
        val codeBrowser: RepoCodeBrowserState = RepoCodeBrowserState(),
        val branchSheet: RepoBranchSheetState = RepoBranchSheetState(),
        val issuesSheet: RepoIssuesSheetState = RepoIssuesSheetState(),
        val pullRequestsSheet: RepoPullRequestsSheetState = RepoPullRequestsSheetState(),
        val commitsSheet: RepoCommitsSheetState = RepoCommitsSheetState(),
        val compareSheet: RepoCompareSheetState = RepoCompareSheetState(),
        val actionsSheet: RepoActionsSheetState = RepoActionsSheetState(),
        val releasesSheet: RepoReleasesSheetState = RepoReleasesSheetState(),
        val peopleSheet: RepoPeopleSheetState = RepoPeopleSheetState(),
        val forksSheet: RepoForksSheetState = RepoForksSheetState(),
    )

    private data class ForksCacheKey(val owner: String, val repo: String, val sort: RepoForksSort)

    private data class ForksCacheEntry(
        val items: ImmutableList<RepoSummary>,
        val page: Int,
        val hasMore: Boolean,
        val timestampMs: Long,
    )

    private val repoKey = MutableStateFlow<RepoKey?>(null)
    private val isFetching = MutableStateFlow(true)
    private val localOverrides = MutableStateFlow(LocalOverrides())
    private val sheetStates = MutableStateFlow(SheetStates())
    private var loadRepoJob: Job? = null
    private var issuesLoadJob: Job? = null
    private var pullRequestsLoadJob: Job? = null
    private var repoLabelsLoadJob: Job? = null
    private var labelsLoadedForKey: RepoKey? = null
    private val slotJobs = mutableMapOf<String, Job>()
    private val codeFileCache = mutableMapOf<String, CodeFile>()
    private val directoryCache = mutableMapOf<String, ImmutableList<RepoContentItem>>()
    private val forksCache = mutableMapOf<ForksCacheKey, ForksCacheEntry>()
    private var codeBrowserRequestId = 0L
    private var compareBaseWasImplicit = false

    private val autocompleteController = ComposerAutocompleteController(
        repository = repository,
        scope = viewModelScope,
    )

    val savedReplies: StateFlow<List<SavedReply>> = repository.observeSavedReplies()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val composerAutocomplete: StateFlow<ComposerAutocompleteUiState> = autocompleteController.state

    init {
        viewModelScope.launch {
            sheetStates
                .map { it.issuesSheet.issues to it.pullRequestsSheet.pullRequests }
                .distinctUntilChanged()
                .collect { (issues, prs) ->
                    autocompleteController.seedReferences(issues = issues, pullRequests = prs)
                }
        }
    }

    fun onComposerTriggerChanged(kind: ComposerTriggerKind?, query: String) {
        autocompleteController.onTriggerChanged(kind, query)
    }

    private fun fileCacheKey(key: RepoKey, branch: String?, path: String): String =
        "${key.owner.lowercase()}/${key.name.lowercase()}:${branch.orEmpty()}:$path"

    private fun directoryCacheKey(key: RepoKey, branch: String?, path: String): String =
        "${key.owner.lowercase()}/${key.name.lowercase()}:${branch.orEmpty()}:dir:$path"

    private fun launchLatest(slot: String, block: suspend CoroutineScope.() -> Unit): Job {
        slotJobs.remove(slot)?.cancel()
        return viewModelScope.launch(block = block).also { job ->
            slotJobs[slot] = job
        }
    }

    private fun cancelAllSlotJobs() {
        slotJobs.values.forEach { it.cancel() }
        slotJobs.clear()
    }

    private val repoFlow = repoKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observeRepo(key.owner, key.name)
                .map { repo ->
                    key to repo?.takeIf {
                        it.owner.equals(key.owner, ignoreCase = true) &&
                            it.name.equals(key.name, ignoreCase = true)
                    }
                }
                .onStart { emit(key to null) }
        }

    val uiState: StateFlow<RepoUiState> = combine(
        repoFlow,
        repository.observeActivePullRequests(),
        localOverrides,
        isFetching,
        sheetStates,
    ) { repoEntry, pullRequests, overrides, fetching, sheets ->
        val (key, dbRepo) = repoEntry
        val repo = dbRepo ?: overrides.loadedRepo?.takeIf {
            it.owner.equals(key.owner, ignoreCase = true) &&
                it.name.equals(key.name, ignoreCase = true)
        }
        val repoPrs = if (repo != null) {
            pullRequests
                .filter { it.repoFullName.equals(repo.fullName, ignoreCase = true) }
                .toImmutableList()
        } else {
            persistentListOf()
        }

        val defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main"
        val resolvedBranch = overrides.activeBranch ?: defaultBranch
        val resolvedWatchState = overrides.watchStateOverride ?: repo?.watchState ?: RepoWatchState.NOT_WATCHING
        val resolvedWatchersCount = overrides.watchersCountOverride ?: repo?.watchersCount ?: 0
        val resolvedIsStarred = overrides.isStarredOverride ?: repo?.isStarred ?: false
        val resolvedStarsCount = overrides.starsCountOverride ?: repo?.starsCount ?: 0
        val enrichedRepo = repo?.let { r ->
            val meta = overrides.fetchedMetadata
            val isDefaultBranch = resolvedBranch == defaultBranch
            val resolvedReadmeError = when {
                overrides.branchReadmeError != null -> overrides.branchReadmeError
                overrides.readmeOverride != null -> null
                !isDefaultBranch -> null
                meta != null -> meta.readmeError
                else -> r.readmeError
            }
            if (meta != null) {
                r.copy(
                    ownerAvatarUrl = meta.ownerAvatarUrl.ifBlank { r.ownerAvatarUrl },
                    licenseName = meta.licenseName ?: r.licenseName,
                    homepage = meta.homepage ?: r.homepage,
                    readmeError = resolvedReadmeError,
                    viewerCanPush = meta.viewerCanPush ?: r.viewerCanPush,
                    viewerIsAdmin = meta.viewerIsAdmin ?: r.viewerIsAdmin,
                    viewerCanTriage = meta.viewerCanTriage ?: r.viewerCanTriage,
                    isArchived = meta.isArchived,
                    isStarred = resolvedIsStarred,
                    starsCount = resolvedStarsCount,
                    watchState = resolvedWatchState,
                    watchersCount = resolvedWatchersCount,
                )
            } else {
                r.copy(
                    readmeError = resolvedReadmeError,
                    isStarred = resolvedIsStarred,
                    starsCount = resolvedStarsCount,
                    watchState = resolvedWatchState,
                    watchersCount = resolvedWatchersCount,
                )
            }
        }

        RepoUiState(
            repo = enrichedRepo,
            isLoading = fetching && repo == null,
            isRefreshing = overrides.isRefreshing,
            errorMessage = overrides.errorMessage,
            activeBranch = resolvedBranch,
            readmeOverride = overrides.readmeOverride,
            isLoadingReadme = overrides.isLoadingReadme,
            watchState = resolvedWatchState,
            watchersCount = resolvedWatchersCount,
            isTogglingWatch = overrides.isTogglingWatch,
            isWatchSheetOpen = overrides.isWatchSheetOpen,
            starSheet = sheets.starSheet,
            isForking = overrides.isForking,
            extraForks = overrides.extraForks,
            hasForked = overrides.hasForked,
            activePullRequests = repoPrs,
            workflowRuns = sheets.actionsSheet.runs,
            activeSubpage = sheets.activeSubpage,
            codeBrowser = sheets.codeBrowser,
            branchSheet = sheets.branchSheet,
            issuesSheet = sheets.issuesSheet,
            pullRequestsSheet = sheets.pullRequestsSheet,
            commitsSheet = sheets.commitsSheet,
            compareSheet = sheets.compareSheet,
            actionsSheet = sheets.actionsSheet,
            releasesSheet = sheets.releasesSheet,
            peopleSheet = sheets.peopleSheet,
            forksSheet = sheets.forksSheet,
            topics = overrides.topics,
            isUpdatingTopics = overrides.isUpdatingTopics,
            transientNotice = overrides.transientNotice,
        )
    }.combine(authRepository.authState) { state, authState ->
        val signedInLogin = (authState as? AuthState.SignedIn)?.user?.login
        val repo = state.repo
        val canManageActions = signedInLogin != null &&
            repo != null &&
            (
                repo.viewerCanPush ?: repo.owner.equals(signedInLogin, ignoreCase = true)
                )
        val canManageSettings = signedInLogin != null &&
            repo != null &&
            (
                repo.viewerIsAdmin ?: repo.owner.equals(signedInLogin, ignoreCase = true)
                )
        val canTriageIssues = signedInLogin != null &&
            repo != null &&
            (
                repo.viewerCanTriage
                    ?: repo.viewerCanPush
                    ?: repo.owner.equals(signedInLogin, ignoreCase = true)
                )
        state.copy(
            canManageActions = canManageActions,
            canManageSettings = canManageSettings,
            canTriageIssues = canTriageIssues,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RepoUiState(),
        )

    private data class PendingUnstarUndo(val key: RepoKey, val mutationVersion: Long)

    private var appliedInitialDestination: Pair<RepoKey, RepoInitialDestination>? = null
    private var starMutationVersion: Long = 0L
    private var pendingUnstarUndo: PendingUnstarUndo? = null

    fun loadRepo(
        owner: String,
        name: String,
        initialDestination: RepoInitialDestination = RepoInitialDestination.Overview,
    ) {
        if (owner.isBlank() || name.isBlank()) return
        val next = RepoKey(owner = owner.trim(), name = name.trim())
        autocompleteController.bindRepo(next.owner, next.name)
        if (repoKey.value != next) {
            loadRepoJob?.cancel()
            issuesLoadJob?.cancel()
            pullRequestsLoadJob?.cancel()
            repoLabelsLoadJob?.cancel()
            cancelAllSlotJobs()
            labelsLoadedForKey = null
            forksCache.clear()
            isFetching.value = true
            appliedInitialDestination = null
            compareBaseWasImplicit = false
            starMutationVersion++
            pendingUnstarUndo = null
            localOverrides.value = LocalOverrides()
            sheetStates.value = SheetStates()
            repoKey.value = next
            loadRepoJob = viewModelScope.launch {
                val loaded = repository.getRepoOverview(next.owner, next.name)
                if (repoKey.value != next) return@launch
                if (loaded == null) {
                    localOverrides.update { it.copy(errorMessage = GitHubError.Unknown) }
                } else {
                    val metadata = FetchedRepoMetadata(
                        ownerAvatarUrl = loaded.ownerAvatarUrl,
                        licenseName = loaded.licenseName,
                        homepage = loaded.homepage,
                        readmeError = loaded.readmeError,
                        viewerCanPush = loaded.viewerCanPush,
                        viewerIsAdmin = loaded.viewerIsAdmin,
                        viewerCanTriage = loaded.viewerCanTriage,
                        isArchived = loaded.isArchived,
                    )
                    localOverrides.update { current ->
                        val keepWatch = current.isTogglingWatch
                        val keepStar = current.isTogglingStar || current.isStarredOverride != null
                        current.copy(
                            loadedRepo = loaded,
                            fetchedMetadata = metadata,
                            watchStateOverride = if (keepWatch) current.watchStateOverride else loaded.watchState,
                            watchersCountOverride =
                            if (keepWatch) current.watchersCountOverride else loaded.watchersCount,
                            isStarredOverride = if (keepStar) current.isStarredOverride else loaded.isStarred,
                            starsCountOverride = if (keepStar) current.starsCountOverride else loaded.starsCount,
                        )
                    }
                    val resolvedDefaultBranch = loaded.defaultBranch.ifBlank { "main" }
                    val currentCompare = sheetStates.value.compareSheet
                    if (sheetStates.value.activeSubpage == RepoActiveSubpage.COMPARE &&
                        compareBaseWasImplicit &&
                        currentCompare.baseRef != resolvedDefaultBranch
                    ) {
                        val updatedHead = currentCompare.headRef.ifBlank { resolvedDefaultBranch }
                        sheetStates.update {
                            it.copy(
                                compareSheet = it.compareSheet.copy(
                                    baseRef = resolvedDefaultBranch,
                                    headRef = updatedHead,
                                ),
                            )
                        }
                        loadComparison(base = resolvedDefaultBranch, head = updatedHead)
                    }
                }
                isFetching.value = false
            }
        }

        if (initialDestination != RepoInitialDestination.Overview &&
            appliedInitialDestination != (next to initialDestination)
        ) {
            appliedInitialDestination = next to initialDestination
            applyInitialDestination(initialDestination)
        }
    }

    private fun applyInitialDestination(destination: RepoInitialDestination) {
        when (destination) {
            RepoInitialDestination.Overview -> Unit
            is RepoInitialDestination.CodeBrowser -> {
                val initialTail = destination.refAndPath?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
                val cachedMatch = initialTail?.let { tail ->
                    matchLongestRefPrefix(
                        refAndPath = tail,
                        candidates = cachedBranchesAndTags(),
                        requireNonEmptyPath = false,
                    )
                }
                val ref = cachedMatch?.first ?: destination.ref?.trim()?.ifBlank { null }
                val path = cachedMatch?.second ?: destination.path.orEmpty()
                if (ref != null) {
                    localOverrides.update { it.copy(activeBranch = ref) }
                }
                openCodeBrowser(
                    initialPath = path,
                    refOverride = ref,
                    rawRefAndPath = if (cachedMatch == null) initialTail else null,
                )
            }
            is RepoInitialDestination.CodeViewer -> {
                val initialTail = destination.refAndPath?.trim()?.trim('/')?.takeIf { it.isNotEmpty() }
                val cachedMatch = initialTail?.let { tail ->
                    matchLongestRefPrefix(
                        refAndPath = tail,
                        candidates = cachedBranchesAndTags(),
                        requireNonEmptyPath = true,
                    )
                }
                val ref = cachedMatch?.first ?: destination.ref.trim().ifBlank { null }
                val path = cachedMatch?.second ?: destination.path
                if (ref != null) {
                    localOverrides.update { it.copy(activeBranch = ref) }
                }
                openCodeFile(
                    path = path,
                    refOverride = ref,
                    startLine = destination.startLine,
                    endLine = destination.endLine,
                    rawRefAndPath = if (cachedMatch == null) initialTail else null,
                )
            }
            is RepoInitialDestination.CommitDetail -> {
                openCommitsSheet()
                if (destination.sha.isNotBlank()) {
                    openCommitDetail(destination.sha.trim())
                }
            }
            is RepoInitialDestination.Actions -> {
                openActionsSheet()
                val targetRunId = destination.runId
                if (targetRunId != null) {
                    val existing = sheetStates.value.actionsSheet.runs.firstOrNull {
                        it.id == targetRunId.toString()
                    }
                    val targetRun = existing ?: WorkflowRunItem(
                        id = targetRunId.toString(),
                        name = "Workflow Run #$targetRunId",
                    )
                    openWorkflowRun(targetRun)
                }
            }
            is RepoInitialDestination.Releases -> {
                openReleasesSheet(
                    highlightTag = destination.tag?.trim()?.ifBlank { null },
                    releaseId = destination.releaseId,
                    selectLatest = destination.selectLatest,
                )
            }
            RepoInitialDestination.Issues -> openIssuesSheet()
            RepoInitialDestination.PullRequests -> openPullRequestsSheet()
            is RepoInitialDestination.Commits -> {
                val branch = destination.branch?.trim()?.ifBlank { null }
                if (branch != null) {
                    localOverrides.update { it.copy(activeBranch = branch) }
                }
                openCommitsSheet(branchOverride = branch)
            }
            is RepoInitialDestination.Compare -> {
                openCompare(
                    baseRef = destination.base,
                    headRef = destination.head,
                )
            }
            is RepoInitialDestination.Discussions -> openDiscussionsPage()
            RepoInitialDestination.Security -> openSecurityPage()
            RepoInitialDestination.Settings -> openSettingsPage()
            RepoInitialDestination.Forks -> openForksSheet()
            is RepoInitialDestination.People -> openPeopleSheet(initialTab = destination.initialTab)
        }
    }

    fun refresh() {
        val key = repoKey.value ?: return
        if (localOverrides.value.isRefreshing) return
        forksCache.clear()
        viewModelScope.launch {
            localOverrides.update { it.copy(isRefreshing = true, errorMessage = null) }
            val knownDefaultBranch = (uiState.value.repo ?: localOverrides.value.loadedRepo)
                ?.defaultBranch
                ?.ifBlank { "main" }
            val activeBranchAtStart = localOverrides.value.activeBranch
            val isNonDefaultBranchAtStart =
                activeBranchAtStart != null &&
                    knownDefaultBranch != null &&
                    activeBranchAtStart != knownDefaultBranch
            var refreshedBranchReadme = false
            val loaded = repository.withForceRefresh {
                if (isNonDefaultBranchAtStart) {
                    slotJobs.remove("readme")?.cancel()
                    refreshedBranchReadme = true
                    coroutineScope {
                        val overviewDeferred = async {
                            repository.getRepoOverview(key.owner, key.name, includeReadme = false)
                        }
                        val readmeDeferred = async {
                            refreshReadmeForBranch(key.owner, key.name, activeBranchAtStart)
                        }
                        val overview = overviewDeferred.await()
                        readmeDeferred.await()
                        overview
                    }
                } else {
                    val overview = repository.getRepoOverview(key.owner, key.name)
                    if (repoKey.value == key && overview != null) {
                        val currentActiveBranch = localOverrides.value.activeBranch
                        val resolvedDefaultBranch = overview.defaultBranch.ifBlank { "main" }
                        if (currentActiveBranch != null && currentActiveBranch != resolvedDefaultBranch) {
                            slotJobs.remove("readme")?.cancel()
                            refreshedBranchReadme = true
                            refreshReadmeForBranch(key.owner, key.name, currentActiveBranch)
                        }
                    }
                    overview
                }
            }
            if (repoKey.value != key) return@launch
            val activeBranch = localOverrides.value.activeBranch
            val isOnDefaultBranch = loaded != null &&
                (activeBranch == null || activeBranch == loaded.defaultBranch.ifBlank { "main" })
            localOverrides.update { current ->
                current.copy(
                    isRefreshing = false,
                    loadedRepo = loaded ?: current.loadedRepo,
                    branchReadmeError = if (isOnDefaultBranch) {
                        null
                    } else {
                        current.branchReadmeError
                    },
                    fetchedMetadata = if (loaded != null) {
                        FetchedRepoMetadata(
                            ownerAvatarUrl = loaded.ownerAvatarUrl,
                            licenseName = loaded.licenseName,
                            homepage = loaded.homepage,
                            readmeError = if (refreshedBranchReadme) {
                                current.fetchedMetadata?.readmeError
                            } else {
                                loaded.readmeError
                            },
                            viewerCanPush = loaded.viewerCanPush,
                            viewerIsAdmin = loaded.viewerIsAdmin,
                            viewerCanTriage = loaded.viewerCanTriage,
                            isArchived = loaded.isArchived,
                        )
                    } else {
                        current.fetchedMetadata
                    },
                    watchStateOverride = if (current.isTogglingWatch) {
                        current.watchStateOverride
                    } else {
                        loaded?.watchState ?: current.watchStateOverride
                    },
                    watchersCountOverride = if (current.isTogglingWatch) {
                        current.watchersCountOverride
                    } else {
                        loaded?.watchersCount ?: current.watchersCountOverride
                    },
                    isStarredOverride = if (current.isTogglingStar) {
                        current.isStarredOverride
                    } else {
                        loaded?.isStarred ?: current.isStarredOverride
                    },
                    starsCountOverride = if (current.isTogglingStar) {
                        current.starsCountOverride
                    } else {
                        loaded?.starsCount ?: current.starsCountOverride
                    },
                    extraForks = if (loaded != null) 0 else current.extraForks,
                    errorMessage = if (loaded == null) GitHubError.Unknown else null,
                )
            }
        }
    }

    fun openSettingsPage() {
        sheetStates.update { it.copy(activeSubpage = RepoActiveSubpage.SETTINGS) }
    }

    fun dismissSettingsPage() {
        sheetStates.update { current ->
            if (current.activeSubpage == RepoActiveSubpage.SETTINGS) {
                current.copy(activeSubpage = RepoActiveSubpage.NONE)
            } else {
                current
            }
        }
    }

    fun openDiscussionsPage() {
        sheetStates.update { it.copy(activeSubpage = RepoActiveSubpage.DISCUSSIONS) }
    }

    fun dismissDiscussionsPage() {
        sheetStates.update { current ->
            if (current.activeSubpage == RepoActiveSubpage.DISCUSSIONS) {
                current.copy(activeSubpage = RepoActiveSubpage.NONE)
            } else {
                current
            }
        }
    }

    fun openSecurityPage() {
        sheetStates.update { it.copy(activeSubpage = RepoActiveSubpage.SECURITY) }
    }

    fun dismissSecurityPage() {
        sheetStates.update { current ->
            if (current.activeSubpage == RepoActiveSubpage.SECURITY) {
                current.copy(activeSubpage = RepoActiveSubpage.NONE)
            } else {
                current
            }
        }
    }

    fun onRepoSettingsUpdated(newDefaultBranch: String? = null, newTopics: List<String>? = null) {
        if (!newDefaultBranch.isNullOrBlank()) {
            localOverrides.update { it.copy(activeBranch = newDefaultBranch) }
        }
        if (newTopics != null) {
            localOverrides.update { it.copy(topics = newTopics.toImmutableList()) }
        }
        refresh()
    }

    // --- Hero Actions ---

    fun toggleStar() {
        val key = repoKey.value ?: return
        val repo = uiState.value.repo ?: return
        if (localOverrides.value.isTogglingStar) return
        starMutationVersion++
        pendingUnstarUndo = null
        localOverrides.update { it.copy(isTogglingStar = true) }
        viewModelScope.launch {
            try {
                repository.toggleStar(repo.owner, repo.name)
            } finally {
                if (repoKey.value == key) {
                    localOverrides.update { it.copy(isTogglingStar = false) }
                }
            }
        }
    }

    fun togglePinned(onResult: (Boolean) -> Unit = {}) {
        val repo = uiState.value.repo ?: return
        viewModelScope.launch {
            val isPinned = repository.toggleRepoPinned(repo.owner, repo.name)
            onResult(isPinned)
        }
    }

    fun onStarActionClick(onStarred: (Result<Boolean>) -> Unit = {}) {
        val repo = uiState.value.repo ?: return
        val key = repoKey.value ?: return
        val wasStarred = repo.isStarred

        sheetStates.update {
            it.copy(
                starSheet = it.starSheet.copy(
                    isOpen = true,
                    isLoading = true,
                    errorMessage = null,
                    errorCanRetry = true,
                    errorFromSave = false,
                ),
            )
        }

        viewModelScope.launch {
            if (!wasStarred) {
                val previousIsStarredOverride = localOverrides.value.isStarredOverride
                val previousStarsCountOverride = localOverrides.value.starsCountOverride
                val optimisticStarsCount = repo.starsCount + 1
                localOverrides.update {
                    it.copy(
                        isTogglingStar = true,
                        isStarredOverride = true,
                        starsCountOverride = optimisticStarsCount,
                    )
                }
                val starResult = coroutineScope {
                    val listsDeferred = async { fetchStarListsForCurrentRepo(key, forceRefresh = false) }
                    val starDeferred = async { repository.setRepoStarred(key.owner, key.name, starred = true) }
                    val result = try {
                        starDeferred.await()
                    } finally {
                        if (repoKey.value == key) {
                            localOverrides.update { it.copy(isTogglingStar = false) }
                        }
                    }
                    if (repoKey.value != key) {
                        listsDeferred.cancel()
                        return@coroutineScope null
                    }
                    onStarred(result)
                    if (result.isFailure) {
                        listsDeferred.cancel()
                        localOverrides.update {
                            it.copy(
                                isStarredOverride = previousIsStarredOverride,
                                starsCountOverride = previousStarsCountOverride,
                            )
                        }
                        sheetStates.update { it.copy(starSheet = it.starSheet.copy(isOpen = false, isLoading = false)) }
                        return@coroutineScope null
                    }
                    listsDeferred.await()
                    result
                }
                if (starResult == null) return@launch
            } else {
                fetchStarListsForCurrentRepo(key, forceRefresh = false)
            }
        }
    }

    fun dismissStarSheet() {
        sheetStates.update { it.copy(starSheet = it.starSheet.copy(isOpen = false)) }
    }

    fun loadStarLists() {
        val key = repoKey.value ?: return
        sheetStates.update {
            it.copy(
                starSheet = it.starSheet.copy(
                    isLoading = true,
                    errorMessage = null,
                    errorCanRetry = true,
                    errorFromSave = false,
                ),
            )
        }
        viewModelScope.launch {
            fetchStarListsForCurrentRepo(key, forceRefresh = true)
        }
    }

    private suspend fun fetchStarListsForCurrentRepo(key: RepoKey, forceRefresh: Boolean = false) {
        val result = repository.getRepoStarLists(key.owner, key.name, forceRefresh = forceRefresh)
        if (repoKey.value != key) return
        result.onSuccess { fetched ->
            val currentIds = fetched.lists.filter { it.containsRepo }.map { it.id }.toSet()
            sheetStates.update {
                it.copy(
                    starSheet = it.starSheet.copy(
                        isLoading = false,
                        repoNodeId = fetched.repoNodeId,
                        lists = fetched.lists.toImmutableList(),
                        selectedListIds = currentIds.toImmutableSet(),
                        initialListIds = currentIds.toImmutableSet(),
                        errorMessage = null,
                        errorCanRetry = true,
                        errorFromSave = false,
                    ),
                )
            }
        }.onFailure { error ->
            sheetStates.update {
                it.copy(
                    starSheet = it.starSheet.copy(
                        isLoading = false,
                        errorMessage = GitHubErrorFormatter.classify(error),
                        errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                        errorFromSave = false,
                    ),
                )
            }
        }
    }

    fun toggleStarListSelection(listId: String) {
        sheetStates.update { state ->
            val current = state.starSheet.selectedListIds
            val next = (if (listId in current) current - listId else current + listId).toImmutableSet()
            state.copy(starSheet = state.starSheet.copy(selectedListIds = next))
        }
    }

    fun saveStarLists(onResult: (Result<Int>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val currentSheet = sheetStates.value.starSheet
        if (currentSheet.isSaving) return
        if (!currentSheet.hasListChanges) {
            dismissStarSheet()
            return
        }
        starMutationVersion++
        pendingUnstarUndo = null
        sheetStates.update { it.copy(starSheet = it.starSheet.copy(isSaving = true, errorMessage = null)) }
        viewModelScope.launch {
            val selectedIds = currentSheet.selectedListIds.toList()
            val result = if (currentSheet.repoNodeId.isNotBlank()) {
                repository.updateRepoStarLists(
                    owner = key.owner,
                    name = key.name,
                    repoNodeId = currentSheet.repoNodeId,
                    listIds = selectedIds,
                )
            } else {
                repository.updateRepoStarLists(
                    owner = key.owner,
                    repo = key.name,
                    listIds = selectedIds,
                )
            }
            if (repoKey.value != key) return@launch
            result.onSuccess { confirmedIds ->
                val confirmedSet = confirmedIds.toImmutableSet()
                if (confirmedSet.isNotEmpty()) {
                    val currentRepo = uiState.value.repo
                    localOverrides.update { current ->
                        val alreadyStarred = current.isStarredOverride ?: currentRepo?.isStarred ?: false
                        if (alreadyStarred) {
                            current.copy(isStarredOverride = true)
                        } else {
                            current.copy(
                                isStarredOverride = true,
                                starsCountOverride = (current.starsCountOverride ?: currentRepo?.starsCount ?: 0) + 1,
                            )
                        }
                    }
                }
                sheetStates.update { state ->
                    val updatedLists = state.starSheet.lists.map { list ->
                        val wasIn = list.id in state.starSheet.initialListIds
                        val isIn = list.id in confirmedSet
                        val delta = when {
                            !wasIn && isIn -> 1
                            wasIn && !isIn -> -1
                            else -> 0
                        }
                        list.copy(
                            containsRepo = isIn,
                            itemsCount = (list.itemsCount + delta).coerceAtLeast(0),
                        )
                    }.toImmutableList()
                    state.copy(
                        starSheet = state.starSheet.copy(
                            isOpen = false,
                            isSaving = false,
                            lists = updatedLists,
                            selectedListIds = confirmedSet,
                            initialListIds = confirmedSet,
                        ),
                    )
                }
                onResult(Result.success(confirmedSet.size))
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        starSheet = it.starSheet.copy(
                            isSaving = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = true,
                        ),
                    )
                }
                onResult(Result.failure(error))
            }
        }
    }

    fun createStarList(
        name: String,
        description: String = "",
        isPrivate: Boolean = false,
        onResult: (Result<UserStarList>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        if (sheetStates.value.starSheet.isCreatingList) return
        sheetStates.update { it.copy(starSheet = it.starSheet.copy(isCreatingList = true, errorMessage = null)) }
        viewModelScope.launch {
            val result = if (!isPrivate) {
                repository.createStarList(
                    name = name,
                    description = description.ifBlank { null },
                )
            } else {
                repository.createUserStarList(
                    name = name,
                    description = description,
                    isPrivate = true,
                )
            }
            if (repoKey.value != key) return@launch
            result.onSuccess { created ->
                sheetStates.update { state ->
                    state.copy(
                        starSheet = state.starSheet.copy(
                            isCreatingList = false,
                            lists = (listOf(created) + state.starSheet.lists).toImmutableList(),
                            selectedListIds = (state.starSheet.selectedListIds + created.id).toImmutableSet(),
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        starSheet = it.starSheet.copy(
                            isCreatingList = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = false,
                        ),
                    )
                }
            }
            onResult(result)
        }
    }

    fun deleteStarList(listId: String, onResult: (Result<Unit>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (sheetStates.value.starSheet.deletingListId != null) return
        sheetStates.update {
            it.copy(starSheet = it.starSheet.copy(deletingListId = listId, errorMessage = null))
        }
        viewModelScope.launch {
            val result = repository.deleteStarList(listId)
            if (repoKey.value != key) return@launch
            result.onSuccess {
                sheetStates.update { state ->
                    state.copy(
                        starSheet = state.starSheet.copy(
                            deletingListId = null,
                            lists = state.starSheet.lists.filterNot { it.id == listId }.toImmutableList(),
                            selectedListIds = (state.starSheet.selectedListIds - listId).toImmutableSet(),
                            initialListIds = (state.starSheet.initialListIds - listId).toImmutableSet(),
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        starSheet = it.starSheet.copy(
                            deletingListId = null,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = false,
                        ),
                    )
                }
            }
            onResult(result)
        }
    }

    fun updateRepoTopics(topics: List<String>, onResult: (Result<List<String>>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isUpdatingTopics) return
        val normalized = topics
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
        localOverrides.update { it.copy(isUpdatingTopics = true) }
        viewModelScope.launch {
            val result = repository.updateRepoTopics(key.owner, key.name, normalized)
            if (repoKey.value != key) return@launch
            result.onSuccess { confirmed ->
                localOverrides.update {
                    it.copy(
                        topics = confirmed.toImmutableList(),
                        isUpdatingTopics = false,
                    )
                }
            }.onFailure {
                localOverrides.update { it.copy(isUpdatingTopics = false) }
            }
            onResult(result)
        }
    }

    fun unstarRepo(onResult: (Result<Boolean>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isTogglingStar) return
        val currentRepo = uiState.value.repo
        val previousIsStarredOverride = localOverrides.value.isStarredOverride
        val previousStarsCountOverride = localOverrides.value.starsCountOverride
        val wasStarred = currentRepo?.isStarred ?: false
        val optimisticStarsCount = if (wasStarred) {
            (currentRepo.starsCount - 1).coerceAtLeast(0)
        } else {
            currentRepo?.starsCount ?: 0
        }
        val mutationVersion = ++starMutationVersion
        pendingUnstarUndo = null
        sheetStates.update { it.copy(starSheet = it.starSheet.copy(isOpen = false)) }
        localOverrides.update {
            it.copy(
                isTogglingStar = true,
                isStarredOverride = false,
                starsCountOverride = optimisticStarsCount,
            )
        }
        viewModelScope.launch {
            val result = try {
                repository.setRepoStarred(key.owner, key.name, starred = false)
            } finally {
                if (repoKey.value == key) {
                    localOverrides.update { it.copy(isTogglingStar = false) }
                }
            }
            if (repoKey.value != key) return@launch
            if (result.isFailure) {
                localOverrides.update {
                    it.copy(
                        isStarredOverride = previousIsStarredOverride,
                        starsCountOverride = previousStarsCountOverride,
                    )
                }
            } else if (starMutationVersion == mutationVersion) {
                pendingUnstarUndo = PendingUnstarUndo(key = key, mutationVersion = mutationVersion)
            }
            onResult(result)
        }
    }

    fun undoUnstarRepo(onResult: (Result<Boolean>) -> Unit = {}) {
        val pending = pendingUnstarUndo ?: return
        val key = repoKey.value
        if (key == null || key != pending.key || starMutationVersion != pending.mutationVersion) {
            pendingUnstarUndo = null
            return
        }
        if (localOverrides.value.isTogglingStar) return
        val currentRepo = uiState.value.repo
        if (currentRepo?.isStarred == true) {
            pendingUnstarUndo = null
            return
        }
        pendingUnstarUndo = null
        starMutationVersion++
        val previousIsStarredOverride = localOverrides.value.isStarredOverride
        val previousStarsCountOverride = localOverrides.value.starsCountOverride
        val optimisticStarsCount = (currentRepo?.starsCount ?: 0) + 1
        localOverrides.update {
            it.copy(
                isTogglingStar = true,
                isStarredOverride = true,
                starsCountOverride = optimisticStarsCount,
            )
        }
        viewModelScope.launch {
            val result = try {
                repository.setRepoStarred(key.owner, key.name, starred = true)
            } finally {
                if (repoKey.value == key) {
                    localOverrides.update { it.copy(isTogglingStar = false) }
                }
            }
            if (repoKey.value != key) return@launch
            if (result.isFailure) {
                localOverrides.update {
                    it.copy(
                        isStarredOverride = previousIsStarredOverride,
                        starsCountOverride = previousStarsCountOverride,
                    )
                }
            }
            onResult(result)
        }
    }

    fun openWatchSheet() {
        localOverrides.update { it.copy(isWatchSheetOpen = true) }
    }

    fun dismissWatchSheet() {
        localOverrides.update { it.copy(isWatchSheetOpen = false) }
    }

    fun setWatchState(targetState: RepoWatchState, onResult: (Result<RepoWatchState>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isTogglingWatch) return
        val previousState = uiState.value.watchState
        val previousCount = uiState.value.watchersCount
        localOverrides.update { it.copy(isWatchSheetOpen = false) }
        if (targetState == previousState) return

        val optimisticCount = adjustedWatchersCount(previousCount, previousState, targetState)
        localOverrides.update {
            it.copy(
                watchStateOverride = targetState,
                watchersCountOverride = optimisticCount,
                isTogglingWatch = true,
            )
        }
        viewModelScope.launch {
            val result = repository.setRepoWatchState(key.owner, key.name, targetState)
            if (repoKey.value != key) return@launch
            result.onSuccess { confirmedState ->
                val confirmedCount = adjustedWatchersCount(previousCount, previousState, confirmedState)
                localOverrides.update {
                    it.copy(
                        watchStateOverride = confirmedState,
                        watchersCountOverride = confirmedCount,
                        isTogglingWatch = false,
                    )
                }
            }.onFailure {
                localOverrides.update {
                    it.copy(
                        watchStateOverride = previousState,
                        watchersCountOverride = previousCount,
                        isTogglingWatch = false,
                    )
                }
            }
            onResult(result)
        }
    }

    private fun adjustedWatchersCount(baseCount: Int, fromState: RepoWatchState, toState: RepoWatchState): Int {
        val delta = when {
            fromState != RepoWatchState.WATCHING && toState == RepoWatchState.WATCHING -> 1
            fromState == RepoWatchState.WATCHING && toState != RepoWatchState.WATCHING -> -1
            else -> 0
        }
        return (baseCount + delta).coerceAtLeast(0)
    }

    fun forkRepo(onResult: (Result<RepoSummary>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isForking) return
        localOverrides.update { it.copy(isForking = true) }
        viewModelScope.launch {
            val result = repository.forkRepository(key.owner, key.name)
            if (repoKey.value != key) return@launch
            result.onSuccess {
                localOverrides.update { current ->
                    current.copy(
                        isForking = false,
                        hasForked = true,
                        extraForks = if (current.hasForked) current.extraForks else current.extraForks + 1,
                    )
                }
                sheetStates.update { sheet ->
                    sheet.copy(
                        forksSheet = sheet.forksSheet.copy(hasLoaded = false),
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
        launchLatest("branches") {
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

                if (repoKey.value != key) return@coroutineScope
                val error = (branchesResult.exceptionOrNull() ?: tagsResult.exceptionOrNull())?.let {
                    GitHubErrorFormatter.classify(it)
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
                readmeOverride = null,
                branchReadmeError = null,
            )
        }
        slotJobs.remove("commits")?.cancel()
        sheetStates.update {
            it.copy(
                branchSheet = it.branchSheet.copy(isOpen = false),
                commitsSheet = it.commitsSheet.copy(
                    loadedBranch = null,
                    commits = persistentListOf(),
                    page = 1,
                    hasMore = false,
                    isLoadingMore = false,
                    loadMoreError = null,
                ),
            )
        }
        if (trimmed != defaultBranch || uiState.value.repo?.readmePreview.isNullOrBlank()) {
            launchLatest("readme") {
                refreshReadmeForBranch(key.owner, key.name, trimmed)
            }
        } else {
            slotJobs.remove("readme")?.cancel()
            localOverrides.update { it.copy(isLoadingReadme = false) }
        }
        val currentState = sheetStates.value
        when (currentState.activeSubpage) {
            RepoActiveSubpage.CODE -> {
                val activeFile = currentState.codeBrowser.selectedFile
                if (activeFile != null) {
                    openCodeFile(path = activeFile.path, refOverride = trimmed)
                } else {
                    val currentPath = currentState.codeBrowser.currentPath
                    loadDirectory(
                        path = currentPath,
                        refOverride = trimmed,
                        fallbackToRootOnNotFound = currentPath.isNotBlank(),
                    )
                }
            }
            RepoActiveSubpage.COMMITS -> {
                if (currentState.commitsSheet.selectedCommitSha == null) {
                    loadCommits(trimmed)
                }
            }
            else -> Unit
        }
    }

    fun consumeTransientNotice() {
        localOverrides.update { it.copy(transientNotice = null) }
    }

    fun createBranch(newBranchName: String, fromBranch: String, onResult: (Result<Unit>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val cleanName = newBranchName.trim()
        val cleanFrom = fromBranch.trim().ifBlank { uiState.value.activeBranch }
        if (cleanName.isBlank() || sheetStates.value.branchSheet.isMutatingBranch) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(branchSheet = it.branchSheet.copy(isMutatingBranch = true, errorMessage = null))
            }
            val result = repository.createBranch(
                owner = key.owner,
                repo = key.name,
                newBranchName = cleanName,
                fromBranch = cleanFrom,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess {
                sheetStates.update {
                    it.copy(branchSheet = it.branchSheet.copy(isMutatingBranch = false))
                }
                loadBranchesAndTags()
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        branchSheet = it.branchSheet.copy(
                            isMutatingBranch = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
            onResult(result)
        }
    }

    fun deleteBranch(branchName: String, onResult: (Result<Unit>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val cleanName = branchName.trim()
        val defaultBranch = uiState.value.repo?.defaultBranch?.ifBlank { "main" } ?: "main"
        if (cleanName.isBlank() ||
            cleanName == defaultBranch ||
            sheetStates.value.branchSheet.deletingBranchName != null
        ) {
            return
        }
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    branchSheet = it.branchSheet.copy(
                        deletingBranchName = cleanName,
                        errorMessage = null,
                    ),
                )
            }
            val result = repository.deleteBranch(
                owner = key.owner,
                repo = key.name,
                branchName = cleanName,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess {
                sheetStates.update { state ->
                    state.copy(
                        branchSheet = state.branchSheet.copy(
                            deletingBranchName = null,
                            branches = state.branchSheet.branches
                                .filterNot { it.name == cleanName }
                                .toImmutableList(),
                        ),
                    )
                }
                if (uiState.value.activeBranch == cleanName) {
                    selectBranch(defaultBranch)
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        branchSheet = it.branchSheet.copy(
                            deletingBranchName = null,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
            onResult(result)
        }
    }

    fun retryBranchReadme() {
        val key = repoKey.value ?: return
        val branch = localOverrides.value.activeBranch ?: uiState.value.activeBranch
        if (localOverrides.value.isLoadingReadme || branch.isBlank()) return
        launchLatest("readme") {
            refreshReadmeForBranch(key.owner, key.name, branch)
        }
    }

    private suspend fun refreshReadmeForBranch(owner: String, repo: String, branch: String) {
        val key = repoKey.value ?: return
        localOverrides.update {
            it.copy(
                isLoadingReadme = true,
                branchReadmeError = null,
                fetchedMetadata = it.fetchedMetadata?.copy(readmeError = null),
            )
        }
        val result = repository.getRepoReadme(owner, repo, ref = branch)
        val currentBranch = localOverrides.value.activeBranch ?: uiState.value.activeBranch
        if (repoKey.value != key || currentBranch != branch) return
        result.onSuccess { readmeContent ->
            localOverrides.update {
                it.copy(
                    readmeOverride = readmeContent,
                    branchReadmeError = null,
                    fetchedMetadata = it.fetchedMetadata?.copy(readmeError = null),
                    isLoadingReadme = false,
                )
            }
        }.onFailure { error ->
            val isNotFound = GitHubErrorFormatter.isNotFoundError(error)
            localOverrides.update {
                it.copy(
                    readmeOverride = null,
                    branchReadmeError = if (isNotFound) null else GitHubErrorFormatter.classify(error),
                    fetchedMetadata = it.fetchedMetadata?.copy(readmeError = null),
                    isLoadingReadme = false,
                )
            }
        }
    }

    // --- Code Browser ---

    fun consumeCodeBrowserFallbackUrl() {
        sheetStates.update {
            if (it.codeBrowser.fallbackExternalUrl == null) {
                it
            } else {
                it.copy(codeBrowser = it.codeBrowser.copy(fallbackExternalUrl = null))
            }
        }
    }

    private fun cachedBranchesAndTags(): List<RepoBranchItem> {
        val sheet = sheetStates.value.branchSheet
        return if (sheet.branches.isEmpty() && sheet.tags.isEmpty()) {
            emptyList()
        } else {
            sheet.branches + sheet.tags
        }
    }

    private suspend fun fetchBranchesAndTagsForRefResolution(key: RepoKey): List<RepoBranchItem>? = coroutineScope {
        val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
        val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
        val branchesResult = branchesDeferred.await()
        val tagsResult = tagsDeferred.await()
        if (repoKey.value != key) return@coroutineScope null

        val branches = branchesResult.getOrNull()
        val tags = tagsResult.getOrNull()
        if (branches != null || tags != null) {
            sheetStates.update {
                it.copy(
                    branchSheet = it.branchSheet.copy(
                        branches = branches?.toImmutableList() ?: it.branchSheet.branches,
                        tags = tags?.toImmutableList() ?: it.branchSheet.tags,
                    ),
                )
            }
        }
        if (branchesResult.isFailure && tagsResult.isFailure) {
            return@coroutineScope null
        }
        (branches ?: sheetStates.value.branchSheet.branches) + (tags ?: sheetStates.value.branchSheet.tags)
    }

    private fun matchLongestRefPrefix(
        refAndPath: String,
        candidates: List<RepoBranchItem>,
        requireNonEmptyPath: Boolean,
    ): Pair<String, String>? {
        val cleanTail = refAndPath.trim().trim('/')
        if (cleanTail.isEmpty() || candidates.isEmpty()) return null
        val bestMatch = candidates
            .asSequence()
            .map { it.name.trim().trim('/') }
            .filter { name ->
                if (name.isEmpty()) {
                    false
                } else if (requireNonEmptyPath) {
                    cleanTail.startsWith("$name/") && cleanTail.length > name.length + 1
                } else {
                    cleanTail == name || cleanTail.startsWith("$name/")
                }
            }
            .maxByOrNull { it.length }
            ?: return null
        val remainingPath = if (cleanTail == bestMatch) "" else cleanTail.removePrefix("$bestMatch/")
        return bestMatch to remainingPath
    }

    fun openCodeBrowser(initialPath: String = "", refOverride: String? = null, rawRefAndPath: String? = null) {
        val cleanInitial = initialPath.trim().trim('/')
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.CODE,
                codeBrowser = it.codeBrowser.copy(
                    selectedFile = null,
                    selectedFileSize = 0L,
                    targetStartLine = null,
                    targetEndLine = null,
                    resolvedInitialPath = if (rawRefAndPath ==
                        null
                    ) {
                        cleanInitial
                    } else {
                        it.codeBrowser.resolvedInitialPath
                    },
                    fallbackExternalUrl = null,
                    errorMessage = null,
                ),
            )
        }
        loadDirectory(initialPath, refOverride = refOverride, rawRefAndPath = rawRefAndPath)
    }

    fun openCodeFile(
        path: String,
        refOverride: String? = null,
        startLine: Int? = null,
        endLine: Int? = null,
        rawRefAndPath: String? = null,
    ) {
        val key = repoKey.value ?: return
        val cleanPath = path.trim().trim('/')
        if (cleanPath.isEmpty()) {
            openCodeBrowser(initialPath = "", refOverride = refOverride, rawRefAndPath = rawRefAndPath)
            return
        }
        val normalizedStart = startLine?.takeIf { it > 0 }
        val normalizedEnd = if (normalizedStart != null) {
            endLine?.takeIf { it > 0 }
        } else {
            null
        }
        val parentPath = cleanPath.substringBeforeLast('/', missingDelimiterValue = "")
        val branch = refOverride?.ifBlank { null }
            ?: localOverrides.value.activeBranch?.ifBlank { null }
            ?: uiState.value.activeBranch.ifBlank { null }
        val cacheKey = fileCacheKey(key, branch, cleanPath)
        val cachedFile = codeFileCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        val nextTargetRequestId = sheetStates.value.codeBrowser.targetLineRequestId + 1
        launchLatest("codeBrowser") {
            if (cachedFile != null) {
                sheetStates.update {
                    it.copy(
                        activeSubpage = RepoActiveSubpage.CODE,
                        codeBrowser = it.codeBrowser.copy(
                            currentPath = parentPath,
                            selectedFile = cachedFile,
                            selectedFileSize = 0L,
                            targetStartLine = normalizedStart,
                            targetEndLine = normalizedEnd,
                            targetLineRequestId = nextTargetRequestId,
                            fallbackExternalUrl = null,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }
            val deferred = async {
                repository.getRepoFileContent(
                    owner = key.owner,
                    repo = key.name,
                    path = cleanPath,
                    ref = branch,
                )
            }
            if (cachedFile == null) {
                yield()
                if (!deferred.isCompleted) {
                    if (repoKey.value != key || requestId != codeBrowserRequestId) {
                        deferred.cancel()
                        return@launchLatest
                    }
                    sheetStates.update {
                        it.copy(
                            activeSubpage = RepoActiveSubpage.CODE,
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = parentPath,
                                selectedFile = null,
                                selectedFileSize = 0L,
                                targetStartLine = normalizedStart,
                                targetEndLine = normalizedEnd,
                                targetLineRequestId = nextTargetRequestId,
                                fallbackExternalUrl = null,
                                isLoading = true,
                                errorMessage = null,
                            ),
                        )
                    }
                }
            }
            deferred.await()
                .onSuccess { codeFile ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    codeFileCache[cacheKey] = codeFile
                    sheetStates.update {
                        it.copy(
                            activeSubpage = RepoActiveSubpage.CODE,
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = parentPath,
                                selectedFile = codeFile,
                                selectedFileSize = 0L,
                                targetStartLine = normalizedStart,
                                targetEndLine = normalizedEnd,
                                targetLineRequestId = nextTargetRequestId,
                                fallbackExternalUrl = null,
                                isLoading = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val cleanTail = rawRefAndPath?.trim()?.trim('/')
                    var fallbackUrl: String? = null
                    if (cleanTail != null && '/' in cleanTail && GitHubErrorFormatter.isNotFoundError(error)) {
                        val candidates = fetchBranchesAndTagsForRefResolution(key)
                        if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                        if (candidates != null) {
                            val resolved = matchLongestRefPrefix(
                                refAndPath = cleanTail,
                                candidates = candidates,
                                requireNonEmptyPath = true,
                            )
                            if (resolved != null && resolved.first != branch) {
                                localOverrides.update { it.copy(activeBranch = resolved.first) }
                                openCodeFile(
                                    path = resolved.second,
                                    refOverride = resolved.first,
                                    startLine = normalizedStart,
                                    endLine = normalizedEnd,
                                    rawRefAndPath = null,
                                )
                                return@launchLatest
                            }
                            if (resolved == null) {
                                fallbackUrl = GitHubUrlBuilder.blobUrlFromTail(
                                    owner = key.owner,
                                    repo = key.name,
                                    refAndPath = cleanTail,
                                    startLine = normalizedStart,
                                    endLine = normalizedEnd,
                                )
                            }
                        }
                    }
                    sheetStates.update {
                        it.copy(
                            activeSubpage = RepoActiveSubpage.CODE,
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = parentPath,
                                selectedFile = cachedFile,
                                selectedFileSize = 0L,
                                fallbackExternalUrl = fallbackUrl,
                                isLoading = false,
                                errorMessage = GitHubErrorFormatter.classify(error),
                            ),
                        )
                    }
                }
        }
    }

    fun dismissCodeBrowser() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.CODE) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
            )
        }
    }

    fun loadDirectory(
        path: String,
        refOverride: String? = null,
        fallbackToRootOnNotFound: Boolean = false,
        rawRefAndPath: String? = null,
    ) {
        val key = repoKey.value ?: return
        val branch = refOverride?.ifBlank { null }
            ?: localOverrides.value.activeBranch?.ifBlank { null }
            ?: uiState.value.activeBranch.ifBlank { null }
        val cleanPath = path.trim().trim('/')
        val cacheKey = directoryCacheKey(key, branch, cleanPath)
        val cachedEntries = directoryCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        launchLatest("codeBrowser") {
            if (cachedEntries != null) {
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            currentPath = cleanPath,
                            entries = cachedEntries,
                            selectedFile = null,
                            selectedFileSize = 0L,
                            targetStartLine = null,
                            targetEndLine = null,
                            fallbackExternalUrl = null,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }
            val deferred = async {
                repository.getRepoDirectoryContents(
                    owner = key.owner,
                    repo = key.name,
                    path = cleanPath,
                    ref = branch,
                )
            }
            if (cachedEntries == null) {
                yield()
                if (!deferred.isCompleted) {
                    if (repoKey.value != key || requestId != codeBrowserRequestId) {
                        deferred.cancel()
                        return@launchLatest
                    }
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = cleanPath,
                                entries = persistentListOf(),
                                selectedFile = null,
                                selectedFileSize = 0L,
                                targetStartLine = null,
                                targetEndLine = null,
                                fallbackExternalUrl = null,
                                isLoading = true,
                                errorMessage = null,
                            ),
                        )
                    }
                }
            }
            deferred.await()
                .onSuccess { items ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val immutable = items.toImmutableList()
                    directoryCache[cacheKey] = immutable
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = cleanPath,
                                entries = immutable,
                                selectedFile = null,
                                selectedFileSize = 0L,
                                targetStartLine = null,
                                targetEndLine = null,
                                fallbackExternalUrl = null,
                                isLoading = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val cleanTail = rawRefAndPath?.trim()?.trim('/')
                    var fallbackUrl: String? = null
                    if (cleanTail != null && '/' in cleanTail && GitHubErrorFormatter.isNotFoundError(error)) {
                        val candidates = fetchBranchesAndTagsForRefResolution(key)
                        if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                        if (candidates != null) {
                            val resolved = matchLongestRefPrefix(
                                refAndPath = cleanTail,
                                candidates = candidates,
                                requireNonEmptyPath = false,
                            )
                            if (resolved != null && resolved.first != branch) {
                                localOverrides.update { it.copy(activeBranch = resolved.first) }
                                sheetStates.update {
                                    it.copy(
                                        codeBrowser = it.codeBrowser.copy(
                                            resolvedInitialPath = resolved.second,
                                        ),
                                    )
                                }
                                loadDirectory(
                                    path = resolved.second,
                                    refOverride = resolved.first,
                                    fallbackToRootOnNotFound = false,
                                    rawRefAndPath = null,
                                )
                                return@launchLatest
                            }
                            if (resolved == null) {
                                fallbackUrl = GitHubUrlBuilder.treeUrlFromTail(
                                    owner = key.owner,
                                    repo = key.name,
                                    refAndPath = cleanTail,
                                )
                            }
                        }
                    }
                    if (fallbackToRootOnNotFound &&
                        cleanPath.isNotEmpty() &&
                        GitHubErrorFormatter.isNotFoundError(error)
                    ) {
                        val refLabel =
                            branch?.ifBlank { null } ?: uiState.value.activeBranch.ifBlank { "selected branch" }
                        localOverrides.update {
                            it.copy(
                                transientNotice = "\"$cleanPath\" not found on $refLabel. Showing repository root.",
                            )
                        }
                        loadDirectory(path = "", refOverride = branch, fallbackToRootOnNotFound = false)
                        return@launchLatest
                    }
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                currentPath = cleanPath,
                                entries = cachedEntries ?: persistentListOf(),
                                selectedFile = null,
                                selectedFileSize = 0L,
                                fallbackExternalUrl = fallbackUrl,
                                isLoading = false,
                                errorMessage = GitHubErrorFormatter.classify(error),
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
        val expectedPath = sheetStates.value.codeBrowser.currentPath
        val cacheKey = fileCacheKey(key, branch, item.path)
        val cachedFile = codeFileCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        launchLatest("codeBrowser") {
            if (cachedFile != null) {
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            selectedFile = cachedFile,
                            selectedFileSize = item.size,
                            targetStartLine = null,
                            targetEndLine = null,
                            isLoading = false,
                            errorMessage = null,
                        ),
                    )
                }
            }
            val deferred = async {
                repository.getRepoFileContent(
                    owner = key.owner,
                    repo = key.name,
                    path = item.path,
                    ref = branch,
                )
            }
            if (cachedFile == null) {
                yield()
                if (!deferred.isCompleted) {
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        sheetStates.value.codeBrowser.currentPath != expectedPath
                    ) {
                        deferred.cancel()
                        return@launchLatest
                    }
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                isLoading = true,
                                errorMessage = null,
                            ),
                        )
                    }
                }
            }
            deferred.await()
                .onSuccess { codeFile ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        sheetStates.value.codeBrowser.currentPath != expectedPath
                    ) {
                        return@launchLatest
                    }
                    codeFileCache[cacheKey] = codeFile
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                selectedFile = codeFile,
                                selectedFileSize = item.size,
                                targetStartLine = null,
                                targetEndLine = null,
                                isLoading = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        sheetStates.value.codeBrowser.currentPath != expectedPath
                    ) {
                        return@launchLatest
                    }
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                selectedFile = cachedFile ?: it.codeBrowser.selectedFile,
                                selectedFileSize =
                                if (cachedFile != null) item.size else it.codeBrowser.selectedFileSize,
                                isLoading = false,
                                errorMessage = GitHubErrorFormatter.classify(error),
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
                        targetStartLine = null,
                        targetEndLine = null,
                        errorMessage = null,
                    ),
                )
            }
            if (browser.entries.isEmpty()) {
                loadDirectory(browser.currentPath)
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

    fun refreshCodeBrowser(directFilePath: String? = null, directRef: String? = null) {
        val key = repoKey.value ?: return
        val browser = sheetStates.value.codeBrowser
        val selectedFile = browser.selectedFile
        val branch = directRef?.ifBlank { null }
            ?: localOverrides.value.activeBranch?.ifBlank { null }
            ?: uiState.value.activeBranch.ifBlank { null }
        val requestId = ++codeBrowserRequestId

        if (selectedFile != null) {
            val expectedPath = browser.currentPath
            val filePath = selectedFile.path
            val cacheKey = fileCacheKey(key, branch, filePath)
            launchLatest("codeBrowser") {
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            isRefreshing = true,
                            errorMessage = null,
                        ),
                    )
                }
                repository.getRepoFileContent(
                    owner = key.owner,
                    repo = key.name,
                    path = filePath,
                    ref = branch,
                ).onSuccess { codeFile ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        sheetStates.value.codeBrowser.currentPath != expectedPath
                    ) {
                        return@onSuccess
                    }
                    codeFileCache[cacheKey] = codeFile
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                selectedFile = codeFile,
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        sheetStates.value.codeBrowser.currentPath != expectedPath
                    ) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            codeBrowser = it.codeBrowser.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = if (it.codeBrowser.selectedFile != null) {
                                    it.codeBrowser.errorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                            ),
                        )
                    }
                }
            }
            return
        }

        if (!directFilePath.isNullOrBlank()) {
            openCodeFile(path = directFilePath, refOverride = directRef)
            return
        }

        val cleanPath = browser.currentPath.trim().trim('/')
        val cacheKey = directoryCacheKey(key, branch, cleanPath)
        launchLatest("codeBrowser") {
            sheetStates.update {
                it.copy(
                    codeBrowser = it.codeBrowser.copy(
                        isRefreshing = true,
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
                if (repoKey.value != key || requestId != codeBrowserRequestId) return@onSuccess
                val immutable = items.toImmutableList()
                directoryCache[cacheKey] = immutable
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            currentPath = cleanPath,
                            entries = immutable,
                            selectedFile = null,
                            selectedFileSize = 0L,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key || requestId != codeBrowserRequestId) return@onFailure
                sheetStates.update {
                    it.copy(
                        codeBrowser = it.codeBrowser.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = if (it.codeBrowser.entries.isNotEmpty()) {
                                it.codeBrowser.errorMessage
                            } else {
                                GitHubErrorFormatter.classify(error)
                            },
                        ),
                    )
                }
            }
        }
    }

    // --- Repo Labels (shared by Issues & PRs filter bars) ---

    private fun ensureRepoLabelsLoaded() {
        val key = repoKey.value ?: return
        if (labelsLoadedForKey == key) return
        if (repoLabelsLoadJob?.isActive == true) return
        repoLabelsLoadJob = viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    issuesSheet = it.issuesSheet.copy(isLoadingLabels = true),
                    pullRequestsSheet = it.pullRequestsSheet.copy(isLoadingLabels = true),
                )
            }
            repository.getRepoLabels(key.owner, key.name)
                .onSuccess { labels ->
                    if (repoKey.value != key) return@onSuccess
                    labelsLoadedForKey = key
                    val immutableLabels = labels.toImmutableList()
                    sheetStates.update {
                        it.copy(
                            issuesSheet = it.issuesSheet.copy(
                                availableLabels = immutableLabels,
                                isLoadingLabels = false,
                            ),
                            pullRequestsSheet = it.pullRequestsSheet.copy(
                                availableLabels = immutableLabels,
                                isLoadingLabels = false,
                            ),
                        )
                    }
                }
                .onFailure {
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            issuesSheet = it.issuesSheet.copy(isLoadingLabels = false),
                            pullRequestsSheet = it.pullRequestsSheet.copy(isLoadingLabels = false),
                        )
                    }
                }
        }
    }

    // --- Issues Sheet ---

    fun openIssuesSheet() {
        val current = sheetStates.value.issuesSheet
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.ISSUES,
                issuesSheet = current.copy(isComposerOpen = false, errorMessage = null),
            )
        }
        ensureRepoLabelsLoaded()
        loadIssues(current.filterState)
    }

    fun dismissIssuesSheet() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.ISSUES) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                issuesSheet = it.issuesSheet.copy(isComposerOpen = false),
            )
        }
    }

    fun setIssuesFilter(state: String) {
        if (sheetStates.value.issuesSheet.filterState == state &&
            sheetStates.value.issuesSheet.issues.isNotEmpty()
        ) {
            return
        }
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(filterState = state, loadMoreError = null)) }
        loadIssues(state)
    }

    fun setIssuesSearchQuery(query: String) {
        val current = sheetStates.value.issuesSheet
        if (current.searchQuery == query) return
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(searchQuery = query, loadMoreError = null)) }
        loadIssues(debounceMs = 300L)
    }

    fun setIssuesLabelFilter(label: String?) {
        val normalized = label?.trim()?.takeIf { it.isNotEmpty() }
        if (sheetStates.value.issuesSheet.labelFilter == normalized) return
        sheetStates.update {
            it.copy(issuesSheet = it.issuesSheet.copy(labelFilter = normalized, loadMoreError = null))
        }
        loadIssues()
    }

    fun setIssuesAuthorFilter(author: String?) {
        val normalized = author?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
        if (sheetStates.value.issuesSheet.authorFilter == normalized) return
        sheetStates.update {
            it.copy(issuesSheet = it.issuesSheet.copy(authorFilter = normalized, loadMoreError = null))
        }
        loadIssues()
    }

    fun setIssuesSortOption(sort: RepoIssueSort) {
        if (sheetStates.value.issuesSheet.sortOption == sort) return
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(sortOption = sort, loadMoreError = null)) }
        loadIssues()
    }

    fun clearIssuesFilters() {
        val current = sheetStates.value.issuesSheet
        if (!current.hasActiveFilters) return
        sheetStates.update {
            it.copy(
                issuesSheet = it.issuesSheet.copy(
                    searchQuery = "",
                    labelFilter = null,
                    authorFilter = null,
                    sortOption = RepoIssueSort.UPDATED,
                    loadMoreError = null,
                ),
            )
        }
        loadIssues()
    }

    fun refreshIssues() {
        loadIssues(isRefresh = true)
    }

    fun loadIssues(
        state: String = sheetStates.value.issuesSheet.filterState,
        debounceMs: Long = 0L,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        issuesLoadJob?.cancel()
        issuesLoadJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val snapshot = sheetStates.value.issuesSheet.copy(filterState = state)
            sheetStates.update {
                it.copy(
                    issuesSheet = it.issuesSheet.copy(
                        filterState = state,
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = if (isRefresh) it.issuesSheet.errorMessage else null,
                    ),
                )
            }
            val result = if (snapshot.hasActiveFilters) {
                repository.searchRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    isPullRequest = false,
                    state = state,
                    query = snapshot.searchQuery,
                    label = snapshot.labelFilter,
                    author = snapshot.authorFilter,
                    sort = snapshot.sortOption.apiValue,
                    page = 1,
                )
            } else {
                repository.getRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    state = state,
                    includePullRequests = false,
                    page = 1,
                )
            }
            result.onSuccess { paged ->
                if (repoKey.value != key) return@onSuccess
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            issues = paged.items.toImmutableList(),
                            isLoading = false,
                            isRefreshing = false,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key) return@onFailure
                sheetStates.update {
                    val sheet = it.issuesSheet
                    val (hasMore, errorMessage) = resolvePagedSheetFailure(
                        isRefresh,
                        sheet.hasMore,
                        sheet.issues.isNotEmpty(),
                        sheet.errorMessage,
                        error,
                    )
                    it.copy(
                        issuesSheet = sheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = errorMessage,
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreIssues() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.issuesSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        val state = current.filterState
        val query = current.searchQuery
        val label = current.labelFilter
        val author = current.authorFilter
        val sort = current.sortOption
        val useSearch = current.hasActiveFilters
        viewModelScope.launch {
            sheetStates.update {
                it.copy(issuesSheet = it.issuesSheet.copy(isLoadingMore = true, loadMoreError = null))
            }
            val result = if (useSearch) {
                repository.searchRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    isPullRequest = false,
                    state = state,
                    query = query,
                    label = label,
                    author = author,
                    sort = sort.apiValue,
                    page = nextPage,
                )
            } else {
                repository.getRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    state = state,
                    includePullRequests = false,
                    page = nextPage,
                )
            }
            result.onSuccess { paged ->
                val latest = sheetStates.value.issuesSheet
                if (repoKey.value != key ||
                    latest.filterState != state ||
                    latest.searchQuery != query ||
                    latest.labelFilter != label ||
                    latest.authorFilter != author ||
                    latest.sortOption != sort
                ) {
                    return@onSuccess
                }
                sheetStates.update { sheet ->
                    val existingIds = sheet.issuesSheet.issues.mapTo(HashSet()) { it.id }
                    val appended = paged.items.filterNot { it.id in existingIds }
                    sheet.copy(
                        issuesSheet = sheet.issuesSheet.copy(
                            issues = (sheet.issuesSheet.issues + appended).toImmutableList(),
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        ),
                    )
                }
            }.onFailure { error ->
                val latest = sheetStates.value.issuesSheet
                if (repoKey.value != key ||
                    latest.filterState != state ||
                    latest.searchQuery != query ||
                    latest.labelFilter != label ||
                    latest.authorFilter != author ||
                    latest.sortOption != sort
                ) {
                    return@onFailure
                }
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
        }
    }

    fun openIssueComposer() {
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isComposerOpen = true)) }
        loadIssueTemplates()
        if (uiState.value.canTriageIssues) {
            ensureRepoLabelsLoaded()
        }
    }

    fun dismissIssueComposer() {
        sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isComposerOpen = false)) }
    }

    fun loadIssueTemplates(force: Boolean = false) {
        val key = repoKey.value ?: return
        val current = sheetStates.value.issuesSheet
        if (current.isLoadingTemplates || (current.hasLoadedTemplates && !force)) return
        val ref = uiState.value.activeBranch.ifBlank { null }
        viewModelScope.launch {
            sheetStates.update {
                it.copy(issuesSheet = it.issuesSheet.copy(isLoadingTemplates = true))
            }
            val result = repository.getIssueTemplates(owner = key.owner, repo = key.name, ref = ref)
            if (repoKey.value != key) return@launch
            result.onSuccess { discovery ->
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            issueTemplates = discovery.templates.toImmutableList(),
                            issueTemplateConfig = discovery.config,
                            isLoadingTemplates = false,
                            hasLoadedTemplates = true,
                        ),
                    )
                }
            }.onFailure {
                sheetStates.update {
                    it.copy(
                        issuesSheet = it.issuesSheet.copy(
                            isLoadingTemplates = false,
                            hasLoadedTemplates = true,
                        ),
                    )
                }
            }
        }
    }

    fun loadIssueComposerTriageOptions(kind: IssueComposerTriageKind, force: Boolean = false) {
        val key = repoKey.value ?: return
        when (kind) {
            IssueComposerTriageKind.LABELS -> {
                val current = sheetStates.value.issuesSheet
                if (current.isLoadingLabels || (current.availableLabels.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    sheetStates.update {
                        it.copy(
                            issuesSheet = it.issuesSheet.copy(
                                isLoadingLabels = true,
                                labelsError = null,
                            ),
                        )
                    }
                    repository.getRepoLabels(key.owner, key.name)
                        .onSuccess { labels ->
                            if (repoKey.value != key) return@onSuccess
                            val immutable = labels.toImmutableList()
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        availableLabels = immutable,
                                        isLoadingLabels = false,
                                        labelsError = null,
                                    ),
                                    pullRequestsSheet = it.pullRequestsSheet.copy(
                                        availableLabels = immutable,
                                        isLoadingLabels = false,
                                    ),
                                )
                            }
                        }
                        .onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        isLoadingLabels = false,
                                        labelsError = GitHubErrorFormatter.classify(error),
                                    ),
                                )
                            }
                        }
                }
            }
            IssueComposerTriageKind.ASSIGNEES -> {
                val current = sheetStates.value.issuesSheet
                if (current.isLoadingAssignees || (current.availableAssignees.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    sheetStates.update {
                        it.copy(
                            issuesSheet = it.issuesSheet.copy(
                                isLoadingAssignees = true,
                                assigneesError = null,
                            ),
                        )
                    }
                    repository.getRepoAssignees(key.owner, key.name)
                        .onSuccess { users ->
                            if (repoKey.value != key) return@onSuccess
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        availableAssignees = users.toImmutableList(),
                                        isLoadingAssignees = false,
                                        assigneesError = null,
                                    ),
                                )
                            }
                        }
                        .onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        isLoadingAssignees = false,
                                        assigneesError = GitHubErrorFormatter.classify(error),
                                    ),
                                )
                            }
                        }
                }
            }
            IssueComposerTriageKind.MILESTONE -> {
                val current = sheetStates.value.issuesSheet
                if (current.isLoadingMilestones || (current.availableMilestones.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    sheetStates.update {
                        it.copy(
                            issuesSheet = it.issuesSheet.copy(
                                isLoadingMilestones = true,
                                milestonesError = null,
                            ),
                        )
                    }
                    repository.getRepoMilestones(key.owner, key.name, state = "open")
                        .onSuccess { milestones ->
                            if (repoKey.value != key) return@onSuccess
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        availableMilestones = milestones.toImmutableList(),
                                        isLoadingMilestones = false,
                                        milestonesError = null,
                                    ),
                                )
                            }
                        }
                        .onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            sheetStates.update {
                                it.copy(
                                    issuesSheet = it.issuesSheet.copy(
                                        isLoadingMilestones = false,
                                        milestonesError = GitHubErrorFormatter.classify(error),
                                    ),
                                )
                            }
                        }
                }
            }
        }
    }

    fun createIssue(
        title: String,
        body: String,
        labels: List<String> = emptyList(),
        assignees: List<String> = emptyList(),
        milestone: Int? = null,
        onResult: (Result<Int>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || sheetStates.value.issuesSheet.isCreatingIssue) return
        val allowTriage = uiState.value.canTriageIssues
        val submittedLabels = if (allowTriage) labels else emptyList()
        val submittedAssignees = if (allowTriage) assignees else emptyList()
        val submittedMilestone = if (allowTriage) milestone else null
        viewModelScope.launch {
            sheetStates.update { it.copy(issuesSheet = it.issuesSheet.copy(isCreatingIssue = true)) }
            val result = repository.createIssue(
                owner = key.owner,
                repo = key.name,
                title = cleanTitle,
                body = body.trim(),
                labels = submittedLabels,
                assignees = submittedAssignees,
                milestone = submittedMilestone,
            )
            if (repoKey.value != key) return@launch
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
            it.copy(
                activeSubpage = RepoActiveSubpage.PULL_REQUESTS,
                pullRequestsSheet = current.copy(errorMessage = null),
            )
        }
        ensureRepoLabelsLoaded()
        loadPullRequests(current.filterState)
    }

    fun dismissPullRequestsSheet() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.PULL_REQUESTS) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                pullRequestsSheet = it.pullRequestsSheet.copy(
                    isComposerOpen = false,
                ),
            )
        }
    }

    fun openPrComposer(
        initialBase: String? = null,
        initialHead: String? = null,
        returnSubpage: RepoActiveSubpage? = null,
    ) {
        val currentPr = sheetStates.value.pullRequestsSheet
        val cachedBranches = sheetStates.value.branchSheet.branches.ifEmpty {
            sheetStates.value.compareSheet.branches
        }
        val initialBranches = if (currentPr.branches.isNotEmpty()) currentPr.branches else cachedBranches
        val previousSubpage = sheetStates.value.activeSubpage
        val resolvedReturnSubpage = returnSubpage ?: if (
            previousSubpage != RepoActiveSubpage.PULL_REQUESTS &&
            previousSubpage != RepoActiveSubpage.NONE
        ) {
            previousSubpage
        } else {
            null
        }
        val defaultBase = uiState.value.repo?.defaultBranch?.ifBlank { null }
            ?: uiState.value.activeBranch.ifBlank { "main" }
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.PULL_REQUESTS,
                pullRequestsSheet = currentPr.copy(
                    isComposerOpen = true,
                    branches = initialBranches,
                    branchesError = null,
                    initialBaseBranch = initialBase?.trim()?.ifBlank { null },
                    initialHeadBranch = initialHead?.trim()?.ifBlank { null },
                    composerReturnSubpage = resolvedReturnSubpage,
                ),
            )
        }
        if (initialBranches.isEmpty() && !currentPr.isLoadingBranches) {
            loadPrComposerBranches()
        }
        loadPrTemplates(defaultBase)
    }

    fun loadPrTemplates(baseBranch: String) {
        val key = repoKey.value ?: return
        val cleanBase = baseBranch.trim().ifBlank { return }
        val current = sheetStates.value.pullRequestsSheet
        if (current.isLoadingPrTemplates && current.prTemplatesBranch == cleanBase) return
        if (!current.isLoadingPrTemplates && current.prTemplatesBranch == cleanBase) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    pullRequestsSheet = it.pullRequestsSheet.copy(
                        isLoadingPrTemplates = true,
                        prTemplatesBranch = cleanBase,
                    ),
                )
            }
            val result = repository.getPullRequestTemplates(
                owner = key.owner,
                repo = key.name,
                ref = cleanBase,
            )
            if (repoKey.value != key || sheetStates.value.pullRequestsSheet.prTemplatesBranch != cleanBase) {
                return@launch
            }
            result.onSuccess { templates ->
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            prTemplates = templates.toImmutableList(),
                            isLoadingPrTemplates = false,
                        ),
                    )
                }
            }.onFailure {
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            prTemplates = persistentListOf(),
                            isLoadingPrTemplates = false,
                        ),
                    )
                }
            }
        }
    }

    fun dismissPrComposer() {
        if (sheetStates.value.pullRequestsSheet.isCreatingPr) return
        sheetStates.update {
            val restoreSubpage = it.pullRequestsSheet.composerReturnSubpage
            it.copy(
                activeSubpage = restoreSubpage ?: it.activeSubpage,
                pullRequestsSheet = it.pullRequestsSheet.copy(
                    isComposerOpen = false,
                    initialBaseBranch = null,
                    initialHeadBranch = null,
                    composerReturnSubpage = null,
                ),
            )
        }
    }

    fun loadPrComposerBranches() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    pullRequestsSheet = it.pullRequestsSheet.copy(
                        isLoadingBranches = true,
                        branchesError = null,
                    ),
                )
            }
            repository.getRepoBranches(key.owner, key.name)
                .onSuccess { branches ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update {
                        it.copy(
                            pullRequestsSheet = it.pullRequestsSheet.copy(
                                branches = branches.toImmutableList(),
                                isLoadingBranches = false,
                                branchesError = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            pullRequestsSheet = it.pullRequestsSheet.copy(
                                isLoadingBranches = false,
                                branchesError = GitHubErrorFormatter.classify(error),
                            ),
                        )
                    }
                }
        }
    }

    fun createPullRequest(
        title: String,
        body: String,
        head: String,
        base: String,
        draft: Boolean,
        onResult: (Result<PullRequestDetail>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanTitle = title.trim()
        val cleanHead = head.trim()
        val cleanBase = base.trim()
        if (cleanTitle.isBlank() ||
            cleanHead.isBlank() ||
            cleanBase.isBlank() ||
            sheetStates.value.pullRequestsSheet.isCreatingPr
        ) {
            return
        }
        viewModelScope.launch {
            sheetStates.update {
                it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(isCreatingPr = true))
            }
            val result = repository.createPullRequest(
                owner = key.owner,
                repo = key.name,
                title = cleanTitle,
                body = body.trim().ifBlank { null },
                head = cleanHead,
                base = cleanBase,
                draft = draft,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess { createdPr ->
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            isCreatingPr = false,
                            isComposerOpen = false,
                            initialBaseBranch = null,
                            initialHeadBranch = null,
                            composerReturnSubpage = null,
                            filterState = "open",
                        ),
                    )
                }
                loadPullRequests("open")
                onResult(Result.success(createdPr))
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(isCreatingPr = false))
                }
                onResult(Result.failure(error))
            }
        }
    }

    fun setPullRequestsFilter(state: String) {
        if (sheetStates.value.pullRequestsSheet.filterState == state &&
            sheetStates.value.pullRequestsSheet.pullRequests.isNotEmpty()
        ) {
            return
        }
        sheetStates.update {
            it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(filterState = state, loadMoreError = null))
        }
        loadPullRequests(state)
    }

    fun setPullRequestsSearchQuery(query: String) {
        val current = sheetStates.value.pullRequestsSheet
        if (current.searchQuery == query) return
        sheetStates.update {
            it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(searchQuery = query, loadMoreError = null))
        }
        loadPullRequests(debounceMs = 300L)
    }

    fun setPullRequestsLabelFilter(label: String?) {
        val normalized = label?.trim()?.takeIf { it.isNotEmpty() }
        if (sheetStates.value.pullRequestsSheet.labelFilter == normalized) return
        sheetStates.update {
            it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(labelFilter = normalized, loadMoreError = null))
        }
        loadPullRequests()
    }

    fun setPullRequestsAuthorFilter(author: String?) {
        val normalized = author?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
        if (sheetStates.value.pullRequestsSheet.authorFilter == normalized) return
        sheetStates.update {
            it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(authorFilter = normalized, loadMoreError = null))
        }
        loadPullRequests()
    }

    fun setPullRequestsSortOption(sort: RepoIssueSort) {
        if (sheetStates.value.pullRequestsSheet.sortOption == sort) return
        sheetStates.update {
            it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(sortOption = sort, loadMoreError = null))
        }
        loadPullRequests()
    }

    fun clearPullRequestsFilters() {
        val current = sheetStates.value.pullRequestsSheet
        if (!current.hasActiveFilters) return
        sheetStates.update {
            it.copy(
                pullRequestsSheet = it.pullRequestsSheet.copy(
                    searchQuery = "",
                    labelFilter = null,
                    authorFilter = null,
                    sortOption = RepoIssueSort.UPDATED,
                    loadMoreError = null,
                ),
            )
        }
        loadPullRequests()
    }

    fun refreshPullRequests() {
        loadPullRequests(isRefresh = true)
    }

    fun loadPullRequests(
        state: String = sheetStates.value.pullRequestsSheet.filterState,
        debounceMs: Long = 0L,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        pullRequestsLoadJob?.cancel()
        pullRequestsLoadJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val snapshot = sheetStates.value.pullRequestsSheet.copy(filterState = state)
            sheetStates.update {
                it.copy(
                    pullRequestsSheet = it.pullRequestsSheet.copy(
                        filterState = state,
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = if (isRefresh) it.pullRequestsSheet.errorMessage else null,
                    ),
                )
            }
            val result: Result<PullRequestsPage> = if (snapshot.hasActiveFilters) {
                repository.searchRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    isPullRequest = true,
                    state = state,
                    query = snapshot.searchQuery,
                    label = snapshot.labelFilter,
                    author = snapshot.authorFilter,
                    sort = snapshot.sortOption.apiValue,
                    page = 1,
                ).map { paged ->
                    PullRequestsPage(
                        pullRequests = paged.items
                            .map { it.toPullRequestSummary(key.owner, key.name) }
                            .toImmutableList(),
                        commentCounts = paged.items.associate { it.number to it.commentsCount }.toImmutableMap(),
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                    )
                }
            } else {
                repository.getRepoPullRequestsPaged(
                    owner = key.owner,
                    repo = key.name,
                    state = state,
                    page = 1,
                ).map { paged ->
                    PullRequestsPage(
                        pullRequests = paged.items.toImmutableList(),
                        commentCounts = persistentMapOf(),
                        page = paged.page,
                        hasNextPage = paged.hasNextPage,
                    )
                }
            }
            result.onSuccess { paged ->
                if (repoKey.value != key) return@onSuccess
                sheetStates.update {
                    it.copy(
                        pullRequestsSheet = it.pullRequestsSheet.copy(
                            pullRequests = paged.pullRequests,
                            commentCounts = paged.commentCounts,
                            isLoading = false,
                            isRefreshing = false,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key) return@onFailure
                sheetStates.update {
                    val sheet = it.pullRequestsSheet
                    val (hasMore, errorMessage) = resolvePagedSheetFailure(
                        isRefresh,
                        sheet.hasMore,
                        sheet.pullRequests.isNotEmpty(),
                        sheet.errorMessage,
                        error,
                    )
                    it.copy(
                        pullRequestsSheet = sheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = errorMessage,
                        ),
                    )
                }
            }
        }
    }

    fun loadMorePullRequests() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.pullRequestsSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        val state = current.filterState
        val query = current.searchQuery
        val label = current.labelFilter
        val author = current.authorFilter
        val sort = current.sortOption
        val useSearch = current.hasActiveFilters
        viewModelScope.launch {
            sheetStates.update {
                it.copy(pullRequestsSheet = it.pullRequestsSheet.copy(isLoadingMore = true, loadMoreError = null))
            }
            if (useSearch) {
                repository.searchRepoIssuesPaged(
                    owner = key.owner,
                    repo = key.name,
                    isPullRequest = true,
                    state = state,
                    query = query,
                    label = label,
                    author = author,
                    sort = sort.apiValue,
                    page = nextPage,
                ).onSuccess { paged ->
                    val latest = sheetStates.value.pullRequestsSheet
                    if (repoKey.value != key ||
                        latest.filterState != state ||
                        latest.searchQuery != query ||
                        latest.labelFilter != label ||
                        latest.authorFilter != author ||
                        latest.sortOption != sort
                    ) {
                        return@onSuccess
                    }
                    val mappedPrs = paged.items.map { it.toPullRequestSummary(key.owner, key.name) }
                    val newCounts = paged.items.associate { it.number to it.commentsCount }
                    sheetStates.update { sheet ->
                        val existingIds = sheet.pullRequestsSheet.pullRequests.mapTo(HashSet()) { it.id }
                        val appended = mappedPrs.filterNot { it.id in existingIds }
                        sheet.copy(
                            pullRequestsSheet = sheet.pullRequestsSheet.copy(
                                pullRequests = (sheet.pullRequestsSheet.pullRequests + appended).toImmutableList(),
                                commentCounts = (sheet.pullRequestsSheet.commentCounts + newCounts).toImmutableMap(),
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                        )
                    }
                }.onFailure { error ->
                    val latest = sheetStates.value.pullRequestsSheet
                    if (repoKey.value != key ||
                        latest.filterState != state ||
                        latest.searchQuery != query ||
                        latest.labelFilter != label ||
                        latest.authorFilter != author ||
                        latest.sortOption != sort
                    ) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            pullRequestsSheet = it.pullRequestsSheet.copy(
                                isLoadingMore = false,
                                loadMoreError = GitHubErrorFormatter.classify(error),
                            ),
                        )
                    }
                }
            } else {
                repository.getRepoPullRequestsPaged(
                    owner = key.owner,
                    repo = key.name,
                    state = state,
                    page = nextPage,
                ).onSuccess { paged ->
                    val latest = sheetStates.value.pullRequestsSheet
                    if (repoKey.value != key ||
                        latest.filterState != state ||
                        latest.hasActiveFilters
                    ) {
                        return@onSuccess
                    }
                    sheetStates.update { sheet ->
                        val existingIds = sheet.pullRequestsSheet.pullRequests.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        sheet.copy(
                            pullRequestsSheet = sheet.pullRequestsSheet.copy(
                                pullRequests = (sheet.pullRequestsSheet.pullRequests + appended).toImmutableList(),
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                        )
                    }
                }.onFailure { error ->
                    val latest = sheetStates.value.pullRequestsSheet
                    if (repoKey.value != key ||
                        latest.filterState != state ||
                        latest.hasActiveFilters
                    ) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            pullRequestsSheet = it.pullRequestsSheet.copy(
                                isLoadingMore = false,
                                loadMoreError = GitHubErrorFormatter.classify(error),
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun IssueSummary.toPullRequestSummary(owner: String, repo: String): PullRequestDetail {
        val prState = if (state.equals("closed", ignoreCase = true)) {
            PrState.CLOSED
        } else {
            PrState.OPEN
        }
        val resolvedOwner = this.owner.ifBlank { owner }
        val resolvedRepo = this.repo.ifBlank { repo }
        return PullRequestDetail(
            id = id.ifBlank { "pr-$resolvedOwner-$resolvedRepo-$number" },
            repoFullName = "$resolvedOwner/$resolvedRepo",
            number = number,
            title = title,
            body = "",
            authorLogin = author,
            state = prState,
            sourceBranch = "",
            targetBranch = "",
            createdAtRelative = updatedAt,
            additions = 0,
            deletions = 0,
            changedFilesCount = 0,
            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
            labels = labels,
            authorAvatarUrl = authorAvatarUrl,
            isDraft = false,
        )
    }

    // --- Commits Sheet & Detail ---

    fun openCommitsSheet(branchOverride: String? = null) {
        val branch = branchOverride?.trim()?.ifBlank { null } ?: uiState.value.activeBranch
        val current = sheetStates.value.commitsSheet
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.COMMITS,
                commitsSheet = current.copy(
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
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.COMMITS) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                commitsSheet = it.commitsSheet.copy(
                    selectedCommitSha = null,
                    commitDetail = null,
                    detailErrorMessage = null,
                    returnSubpage = null,
                ),
            )
        }
    }

    fun refreshCommits() {
        val current = sheetStates.value.commitsSheet
        val selectedSha = current.selectedCommitSha
        if (selectedSha != null) {
            openCommitDetail(sha = selectedSha, isRefresh = true)
        } else {
            loadCommits(branch = current.loadedBranch ?: uiState.value.activeBranch, isRefresh = true)
        }
    }

    fun loadCommits(branch: String = uiState.value.activeBranch, isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("commits") {
            sheetStates.update {
                it.copy(
                    commitsSheet = it.commitsSheet.copy(
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = if (isRefresh) it.commitsSheet.errorMessage else null,
                    ),
                )
            }
            repository.getRepoCommitsPaged(
                owner = key.owner,
                repo = key.name,
                branch = branch.ifBlank { null },
                page = 1,
            ).onSuccess { paged ->
                if (repoKey.value != key) return@onSuccess
                sheetStates.update {
                    it.copy(
                        commitsSheet = it.commitsSheet.copy(
                            loadedBranch = branch,
                            commits = paged.items.toImmutableList(),
                            isLoading = false,
                            isRefreshing = false,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key) return@onFailure
                sheetStates.update {
                    val sheet = it.commitsSheet
                    val (hasMore, errorMessage) = resolvePagedSheetFailure(
                        isRefresh,
                        sheet.hasMore,
                        sheet.commits.isNotEmpty(),
                        sheet.errorMessage,
                        error,
                    )
                    it.copy(
                        commitsSheet = sheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = errorMessage,
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreCommits() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.commitsSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val branch = current.loadedBranch ?: uiState.value.activeBranch
        val nextPage = current.page + 1
        viewModelScope.launch {
            sheetStates.update {
                it.copy(commitsSheet = it.commitsSheet.copy(isLoadingMore = true, loadMoreError = null))
            }
            repository.getRepoCommitsPaged(
                owner = key.owner,
                repo = key.name,
                branch = branch.ifBlank { null },
                page = nextPage,
            ).onSuccess { paged ->
                if (repoKey.value != key || sheetStates.value.commitsSheet.loadedBranch != branch) return@onSuccess
                sheetStates.update { sheet ->
                    val existingShas = sheet.commitsSheet.commits.mapTo(HashSet()) { it.sha }
                    val appended = paged.items.filterNot { it.sha in existingShas }
                    sheet.copy(
                        commitsSheet = sheet.commitsSheet.copy(
                            commits = (sheet.commitsSheet.commits + appended).toImmutableList(),
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key || sheetStates.value.commitsSheet.loadedBranch != branch) return@onFailure
                sheetStates.update {
                    it.copy(
                        commitsSheet = it.commitsSheet.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
        }
    }

    fun openCommitDetail(sha: String, isRefresh: Boolean = false, returnSubpage: RepoActiveSubpage? = null) {
        val key = repoKey.value ?: return
        launchLatest("commitDetail") {
            sheetStates.update {
                val previousSubpage = it.activeSubpage
                val resolvedReturnSubpage = returnSubpage ?: when {
                    previousSubpage != RepoActiveSubpage.COMMITS && previousSubpage != RepoActiveSubpage.NONE ->
                        previousSubpage
                    it.commitsSheet.selectedCommitSha == sha ->
                        it.commitsSheet.returnSubpage
                    else -> null
                }
                it.copy(
                    activeSubpage = RepoActiveSubpage.COMMITS,
                    commitsSheet = it.commitsSheet.copy(
                        selectedCommitSha = sha,
                        commitDetail = if (isRefresh && it.commitsSheet.selectedCommitSha == sha) {
                            it.commitsSheet.commitDetail
                        } else {
                            null
                        },
                        isLoadingDetail = !isRefresh,
                        isRefreshing = isRefresh,
                        detailErrorMessage = if (isRefresh) it.commitsSheet.detailErrorMessage else null,
                        returnSubpage = resolvedReturnSubpage,
                    ),
                )
            }
            repository.getCommitDetail(key.owner, key.name, sha)
                .onSuccess { detail ->
                    if (repoKey.value != key || sheetStates.value.commitsSheet.selectedCommitSha != sha) {
                        return@onSuccess
                    }
                    sheetStates.update {
                        it.copy(
                            commitsSheet = it.commitsSheet.copy(
                                commitDetail = detail,
                                isLoadingDetail = false,
                                isRefreshing = false,
                                detailErrorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || sheetStates.value.commitsSheet.selectedCommitSha != sha) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(
                            commitsSheet = it.commitsSheet.copy(
                                isLoadingDetail = false,
                                isRefreshing = false,
                                detailErrorMessage = if (isRefresh && it.commitsSheet.commitDetail != null) {
                                    it.commitsSheet.detailErrorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                            ),
                        )
                    }
                }
        }
    }

    fun closeCommitDetail() {
        sheetStates.update {
            val restoreSubpage = it.commitsSheet.returnSubpage
            it.copy(
                activeSubpage = restoreSubpage ?: it.activeSubpage,
                commitsSheet = it.commitsSheet.copy(
                    selectedCommitSha = null,
                    commitDetail = null,
                    isLoadingDetail = false,
                    detailErrorMessage = null,
                    returnSubpage = null,
                ),
            )
        }
    }

    // --- Compare Refs Subpage ---

    fun openCompare(baseRef: String? = null, headRef: String? = null, returnSubpage: RepoActiveSubpage? = null) {
        val defaultBranch = uiState.value.repo?.defaultBranch?.ifBlank { "main" }
            ?: localOverrides.value.loadedRepo?.defaultBranch?.ifBlank { "main" }
            ?: "main"
        val activeBranch = localOverrides.value.activeBranch?.ifBlank { null } ?: defaultBranch
        val cleanBase = baseRef?.trim()?.ifBlank { null }
        val cleanHead = headRef?.trim()?.ifBlank { null }
        compareBaseWasImplicit = cleanBase == null

        val resolvedBase = cleanBase ?: defaultBranch
        val resolvedHead = cleanHead ?: activeBranch

        val cachedBranches = sheetStates.value.compareSheet.branches.ifEmpty {
            sheetStates.value.branchSheet.branches.ifEmpty {
                sheetStates.value.pullRequestsSheet.branches
            }
        }
        val cachedTags = sheetStates.value.compareSheet.tags.ifEmpty {
            sheetStates.value.branchSheet.tags
        }
        val previousSubpage = sheetStates.value.activeSubpage
        val resolvedReturnSubpage = returnSubpage ?: if (
            previousSubpage != RepoActiveSubpage.COMPARE &&
            previousSubpage != RepoActiveSubpage.NONE
        ) {
            previousSubpage
        } else {
            sheetStates.value.compareSheet.returnSubpage
        }

        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.COMPARE,
                branchSheet = it.branchSheet.copy(isOpen = false),
                compareSheet = it.compareSheet.copy(
                    baseRef = resolvedBase,
                    headRef = resolvedHead,
                    branches = cachedBranches,
                    tags = cachedTags,
                    errorMessage = null,
                    returnSubpage = resolvedReturnSubpage,
                ),
            )
        }
        if (cachedBranches.isEmpty() && cachedTags.isEmpty()) {
            loadCompareRefs()
        }
        loadComparison(base = resolvedBase, head = resolvedHead)
    }

    fun setCompareBase(ref: String) {
        val cleanRef = ref.trim()
        if (cleanRef.isEmpty()) return
        val current = sheetStates.value.compareSheet
        if (current.baseRef == cleanRef && current.comparison != null) return
        compareBaseWasImplicit = false
        sheetStates.update {
            it.copy(
                compareSheet = it.compareSheet.copy(
                    baseRef = cleanRef,
                    errorMessage = null,
                ),
            )
        }
        loadComparison(base = cleanRef, head = current.headRef)
    }

    fun setCompareHead(ref: String) {
        val cleanRef = ref.trim()
        if (cleanRef.isEmpty()) return
        val current = sheetStates.value.compareSheet
        if (current.headRef == cleanRef && current.comparison != null) return
        sheetStates.update {
            it.copy(
                compareSheet = it.compareSheet.copy(
                    headRef = cleanRef,
                    errorMessage = null,
                ),
            )
        }
        loadComparison(base = current.baseRef, head = cleanRef)
    }

    fun swapCompareRefs() {
        val current = sheetStates.value.compareSheet
        val nextBase = current.headRef
        val nextHead = current.baseRef
        if (nextBase.isBlank() || nextHead.isBlank()) return
        compareBaseWasImplicit = false
        sheetStates.update {
            it.copy(
                compareSheet = it.compareSheet.copy(
                    baseRef = nextBase,
                    headRef = nextHead,
                    errorMessage = null,
                ),
            )
        }
        loadComparison(base = nextBase, head = nextHead)
    }

    fun selectCompareTab(tab: Int) {
        val clamped = tab.coerceIn(0, 1)
        sheetStates.update {
            it.copy(compareSheet = it.compareSheet.copy(selectedTab = clamped))
        }
    }

    fun refreshCompare() {
        val current = sheetStates.value.compareSheet
        if (current.baseRef.isBlank() || current.headRef.isBlank()) return
        loadComparison(base = current.baseRef, head = current.headRef, isRefresh = true)
    }

    fun retryCompare() {
        val current = sheetStates.value.compareSheet
        if (current.baseRef.isBlank() || current.headRef.isBlank()) return
        loadComparison(base = current.baseRef, head = current.headRef, isRefresh = false)
    }

    fun dismissCompare() {
        compareBaseWasImplicit = false
        sheetStates.update {
            val restoreSubpage = it.compareSheet.returnSubpage
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.COMPARE) {
                    restoreSubpage ?: RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                compareSheet = it.compareSheet.copy(returnSubpage = null),
            )
        }
    }

    private fun loadCompareRefs() {
        val key = repoKey.value ?: return
        launchLatest("compareRefs") {
            sheetStates.update {
                it.copy(compareSheet = it.compareSheet.copy(isLoadingRefs = true))
            }
            coroutineScope {
                val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
                val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
                val branchesResult = branchesDeferred.await()
                val tagsResult = tagsDeferred.await()
                if (repoKey.value != key) return@coroutineScope
                sheetStates.update { current ->
                    val resolvedBranches = branchesResult.getOrNull()?.toImmutableList()
                        ?: current.compareSheet.branches
                    val resolvedTags = tagsResult.getOrNull()?.toImmutableList()
                        ?: current.compareSheet.tags
                    current.copy(
                        compareSheet = current.compareSheet.copy(
                            branches = resolvedBranches,
                            tags = resolvedTags,
                            isLoadingRefs = false,
                        ),
                    )
                }
            }
        }
    }

    private fun loadComparison(base: String, head: String, isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        val cleanBase = base.trim()
        val cleanHead = head.trim()
        if (cleanBase.isEmpty() || cleanHead.isEmpty()) return
        val repoFullName = "${key.owner}/${key.name}"
        launchLatest("compareDiff") {
            sheetStates.update {
                it.copy(
                    compareSheet = it.compareSheet.copy(
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        errorMessage = if (isRefresh) it.compareSheet.errorMessage else null,
                    ),
                )
            }
            val result = if (isRefresh) {
                repository.withForceRefresh {
                    repository.compareRefs(repoFullName, cleanBase, cleanHead)
                }
            } else {
                repository.compareRefs(repoFullName, cleanBase, cleanHead)
            }
            if (repoKey.value != key) return@launchLatest
            val latestCompare = sheetStates.value.compareSheet
            if (latestCompare.baseRef != cleanBase || latestCompare.headRef != cleanHead) {
                return@launchLatest
            }
            result.onSuccess { comparison ->
                sheetStates.update {
                    it.copy(
                        compareSheet = it.compareSheet.copy(
                            comparison = comparison,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                sheetStates.update {
                    it.copy(
                        compareSheet = it.compareSheet.copy(
                            comparison = if (isRefresh) it.compareSheet.comparison else null,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
        }
    }

    // --- Actions Sheet ---

    fun openActionsSheet() {
        val current = sheetStates.value.actionsSheet
        val cachedBranches = sheetStates.value.branchSheet.branches
        val initialBranches = if (current.dispatchBranches.isNotEmpty()) {
            current.dispatchBranches
        } else {
            cachedBranches
        }
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.ACTIONS,
                actionsSheet = current.copy(
                    errorMessage = null,
                    dispatchBranches = initialBranches,
                ),
            )
        }
        if ((!current.hasLoaded || current.runs.isEmpty()) && !current.isLoading) {
            loadWorkflowRuns()
        }
        if (current.workflows.isEmpty() && !current.isLoadingWorkflows) {
            loadRepoWorkflows()
        }
        if (initialBranches.isEmpty() && !current.isLoadingDispatchBranches) {
            loadDispatchBranches()
        }
    }

    fun dismissActionsSheet() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.ACTIONS) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                actionsSheet = it.actionsSheet.copy(
                    selectedRun = null,
                    jobs = persistentListOf(),
                    isLoadingJobs = false,
                    jobsError = null,
                    selectedJob = null,
                    jobLogs = null,
                    isLoadingLogs = false,
                    logsError = null,
                    isDispatchSheetOpen = false,
                    artifacts = persistentListOf(),
                    isLoadingArtifacts = false,
                    artifactsError = null,
                    downloadingArtifactId = null,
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
                            artifacts = persistentListOf(),
                            isLoadingArtifacts = false,
                            artifactsError = null,
                            downloadingArtifactId = null,
                        ),
                    )
                }
            }
            else -> dismissActionsSheet()
        }
    }

    fun openWorkflowYaml(path: String) {
        val cleanPath = path.trim().trimStart('/')
        if (cleanPath.isBlank()) return
        dismissActionsSheet()
        openCodeFile(path = cleanPath)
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
                        jobsError = GitHubError.Unknown,
                        selectedJob = null,
                        jobLogs = null,
                        isLoadingLogs = false,
                        logsError = null,
                        artifacts = persistentListOf(),
                        isLoadingArtifacts = false,
                        artifactsError = null,
                        downloadingArtifactId = null,
                    ),
                )
            }
            return
        }
        launchLatest("workflowRun") {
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
                        artifacts = persistentListOf(),
                        isLoadingArtifacts = true,
                        artifactsError = null,
                        downloadingArtifactId = null,
                    ),
                )
            }
            launch {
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
                                    jobsError = GitHubErrorFormatter.classify(error),
                                ),
                            )
                        }
                    }
            }
            launch {
                repository.getWorkflowRunArtifacts(key.owner, key.name, runId)
                    .onSuccess { artifacts ->
                        if (repoKey.value != key || sheetStates.value.actionsSheet.selectedRun?.id != run.id) {
                            return@onSuccess
                        }
                        sheetStates.update {
                            it.copy(
                                actionsSheet = it.actionsSheet.copy(
                                    artifacts = artifacts.distinctBy { a -> a.id }.toImmutableList(),
                                    isLoadingArtifacts = false,
                                    artifactsError = null,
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
                                    isLoadingArtifacts = false,
                                    artifactsError = GitHubErrorFormatter.classify(error),
                                ),
                            )
                        }
                    }
            }
        }
    }

    fun resolveArtifactDownloadUrl(artifact: WorkflowArtifact, onResult: (Result<String>) -> Unit = {}) {
        val key = repoKey.value ?: return
        if (sheetStates.value.actionsSheet.downloadingArtifactId != null) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(downloadingArtifactId = artifact.id))
            }
            val result = repository.resolveArtifactDownloadUrl(key.owner, key.name, artifact.id)
            if (repoKey.value != key) return@launch
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(downloadingArtifactId = null))
            }
            onResult(result)
        }
    }

    fun enqueueDownload(
        url: String,
        fileName: String,
        expectedSizeBytes: Long = -1L,
        expectedSha256: String? = null,
        conflictStrategy: DownloadConflictStrategy = DownloadConflictStrategy.ASK,
        onResult: (DownloadEnqueueResult) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = downloadController.enqueue(
                url = url,
                fileName = fileName,
                expectedSizeBytes = expectedSizeBytes,
                expectedSha256 = expectedSha256,
                conflictStrategy = conflictStrategy,
            )
            onResult(result)
        }
    }

    fun pauseDownload(taskId: String) {
        downloadController.pause(taskId)
    }

    fun resumeDownload(taskId: String) {
        downloadController.resume(taskId)
    }

    fun retryDownload(taskId: String) {
        downloadController.retry(taskId)
    }

    fun cancelDownload(taskId: String) {
        downloadController.cancel(taskId)
    }

    fun retryJobs() {
        val run = sheetStates.value.actionsSheet.selectedRun ?: return
        openWorkflowRun(run)
    }

    fun refreshActions(selectedTab: Int = 0) {
        val actions = sheetStates.value.actionsSheet
        val selectedJob = actions.selectedJob
        val selectedRun = actions.selectedRun
        when {
            selectedJob != null -> openWorkflowJobLogs(job = selectedJob, isRefresh = true)
            selectedRun != null -> refreshWorkflowRunDetail(run = selectedRun)
            selectedTab == 1 -> loadRepoWorkflows(isRefresh = true)
            else -> loadWorkflowRuns(isRefresh = true)
        }
    }

    private fun refreshWorkflowRunDetail(run: WorkflowRunItem) {
        val key = repoKey.value ?: return
        val runId = run.id.toLongOrNull() ?: return
        launchLatest("workflowRun") {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        isRefreshing = true,
                    ),
                )
            }
            val (jobsResult, artifactsResult) = coroutineScope {
                val jobsDeferred = async { repository.getWorkflowRunJobs(key.owner, key.name, runId) }
                val artifactsDeferred = async { repository.getWorkflowRunArtifacts(key.owner, key.name, runId) }
                jobsDeferred.await() to artifactsDeferred.await()
            }
            if (repoKey.value != key || sheetStates.value.actionsSheet.selectedRun?.id != run.id) {
                return@launchLatest
            }
            sheetStates.update { current ->
                var updated = current.actionsSheet.copy(isRefreshing = false)
                jobsResult.onSuccess { jobs ->
                    updated = updated.copy(
                        jobs = jobs.distinctBy { job -> job.id }.toImmutableList(),
                        isLoadingJobs = false,
                        jobsError = null,
                    )
                }.onFailure { error ->
                    updated = updated.copy(
                        isLoadingJobs = false,
                        jobsError =
                        if (updated.jobs.isNotEmpty()) updated.jobsError else GitHubErrorFormatter.classify(error),
                    )
                }
                artifactsResult.onSuccess { artifacts ->
                    updated = updated.copy(
                        artifacts = artifacts.distinctBy { a -> a.id }.toImmutableList(),
                        isLoadingArtifacts = false,
                        artifactsError = null,
                    )
                }.onFailure { error ->
                    updated = updated.copy(
                        isLoadingArtifacts = false,
                        artifactsError = if (updated.artifacts.isNotEmpty()) {
                            updated.artifactsError
                        } else {
                            GitHubErrorFormatter.classify(error)
                        },
                    )
                }
                current.copy(actionsSheet = updated)
            }
        }
    }

    fun openWorkflowJobLogs(job: WorkflowJobItem, isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("workflowJobLogs") {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        selectedJob = job,
                        jobLogs = if (isRefresh && it.actionsSheet.selectedJob?.id == job.id) {
                            it.actionsSheet.jobLogs
                        } else {
                            null
                        },
                        isLoadingLogs = !isRefresh,
                        isRefreshing = isRefresh,
                        logsError = if (isRefresh) it.actionsSheet.logsError else null,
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
                                isRefreshing = false,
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
                                isRefreshing = false,
                                logsError = if (isRefresh && !it.actionsSheet.jobLogs.isNullOrEmpty()) {
                                    it.actionsSheet.logsError
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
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

    fun updateActionsWorkflowFilter(workflowId: Long?) {
        val current = sheetStates.value.actionsSheet
        if (current.workflowIdFilter == workflowId) return
        applyActionsFilters(
            workflowId = workflowId,
            branch = current.branchFilter,
            status = current.statusFilter,
            event = current.eventFilter,
            actor = current.actorFilter,
        )
    }

    fun updateActionsBranchFilter(branch: String?) {
        val normalized = branch?.trim()?.ifBlank { null }
        val current = sheetStates.value.actionsSheet
        if (current.branchFilter == normalized) return
        applyActionsFilters(
            workflowId = current.workflowIdFilter,
            branch = normalized,
            status = current.statusFilter,
            event = current.eventFilter,
            actor = current.actorFilter,
        )
    }

    fun updateActionsStatusFilter(status: String?) {
        val normalized = status?.trim()?.ifBlank { null }
        val current = sheetStates.value.actionsSheet
        if (current.statusFilter == normalized) return
        applyActionsFilters(
            workflowId = current.workflowIdFilter,
            branch = current.branchFilter,
            status = normalized,
            event = current.eventFilter,
            actor = current.actorFilter,
        )
    }

    fun updateActionsEventFilter(event: String?) {
        val normalized = event?.trim()?.ifBlank { null }
        val current = sheetStates.value.actionsSheet
        if (current.eventFilter == normalized) return
        applyActionsFilters(
            workflowId = current.workflowIdFilter,
            branch = current.branchFilter,
            status = current.statusFilter,
            event = normalized,
            actor = current.actorFilter,
        )
    }

    fun updateActionsActorFilter(actor: String?) {
        val normalized = actor?.trim()?.removePrefix("@")?.ifBlank { null }
        val current = sheetStates.value.actionsSheet
        if (current.actorFilter == normalized) return
        applyActionsFilters(
            workflowId = current.workflowIdFilter,
            branch = current.branchFilter,
            status = current.statusFilter,
            event = current.eventFilter,
            actor = normalized,
        )
    }

    fun clearActionsFilters() {
        val current = sheetStates.value.actionsSheet
        if (!current.hasActiveFilters) return
        applyActionsFilters(
            workflowId = null,
            branch = null,
            status = null,
            event = null,
            actor = null,
        )
    }

    private fun applyActionsFilters(
        workflowId: Long?,
        branch: String?,
        status: String?,
        event: String?,
        actor: String?,
    ) {
        sheetStates.update {
            it.copy(
                actionsSheet = it.actionsSheet.copy(
                    workflowIdFilter = workflowId,
                    branchFilter = branch,
                    statusFilter = status,
                    eventFilter = event,
                    actorFilter = actor,
                    runs = persistentListOf(),
                    page = 1,
                    hasMore = false,
                    isLoadingMore = false,
                    errorMessage = null,
                ),
            )
        }
        loadWorkflowRuns()
    }

    fun loadWorkflowRuns(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        val snapshot = sheetStates.value.actionsSheet
        launchLatest("workflowRuns") {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        errorMessage = if (isRefresh) it.actionsSheet.errorMessage else null,
                    ),
                )
            }
            repository.getRepoWorkflowRunsPaged(
                owner = key.owner,
                repo = key.name,
                page = 1,
                workflowId = snapshot.workflowIdFilter,
                branch = snapshot.branchFilter,
                status = snapshot.statusFilter,
                event = snapshot.eventFilter,
                actor = snapshot.actorFilter,
            )
                .onSuccess { paged ->
                    if (repoKey.value != key || !sheetStates.value.actionsSheet.matchesFilters(snapshot)) {
                        return@onSuccess
                    }
                    sheetStates.update {
                        val deduped = paged.items.distinctBy { run -> run.id }.toImmutableList()
                        val updatedSelectedRun = it.actionsSheet.selectedRun?.let { current ->
                            deduped.firstOrNull { refreshed -> refreshed.id == current.id } ?: current
                        }
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                runs = deduped,
                                selectedRun = updatedSelectedRun,
                                isLoading = false,
                                isRefreshing = false,
                                hasLoaded = true,
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key || !sheetStates.value.actionsSheet.matchesFilters(snapshot)) {
                        return@onFailure
                    }
                    sheetStates.update {
                        val sheet = it.actionsSheet
                        val (hasMore, errorMessage) = resolvePagedSheetFailure(
                            isRefresh,
                            sheet.hasMore,
                            sheet.runs.isNotEmpty(),
                            sheet.errorMessage,
                            error,
                        )
                        it.copy(
                            actionsSheet = sheet.copy(
                                isLoading = false,
                                isRefreshing = false,
                                hasMore = hasMore,
                                isLoadingMore = false,
                                errorMessage = errorMessage,
                            ),
                        )
                    }
                }
        }
    }

    fun loadMoreWorkflowRuns() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.actionsSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        launchLatest("workflowRunsMore") {
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(isLoadingMore = true))
            }
            repository.getRepoWorkflowRunsPaged(
                owner = key.owner,
                repo = key.name,
                page = nextPage,
                workflowId = current.workflowIdFilter,
                branch = current.branchFilter,
                status = current.statusFilter,
                event = current.eventFilter,
                actor = current.actorFilter,
            )
                .onSuccess { paged ->
                    if (repoKey.value != key || !sheetStates.value.actionsSheet.matchesFilters(current)) {
                        return@onSuccess
                    }
                    sheetStates.update { sheet ->
                        val existingIds = sheet.actionsSheet.runs.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        val combined = (sheet.actionsSheet.runs + appended).toImmutableList()
                        val updatedSelectedRun = sheet.actionsSheet.selectedRun?.let { selected ->
                            combined.firstOrNull { refreshed -> refreshed.id == selected.id } ?: selected
                        }
                        sheet.copy(
                            actionsSheet = sheet.actionsSheet.copy(
                                runs = combined,
                                selectedRun = updatedSelectedRun,
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                            ),
                        )
                    }
                }
                .onFailure {
                    if (repoKey.value != key || !sheetStates.value.actionsSheet.matchesFilters(current)) {
                        return@onFailure
                    }
                    sheetStates.update {
                        it.copy(actionsSheet = it.actionsSheet.copy(isLoadingMore = false))
                    }
                }
        }
    }

    fun cancelWorkflowRun(run: WorkflowRunItem, onResult: (Result<Unit>) -> Unit = {}) {
        performWorkflowRunAction(run, onResult) { owner, repo, runId ->
            repository.cancelWorkflowRun(owner, repo, runId)
        }
    }

    fun rerunWorkflowRun(run: WorkflowRunItem, onResult: (Result<Unit>) -> Unit = {}) {
        performWorkflowRunAction(run, onResult) { owner, repo, runId ->
            repository.rerunWorkflowRun(owner, repo, runId)
        }
    }

    fun rerunWorkflowFailedJobs(run: WorkflowRunItem, onResult: (Result<Unit>) -> Unit = {}) {
        performWorkflowRunAction(run, onResult) { owner, repo, runId ->
            repository.rerunWorkflowFailedJobs(owner, repo, runId)
        }
    }

    private fun performWorkflowRunAction(
        run: WorkflowRunItem,
        onResult: (Result<Unit>) -> Unit,
        action: suspend (owner: String, repo: String, runId: Long) -> Result<Unit>,
    ) {
        val key = repoKey.value ?: return
        val runId = run.id.toLongOrNull()
        if (runId == null) {
            onResult(Result.failure(IllegalArgumentException("Invalid workflow run ID.")))
            return
        }
        if (sheetStates.value.actionsSheet.isPerformingRunAction) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        isPerformingRunAction = true,
                        activeRunActionId = run.id,
                    ),
                )
            }
            val result = action(key.owner, key.name, runId)
            if (repoKey.value != key) return@launch
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        isPerformingRunAction = false,
                        activeRunActionId = null,
                    ),
                )
            }
            result.onSuccess {
                loadWorkflowRuns()
                if (sheetStates.value.actionsSheet.selectedRun?.id == run.id) {
                    openWorkflowRun(run)
                }
            }
            onResult(result)
        }
    }

    fun openDispatchWorkflowSheet() {
        val currentActions = sheetStates.value.actionsSheet
        val cachedBranches = sheetStates.value.branchSheet.branches
        val initialBranches = if (currentActions.dispatchBranches.isNotEmpty()) {
            currentActions.dispatchBranches
        } else {
            cachedBranches
        }
        sheetStates.update {
            it.copy(
                actionsSheet = currentActions.copy(
                    isDispatchSheetOpen = true,
                    workflowsError = null,
                    dispatchBranches = initialBranches,
                ),
            )
        }
        if (currentActions.workflows.isEmpty() && !currentActions.isLoadingWorkflows) {
            loadRepoWorkflows()
        }
        if (initialBranches.isEmpty() && !currentActions.isLoadingDispatchBranches) {
            loadDispatchBranches()
        }
    }

    fun dismissDispatchWorkflowSheet() {
        if (sheetStates.value.actionsSheet.isDispatchingWorkflow) return
        sheetStates.update {
            it.copy(actionsSheet = it.actionsSheet.copy(isDispatchSheetOpen = false))
        }
    }

    fun loadRepoWorkflows(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    actionsSheet = it.actionsSheet.copy(
                        isLoadingWorkflows = !isRefresh,
                        isRefreshing = isRefresh,
                        workflowsError = if (isRefresh) it.actionsSheet.workflowsError else null,
                    ),
                )
            }
            repository.getRepoWorkflows(key.owner, key.name)
                .onSuccess { workflows ->
                    if (repoKey.value != key) return@onSuccess
                    val activeFirst = workflows
                        .filter { it.state.equals("active", ignoreCase = true) }
                        .ifEmpty { workflows }
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                workflows = activeFirst.toImmutableList(),
                                isLoadingWorkflows = false,
                                isRefreshing = false,
                                workflowsError = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                isLoadingWorkflows = false,
                                isRefreshing = false,
                                workflowsError = if (isRefresh && it.actionsSheet.workflows.isNotEmpty()) {
                                    it.actionsSheet.workflowsError
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                            ),
                        )
                    }
                }
        }
    }

    private fun loadDispatchBranches() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(isLoadingDispatchBranches = true))
            }
            repository.getRepoBranches(key.owner, key.name)
                .onSuccess { branches ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update {
                        it.copy(
                            actionsSheet = it.actionsSheet.copy(
                                dispatchBranches = branches.toImmutableList(),
                                isLoadingDispatchBranches = false,
                            ),
                        )
                    }
                }
                .onFailure {
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(actionsSheet = it.actionsSheet.copy(isLoadingDispatchBranches = false))
                    }
                }
        }
    }

    fun dispatchWorkflow(workflowId: Long, ref: String, onResult: (Result<Unit>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val cleanRef = ref.trim()
        if (cleanRef.isBlank() || sheetStates.value.actionsSheet.isDispatchingWorkflow) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(actionsSheet = it.actionsSheet.copy(isDispatchingWorkflow = true))
            }
            val result = repository.dispatchWorkflow(
                owner = key.owner,
                repo = key.name,
                workflowId = workflowId,
                ref = cleanRef,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess {
                sheetStates.update {
                    it.copy(
                        actionsSheet = it.actionsSheet.copy(
                            isDispatchingWorkflow = false,
                            isDispatchSheetOpen = false,
                        ),
                    )
                }
                loadWorkflowRuns()
            }.onFailure {
                sheetStates.update {
                    it.copy(actionsSheet = it.actionsSheet.copy(isDispatchingWorkflow = false))
                }
            }
            onResult(result)
        }
    }

    // --- Releases Sheet ---

    fun openReleasesSheet(highlightTag: String? = null, releaseId: Long? = null, selectLatest: Boolean = false) {
        val current = sheetStates.value.releasesSheet
        val effectiveTag = highlightTag ?: current.highlightedTag
        val matchedExisting = releaseId?.let { targetId ->
            current.releases.firstOrNull { it.id == targetId.toString() }
        }
        val latestExisting = if (selectLatest && releaseId == null) {
            current.releases.firstOrNull { !it.isDraft && !it.isPrerelease }
                ?: current.releases.firstOrNull { !it.isDraft }
        } else {
            null
        }
        val shouldDeferSelectLatest = selectLatest && releaseId == null && latestExisting == null
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.RELEASES,
                releasesSheet = current.copy(
                    highlightedTag = latestExisting?.tagName ?: effectiveTag,
                    pendingReleaseId = if (matchedExisting != null) null else releaseId,
                    selectLatestPending = shouldDeferSelectLatest,
                    autoSelectedLatestReleaseId = latestExisting?.id ?: current.autoSelectedLatestReleaseId,
                    selectedRelease = matchedExisting ?: latestExisting ?: current.selectedRelease,
                    releases = prioritizeReleaseByTag(current.releases, effectiveTag).toImmutableList(),
                    isLoading = if (releaseId != null && matchedExisting == null) true else current.isLoading,
                    errorMessage = null,
                ),
            )
        }
        if (releaseId != null && matchedExisting == null) {
            loadReleaseById(releaseId)
        } else if (current.releases.isEmpty() && !current.isLoading) {
            loadReleases()
        }
    }

    private fun loadReleaseById(releaseId: Long) {
        val key = repoKey.value ?: return
        launchLatest("release_by_id") {
            repository.getRepoReleaseById(key.owner, key.name, releaseId)
                .onSuccess { release ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update { sheet ->
                        val existing = sheet.releasesSheet.releases
                        val updatedList = if (existing.any { it.id == release.id }) {
                            existing
                        } else {
                            (listOf(release) + existing).toImmutableList()
                        }
                        sheet.copy(
                            releasesSheet = sheet.releasesSheet.copy(
                                releases = updatedList,
                                selectedRelease = release,
                                highlightedTag = release.tagName,
                                pendingReleaseId = null,
                                isLoading = false,
                                errorMessage = null,
                            ),
                        )
                    }
                    // Warm the list behind it without blocking detail rendering
                    if (sheetStates.value.releasesSheet.releases.size <= 1) {
                        loadReleases()
                    }
                }
                .onFailure {
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update { sheet ->
                        sheet.copy(
                            releasesSheet = sheet.releasesSheet.copy(
                                pendingReleaseId = null,
                                isLoading = false,
                            ),
                        )
                    }
                    loadReleases()
                }
        }
    }

    fun dismissReleasesSheet() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.RELEASES) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
                releasesSheet = it.releasesSheet.copy(
                    highlightedTag = null,
                    pendingReleaseId = null,
                    selectLatestPending = false,
                    autoSelectedLatestReleaseId = null,
                    selectedRelease = null,
                    isComposerOpen = false,
                    editingRelease = null,
                ),
            )
        }
    }

    fun openReleaseDetail(release: ReleaseItem) {
        sheetStates.update {
            it.copy(releasesSheet = it.releasesSheet.copy(selectedRelease = release))
        }
    }

    fun dismissReleaseDetail() {
        sheetStates.update {
            it.copy(releasesSheet = it.releasesSheet.copy(selectedRelease = null))
        }
    }

    fun openReleaseComposer(editing: ReleaseItem? = null) {
        sheetStates.update {
            it.copy(
                releasesSheet = it.releasesSheet.copy(
                    isComposerOpen = true,
                    editingRelease = editing,
                ),
            )
        }
    }

    fun dismissReleaseComposer() {
        if (sheetStates.value.releasesSheet.isSavingRelease) return
        sheetStates.update {
            it.copy(
                releasesSheet = it.releasesSheet.copy(
                    isComposerOpen = false,
                    editingRelease = null,
                ),
            )
        }
    }

    fun generateReleaseNotes(tagName: String, onResult: (Result<String>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val cleanTag = tagName.trim()
        if (cleanTag.isBlank() || sheetStates.value.releasesSheet.isGeneratingNotes) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isGeneratingNotes = true))
            }
            val result = repository.generateReleaseNotes(key.owner, key.name, cleanTag)
            if (repoKey.value != key) return@launch
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isGeneratingNotes = false))
            }
            onResult(result)
        }
    }

    fun createRelease(
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
        onResult: (Result<ReleaseItem>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanTag = tagName.trim()
        if (cleanTag.isBlank() || sheetStates.value.releasesSheet.isSavingRelease) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isSavingRelease = true))
            }
            val result = repository.createRelease(
                owner = key.owner,
                repo = key.name,
                tagName = cleanTag,
                name = name.trim().ifBlank { cleanTag },
                body = body.trim(),
                draft = draft,
                prerelease = prerelease,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess { created ->
                sheetStates.update { state ->
                    val updatedList = (listOf(created) + state.releasesSheet.releases.filterNot { it.id == created.id })
                        .toImmutableList()
                    state.copy(
                        releasesSheet = state.releasesSheet.copy(
                            releases = updatedList,
                            isSavingRelease = false,
                            isComposerOpen = false,
                            editingRelease = null,
                            selectedRelease = created,
                        ),
                    )
                }
            }.onFailure {
                sheetStates.update {
                    it.copy(releasesSheet = it.releasesSheet.copy(isSavingRelease = false))
                }
            }
            onResult(result)
        }
    }

    fun updateRelease(
        release: ReleaseItem,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
        onResult: (Result<ReleaseItem>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val releaseId = release.id.toLongOrNull()
        val cleanTag = tagName.trim()
        if (releaseId == null) {
            onResult(Result.failure(IllegalArgumentException("Invalid release ID")))
            return
        }
        if (cleanTag.isBlank() || sheetStates.value.releasesSheet.isSavingRelease) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isSavingRelease = true))
            }
            val result = repository.updateRelease(
                owner = key.owner,
                repo = key.name,
                releaseId = releaseId,
                tagName = cleanTag,
                name = name.trim().ifBlank { cleanTag },
                body = body.trim(),
                draft = draft,
                prerelease = prerelease,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess { updated ->
                sheetStates.update { state ->
                    val updatedList = state.releasesSheet.releases
                        .map { if (it.id == release.id || it.id == updated.id) updated else it }
                        .toImmutableList()
                    state.copy(
                        releasesSheet = state.releasesSheet.copy(
                            releases = updatedList,
                            isSavingRelease = false,
                            isComposerOpen = false,
                            editingRelease = null,
                            selectedRelease = if (state.releasesSheet.selectedRelease?.id == release.id) {
                                updated
                            } else {
                                state.releasesSheet.selectedRelease
                            },
                        ),
                    )
                }
            }.onFailure {
                sheetStates.update {
                    it.copy(releasesSheet = it.releasesSheet.copy(isSavingRelease = false))
                }
            }
            onResult(result)
        }
    }

    fun deleteRelease(release: ReleaseItem, onResult: (Result<Unit>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val releaseId = release.id.toLongOrNull()
        if (releaseId == null) {
            onResult(Result.failure(IllegalArgumentException("Invalid release ID")))
            return
        }
        if (sheetStates.value.releasesSheet.isDeletingRelease) return
        viewModelScope.launch {
            sheetStates.update {
                it.copy(releasesSheet = it.releasesSheet.copy(isDeletingRelease = true))
            }
            val result = repository.deleteRelease(
                owner = key.owner,
                repo = key.name,
                releaseId = releaseId,
            )
            if (repoKey.value != key) return@launch
            result.onSuccess {
                sheetStates.update { state ->
                    state.copy(
                        releasesSheet = state.releasesSheet.copy(
                            releases = state.releasesSheet.releases
                                .filterNot { it.id == release.id }
                                .toImmutableList(),
                            isDeletingRelease = false,
                            selectedRelease = if (state.releasesSheet.selectedRelease?.id == release.id) {
                                null
                            } else {
                                state.releasesSheet.selectedRelease
                            },
                        ),
                    )
                }
            }.onFailure {
                sheetStates.update {
                    it.copy(releasesSheet = it.releasesSheet.copy(isDeletingRelease = false))
                }
            }
            onResult(result)
        }
    }

    fun refreshReleases() {
        loadReleases(isRefresh = true)
    }

    fun loadReleases(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("releases") {
            sheetStates.update {
                it.copy(
                    releasesSheet = it.releasesSheet.copy(
                        isLoading = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = if (isRefresh) it.releasesSheet.errorMessage else null,
                    ),
                )
            }
            repository.getRepoReleasesPaged(key.owner, key.name, page = 1)
                .onSuccess { paged ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update { sheet ->
                        val ordered = prioritizeReleaseByTag(paged.items, sheet.releasesSheet.highlightedTag)
                        val autoLatest = if (sheet.releasesSheet.selectLatestPending &&
                            sheet.releasesSheet.selectedRelease == null
                        ) {
                            ordered.firstOrNull { !it.isDraft && !it.isPrerelease }
                                ?: ordered.firstOrNull { !it.isDraft }
                        } else {
                            null
                        }
                        sheet.copy(
                            releasesSheet = sheet.releasesSheet.copy(
                                releases = ordered.toImmutableList(),
                                selectedRelease = autoLatest ?: sheet.releasesSheet.selectedRelease,
                                highlightedTag = autoLatest?.tagName ?: sheet.releasesSheet.highlightedTag,
                                selectLatestPending = false,
                                autoSelectedLatestReleaseId =
                                autoLatest?.id ?: sheet.releasesSheet.autoSelectedLatestReleaseId,
                                isLoading = false,
                                isRefreshing = false,
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        val sheet = it.releasesSheet
                        val (hasMore, errorMessage) = resolvePagedSheetFailure(
                            isRefresh,
                            sheet.hasMore,
                            sheet.releases.isNotEmpty(),
                            sheet.errorMessage,
                            error,
                        )
                        it.copy(
                            releasesSheet = sheet.copy(
                                isLoading = false,
                                isRefreshing = false,
                                hasMore = hasMore,
                                isLoadingMore = false,
                                loadMoreError = null,
                                errorMessage = errorMessage,
                            ),
                        )
                    }
                }
        }
    }

    fun loadMoreReleases() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.releasesSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        viewModelScope.launch {
            sheetStates.update {
                it.copy(
                    releasesSheet = it.releasesSheet.copy(
                        isLoadingMore = true,
                        loadMoreError = null,
                    ),
                )
            }
            repository.getRepoReleasesPaged(key.owner, key.name, page = nextPage)
                .onSuccess { paged ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update { sheet ->
                        val existingIds = sheet.releasesSheet.releases.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        val combined = prioritizeReleaseByTag(
                            sheet.releasesSheet.releases + appended,
                            sheet.releasesSheet.highlightedTag,
                        )
                        sheet.copy(
                            releasesSheet = sheet.releasesSheet.copy(
                                releases = combined.toImmutableList(),
                                page = paged.page,
                                hasMore = paged.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            releasesSheet = it.releasesSheet.copy(
                                isLoadingMore = false,
                                loadMoreError = GitHubErrorFormatter.classify(error),
                            ),
                        )
                    }
                }
        }
    }

    private fun prioritizeReleaseByTag(releases: List<ReleaseItem>, tag: String?): List<ReleaseItem> {
        val target = tag?.trim()?.takeIf { it.isNotEmpty() } ?: return releases
        val idx = releases.indexOfFirst { it.tagName.equals(target, ignoreCase = true) }
        if (idx <= 0) return releases
        return buildList(releases.size) {
            add(releases[idx])
            releases.forEachIndexed { index, item ->
                if (index != idx) add(item)
            }
        }
    }

    // --- People Sheet (Contributors & Stargazers) ---

    fun openPeopleSheet(initialTab: Int = 0) {
        val current = sheetStates.value.peopleSheet
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.PEOPLE,
                peopleSheet = current.copy(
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
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.PEOPLE) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
            )
        }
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

    fun refreshPeople() {
        if (sheetStates.value.peopleSheet.selectedTab == 0) {
            loadContributors(isRefresh = true)
        } else {
            loadStargazers(isRefresh = true)
        }
    }

    fun loadContributors(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("contributors") {
            sheetStates.update {
                it.copy(
                    peopleSheet = it.peopleSheet.copy(
                        isLoadingContributors = !isRefresh,
                        isRefreshing = isRefresh,
                        errorMessage = if (isRefresh) it.peopleSheet.errorMessage else null,
                    ),
                )
            }
            val statsResult = repository.getRepoContributorStats(key.owner, key.name)
            if (repoKey.value != key) return@launchLatest
            statsResult.onSuccess { stats ->
                val mappedUsers = stats.map { contributor ->
                    UserSummary(
                        login = contributor.login,
                        name = "",
                        avatarUrl = contributor.avatarUrl,
                        bio = buildString {
                            append(contributor.contributions)
                            append(' ')
                            append(if (contributor.contributions == 1) "contribution" else "contributions")
                        },
                    )
                }
                sheetStates.update {
                    it.copy(
                        peopleSheet = it.peopleSheet.copy(
                            contributorStats = stats.toImmutableList(),
                            contributors = mappedUsers.toImmutableList(),
                            isLoadingContributors = false,
                            isRefreshing = false,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { statsError ->
                repository.getRepoContributors(key.owner, key.name)
                    .onSuccess { users ->
                        if (repoKey.value != key) return@onSuccess
                        sheetStates.update {
                            it.copy(
                                peopleSheet = it.peopleSheet.copy(
                                    contributors = users.toImmutableList(),
                                    isLoadingContributors = false,
                                    isRefreshing = false,
                                    errorMessage = null,
                                ),
                            )
                        }
                    }
                    .onFailure { fallbackError ->
                        if (repoKey.value != key) return@onFailure
                        sheetStates.update {
                            it.copy(
                                peopleSheet = it.peopleSheet.copy(
                                    isLoadingContributors = false,
                                    isRefreshing = false,
                                    errorMessage = if (isRefresh && it.peopleSheet.contributors.isNotEmpty()) {
                                        it.peopleSheet.errorMessage
                                    } else {
                                        GitHubErrorFormatter.classify(fallbackError)
                                    },
                                ),
                            )
                        }
                    }
            }
        }
    }

    fun loadStargazers(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("stargazers") {
            sheetStates.update {
                it.copy(
                    peopleSheet = it.peopleSheet.copy(
                        isLoadingStargazers = !isRefresh,
                        isRefreshing = isRefresh,
                        errorMessage = if (isRefresh) it.peopleSheet.errorMessage else null,
                    ),
                )
            }
            repository.getRepoStargazers(key.owner, key.name)
                .onSuccess { users ->
                    if (repoKey.value != key) return@onSuccess
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                stargazers = users.toImmutableList(),
                                isLoadingStargazers = false,
                                isRefreshing = false,
                                errorMessage = null,
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    sheetStates.update {
                        it.copy(
                            peopleSheet = it.peopleSheet.copy(
                                isLoadingStargazers = false,
                                isRefreshing = false,
                                errorMessage = if (isRefresh && it.peopleSheet.stargazers.isNotEmpty()) {
                                    it.peopleSheet.errorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                            ),
                        )
                    }
                }
        }
    }

    // --- Forks Sheet ---

    fun openForksSheet() {
        val current = sheetStates.value.forksSheet
        sheetStates.update {
            it.copy(
                activeSubpage = RepoActiveSubpage.FORKS,
                forksSheet = current.copy(errorMessage = null),
            )
        }
        if (!current.hasLoaded && !current.isLoading) {
            loadForks(current.selectedSort)
        }
    }

    fun dismissForksSheet() {
        sheetStates.update {
            it.copy(
                activeSubpage = if (it.activeSubpage == RepoActiveSubpage.FORKS) {
                    RepoActiveSubpage.NONE
                } else {
                    it.activeSubpage
                },
            )
        }
    }

    fun selectForksSort(sort: RepoForksSort) {
        val key = repoKey.value ?: return
        val current = sheetStates.value.forksSheet
        if (sort == current.selectedSort && (current.hasLoaded || current.isLoading)) return
        slotJobs.remove("forks")?.cancel()
        val cacheKey = ForksCacheKey(
            owner = key.owner.lowercase(),
            repo = key.name.lowercase(),
            sort = sort,
        )
        val cached = forksCache[cacheKey]
        if (cached != null) {
            val isFresh = (System.currentTimeMillis() - cached.timestampMs) < FORKS_CACHE_TTL_MS
            sheetStates.update {
                it.copy(
                    forksSheet = RepoForksSheetState(
                        selectedSort = sort,
                        forks = cached.items,
                        isLoading = false,
                        isLoadingMore = false,
                        hasLoaded = true,
                        page = cached.page,
                        hasMore = cached.hasMore,
                        errorMessage = null,
                    ),
                )
            }
            if (!isFresh) {
                fetchForks(sort = sort, keepExistingItems = true)
            }
            return
        }
        sheetStates.update {
            it.copy(
                forksSheet = RepoForksSheetState(
                    selectedSort = sort,
                    isLoading = true,
                ),
            )
        }
        fetchForks(sort = sort, keepExistingItems = false)
    }

    fun refreshForks() {
        val sort = sheetStates.value.forksSheet.selectedSort
        fetchForks(sort = sort, keepExistingItems = true, isRefresh = true)
    }

    fun loadForks(sort: RepoForksSort = sheetStates.value.forksSheet.selectedSort) {
        val current = sheetStates.value.forksSheet
        val keepExisting = current.selectedSort == sort && current.forks.isNotEmpty()
        fetchForks(sort = sort, keepExistingItems = keepExisting, isRefresh = false)
    }

    private fun fetchForks(sort: RepoForksSort, keepExistingItems: Boolean, isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        val cacheKey = ForksCacheKey(
            owner = key.owner.lowercase(),
            repo = key.name.lowercase(),
            sort = sort,
        )
        launchLatest("forks") {
            sheetStates.update {
                it.copy(
                    forksSheet = it.forksSheet.copy(
                        selectedSort = sort,
                        isLoading = !keepExistingItems && !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = if (isRefresh) it.forksSheet.errorMessage else null,
                    ),
                )
            }
            repository.getRepoForksPaged(
                owner = key.owner,
                repo = key.name,
                sort = sort.apiValue,
                page = 1,
            ).onSuccess { paged ->
                val items = paged.items.toImmutableList()
                forksCache[cacheKey] = ForksCacheEntry(
                    items = items,
                    page = paged.page,
                    hasMore = paged.hasNextPage,
                    timestampMs = System.currentTimeMillis(),
                )
                if (repoKey.value != key || sheetStates.value.forksSheet.selectedSort != sort) {
                    return@onSuccess
                }
                sheetStates.update {
                    it.copy(
                        forksSheet = it.forksSheet.copy(
                            forks = items,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            loadMoreError = null,
                            hasLoaded = true,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key || sheetStates.value.forksSheet.selectedSort != sort) {
                    return@onFailure
                }
                sheetStates.update {
                    it.copy(
                        forksSheet = it.forksSheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = if ((keepExistingItems || isRefresh) && it.forksSheet.forks.isNotEmpty()) {
                                it.forksSheet.errorMessage
                            } else {
                                GitHubErrorFormatter.classify(error)
                            },
                        ),
                    )
                }
            }
        }
    }

    fun loadMoreForks() {
        val key = repoKey.value ?: return
        val current = sheetStates.value.forksSheet
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val sort = current.selectedSort
        val nextPage = current.page + 1
        val cacheKey = ForksCacheKey(
            owner = key.owner.lowercase(),
            repo = key.name.lowercase(),
            sort = sort,
        )
        launchLatest("forks") {
            sheetStates.update {
                it.copy(forksSheet = it.forksSheet.copy(isLoadingMore = true, loadMoreError = null))
            }
            repository.getRepoForksPaged(
                owner = key.owner,
                repo = key.name,
                sort = sort.apiValue,
                page = nextPage,
            ).onSuccess { paged ->
                if (repoKey.value != key || sheetStates.value.forksSheet.selectedSort != sort) {
                    return@onSuccess
                }
                var updatedItems: ImmutableList<RepoSummary> = persistentListOf()
                sheetStates.update { sheet ->
                    val existingKeys = sheet.forksSheet.forks.mapTo(HashSet()) {
                        it.fullName.lowercase()
                    }
                    val appended = paged.items.filterNot { it.fullName.lowercase() in existingKeys }
                    updatedItems = (sheet.forksSheet.forks + appended).toImmutableList()
                    sheet.copy(
                        forksSheet = sheet.forksSheet.copy(
                            forks = updatedItems,
                            isLoadingMore = false,
                            loadMoreError = null,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                        ),
                    )
                }
                val existingTimestamp = forksCache[cacheKey]?.timestampMs ?: System.currentTimeMillis()
                forksCache[cacheKey] = ForksCacheEntry(
                    items = updatedItems,
                    page = paged.page,
                    hasMore = paged.hasNextPage,
                    timestampMs = existingTimestamp,
                )
            }.onFailure { error ->
                if (repoKey.value != key || sheetStates.value.forksSheet.selectedSort != sort) {
                    return@onFailure
                }
                sheetStates.update {
                    it.copy(
                        forksSheet = it.forksSheet.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
                        ),
                    )
                }
            }
        }
    }

    private data class PullRequestsPage(
        val pullRequests: ImmutableList<PullRequestDetail>,
        val commentCounts: ImmutableMap<Int, Int>,
        val page: Int,
        val hasNextPage: Boolean,
    )

    private fun resolvePagedSheetFailure(
        isRefresh: Boolean,
        currentHasMore: Boolean,
        hasExistingItems: Boolean,
        currentError: GitHubError?,
        error: Throwable,
    ): Pair<Boolean, GitHubError?> = (if (isRefresh) currentHasMore else false) to
        if (isRefresh && hasExistingItems) currentError else GitHubErrorFormatter.classify(error)

    private companion object {
        const val FORKS_CACHE_TTL_MS = 2 * 60 * 1000L
    }
}
