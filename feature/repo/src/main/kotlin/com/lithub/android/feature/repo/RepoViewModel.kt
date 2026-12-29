package com.lithub.android.feature.repo

import androidx.annotation.StringRes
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
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PagedResult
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
import com.lithub.android.core.model.WorkflowDispatchInput
import com.lithub.android.core.model.WorkflowDispatchInputType
import com.lithub.android.core.model.WorkflowDispatchMalformedReason
import com.lithub.android.core.model.WorkflowDispatchParseResult
import com.lithub.android.core.model.WorkflowDispatchParser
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
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import timber.log.Timber
import javax.inject.Inject
import com.lithub.android.core.designsystem.R as DesignSystemR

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

enum class RepoForksSort(
    val apiValue: String,
    @param:StringRes val labelRes: Int,
) {
    NEWEST("newest", R.string.repo_forks_sort_newest),
    STARGAZERS("stargazers", R.string.repo_forks_sort_stars),
    OLDEST("oldest", R.string.repo_forks_sort_oldest),
}

@Immutable
data class DispatchWorkflowInputsState(
    val workflowPath: String = "",
    val ref: String = "",
    val isLoading: Boolean = false,
    val loadError: GitHubError? = null,
    val parseError: WorkflowDispatchMalformedReason? = null,
    val hasWorkflowDispatchTrigger: Boolean = true,
    val inputs: ImmutableList<WorkflowDispatchInput> = persistentListOf(),
    val truncatedCount: Int = 0,
    val environments: ImmutableList<String> = persistentListOf(),
    val isLoadingEnvironments: Boolean = false,
    val hasLoadedEnvironments: Boolean = false,
)

@Immutable
data class RepoActionsSheetState(
    val runs: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: GitHubError? = null,
    val selectedRun: WorkflowRunItem? = null,
    val selectedAttemptNumber: Int? = null,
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
    val dispatchInputsState: DispatchWorkflowInputsState = DispatchWorkflowInputsState(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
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
        get() =
            workflowIdFilter != null ||
                !branchFilter.isNullOrBlank() ||
                !statusFilter.isNullOrBlank() ||
                !eventFilter.isNullOrBlank() ||
                !actorFilter.isNullOrBlank()

    internal fun matchesFilters(other: RepoActionsSheetState): Boolean =
        workflowIdFilter == other.workflowIdFilter &&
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

enum class RepoIssueSort(
    @param:StringRes val labelRes: Int,
    val apiValue: String,
) {
    UPDATED(labelRes = R.string.repo_sort_updated, apiValue = "updated"),
    CREATED(labelRes = R.string.repo_sort_newest, apiValue = "created"),
    COMMENTS(labelRes = R.string.repo_sort_comments, apiValue = "comments"),
}

enum class IssueComposerTriageKind(
    @param:StringRes val titleRes: Int,
) {
    LABELS(DesignSystemR.string.designsystem_triage_title_labels),
    ASSIGNEES(DesignSystemR.string.designsystem_triage_title_assignees),
    MILESTONE(DesignSystemR.string.designsystem_triage_title_milestone),
}

@Immutable
data class RepoIssuesSheetState(
    val filterState: String = "open", // "open" | "closed"
    val omitStateInSearch: Boolean = false,
    val initialFiltersExpanded: Boolean = false,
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
    val templateLoadError: GitHubError? = null,
    val pinnedIssues: ImmutableList<IssueSummary> = persistentListOf(),
    val issues: ImmutableList<IssueSummary> = persistentListOf(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val isComposerOpen: Boolean = false,
    val composerLaunchRequestId: Int = 0,
    val composerPreferChooser: Boolean = false,
    val composerInitialTitle: String? = null,
    val composerInitialBody: String? = null,
    val composerInitialLabels: ImmutableList<String> = persistentListOf(),
    val composerInitialTemplate: String? = null,
    val composerInitialAssignees: ImmutableList<String> = persistentListOf(),
    val composerInitialMilestone: String? = null,
    val isCreatingIssue: Boolean = false,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
) {
    val hasActiveFilters: Boolean
        get() =
            hasActiveWorkItemFilters(
                searchQuery = "",
                labelFilter = labelFilter,
                authorFilter = authorFilter,
                sortOption = sortOption,
            )
}

@Immutable
data class RepoPullRequestsSheetState(
    val filterState: String = "open", // "open" | "closed"
    val omitStateInSearch: Boolean = false,
    val initialFiltersExpanded: Boolean = false,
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
        get() =
            hasActiveWorkItemFilters(
                searchQuery = "",
                labelFilter = labelFilter,
                authorFilter = authorFilter,
                sortOption = sortOption,
            )
}

private fun hasActiveWorkItemFilters(
    searchQuery: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
): Boolean =
    searchQuery.isNotBlank() ||
        !labelFilter.isNullOrBlank() ||
        !authorFilter.isNullOrBlank() ||
        sortOption != RepoIssueSort.UPDATED

private data class WorkItemFilterSnapshot(
    val filterState: String,
    val omitStateInSearch: Boolean = false,
    val searchQuery: String,
    val labelFilter: String?,
    val authorFilter: String?,
    val sortOption: RepoIssueSort,
) {
    val hasActiveFilters: Boolean
        get() =
            hasActiveWorkItemFilters(
                searchQuery = searchQuery,
                labelFilter = labelFilter,
                authorFilter = authorFilter,
                sortOption = sortOption,
            )
}

private fun RepoIssuesSheetState.filterSnapshot(searchQuery: String): WorkItemFilterSnapshot =
    WorkItemFilterSnapshot(
        filterState = filterState,
        omitStateInSearch = omitStateInSearch,
        searchQuery = searchQuery,
        labelFilter = labelFilter,
        authorFilter = authorFilter,
        sortOption = sortOption,
    )

private fun RepoPullRequestsSheetState.filterSnapshot(searchQuery: String): WorkItemFilterSnapshot =
    WorkItemFilterSnapshot(
        filterState = filterState,
        omitStateInSearch = omitStateInSearch,
        searchQuery = searchQuery,
        labelFilter = labelFilter,
        authorFilter = authorFilter,
        sortOption = sortOption,
    )

@Immutable
data class RepoCommitsSheetState(
    val loadedBranch: String? = null,
    val pathFilter: String? = null,
    val rawRefAndPath: String? = null,
    val fallbackExternalUrl: String? = null,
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
    val branchesError: GitHubError? = null,
    val tags: ImmutableList<RepoBranchItem> = persistentListOf(),
    val tagsError: GitHubError? = null,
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
    val selectLatestPending: Boolean = false,
    val autoSelectedLatestReleaseId: String? = null,
    val autoSelectedTagReleaseId: String? = null,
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
data class RepoIdentity(
    val owner: String,
    val name: String,
)

@Immutable
data class RepoSubpageBackState(
    val hasSelectedCommit: Boolean = false,
    val isIssueComposerOpen: Boolean = false,
    val isPrComposerOpen: Boolean = false,
    val hasSelectedCodeFile: Boolean = false,
    val codeCurrentPath: String = "",
    val codeResolvedInitialPath: String? = null,
    val hasSelectedActionJob: Boolean = false,
    val hasSelectedActionRun: Boolean = false,
    val isReleaseComposerOpen: Boolean = false,
    val selectedReleaseId: String? = null,
    val autoSelectedLatestReleaseId: String? = null,
    val autoSelectedTagReleaseId: String? = null,
)

@Immutable
data class RepoOverviewUiState(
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
    val isForking: Boolean = false,
    val extraForks: Int = 0,
    val hasForked: Boolean = false,
    val activePullRequests: ImmutableList<PullRequestDetail> = persistentListOf(),
    val workflowRuns: ImmutableList<WorkflowRunItem> = persistentListOf(),
    val canManageActions: Boolean = false,
    val canManageSettings: Boolean = false,
    val canTriageIssues: Boolean = false,
    val topics: ImmutableList<String> = persistentListOf(),
    val isUpdatingTopics: Boolean = false,
    val transientNotice: String? = null,
) {
    val effectiveForksCount: Int
        get() = (repo?.forksCount ?: 0) + extraForks

    val effectiveReadme: String
        get() =
            when {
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
        get() =
            when {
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
    private val endpointProvider: GitHubEndpointProvider = GitHubEndpointProvider.Default,
) : ViewModel(viewModelScope) {
    @Inject
    constructor(
        repository: LitHubRepository,
        authRepository: AuthRepository,
        downloadController: FileDownloadController,
        endpointProvider: GitHubEndpointProvider,
    ) : this(
        repository = repository,
        authRepository = authRepository,
        downloadController = downloadController,
        viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        endpointProvider = endpointProvider,
    )

    val downloadsByUrl: StateFlow<ImmutableMap<String, DownloadTask>> =
        downloadController
            .observeDownloads()
            .map { tasks ->
                buildMap {
                    tasks.forEach { task ->
                        if (!containsKey(task.url)) {
                            put(task.url, task)
                        }
                    }
                }.toImmutableMap()
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = persistentMapOf(),
            )

    private data class RepoKey(
        val owner: String,
        val name: String,
    )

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

    private data class ForksCacheKey(
        val owner: String,
        val repo: String,
        val sort: RepoForksSort,
    )

    private data class ForksCacheEntry(
        val items: ImmutableList<RepoSummary>,
        val page: Int,
        val hasMore: Boolean,
        val timestampMs: Long,
    )

    private val repoKey = MutableStateFlow<RepoKey?>(null)
    private val isFetching = MutableStateFlow(true)
    private val localOverrides = MutableStateFlow(LocalOverrides())

    private val _activeSubpage = MutableStateFlow(RepoActiveSubpage.NONE)
    val activeSubpage: StateFlow<RepoActiveSubpage> = _activeSubpage.asStateFlow()

    private val _starSheetState = MutableStateFlow(RepoStarListsSheetState())
    val starSheetState: StateFlow<RepoStarListsSheetState> = _starSheetState.asStateFlow()

    private val _codeBrowserState = MutableStateFlow(RepoCodeBrowserState())
    val codeBrowserState: StateFlow<RepoCodeBrowserState> = _codeBrowserState.asStateFlow()

    private val _branchSheetState = MutableStateFlow(RepoBranchSheetState())
    val branchSheetState: StateFlow<RepoBranchSheetState> = _branchSheetState.asStateFlow()

    private val _issuesState = MutableStateFlow(RepoIssuesSheetState())
    val issuesState: StateFlow<RepoIssuesSheetState> = _issuesState.asStateFlow()

    private val _issuesSearchQuery = MutableStateFlow("")
    val issuesSearchQuery: StateFlow<String> = _issuesSearchQuery.asStateFlow()

    private val _pullRequestsState = MutableStateFlow(RepoPullRequestsSheetState())
    val pullRequestsState: StateFlow<RepoPullRequestsSheetState> = _pullRequestsState.asStateFlow()

    private val _pullRequestsSearchQuery = MutableStateFlow("")
    val pullRequestsSearchQuery: StateFlow<String> = _pullRequestsSearchQuery.asStateFlow()

    private val _commitsState = MutableStateFlow(RepoCommitsSheetState())
    val commitsState: StateFlow<RepoCommitsSheetState> = _commitsState.asStateFlow()

    private val _compareState = MutableStateFlow(RepoCompareSheetState())
    val compareState: StateFlow<RepoCompareSheetState> = _compareState.asStateFlow()

    private val _actionsState = MutableStateFlow(RepoActionsSheetState())
    val actionsState: StateFlow<RepoActionsSheetState> = _actionsState.asStateFlow()
    private var pendingActionsWorkflowFile: String? = null

    private val _releasesState = MutableStateFlow(RepoReleasesSheetState())
    val releasesState: StateFlow<RepoReleasesSheetState> = _releasesState.asStateFlow()

    private val _peopleState = MutableStateFlow(RepoPeopleSheetState())
    val peopleState: StateFlow<RepoPeopleSheetState> = _peopleState.asStateFlow()

    private val _forksState = MutableStateFlow(RepoForksSheetState())
    val forksState: StateFlow<RepoForksSheetState> = _forksState.asStateFlow()

    val repoIdentity: StateFlow<RepoIdentity?> =
        repoKey
            .map { key -> key?.let { RepoIdentity(owner = it.owner, name = it.name) } }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null,
            )

    private data class CodeBackNavSlice(
        val hasSelectedFile: Boolean,
        val currentPath: String,
        val resolvedInitialPath: String?,
    )

    private data class ActionsBackNavSlice(
        val hasSelectedJob: Boolean,
        val hasSelectedRun: Boolean,
    )

    private data class ReleasesBackNavSlice(
        val isComposerOpen: Boolean,
        val selectedReleaseId: String?,
        val autoSelectedLatestReleaseId: String?,
        val autoSelectedTagReleaseId: String?,
    )

    val subpageBackState: StateFlow<RepoSubpageBackState> =
        combine(
            combine(
                _commitsState.map { it.selectedCommitSha != null }.distinctUntilChanged(),
                _issuesState.map { it.isComposerOpen }.distinctUntilChanged(),
                _pullRequestsState.map { it.isComposerOpen }.distinctUntilChanged(),
            ) { hasSelectedCommit, isIssueComposerOpen, isPrComposerOpen ->
                Triple(hasSelectedCommit, isIssueComposerOpen, isPrComposerOpen)
            },
            _codeBrowserState
                .map {
                    CodeBackNavSlice(
                        hasSelectedFile = it.selectedFile != null,
                        currentPath = it.currentPath,
                        resolvedInitialPath = it.resolvedInitialPath,
                    )
                }.distinctUntilChanged(),
            _actionsState
                .map {
                    ActionsBackNavSlice(
                        hasSelectedJob = it.selectedJob != null,
                        hasSelectedRun = it.selectedRun != null,
                    )
                }.distinctUntilChanged(),
            _releasesState
                .map {
                    ReleasesBackNavSlice(
                        isComposerOpen = it.isComposerOpen,
                        selectedReleaseId = it.selectedRelease?.id,
                        autoSelectedLatestReleaseId = it.autoSelectedLatestReleaseId,
                        autoSelectedTagReleaseId = it.autoSelectedTagReleaseId,
                    )
                }.distinctUntilChanged(),
        ) { (hasSelectedCommit, isIssueComposerOpen, isPrComposerOpen), codeSlice, actionsSlice, releasesSlice ->
            RepoSubpageBackState(
                hasSelectedCommit = hasSelectedCommit,
                isIssueComposerOpen = isIssueComposerOpen,
                isPrComposerOpen = isPrComposerOpen,
                hasSelectedCodeFile = codeSlice.hasSelectedFile,
                codeCurrentPath = codeSlice.currentPath,
                codeResolvedInitialPath = codeSlice.resolvedInitialPath,
                hasSelectedActionJob = actionsSlice.hasSelectedJob,
                hasSelectedActionRun = actionsSlice.hasSelectedRun,
                isReleaseComposerOpen = releasesSlice.isComposerOpen,
                selectedReleaseId = releasesSlice.selectedReleaseId,
                autoSelectedLatestReleaseId = releasesSlice.autoSelectedLatestReleaseId,
                autoSelectedTagReleaseId = releasesSlice.autoSelectedTagReleaseId,
            )
        }.distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = RepoSubpageBackState(),
            )

    private var loadRepoJob: Job? = null
    private var repoLabelsLoadJob: Job? = null
    private var dispatchInputsLoadJob: Job? = null
    private var dispatchEnvironmentsLoadJob: Job? = null
    private var labelsLoadedForKey: RepoKey? = null
    private val slotJobs = mutableMapOf<String, Job>()
    private val codeFileCache = mutableMapOf<String, CodeFile>()
    private val directoryCache = mutableMapOf<String, ImmutableList<RepoContentItem>>()
    private val forksCache = mutableMapOf<ForksCacheKey, ForksCacheEntry>()
    private var codeBrowserRequestId = 0L
    private var compareBaseWasImplicit = false

    private val autocompleteController =
        ComposerAutocompleteController(
            repository = repository,
            scope = viewModelScope,
        )

    val savedReplies: StateFlow<List<SavedReply>> =
        repository
            .observeSavedReplies()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    val composerAutocomplete: StateFlow<ComposerAutocompleteUiState> = autocompleteController.state

    init {
        viewModelScope.launch {
            combine(
                _issuesState.map { it.issues }.distinctUntilChanged(),
                _pullRequestsState.map { it.pullRequests }.distinctUntilChanged(),
            ) { issues, prs -> issues to prs }
                .collect { (issues, prs) ->
                    autocompleteController.seedReferences(issues = issues, pullRequests = prs)
                }
        }
        viewModelScope.launch {
            runCatching { repository.observeOfflineActionQueuedEvents() }
                .getOrElse { emptyFlow() }
                .collect { event ->
                    val activeKey = repoKey.value ?: return@collect
                    if (event.actionType == OfflinePendingAction.ACTION_STAR_REPO &&
                        event.targetKey.equals("${activeKey.owner}/${activeKey.name}", ignoreCase = true)
                    ) {
                        localOverrides.update {
                            it.copy(transientNotice = formatQueuedStarMessage(isTimeout = event.isTimeout))
                        }
                    }
                }
        }
        viewModelScope.launch {
            _activeSubpage.collect { subpage ->
                if (subpage == RepoActiveSubpage.NONE) {
                    hydratePendingDefaultBranchReadmeIfNeeded()
                }
            }
        }
    }

    private fun formatQueuedStarMessage(isTimeout: Boolean): String =
        if (isTimeout) {
            "Request timed out — star change queued for sync"
        } else {
            "Offline — star change queued and will sync when online"
        }

    private fun resetAllSubpageStates() {
        _activeSubpage.value = RepoActiveSubpage.NONE
        _starSheetState.value = RepoStarListsSheetState()
        _codeBrowserState.value = RepoCodeBrowserState()
        _branchSheetState.value = RepoBranchSheetState()
        _issuesState.value = RepoIssuesSheetState()
        _issuesSearchQuery.value = ""
        _pullRequestsState.value = RepoPullRequestsSheetState()
        _pullRequestsSearchQuery.value = ""
        _commitsState.value = RepoCommitsSheetState()
        _compareState.value = RepoCompareSheetState()
        _actionsState.value = RepoActionsSheetState()
        pendingActionsWorkflowFile = null
        _releasesState.value = RepoReleasesSheetState()
        _peopleState.value = RepoPeopleSheetState()
        _forksState.value = RepoForksSheetState()
    }

    fun onComposerTriggerChanged(
        kind: ComposerTriggerKind?,
        query: String,
    ) {
        autocompleteController.onTriggerChanged(kind, query)
    }

    private fun fileCacheKey(
        key: RepoKey,
        branch: String?,
        path: String,
    ): String = "${key.owner.lowercase()}/${key.name.lowercase()}:${branch.orEmpty()}:$path"

    private fun directoryCacheKey(
        key: RepoKey,
        branch: String?,
        path: String,
    ): String = "${key.owner.lowercase()}/${key.name.lowercase()}:${branch.orEmpty()}:dir:$path"

    private fun launchLatest(
        slot: String,
        block: suspend CoroutineScope.() -> Unit,
    ): Job {
        slotJobs.remove(slot)?.cancel()
        return viewModelScope.launch(block = block).also { job ->
            slotJobs[slot] = job
        }
    }

    private fun cancelAllSlotJobs() {
        slotJobs.values.forEach { it.cancel() }
        slotJobs.clear()
    }

    private val repoFlow =
        repoKey
            .filterNotNull()
            .flatMapLatest { key ->
                repository
                    .observeRepo(key.owner, key.name)
                    .map { repo ->
                        key to
                            repo?.takeIf {
                                it.owner.equals(key.owner, ignoreCase = true) &&
                                    it.name.equals(key.name, ignoreCase = true)
                            }
                    }.onStart { emit(key to null) }
            }

    private val filteredRepoPrsFlow =
        combine(
            repoKey.filterNotNull(),
            repository.observeActivePullRequests(),
        ) { key, pullRequests ->
            val targetFullName = "${key.owner}/${key.name}"
            key to
                pullRequests
                    .filter { it.repoFullName.equals(targetFullName, ignoreCase = true) }
                    .toImmutableList()
        }.flowOn(Dispatchers.Default)

    val overviewState: StateFlow<RepoOverviewUiState> =
        combine(
            repoFlow,
            filteredRepoPrsFlow,
            localOverrides,
            isFetching,
        ) { repoEntry, prsEntry, overrides, fetching ->
            val (key, dbRepo) = repoEntry
            val repo =
                dbRepo ?: overrides.loadedRepo?.takeIf {
                    it.owner.equals(key.owner, ignoreCase = true) &&
                        it.name.equals(key.name, ignoreCase = true)
                }
            val repoPrs =
                if (repo != null && prsEntry.first == key) {
                    prsEntry.second
                } else {
                    persistentListOf()
                }

            val defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main"
            val resolvedBranch = overrides.activeBranch ?: defaultBranch
            val resolvedWatchState = overrides.watchStateOverride ?: repo?.watchState ?: RepoWatchState.NOT_WATCHING
            val resolvedWatchersCount = overrides.watchersCountOverride ?: repo?.watchersCount ?: 0
            val resolvedIsStarred = overrides.isStarredOverride ?: repo?.isStarred ?: false
            val resolvedStarsCount = overrides.starsCountOverride ?: repo?.starsCount ?: 0
            val enrichedRepo =
                repo?.let { r ->
                    val meta = overrides.fetchedMetadata
                    val isDefaultBranch = resolvedBranch == defaultBranch
                    val resolvedReadmeError =
                        when {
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

            RepoOverviewUiState(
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
                isForking = overrides.isForking,
                extraForks = overrides.extraForks,
                hasForked = overrides.hasForked,
                activePullRequests = repoPrs,
                topics = overrides.topics,
                isUpdatingTopics = overrides.isUpdatingTopics,
                transientNotice = overrides.transientNotice,
            )
        }.combine(authRepository.authState) { state, authState ->
            val signedInLogin = (authState as? AuthState.SignedIn)?.user?.login
            val repo = state.repo
            val canManageActions =
                signedInLogin != null &&
                    repo != null &&
                    (
                        repo.viewerCanPush ?: repo.owner.equals(signedInLogin, ignoreCase = true)
                    )
            val canManageSettings =
                signedInLogin != null &&
                    repo != null &&
                    (
                        repo.viewerIsAdmin ?: repo.owner.equals(signedInLogin, ignoreCase = true)
                    )
            val canTriageIssues =
                signedInLogin != null &&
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
        }.combine(_actionsState.map { it.runs }.distinctUntilChanged()) { state, workflowRuns ->
            state.copy(workflowRuns = workflowRuns)
        }.distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = RepoOverviewUiState(),
            )

    private data class SubpageGroupA(
        val activeSubpage: RepoActiveSubpage,
        val starSheet: RepoStarListsSheetState,
        val codeBrowser: RepoCodeBrowserState,
        val branchSheet: RepoBranchSheetState,
        val issuesSheet: RepoIssuesSheetState,
    )

    private data class SubpageGroupB(
        val pullRequestsSheet: RepoPullRequestsSheetState,
        val commitsSheet: RepoCommitsSheetState,
        val compareSheet: RepoCompareSheetState,
        val actionsSheet: RepoActionsSheetState,
    )

    private data class SubpageGroupC(
        val releasesSheet: RepoReleasesSheetState,
        val peopleSheet: RepoPeopleSheetState,
        val forksSheet: RepoForksSheetState,
    )

    val uiState: StateFlow<RepoUiState> =
        combine(
            overviewState,
            combine(
                activeSubpage,
                starSheetState,
                codeBrowserState,
                branchSheetState,
                issuesState,
                ::SubpageGroupA,
            ),
            combine(
                pullRequestsState,
                commitsState,
                compareState,
                actionsState,
                ::SubpageGroupB,
            ),
            combine(
                releasesState,
                peopleState,
                forksState,
                ::SubpageGroupC,
            ),
        ) { overview, groupA, groupB, groupC ->
            RepoUiState(
                repo = overview.repo,
                isLoading = overview.isLoading,
                isRefreshing = overview.isRefreshing,
                errorMessage = overview.errorMessage,
                activeBranch = overview.activeBranch,
                readmeOverride = overview.readmeOverride,
                isLoadingReadme = overview.isLoadingReadme,
                watchState = overview.watchState,
                watchersCount = overview.watchersCount,
                isTogglingWatch = overview.isTogglingWatch,
                isWatchSheetOpen = overview.isWatchSheetOpen,
                starSheet = groupA.starSheet,
                isForking = overview.isForking,
                extraForks = overview.extraForks,
                hasForked = overview.hasForked,
                activePullRequests = overview.activePullRequests,
                workflowRuns = overview.workflowRuns,
                canManageActions = overview.canManageActions,
                canManageSettings = overview.canManageSettings,
                canTriageIssues = overview.canTriageIssues,
                activeSubpage = groupA.activeSubpage,
                codeBrowser = groupA.codeBrowser,
                branchSheet = groupA.branchSheet,
                issuesSheet = groupA.issuesSheet,
                pullRequestsSheet = groupB.pullRequestsSheet,
                commitsSheet = groupB.commitsSheet,
                compareSheet = groupB.compareSheet,
                actionsSheet = groupB.actionsSheet,
                releasesSheet = groupC.releasesSheet,
                peopleSheet = groupC.peopleSheet,
                forksSheet = groupC.forksSheet,
                topics = overview.topics,
                isUpdatingTopics = overview.isUpdatingTopics,
                transientNotice = overview.transientNotice,
            )
        }.distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = RepoUiState(),
            )

    private data class PendingUnstarUndo(
        val key: RepoKey,
        val mutationVersion: Long,
    )

    private var appliedInitialDestination: Pair<RepoKey, RepoInitialDestination>? = null
    private var pendingDefaultBranchReadmeKey: RepoKey? = null
    private var starMutationVersion: Long = 0L
    private var pendingUnstarUndo: PendingUnstarUndo? = null

    fun loadRepo(
        owner: String,
        name: String,
        initialDestination: RepoInitialDestination = RepoInitialDestination.Overview,
    ) {
        if (owner.isBlank() || name.isBlank()) return
        val next = RepoKey(owner = owner.trim(), name = name.trim())
        val includeReadme = initialDestination == RepoInitialDestination.Overview
        val isNewRepo = repoKey.value != next
        autocompleteController.bindRepo(next.owner, next.name)
        if (isNewRepo) {
            loadRepoJob?.cancel()
            repoLabelsLoadJob?.cancel()
            dispatchInputsLoadJob?.cancel()
            dispatchEnvironmentsLoadJob?.cancel()
            cancelAllSlotJobs()
            labelsLoadedForKey = null
            forksCache.clear()
            isFetching.value = true
            appliedInitialDestination = null
            pendingDefaultBranchReadmeKey = null
            compareBaseWasImplicit = false
            starMutationVersion++
            pendingUnstarUndo = null
            localOverrides.value = LocalOverrides()
            resetAllSubpageStates()
            repoKey.value = next
            loadRepoJob =
                viewModelScope.launch {
                    val loaded =
                        if (includeReadme) {
                            repository.getRepoOverview(next.owner, next.name)
                        } else {
                            repository.getRepoOverview(next.owner, next.name, includeReadme = false)
                        }
                    if (repoKey.value != next) return@launch
                    if (loaded == null) {
                        localOverrides.update { it.copy(errorMessage = GitHubError.Unknown) }
                    } else {
                        val metadata =
                            FetchedRepoMetadata(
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
                        val currentCompare = _compareState.value
                        if (_activeSubpage.value == RepoActiveSubpage.COMPARE &&
                            compareBaseWasImplicit &&
                            currentCompare.baseRef != resolvedDefaultBranch
                        ) {
                            val updatedHead = currentCompare.headRef.ifBlank { resolvedDefaultBranch }
                            _compareState.update {
                                it.copy(
                                    baseRef = resolvedDefaultBranch,
                                    headRef = updatedHead,
                                    comparison = null,
                                    isLoading = true,
                                    isRefreshing = false,
                                    errorMessage = null,
                                )
                            }
                            loadComparison(base = resolvedDefaultBranch, head = updatedHead)
                        }
                    }
                    isFetching.value = false
                    hydratePendingDefaultBranchReadmeIfNeeded()
                }
        }

        if (initialDestination != RepoInitialDestination.Overview &&
            appliedInitialDestination != (next to initialDestination)
        ) {
            appliedInitialDestination = next to initialDestination
            applyInitialDestination(initialDestination)
        }
        if (isNewRepo && !includeReadme) {
            pendingDefaultBranchReadmeKey = next
        }
        hydratePendingDefaultBranchReadmeIfNeeded()
    }

    private fun hydratePendingDefaultBranchReadmeIfNeeded() {
        val key = repoKey.value ?: return
        val isPendingOnOverview =
            pendingDefaultBranchReadmeKey == key && _activeSubpage.value == RepoActiveSubpage.NONE
        val repo = overviewState.value.repo ?: localOverrides.value.loadedRepo
        val isReady = isPendingOnOverview && (repo != null || !isFetching.value)
        if (isReady) {
            val defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main"
            val activeBranch = localOverrides.value.activeBranch
            if (activeBranch == null || activeBranch == defaultBranch) {
                pendingDefaultBranchReadmeKey = null
                launchLatest("readme") {
                    refreshReadmeForBranch(key.owner, key.name, defaultBranch)
                }
            }
        }
    }

    private fun applyInitialDestination(destination: RepoInitialDestination) {
        when (destination) {
            RepoInitialDestination.Overview -> Unit
            is RepoInitialDestination.CodeBrowser -> {
                val initialTail =
                    destination.refAndPath
                        ?.trim()
                        ?.trim('/')
                        ?.takeIf { it.isNotEmpty() }
                val cachedMatch =
                    initialTail?.let { tail ->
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
                val initialTail =
                    destination.refAndPath
                        ?.trim()
                        ?.trim('/')
                        ?.takeIf { it.isNotEmpty() }
                val cachedMatch =
                    initialTail?.let { tail ->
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
                val targetWorkflowFile = destination.workflowFile?.trim()?.ifBlank { null }
                pendingActionsWorkflowFile = targetWorkflowFile
                openActionsSheet()
                if (targetWorkflowFile != null && _actionsState.value.workflows.isNotEmpty()) {
                    applyPendingActionsWorkflowFilter(_actionsState.value.workflows)
                }
                val targetRunId = destination.runId
                if (targetRunId != null) {
                    val key = repoKey.value
                    val existing =
                        _actionsState.value.runs.firstOrNull {
                            it.id == targetRunId.toString()
                        }
                    val fallbackHtmlUrl =
                        key
                            ?.let {
                                GitHubUrlBuilder.workflowRunUrl(
                                    owner = it.owner,
                                    repo = it.name,
                                    runId = targetRunId,
                                    attemptNumber = destination.attemptNumber,
                                    webBaseUrl = endpointProvider.webBaseUrl,
                                )
                            }.orEmpty()
                    val targetRun =
                        existing ?: WorkflowRunItem(
                            id = targetRunId.toString(),
                            name = "Workflow Run #$targetRunId",
                            htmlUrl = fallbackHtmlUrl,
                        )
                    openWorkflowRun(
                        targetRun,
                        targetJobId = destination.jobId,
                        attemptNumber = destination.attemptNumber,
                    )
                }
            }
            is RepoInitialDestination.Releases -> {
                openReleasesSheet(
                    highlightTag = destination.tag?.trim()?.ifBlank { null },
                    releaseId = destination.releaseId,
                    selectLatest = destination.selectLatest,
                )
            }
            is RepoInitialDestination.Issues -> {
                openIssuesSheet(initialQuery = destination.initialQuery)
                if (destination.openComposer) {
                    openIssueComposer(
                        preferChooser = destination.preferChooser,
                        initialTitle = destination.initialTitle,
                        initialBody = destination.initialBody,
                        initialLabels = destination.initialLabels,
                        initialTemplate = destination.initialTemplate,
                        initialAssignees = destination.initialAssignees,
                        initialMilestone = destination.initialMilestone,
                    )
                }
            }
            is RepoInitialDestination.PullRequests -> {
                openPullRequestsSheet(initialQuery = destination.initialQuery)
            }
            is RepoInitialDestination.Commits -> {
                val initialTail =
                    (destination.refAndPath ?: destination.branch)
                        ?.trim()
                        ?.trim('/')
                        ?.takeIf { it.isNotEmpty() }
                val cachedMatch =
                    initialTail?.let { tail ->
                        matchLongestRefPrefix(
                            refAndPath = tail,
                            candidates = cachedBranchesAndTags(),
                            requireNonEmptyPath = false,
                        )
                    }
                openCommitsSheet(
                    branchOverride = cachedMatch?.first,
                    pathFilter = cachedMatch?.second?.ifBlank { null },
                    rawRefAndPath = initialTail,
                )
            }
            is RepoInitialDestination.Compare -> {
                openCompare(
                    baseRef = destination.base,
                    headRef = destination.head,
                )
            }
            is RepoInitialDestination.Discussions -> openDiscussionsPage()
            is RepoInitialDestination.Security -> openSecurityPage()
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
            val knownDefaultBranch =
                (overviewState.value.repo ?: localOverrides.value.loadedRepo)
                    ?.defaultBranch
                    ?.ifBlank { "main" }
            val activeBranchAtStart = localOverrides.value.activeBranch
            val isNonDefaultBranchAtStart =
                activeBranchAtStart != null &&
                    knownDefaultBranch != null &&
                    activeBranchAtStart != knownDefaultBranch
            var refreshedBranchReadme = false
            val loaded =
                repository.withForceRefresh {
                    if (isNonDefaultBranchAtStart) {
                        slotJobs.remove("readme")?.cancel()
                        refreshedBranchReadme = true
                        coroutineScope {
                            val overviewDeferred =
                                async {
                                    repository.getRepoOverview(key.owner, key.name, includeReadme = false)
                                }
                            val readmeDeferred =
                                async {
                                    refreshReadmeForBranch(key.owner, key.name, activeBranchAtStart)
                                }
                            val overview = overviewDeferred.await()
                            readmeDeferred.await()
                            overview
                        }
                    } else {
                        val overview = repository.getRepoOverview(key.owner, key.name)
                        if (repoKey.value == key && overview != null) {
                            pendingDefaultBranchReadmeKey = null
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
            val isOnDefaultBranch =
                loaded != null &&
                    (activeBranch == null || activeBranch == loaded.defaultBranch.ifBlank { "main" })
            localOverrides.update { current ->
                current.copy(
                    isRefreshing = false,
                    loadedRepo = loaded ?: current.loadedRepo,
                    branchReadmeError =
                        if (isOnDefaultBranch) {
                            null
                        } else {
                            current.branchReadmeError
                        },
                    fetchedMetadata =
                        if (loaded != null) {
                            FetchedRepoMetadata(
                                ownerAvatarUrl = loaded.ownerAvatarUrl,
                                licenseName = loaded.licenseName,
                                homepage = loaded.homepage,
                                readmeError =
                                    if (refreshedBranchReadme) {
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
                    watchStateOverride =
                        if (current.isTogglingWatch) {
                            current.watchStateOverride
                        } else {
                            loaded?.watchState ?: current.watchStateOverride
                        },
                    watchersCountOverride =
                        if (current.isTogglingWatch) {
                            current.watchersCountOverride
                        } else {
                            loaded?.watchersCount ?: current.watchersCountOverride
                        },
                    isStarredOverride =
                        if (current.isTogglingStar) {
                            current.isStarredOverride
                        } else {
                            loaded?.isStarred ?: current.isStarredOverride
                        },
                    starsCountOverride =
                        if (current.isTogglingStar) {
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
        _activeSubpage.update {
            RepoActiveSubpage.SETTINGS
        }
    }

    fun dismissSettingsPage() {
        _activeSubpage.update { current ->
            if (current == RepoActiveSubpage.SETTINGS) {
                RepoActiveSubpage.NONE
            } else {
                current
            }
        }
    }

    fun openDiscussionsPage() {
        _activeSubpage.update {
            RepoActiveSubpage.DISCUSSIONS
        }
    }

    fun dismissDiscussionsPage() {
        _activeSubpage.update { current ->
            if (current == RepoActiveSubpage.DISCUSSIONS) {
                RepoActiveSubpage.NONE
            } else {
                current
            }
        }
    }

    fun openSecurityPage() {
        _activeSubpage.update {
            RepoActiveSubpage.SECURITY
        }
    }

    fun dismissSecurityPage() {
        _activeSubpage.update { current ->
            if (current == RepoActiveSubpage.SECURITY) {
                RepoActiveSubpage.NONE
            } else {
                current
            }
        }
    }

    fun onRepoSettingsUpdated(
        newDefaultBranch: String? = null,
        newTopics: List<String>? = null,
    ) {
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
        val repo = overviewState.value.repo ?: return
        if (localOverrides.value.isTogglingStar) return
        val optimisticStarred = !repo.isStarred
        val optimisticStarsCount =
            if (optimisticStarred) {
                repo.starsCount + 1
            } else {
                (repo.starsCount - 1).coerceAtLeast(0)
            }
        val previousIsStarredOverride = localOverrides.value.isStarredOverride
        val previousStarsCountOverride = localOverrides.value.starsCountOverride
        starMutationVersion++
        pendingUnstarUndo = null
        localOverrides.update {
            it.copy(
                isTogglingStar = true,
                isStarredOverride = optimisticStarred,
                starsCountOverride = optimisticStarsCount,
            )
        }
        viewModelScope.launch {
            try {
                runCatching { repository.toggleStar(repo.owner, repo.name) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        if (repoKey.value != key) return@onFailure
                        if (error is OfflineActionQueuedException) {
                            localOverrides.update {
                                it.copy(transientNotice = formatQueuedStarMessage(isTimeout = error.isTimeout))
                            }
                        } else {
                            localOverrides.update {
                                it.copy(
                                    isStarredOverride = previousIsStarredOverride,
                                    starsCountOverride = previousStarsCountOverride,
                                )
                            }
                        }
                    }
            } finally {
                if (repoKey.value == key) {
                    localOverrides.update { it.copy(isTogglingStar = false) }
                }
            }
        }
    }

    fun togglePinned(onResult: (Boolean) -> Unit = {}) {
        val repo = overviewState.value.repo ?: return
        viewModelScope.launch {
            val isPinned = repository.toggleRepoPinned(repo.owner, repo.name)
            onResult(isPinned)
        }
    }

    fun onStarActionClick(onStarred: (Result<Boolean>) -> Unit = {}) {
        val repo = overviewState.value.repo ?: return
        val key = repoKey.value ?: return
        val wasStarred = repo.isStarred

        _starSheetState.update {
            it.copy(
                isOpen = true,
                isLoading = true,
                errorMessage = null,
                errorCanRetry = true,
                errorFromSave = false,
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
                val starResult =
                    coroutineScope {
                        val listsDeferred = async { fetchStarListsForCurrentRepo(key, forceRefresh = false) }
                        val starDeferred = async { repository.setRepoStarred(key.owner, key.name, starred = true) }
                        val result =
                            try {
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
                        val queuedError = result.exceptionOrNull() as? OfflineActionQueuedException
                        if (queuedError != null) {
                            listsDeferred.cancel()
                            localOverrides.update {
                                it.copy(transientNotice = formatQueuedStarMessage(isTimeout = queuedError.isTimeout))
                            }
                            _starSheetState.update {
                                it.copy(isOpen = false, isLoading = false)
                            }
                            onStarred(Result.success(true))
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
                            _starSheetState.update {
                                it.copy(isOpen = false, isLoading = false)
                            }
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
        _starSheetState.update {
            it.copy(isOpen = false)
        }
    }

    fun loadStarLists() {
        val key = repoKey.value ?: return
        _starSheetState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                errorCanRetry = true,
                errorFromSave = false,
            )
        }
        viewModelScope.launch {
            fetchStarListsForCurrentRepo(key, forceRefresh = true)
        }
    }

    private suspend fun fetchStarListsForCurrentRepo(
        key: RepoKey,
        forceRefresh: Boolean = false,
    ) {
        val result = repository.getRepoStarLists(key.owner, key.name, forceRefresh = forceRefresh)
        if (repoKey.value != key) return
        result
            .onSuccess { fetched ->
                val currentIds =
                    fetched.lists
                        .filter { it.containsRepo }
                        .map { it.id }
                        .toSet()
                _starSheetState.update {
                    it.copy(
                        isLoading = false,
                        repoNodeId = fetched.repoNodeId,
                        lists = fetched.lists.toImmutableList(),
                        selectedListIds = currentIds.toImmutableSet(),
                        initialListIds = currentIds.toImmutableSet(),
                        errorMessage = null,
                        errorCanRetry = true,
                        errorFromSave = false,
                    )
                }
            }.onFailure { error ->
                _starSheetState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = GitHubErrorFormatter.classify(error),
                        errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                        errorFromSave = false,
                    )
                }
            }
    }

    fun toggleStarListSelection(listId: String) {
        _starSheetState.update { state ->
            val current = state.selectedListIds
            val next = (if (listId in current) current - listId else current + listId).toImmutableSet()
            state.copy(selectedListIds = next)
        }
    }

    fun saveStarLists(onResult: (Result<Int>) -> Unit = {}) {
        val key = repoKey.value ?: return
        val currentSheet = _starSheetState.value
        if (currentSheet.isSaving) return
        if (!currentSheet.hasListChanges) {
            dismissStarSheet()
            return
        }
        starMutationVersion++
        pendingUnstarUndo = null
        _starSheetState.update {
            it.copy(isSaving = true, errorMessage = null)
        }
        viewModelScope.launch {
            val selectedIds = currentSheet.selectedListIds.toList()
            val result =
                if (currentSheet.repoNodeId.isNotBlank()) {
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
            result
                .onSuccess { confirmedIds ->
                    val confirmedSet = confirmedIds.toImmutableSet()
                    if (confirmedSet.isNotEmpty()) {
                        val currentRepo = overviewState.value.repo
                        localOverrides.update { current ->
                            val alreadyStarred = current.isStarredOverride ?: currentRepo?.isStarred ?: false
                            if (alreadyStarred) {
                                current.copy(isStarredOverride = true)
                            } else {
                                current.copy(
                                    isStarredOverride = true,
                                    starsCountOverride =
                                        (current.starsCountOverride ?: currentRepo?.starsCount ?: 0) + 1,
                                )
                            }
                        }
                    }
                    _starSheetState.update { state ->
                        val updatedLists =
                            state.lists
                                .map { list ->
                                    val wasIn = list.id in state.initialListIds
                                    val isIn = list.id in confirmedSet
                                    val delta =
                                        when {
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
                            isOpen = false,
                            isSaving = false,
                            lists = updatedLists,
                            selectedListIds = confirmedSet,
                            initialListIds = confirmedSet,
                        )
                    }
                    onResult(Result.success(confirmedSet.size))
                }.onFailure { error ->
                    _starSheetState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = true,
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
        if (_starSheetState.value.isCreatingList) return
        _starSheetState.update {
            it.copy(isCreatingList = true, errorMessage = null)
        }
        viewModelScope.launch {
            val result =
                if (!isPrivate) {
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
            result
                .onSuccess { created ->
                    _starSheetState.update { state ->
                        state.copy(
                            isCreatingList = false,
                            lists = (listOf(created) + state.lists).toImmutableList(),
                            selectedListIds = (state.selectedListIds + created.id).toImmutableSet(),
                        )
                    }
                }.onFailure { error ->
                    _starSheetState.update {
                        it.copy(
                            isCreatingList = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = false,
                        )
                    }
                }
            onResult(result)
        }
    }

    fun deleteStarList(
        listId: String,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        if (_starSheetState.value.deletingListId != null) return
        _starSheetState.update {
            it.copy(deletingListId = listId, errorMessage = null)
        }
        viewModelScope.launch {
            val result = repository.deleteStarList(listId)
            if (repoKey.value != key) return@launch
            result
                .onSuccess {
                    _starSheetState.update { state ->
                        state.copy(
                            deletingListId = null,
                            lists = state.lists.filterNot { it.id == listId }.toImmutableList(),
                            selectedListIds = (state.selectedListIds - listId).toImmutableSet(),
                            initialListIds = (state.initialListIds - listId).toImmutableSet(),
                        )
                    }
                }.onFailure { error ->
                    _starSheetState.update {
                        it.copy(
                            deletingListId = null,
                            errorMessage = GitHubErrorFormatter.classify(error),
                            errorCanRetry = !GitHubErrorFormatter.isOAuthAppRestrictionError(error),
                            errorFromSave = false,
                        )
                    }
                }
            onResult(result)
        }
    }

    fun updateRepoTopics(
        topics: List<String>,
        onResult: (Result<List<String>>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isUpdatingTopics) return
        val normalized =
            topics
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
        localOverrides.update { it.copy(isUpdatingTopics = true) }
        viewModelScope.launch {
            val result = repository.updateRepoTopics(key.owner, key.name, normalized)
            if (repoKey.value != key) return@launch
            result
                .onSuccess { confirmed ->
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
        val currentRepo = overviewState.value.repo
        val previousIsStarredOverride = localOverrides.value.isStarredOverride
        val previousStarsCountOverride = localOverrides.value.starsCountOverride
        val wasStarred = currentRepo?.isStarred ?: false
        val optimisticStarsCount =
            if (wasStarred) {
                (currentRepo.starsCount - 1).coerceAtLeast(0)
            } else {
                currentRepo?.starsCount ?: 0
            }
        val mutationVersion = ++starMutationVersion
        pendingUnstarUndo = null
        _starSheetState.update {
            it.copy(isOpen = false)
        }
        localOverrides.update {
            it.copy(
                isTogglingStar = true,
                isStarredOverride = false,
                starsCountOverride = optimisticStarsCount,
            )
        }
        viewModelScope.launch {
            val result =
                try {
                    repository.setRepoStarred(key.owner, key.name, starred = false)
                } finally {
                    if (repoKey.value == key) {
                        localOverrides.update { it.copy(isTogglingStar = false) }
                    }
                }
            if (repoKey.value != key) return@launch
            val queuedError = result.exceptionOrNull() as? OfflineActionQueuedException
            if (queuedError != null) {
                localOverrides.update {
                    it.copy(transientNotice = formatQueuedStarMessage(isTimeout = queuedError.isTimeout))
                }
                if (starMutationVersion == mutationVersion) {
                    pendingUnstarUndo = PendingUnstarUndo(key = key, mutationVersion = mutationVersion)
                }
                onResult(Result.success(false))
                return@launch
            }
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
        val currentRepo = overviewState.value.repo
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
            val result =
                try {
                    repository.setRepoStarred(key.owner, key.name, starred = true)
                } finally {
                    if (repoKey.value == key) {
                        localOverrides.update { it.copy(isTogglingStar = false) }
                    }
                }
            if (repoKey.value != key) return@launch
            val queuedError = result.exceptionOrNull() as? OfflineActionQueuedException
            if (queuedError != null) {
                localOverrides.update {
                    it.copy(transientNotice = formatQueuedStarMessage(isTimeout = queuedError.isTimeout))
                }
                onResult(Result.success(true))
                return@launch
            }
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

    fun setWatchState(
        targetState: RepoWatchState,
        onResult: (Result<RepoWatchState>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        if (localOverrides.value.isTogglingWatch) return
        val previousState = overviewState.value.watchState
        val previousCount = overviewState.value.watchersCount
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
            result
                .onSuccess { confirmedState ->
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

    private fun adjustedWatchersCount(
        baseCount: Int,
        fromState: RepoWatchState,
        toState: RepoWatchState,
    ): Int {
        val delta =
            when {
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
            result
                .onSuccess {
                    localOverrides.update { current ->
                        current.copy(
                            isForking = false,
                            hasForked = true,
                            extraForks = if (current.hasForked) current.extraForks else current.extraForks + 1,
                        )
                    }
                    _forksState.update { sheet ->
                        sheet.copy(hasLoaded = false)
                    }
                }.onFailure {
                    localOverrides.update { it.copy(isForking = false) }
                }
            onResult(result)
        }
    }

    // --- Branch & Tag Switcher ---

    fun openBranchSheet() {
        val current = _branchSheetState.value
        _branchSheetState.update {
            current.copy(isOpen = true, errorMessage = null)
        }
        if (current.branches.isEmpty() && !current.isLoadingBranches) {
            loadBranchesAndTags()
        }
    }

    fun dismissBranchSheet() {
        _branchSheetState.update {
            it.copy(isOpen = false)
        }
    }

    fun selectBranchSheetTab(tabIndex: Int) {
        _branchSheetState.update {
            it.copy(selectedTab = tabIndex)
        }
        val current = _branchSheetState.value
        if (tabIndex == 0 && current.branches.isEmpty() && !current.isLoadingBranches) {
            loadBranchesAndTags()
        } else if (tabIndex == 1 && current.tags.isEmpty() && !current.isLoadingTags) {
            loadBranchesAndTags()
        }
    }

    fun loadBranchesAndTags() {
        val key = repoKey.value ?: return
        launchLatest("branches") {
            _branchSheetState.update {
                it.copy(
                    isLoadingBranches = true,
                    isLoadingTags = true,
                    errorMessage = null,
                )
            }
            coroutineScope {
                val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
                val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
                val branchesResult = branchesDeferred.await()
                val tagsResult = tagsDeferred.await()

                if (repoKey.value != key) return@coroutineScope
                val error =
                    (branchesResult.exceptionOrNull() ?: tagsResult.exceptionOrNull())?.let {
                        GitHubErrorFormatter.classify(it)
                    }

                _branchSheetState.update {
                    it.copy(
                        branches = branchesResult.getOrNull()?.toImmutableList() ?: it.branches,
                        tags = tagsResult.getOrNull()?.toImmutableList() ?: it.tags,
                        isLoadingBranches = false,
                        isLoadingTags = false,
                        errorMessage = if (branchesResult.isFailure && tagsResult.isFailure) error else null,
                    )
                }
            }
        }
    }

    fun selectBranch(branchName: String) {
        val key = repoKey.value ?: return
        val trimmed = branchName.trim()
        if (trimmed.isBlank()) return
        val defaultBranch =
            overviewState.value.repo
                ?.defaultBranch
                ?.ifBlank { "main" } ?: "main"
        localOverrides.update {
            it.copy(
                activeBranch = trimmed,
                readmeOverride = null,
                branchReadmeError = null,
            )
        }
        slotJobs.remove("commits")?.cancel()
        _branchSheetState.update {
            it.copy(isOpen = false)
        }
        val currentPathFilter = _commitsState.value.pathFilter
        _commitsState.update {
            it.copy(
                loadedBranch = null,
                rawRefAndPath = null,
                fallbackExternalUrl = null,
                commits = persistentListOf(),
                page = 1,
                hasMore = false,
                isLoadingMore = false,
                loadMoreError = null,
            )
        }
        if (trimmed != defaultBranch ||
            pendingDefaultBranchReadmeKey == key ||
            overviewState.value.repo
                ?.readmePreview
                .isNullOrBlank()
        ) {
            if (trimmed == defaultBranch) {
                pendingDefaultBranchReadmeKey = null
            }
            launchLatest("readme") {
                refreshReadmeForBranch(key.owner, key.name, trimmed)
            }
        } else {
            slotJobs.remove("readme")?.cancel()
            localOverrides.update { it.copy(isLoadingReadme = false) }
        }
        when (_activeSubpage.value) {
            RepoActiveSubpage.CODE -> {
                val browser = _codeBrowserState.value
                val activeFile = browser.selectedFile
                if (activeFile != null) {
                    openCodeFile(path = activeFile.path, refOverride = trimmed)
                } else {
                    val currentPath = browser.currentPath
                    loadDirectory(
                        path = currentPath,
                        refOverride = trimmed,
                        fallbackToRootOnNotFound = currentPath.isNotBlank(),
                    )
                }
            }
            RepoActiveSubpage.COMMITS -> {
                if (_commitsState.value.selectedCommitSha == null) {
                    loadCommits(branch = trimmed, pathFilter = currentPathFilter)
                }
            }
            else -> Unit
        }
    }

    fun consumeTransientNotice() {
        localOverrides.update { it.copy(transientNotice = null) }
    }

    fun createBranch(
        newBranchName: String,
        fromBranch: String,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanName = newBranchName.trim()
        val cleanFrom = fromBranch.trim().ifBlank { overviewState.value.activeBranch }
        if (cleanName.isBlank() || _branchSheetState.value.isMutatingBranch) return
        viewModelScope.launch {
            _branchSheetState.update {
                it.copy(isMutatingBranch = true, errorMessage = null)
            }
            val result =
                repository.createBranch(
                    owner = key.owner,
                    repo = key.name,
                    newBranchName = cleanName,
                    fromBranch = cleanFrom,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess {
                    _branchSheetState.update {
                        it.copy(isMutatingBranch = false)
                    }
                    loadBranchesAndTags()
                }.onFailure { error ->
                    _branchSheetState.update {
                        it.copy(
                            isMutatingBranch = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
            onResult(result)
        }
    }

    fun deleteBranch(
        branchName: String,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanName = branchName.trim()
        val defaultBranch =
            overviewState.value.repo
                ?.defaultBranch
                ?.ifBlank { "main" } ?: "main"
        if (cleanName.isBlank() ||
            cleanName == defaultBranch ||
            _branchSheetState.value.deletingBranchName != null
        ) {
            return
        }
        viewModelScope.launch {
            _branchSheetState.update {
                it.copy(
                    deletingBranchName = cleanName,
                    errorMessage = null,
                )
            }
            val result =
                repository.deleteBranch(
                    owner = key.owner,
                    repo = key.name,
                    branchName = cleanName,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess {
                    _branchSheetState.update { state ->
                        state.copy(
                            deletingBranchName = null,
                            branches =
                                state.branches
                                    .filterNot { it.name == cleanName }
                                    .toImmutableList(),
                        )
                    }
                    if (overviewState.value.activeBranch == cleanName) {
                        selectBranch(defaultBranch)
                    }
                }.onFailure { error ->
                    _branchSheetState.update {
                        it.copy(
                            deletingBranchName = null,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
            onResult(result)
        }
    }

    fun retryBranchReadme() {
        val key = repoKey.value ?: return
        val branch = localOverrides.value.activeBranch ?: overviewState.value.activeBranch
        if (localOverrides.value.isLoadingReadme || branch.isBlank()) return
        launchLatest("readme") {
            refreshReadmeForBranch(key.owner, key.name, branch)
        }
    }

    private suspend fun refreshReadmeForBranch(
        owner: String,
        repo: String,
        branch: String,
    ) {
        val key = repoKey.value ?: return
        localOverrides.update {
            it.copy(
                isLoadingReadme = true,
                branchReadmeError = null,
                fetchedMetadata = it.fetchedMetadata?.copy(readmeError = null),
            )
        }
        val result = repository.getRepoReadme(owner, repo, ref = branch)
        val currentBranch =
            localOverrides.value.activeBranch
                ?: localOverrides.value.loadedRepo
                    ?.defaultBranch
                    ?.ifBlank { "main" }
                ?: overviewState.value.activeBranch
        if (repoKey.value != key || currentBranch != branch) return
        result
            .onSuccess { readmeContent ->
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
        _codeBrowserState.update {
            if (it.fallbackExternalUrl == null) {
                it
            } else {
                it.copy(fallbackExternalUrl = null)
            }
        }
    }

    private fun cachedBranchesAndTags(): List<RepoBranchItem> {
        val sheet = _branchSheetState.value
        return if (sheet.branches.isEmpty() && sheet.tags.isEmpty()) {
            emptyList()
        } else {
            sheet.branches + sheet.tags
        }
    }

    private suspend fun fetchBranchesAndTagsForRefResolution(key: RepoKey): List<RepoBranchItem>? =
        coroutineScope {
            val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
            val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
            val branchesResult = branchesDeferred.await()
            val tagsResult = tagsDeferred.await()
            if (repoKey.value != key) return@coroutineScope null

            val branches = branchesResult.getOrNull()
            val tags = tagsResult.getOrNull()
            if (branches != null || tags != null) {
                _branchSheetState.update {
                    it.copy(
                        branches = branches?.toImmutableList() ?: it.branches,
                        tags = tags?.toImmutableList() ?: it.tags,
                    )
                }
            }
            if (branchesResult.isFailure && tagsResult.isFailure) {
                return@coroutineScope null
            }
            (branches ?: _branchSheetState.value.branches) + (tags ?: _branchSheetState.value.tags)
        }

    private fun matchLongestRefPrefix(
        refAndPath: String,
        candidates: List<RepoBranchItem>,
        requireNonEmptyPath: Boolean,
    ): Pair<String, String>? {
        val cleanTail = refAndPath.trim().trim('/')
        if (cleanTail.isEmpty() || candidates.isEmpty()) return null
        val bestMatch =
            candidates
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
                }.maxByOrNull { it.length }
                ?: return null
        val remainingPath = if (cleanTail == bestMatch) "" else cleanTail.removePrefix("$bestMatch/")
        return bestMatch to remainingPath
    }

    fun openCodeBrowser(
        initialPath: String = "",
        refOverride: String? = null,
        rawRefAndPath: String? = null,
    ) {
        val cleanInitial = initialPath.trim().trim('/')
        _codeBrowserState.update {
            it.copy(
                selectedFile = null,
                selectedFileSize = 0L,
                targetStartLine = null,
                targetEndLine = null,
                resolvedInitialPath = if (rawRefAndPath == null) cleanInitial else it.resolvedInitialPath,
                fallbackExternalUrl = null,
                errorMessage = null,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.CODE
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
        val normalizedEnd =
            if (normalizedStart != null) {
                endLine?.takeIf { it > 0 }
            } else {
                null
            }
        val parentPath = cleanPath.substringBeforeLast('/', missingDelimiterValue = "")
        val branch =
            refOverride?.ifBlank { null }
                ?: localOverrides.value.activeBranch?.ifBlank { null }
                ?: overviewState.value.activeBranch.ifBlank { null }
        val cacheKey = fileCacheKey(key, branch, cleanPath)
        val cachedFile = codeFileCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        val nextTargetRequestId = _codeBrowserState.value.targetLineRequestId + 1
        launchLatest("codeBrowser") {
            if (cachedFile != null) {
                _codeBrowserState.update {
                    it.copy(
                        currentPath = parentPath,
                        selectedFile = cachedFile,
                        selectedFileSize = 0L,
                        targetStartLine = normalizedStart,
                        targetEndLine = normalizedEnd,
                        targetLineRequestId = nextTargetRequestId,
                        fallbackExternalUrl = null,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                _activeSubpage.update {
                    RepoActiveSubpage.CODE
                }
            }
            val deferred =
                async {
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
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = parentPath,
                            selectedFile = null,
                            selectedFileSize = 0L,
                            targetStartLine = normalizedStart,
                            targetEndLine = normalizedEnd,
                            targetLineRequestId = nextTargetRequestId,
                            fallbackExternalUrl = null,
                            isLoading = true,
                            errorMessage = null,
                        )
                    }
                    _activeSubpage.update {
                        RepoActiveSubpage.CODE
                    }
                }
            }
            deferred
                .await()
                .onSuccess { codeFile ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    codeFileCache[cacheKey] = codeFile
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = parentPath,
                            selectedFile = codeFile,
                            selectedFileSize = 0L,
                            targetStartLine = normalizedStart,
                            targetEndLine = normalizedEnd,
                            targetLineRequestId = nextTargetRequestId,
                            fallbackExternalUrl = null,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    _activeSubpage.update {
                        RepoActiveSubpage.CODE
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val cleanTail = rawRefAndPath?.trim()?.trim('/')
                    var fallbackUrl: String? = null
                    if (cleanTail != null && '/' in cleanTail && GitHubErrorFormatter.isNotFoundError(error)) {
                        val candidates = fetchBranchesAndTagsForRefResolution(key)
                        if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                        if (candidates != null) {
                            val resolved =
                                matchLongestRefPrefix(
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
                                fallbackUrl =
                                    GitHubUrlBuilder.blobUrlFromTail(
                                        owner = key.owner,
                                        repo = key.name,
                                        refAndPath = cleanTail,
                                        startLine = normalizedStart,
                                        endLine = normalizedEnd,
                                        webBaseUrl = endpointProvider.webBaseUrl,
                                    )
                            }
                        }
                    }
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = parentPath,
                            selectedFile = cachedFile,
                            selectedFileSize = 0L,
                            fallbackExternalUrl = fallbackUrl,
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    }
                    _activeSubpage.update {
                        RepoActiveSubpage.CODE
                    }
                }
        }
    }

    fun dismissCodeBrowser() {
        _activeSubpage.update {
            if (it == RepoActiveSubpage.CODE) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun loadDirectory(
        path: String,
        refOverride: String? = null,
        fallbackToRootOnNotFound: Boolean = false,
        rawRefAndPath: String? = null,
    ) {
        val key = repoKey.value ?: return
        val branch =
            refOverride?.ifBlank { null }
                ?: localOverrides.value.activeBranch?.ifBlank { null }
                ?: overviewState.value.activeBranch.ifBlank { null }
        val cleanPath = path.trim().trim('/')
        val cacheKey = directoryCacheKey(key, branch, cleanPath)
        val cachedEntries = directoryCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        launchLatest("codeBrowser") {
            if (cachedEntries != null) {
                _codeBrowserState.update {
                    it.copy(
                        currentPath = cleanPath,
                        entries = cachedEntries,
                        selectedFile = null,
                        selectedFileSize = 0L,
                        targetStartLine = null,
                        targetEndLine = null,
                        fallbackExternalUrl = null,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }
            val deferred =
                async {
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
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = cleanPath,
                            entries = persistentListOf(),
                            selectedFile = null,
                            selectedFileSize = 0L,
                            targetStartLine = null,
                            targetEndLine = null,
                            fallbackExternalUrl = null,
                            isLoading = true,
                            errorMessage = null,
                        )
                    }
                }
            }
            deferred
                .await()
                .onSuccess { items ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val immutable = items.toImmutableList()
                    directoryCache[cacheKey] = immutable
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = cleanPath,
                            entries = immutable,
                            selectedFile = null,
                            selectedFileSize = 0L,
                            targetStartLine = null,
                            targetEndLine = null,
                            fallbackExternalUrl = null,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                    val cleanTail = rawRefAndPath?.trim()?.trim('/')
                    var fallbackUrl: String? = null
                    if (cleanTail != null && '/' in cleanTail && GitHubErrorFormatter.isNotFoundError(error)) {
                        val candidates = fetchBranchesAndTagsForRefResolution(key)
                        if (repoKey.value != key || requestId != codeBrowserRequestId) return@launchLatest
                        if (candidates != null) {
                            val resolved =
                                matchLongestRefPrefix(
                                    refAndPath = cleanTail,
                                    candidates = candidates,
                                    requireNonEmptyPath = false,
                                )
                            if (resolved != null && resolved.first != branch) {
                                localOverrides.update { it.copy(activeBranch = resolved.first) }
                                _codeBrowserState.update {
                                    it.copy(
                                        resolvedInitialPath = resolved.second,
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
                                fallbackUrl =
                                    GitHubUrlBuilder.treeUrlFromTail(
                                        owner = key.owner,
                                        repo = key.name,
                                        refAndPath = cleanTail,
                                        webBaseUrl = endpointProvider.webBaseUrl,
                                    )
                            }
                        }
                    }
                    if (fallbackToRootOnNotFound &&
                        cleanPath.isNotEmpty() &&
                        GitHubErrorFormatter.isNotFoundError(error)
                    ) {
                        val refLabel =
                            branch?.ifBlank { null } ?: overviewState.value.activeBranch.ifBlank { "selected branch" }
                        localOverrides.update {
                            it.copy(
                                transientNotice = "\"$cleanPath\" not found on $refLabel. Showing repository root.",
                            )
                        }
                        loadDirectory(path = "", refOverride = branch, fallbackToRootOnNotFound = false)
                        return@launchLatest
                    }
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = cleanPath,
                            entries = cachedEntries ?: persistentListOf(),
                            selectedFile = null,
                            selectedFileSize = 0L,
                            fallbackExternalUrl = fallbackUrl,
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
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
        val branch = overviewState.value.activeBranch.ifBlank { null }
        val expectedPath = _codeBrowserState.value.currentPath
        val cacheKey = fileCacheKey(key, branch, item.path)
        val cachedFile = codeFileCache[cacheKey]
        val requestId = ++codeBrowserRequestId
        launchLatest("codeBrowser") {
            if (cachedFile != null) {
                _codeBrowserState.update {
                    it.copy(
                        selectedFile = cachedFile,
                        selectedFileSize = item.size,
                        targetStartLine = null,
                        targetEndLine = null,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            }
            val deferred =
                async {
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
                        _codeBrowserState.value.currentPath != expectedPath
                    ) {
                        deferred.cancel()
                        return@launchLatest
                    }
                    _codeBrowserState.update {
                        it.copy(
                            isLoading = true,
                            errorMessage = null,
                        )
                    }
                }
            }
            deferred
                .await()
                .onSuccess { codeFile ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        _codeBrowserState.value.currentPath != expectedPath
                    ) {
                        return@launchLatest
                    }
                    codeFileCache[cacheKey] = codeFile
                    _codeBrowserState.update {
                        it.copy(
                            selectedFile = codeFile,
                            selectedFileSize = item.size,
                            targetStartLine = null,
                            targetEndLine = null,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key ||
                        requestId != codeBrowserRequestId ||
                        _codeBrowserState.value.currentPath != expectedPath
                    ) {
                        return@launchLatest
                    }
                    _codeBrowserState.update {
                        it.copy(
                            selectedFile = cachedFile ?: it.selectedFile,
                            selectedFileSize =
                                if (cachedFile != null) item.size else it.selectedFileSize,
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    fun navigateUpInCodeBrowser() {
        val browser = _codeBrowserState.value
        if (browser.selectedFile != null) {
            _codeBrowserState.update {
                it.copy(
                    selectedFile = null,
                    selectedFileSize = 0L,
                    targetStartLine = null,
                    targetEndLine = null,
                    errorMessage = null,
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
        val browser = _codeBrowserState.value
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

    fun refreshCodeBrowser(
        directFilePath: String? = null,
        directRef: String? = null,
    ) {
        val key = repoKey.value ?: return
        val browser = _codeBrowserState.value
        val selectedFile = browser.selectedFile
        val branch =
            directRef?.ifBlank { null }
                ?: localOverrides.value.activeBranch?.ifBlank { null }
                ?: overviewState.value.activeBranch.ifBlank { null }
        val requestId = ++codeBrowserRequestId

        if (selectedFile != null) {
            val expectedPath = browser.currentPath
            val filePath = selectedFile.path
            val cacheKey = fileCacheKey(key, branch, filePath)
            launchLatest("codeBrowser") {
                _codeBrowserState.update {
                    it.copy(
                        isRefreshing = true,
                        errorMessage = null,
                    )
                }
                repository
                    .getRepoFileContent(
                        owner = key.owner,
                        repo = key.name,
                        path = filePath,
                        ref = branch,
                    ).onSuccess { codeFile ->
                        if (repoKey.value != key ||
                            requestId != codeBrowserRequestId ||
                            _codeBrowserState.value.currentPath != expectedPath
                        ) {
                            return@onSuccess
                        }
                        codeFileCache[cacheKey] = codeFile
                        _codeBrowserState.update {
                            it.copy(
                                selectedFile = codeFile,
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = null,
                            )
                        }
                    }.onFailure { error ->
                        if (repoKey.value != key ||
                            requestId != codeBrowserRequestId ||
                            _codeBrowserState.value.currentPath != expectedPath
                        ) {
                            return@onFailure
                        }
                        _codeBrowserState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage =
                                    if (it.selectedFile != null) {
                                        it.errorMessage
                                    } else {
                                        GitHubErrorFormatter.classify(error)
                                    },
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
            _codeBrowserState.update {
                it.copy(
                    isRefreshing = true,
                    errorMessage = null,
                )
            }
            repository
                .getRepoDirectoryContents(
                    owner = key.owner,
                    repo = key.name,
                    path = cleanPath,
                    ref = branch,
                ).onSuccess { items ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@onSuccess
                    val immutable = items.toImmutableList()
                    directoryCache[cacheKey] = immutable
                    _codeBrowserState.update {
                        it.copy(
                            currentPath = cleanPath,
                            entries = immutable,
                            selectedFile = null,
                            selectedFileSize = 0L,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || requestId != codeBrowserRequestId) return@onFailure
                    _codeBrowserState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage =
                                if (it.entries.isNotEmpty()) {
                                    it.errorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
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
        repoLabelsLoadJob =
            viewModelScope.launch {
                _issuesState.update {
                    it.copy(isLoadingLabels = true)
                }
                _pullRequestsState.update {
                    it.copy(isLoadingLabels = true)
                }
                repository
                    .getRepoLabels(key.owner, key.name)
                    .onSuccess { labels ->
                        if (repoKey.value != key) return@onSuccess
                        labelsLoadedForKey = key
                        val immutableLabels = labels.toImmutableList()
                        _issuesState.update {
                            it.copy(
                                availableLabels = immutableLabels,
                                isLoadingLabels = false,
                            )
                        }
                        _pullRequestsState.update {
                            it.copy(
                                availableLabels = immutableLabels,
                                isLoadingLabels = false,
                            )
                        }
                    }.onFailure {
                        if (repoKey.value != key) return@onFailure
                        _issuesState.update {
                            it.copy(isLoadingLabels = false)
                        }
                        _pullRequestsState.update {
                            it.copy(isLoadingLabels = false)
                        }
                    }
            }
    }

    // --- Issues Sheet ---

    fun openIssuesSheet(initialQuery: String? = null) {
        val key = repoKey.value
        val parsed =
            initialQuery?.let {
                RepoWorkItemQueryParser.parse(
                    rawQuery = it,
                    owner = key?.owner,
                    repo = key?.name,
                )
            }
        if (parsed != null) {
            _issuesSearchQuery.value = parsed.searchQuery
        }
        val targetState =
            if (parsed != null) {
                parsed.filterState
            } else {
                _issuesState.value.filterState
            }
        _issuesState.update { current ->
            if (parsed != null) {
                current.copy(
                    filterState = parsed.filterState,
                    omitStateInSearch = parsed.omitStateInSearch,
                    initialFiltersExpanded = parsed.hasActiveFilters,
                    labelFilter = parsed.labelFilter,
                    authorFilter = parsed.authorFilter,
                    sortOption = parsed.sortOption,
                    isComposerOpen = false,
                    errorMessage = null,
                    loadMoreError = null,
                )
            } else {
                current.copy(isComposerOpen = false, errorMessage = null)
            }
        }
        _activeSubpage.update {
            RepoActiveSubpage.ISSUES
        }
        ensureRepoLabelsLoaded()
        loadIssues(targetState)
    }

    fun dismissIssuesSheet() {
        _issuesState.update {
            it.copy(
                isComposerOpen = false,
                composerPreferChooser = false,
                composerInitialTitle = null,
                composerInitialBody = null,
                composerInitialLabels = persistentListOf(),
                composerInitialTemplate = null,
                composerInitialAssignees = persistentListOf(),
                composerInitialMilestone = null,
            )
        }
        _activeSubpage.update {
            if (it == RepoActiveSubpage.ISSUES) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun setIssuesFilter(state: String) {
        setWorkItemFilter(WorkItemKind.ISSUES, state)
    }

    fun setIssuesSearchQuery(query: String) {
        setWorkItemSearchQuery(WorkItemKind.ISSUES, query)
    }

    fun setIssuesLabelFilter(label: String?) {
        setWorkItemLabelFilter(WorkItemKind.ISSUES, label)
    }

    fun setIssuesAuthorFilter(author: String?) {
        setWorkItemAuthorFilter(WorkItemKind.ISSUES, author)
    }

    fun setIssuesSortOption(sort: RepoIssueSort) {
        setWorkItemSortOption(WorkItemKind.ISSUES, sort)
    }

    fun clearIssuesFilters() {
        clearWorkItemFilters(WorkItemKind.ISSUES)
    }

    fun refreshIssues() {
        loadIssues(isRefresh = true)
    }

    fun loadIssues(
        state: String = _issuesState.value.filterState,
        debounceMs: Long = 0L,
        isRefresh: Boolean = false,
    ) {
        loadWorkItemsPageOne(
            kind = WorkItemKind.ISSUES,
            state = state,
            debounceMs = debounceMs,
            isRefresh = isRefresh,
        )
    }

    fun loadMoreIssues() {
        loadMoreWorkItems(WorkItemKind.ISSUES)
    }

    @Suppress("LongParameterList")
    fun openIssueComposer(
        preferChooser: Boolean = false,
        initialTitle: String? = null,
        initialBody: String? = null,
        initialLabels: List<String> = emptyList(),
        initialTemplate: String? = null,
        initialAssignees: List<String> = emptyList(),
        initialMilestone: String? = null,
    ) {
        val normalizedTitle = initialTitle?.takeIf { it.isNotBlank() }
        val normalizedBody = initialBody?.takeIf { it.isNotBlank() }
        val normalizedLabels =
            initialLabels
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toImmutableList()
        val normalizedTemplate = initialTemplate?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedAssignees =
            initialAssignees
                .map { it.trim().trimStart('@').trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toImmutableList()
        val normalizedMilestone = initialMilestone?.trim()?.takeIf { it.isNotEmpty() }
        _issuesState.update {
            it.copy(
                isComposerOpen = true,
                composerLaunchRequestId = it.composerLaunchRequestId + 1,
                composerPreferChooser = preferChooser,
                composerInitialTitle = normalizedTitle,
                composerInitialBody = normalizedBody,
                composerInitialLabels = normalizedLabels,
                composerInitialTemplate = normalizedTemplate,
                composerInitialAssignees = normalizedAssignees,
                composerInitialMilestone = normalizedMilestone,
            )
        }
        loadIssueTemplates()
        if (overviewState.value.canTriageIssues) {
            ensureRepoLabelsLoaded()
            if (normalizedMilestone != null) {
                loadIssueComposerTriageOptions(IssueComposerTriageKind.MILESTONE)
            }
        }
    }

    fun dismissIssueComposer() {
        _issuesState.update {
            it.copy(
                isComposerOpen = false,
                composerPreferChooser = false,
                composerInitialTitle = null,
                composerInitialBody = null,
                composerInitialLabels = persistentListOf(),
                composerInitialTemplate = null,
                composerInitialAssignees = persistentListOf(),
                composerInitialMilestone = null,
            )
        }
    }

    fun loadIssueTemplates(force: Boolean = false) {
        val key = repoKey.value ?: return
        val current = _issuesState.value
        if (current.isLoadingTemplates || (current.hasLoadedTemplates && !force)) return
        val ref = overviewState.value.activeBranch.ifBlank { null }
        viewModelScope.launch {
            _issuesState.update {
                it.copy(
                    isLoadingTemplates = true,
                    templateLoadError = null,
                )
            }
            val result = repository.getIssueTemplates(owner = key.owner, repo = key.name, ref = ref)
            if (repoKey.value != key) return@launch
            result
                .onSuccess { discovery ->
                    _issuesState.update {
                        it.copy(
                            issueTemplates = discovery.templates.toImmutableList(),
                            issueTemplateConfig = discovery.config,
                            isLoadingTemplates = false,
                            hasLoadedTemplates = true,
                            templateLoadError = null,
                        )
                    }
                }.onFailure { error ->
                    _issuesState.update {
                        it.copy(
                            isLoadingTemplates = false,
                            hasLoadedTemplates = false,
                            templateLoadError = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    fun loadIssueComposerTriageOptions(
        kind: IssueComposerTriageKind,
        force: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        when (kind) {
            IssueComposerTriageKind.LABELS -> {
                val current = _issuesState.value
                if (current.isLoadingLabels || (current.availableLabels.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    _issuesState.update {
                        it.copy(
                            isLoadingLabels = true,
                            labelsError = null,
                        )
                    }
                    repository
                        .getRepoLabels(key.owner, key.name)
                        .onSuccess { labels ->
                            if (repoKey.value != key) return@onSuccess
                            val immutable = labels.toImmutableList()
                            _issuesState.update {
                                it.copy(
                                    availableLabels = immutable,
                                    isLoadingLabels = false,
                                    labelsError = null,
                                )
                            }
                            _pullRequestsState.update {
                                it.copy(
                                    availableLabels = immutable,
                                    isLoadingLabels = false,
                                )
                            }
                        }.onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            _issuesState.update {
                                it.copy(
                                    isLoadingLabels = false,
                                    labelsError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
            }
            IssueComposerTriageKind.ASSIGNEES -> {
                val current = _issuesState.value
                if (current.isLoadingAssignees || (current.availableAssignees.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    _issuesState.update {
                        it.copy(
                            isLoadingAssignees = true,
                            assigneesError = null,
                        )
                    }
                    repository
                        .getRepoAssignees(key.owner, key.name)
                        .onSuccess { users ->
                            if (repoKey.value != key) return@onSuccess
                            _issuesState.update {
                                it.copy(
                                    availableAssignees = users.toImmutableList(),
                                    isLoadingAssignees = false,
                                    assigneesError = null,
                                )
                            }
                        }.onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            _issuesState.update {
                                it.copy(
                                    isLoadingAssignees = false,
                                    assigneesError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
            }
            IssueComposerTriageKind.MILESTONE -> {
                val current = _issuesState.value
                if (current.isLoadingMilestones || (current.availableMilestones.isNotEmpty() && !force)) return
                viewModelScope.launch {
                    _issuesState.update {
                        it.copy(
                            isLoadingMilestones = true,
                            milestonesError = null,
                        )
                    }
                    repository
                        .getRepoMilestones(key.owner, key.name, state = "open")
                        .onSuccess { milestones ->
                            if (repoKey.value != key) return@onSuccess
                            _issuesState.update {
                                it.copy(
                                    availableMilestones = milestones.toImmutableList(),
                                    isLoadingMilestones = false,
                                    milestonesError = null,
                                )
                            }
                        }.onFailure { error ->
                            if (repoKey.value != key) return@onFailure
                            _issuesState.update {
                                it.copy(
                                    isLoadingMilestones = false,
                                    milestonesError = GitHubErrorFormatter.classify(error),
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
        if (cleanTitle.isBlank() || _issuesState.value.isCreatingIssue) return
        val allowTriage = overviewState.value.canTriageIssues
        val submittedLabels = if (allowTriage) labels else emptyList()
        val submittedAssignees = if (allowTriage) assignees else emptyList()
        val submittedMilestone = if (allowTriage) milestone else null
        viewModelScope.launch {
            _issuesState.update {
                it.copy(isCreatingIssue = true)
            }
            val result =
                repository.createIssue(
                    owner = key.owner,
                    repo = key.name,
                    title = cleanTitle,
                    body = body.trim(),
                    labels = submittedLabels,
                    assignees = submittedAssignees,
                    milestone = submittedMilestone,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess { created ->
                    _issuesState.update {
                        it.copy(
                            isCreatingIssue = false,
                            isComposerOpen = false,
                            filterState = "open",
                        )
                    }
                    loadIssues("open")
                    onResult(Result.success(created.number))
                }.onFailure { error ->
                    _issuesState.update {
                        it.copy(isCreatingIssue = false)
                    }
                    onResult(Result.failure(error))
                }
        }
    }

    // --- Pull Requests Sheet ---

    fun openPullRequestsSheet(initialQuery: String? = null) {
        val key = repoKey.value
        val parsed =
            initialQuery?.let {
                RepoWorkItemQueryParser.parse(
                    rawQuery = it,
                    owner = key?.owner,
                    repo = key?.name,
                )
            }
        if (parsed != null) {
            _pullRequestsSearchQuery.value = parsed.searchQuery
        }
        val targetState =
            if (parsed != null) {
                parsed.filterState
            } else {
                _pullRequestsState.value.filterState
            }
        _pullRequestsState.update { current ->
            if (parsed != null) {
                current.copy(
                    filterState = parsed.filterState,
                    omitStateInSearch = parsed.omitStateInSearch,
                    initialFiltersExpanded = parsed.hasActiveFilters,
                    labelFilter = parsed.labelFilter,
                    authorFilter = parsed.authorFilter,
                    sortOption = parsed.sortOption,
                    errorMessage = null,
                    loadMoreError = null,
                )
            } else {
                current.copy(errorMessage = null)
            }
        }
        _activeSubpage.update {
            RepoActiveSubpage.PULL_REQUESTS
        }
        ensureRepoLabelsLoaded()
        loadPullRequests(targetState)
    }

    fun dismissPullRequestsSheet() {
        _pullRequestsState.update {
            it.copy(
                isComposerOpen = false,
            )
        }
        _activeSubpage.update {
            if (it == RepoActiveSubpage.PULL_REQUESTS) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun openPrComposer(
        initialBase: String? = null,
        initialHead: String? = null,
        returnSubpage: RepoActiveSubpage? = null,
    ) {
        val currentPr = _pullRequestsState.value
        val cachedBranches =
            _branchSheetState.value.branches.ifEmpty {
                _compareState.value.branches
            }
        val initialBranches = if (currentPr.branches.isNotEmpty()) currentPr.branches else cachedBranches
        val previousSubpage = _activeSubpage.value
        val resolvedReturnSubpage =
            returnSubpage ?: if (
                previousSubpage != RepoActiveSubpage.PULL_REQUESTS &&
                previousSubpage != RepoActiveSubpage.NONE
            ) {
                previousSubpage
            } else {
                null
            }
        val defaultBase =
            overviewState.value.repo
                ?.defaultBranch
                ?.ifBlank { null }
                ?: overviewState.value.activeBranch.ifBlank { "main" }
        _pullRequestsState.update {
            currentPr.copy(
                isComposerOpen = true,
                branches = initialBranches,
                branchesError = null,
                initialBaseBranch = initialBase?.trim()?.ifBlank { null },
                initialHeadBranch = initialHead?.trim()?.ifBlank { null },
                composerReturnSubpage = resolvedReturnSubpage,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.PULL_REQUESTS
        }
        if (initialBranches.isEmpty() && !currentPr.isLoadingBranches) {
            loadPrComposerBranches()
        }
        loadPrTemplates(defaultBase)
    }

    fun loadPrTemplates(baseBranch: String) {
        val key = repoKey.value ?: return
        val cleanBase = baseBranch.trim().ifBlank { return }
        val current = _pullRequestsState.value
        if (current.isLoadingPrTemplates && current.prTemplatesBranch == cleanBase) return
        if (!current.isLoadingPrTemplates && current.prTemplatesBranch == cleanBase) return
        viewModelScope.launch {
            _pullRequestsState.update {
                it.copy(
                    isLoadingPrTemplates = true,
                    prTemplatesBranch = cleanBase,
                )
            }
            val result =
                repository.getPullRequestTemplates(
                    owner = key.owner,
                    repo = key.name,
                    ref = cleanBase,
                )
            if (repoKey.value != key || _pullRequestsState.value.prTemplatesBranch != cleanBase) {
                return@launch
            }
            result
                .onSuccess { templates ->
                    _pullRequestsState.update {
                        it.copy(
                            prTemplates = templates.toImmutableList(),
                            isLoadingPrTemplates = false,
                        )
                    }
                }.onFailure {
                    _pullRequestsState.update {
                        it.copy(
                            prTemplates = persistentListOf(),
                            isLoadingPrTemplates = false,
                        )
                    }
                }
        }
    }

    fun dismissPrComposer() {
        if (_pullRequestsState.value.isCreatingPr) return
        val restoreSubpage = _pullRequestsState.value.composerReturnSubpage
        _pullRequestsState.update {
            it.copy(
                isComposerOpen = false,
                initialBaseBranch = null,
                initialHeadBranch = null,
                composerReturnSubpage = null,
            )
        }
        if (restoreSubpage != null) {
            _activeSubpage.value = restoreSubpage
        }
    }

    fun loadPrComposerBranches() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            _pullRequestsState.update {
                it.copy(
                    isLoadingBranches = true,
                    branchesError = null,
                )
            }
            repository
                .getRepoBranches(key.owner, key.name)
                .onSuccess { branches ->
                    if (repoKey.value != key) return@onSuccess
                    _pullRequestsState.update {
                        it.copy(
                            branches = branches.toImmutableList(),
                            isLoadingBranches = false,
                            branchesError = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    _pullRequestsState.update {
                        it.copy(
                            isLoadingBranches = false,
                            branchesError = GitHubErrorFormatter.classify(error),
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
            _pullRequestsState.value.isCreatingPr
        ) {
            return
        }
        viewModelScope.launch {
            _pullRequestsState.update {
                it.copy(isCreatingPr = true)
            }
            val result =
                repository.createPullRequest(
                    owner = key.owner,
                    repo = key.name,
                    title = cleanTitle,
                    body = body.trim().ifBlank { null },
                    head = cleanHead,
                    base = cleanBase,
                    draft = draft,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess { createdPr ->
                    _pullRequestsState.update {
                        it.copy(
                            isCreatingPr = false,
                            isComposerOpen = false,
                            initialBaseBranch = null,
                            initialHeadBranch = null,
                            composerReturnSubpage = null,
                            filterState = "open",
                        )
                    }
                    loadPullRequests("open")
                    onResult(Result.success(createdPr))
                }.onFailure { error ->
                    _pullRequestsState.update {
                        it.copy(isCreatingPr = false)
                    }
                    onResult(Result.failure(error))
                }
        }
    }

    fun setPullRequestsFilter(state: String) {
        setWorkItemFilter(WorkItemKind.PULL_REQUESTS, state)
    }

    fun setPullRequestsSearchQuery(query: String) {
        setWorkItemSearchQuery(WorkItemKind.PULL_REQUESTS, query)
    }

    fun setPullRequestsLabelFilter(label: String?) {
        setWorkItemLabelFilter(WorkItemKind.PULL_REQUESTS, label)
    }

    fun setPullRequestsAuthorFilter(author: String?) {
        setWorkItemAuthorFilter(WorkItemKind.PULL_REQUESTS, author)
    }

    fun setPullRequestsSortOption(sort: RepoIssueSort) {
        setWorkItemSortOption(WorkItemKind.PULL_REQUESTS, sort)
    }

    fun clearPullRequestsFilters() {
        clearWorkItemFilters(WorkItemKind.PULL_REQUESTS)
    }

    fun refreshPullRequests() {
        loadPullRequests(isRefresh = true)
    }

    fun loadPullRequests(
        state: String = _pullRequestsState.value.filterState,
        debounceMs: Long = 0L,
        isRefresh: Boolean = false,
    ) {
        loadWorkItemsPageOne(
            kind = WorkItemKind.PULL_REQUESTS,
            state = state,
            debounceMs = debounceMs,
            isRefresh = isRefresh,
        )
    }

    fun loadMorePullRequests() {
        loadMoreWorkItems(WorkItemKind.PULL_REQUESTS)
    }

    private enum class WorkItemKind(
        val loadSlot: String,
        val loadMoreSlot: String,
    ) {
        ISSUES(loadSlot = "issues", loadMoreSlot = "issuesMore"),
        PULL_REQUESTS(loadSlot = "pullRequests", loadMoreSlot = "pullRequestsMore"),
    }

    private sealed interface WorkItemPage {
        data class Issues(
            val paged: PagedResult<IssueSummary>,
        ) : WorkItemPage

        data class PullRequests(
            val paged: PullRequestsPage,
        ) : WorkItemPage
    }

    private fun workItemFilterSnapshot(kind: WorkItemKind): WorkItemFilterSnapshot =
        when (kind) {
            WorkItemKind.ISSUES -> _issuesState.value.filterSnapshot(_issuesSearchQuery.value)
            WorkItemKind.PULL_REQUESTS -> _pullRequestsState.value.filterSnapshot(_pullRequestsSearchQuery.value)
        }

    private fun updateWorkItemFilter(
        kind: WorkItemKind,
        transform: (WorkItemFilterSnapshot) -> WorkItemFilterSnapshot,
    ) {
        when (kind) {
            WorkItemKind.ISSUES ->
                _issuesState.update { sheet ->
                    val next = transform(sheet.filterSnapshot(_issuesSearchQuery.value))
                    sheet.copy(
                        filterState = next.filterState,
                        omitStateInSearch = next.omitStateInSearch,
                        labelFilter = next.labelFilter,
                        authorFilter = next.authorFilter,
                        sortOption = next.sortOption,
                        loadMoreError = null,
                    )
                }
            WorkItemKind.PULL_REQUESTS ->
                _pullRequestsState.update { sheet ->
                    val next = transform(sheet.filterSnapshot(_pullRequestsSearchQuery.value))
                    sheet.copy(
                        filterState = next.filterState,
                        omitStateInSearch = next.omitStateInSearch,
                        labelFilter = next.labelFilter,
                        authorFilter = next.authorFilter,
                        sortOption = next.sortOption,
                        loadMoreError = null,
                    )
                }
        }
    }

    private fun setWorkItemFilter(
        kind: WorkItemKind,
        state: String,
    ) {
        val hasItems =
            when (kind) {
                WorkItemKind.ISSUES -> _issuesState.value.issues.isNotEmpty()
                WorkItemKind.PULL_REQUESTS -> _pullRequestsState.value.pullRequests.isNotEmpty()
            }
        val snapshot = workItemFilterSnapshot(kind)
        if (snapshot.filterState == state && !snapshot.omitStateInSearch && hasItems) return
        updateWorkItemFilter(kind) { it.copy(filterState = state, omitStateInSearch = false) }
        loadWorkItemsPageOne(kind = kind, state = state)
    }

    private fun setWorkItemSearchQuery(
        kind: WorkItemKind,
        query: String,
    ) {
        val queryFlow =
            when (kind) {
                WorkItemKind.ISSUES -> _issuesSearchQuery
                WorkItemKind.PULL_REQUESTS -> _pullRequestsSearchQuery
            }
        if (queryFlow.value == query) return
        queryFlow.value = query
        loadWorkItemsPageOne(kind = kind, debounceMs = WORK_ITEM_SEARCH_DEBOUNCE_MS)
    }

    private fun setWorkItemLabelFilter(
        kind: WorkItemKind,
        label: String?,
    ) {
        val normalized = label?.trim()?.takeIf { it.isNotEmpty() }
        if (workItemFilterSnapshot(kind).labelFilter == normalized) return
        updateWorkItemFilter(kind) { it.copy(labelFilter = normalized) }
        loadWorkItemsPageOne(kind = kind)
    }

    private fun setWorkItemAuthorFilter(
        kind: WorkItemKind,
        author: String?,
    ) {
        val normalized = author?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
        if (workItemFilterSnapshot(kind).authorFilter == normalized) return
        updateWorkItemFilter(kind) { it.copy(authorFilter = normalized) }
        loadWorkItemsPageOne(kind = kind)
    }

    private fun setWorkItemSortOption(
        kind: WorkItemKind,
        sort: RepoIssueSort,
    ) {
        if (workItemFilterSnapshot(kind).sortOption == sort) return
        updateWorkItemFilter(kind) { it.copy(sortOption = sort) }
        loadWorkItemsPageOne(kind = kind)
    }

    private fun clearWorkItemFilters(kind: WorkItemKind) {
        if (!workItemFilterSnapshot(kind).hasActiveFilters) return
        when (kind) {
            WorkItemKind.ISSUES -> _issuesSearchQuery.value = ""
            WorkItemKind.PULL_REQUESTS -> _pullRequestsSearchQuery.value = ""
        }
        updateWorkItemFilter(kind) {
            it.copy(
                searchQuery = "",
                omitStateInSearch = false,
                labelFilter = null,
                authorFilter = null,
                sortOption = RepoIssueSort.UPDATED,
            )
        }
        loadWorkItemsPageOne(kind = kind)
    }

    private suspend fun fetchWorkItemPage(
        kind: WorkItemKind,
        key: RepoKey,
        filter: WorkItemFilterSnapshot,
        page: Int,
    ): Result<WorkItemPage> {
        val searchState = if (filter.omitStateInSearch) null else filter.filterState
        return when (kind) {
            WorkItemKind.ISSUES -> {
                val result =
                    if (filter.hasActiveFilters) {
                        repository.searchRepoIssuesPaged(
                            owner = key.owner,
                            repo = key.name,
                            isPullRequest = false,
                            state = searchState,
                            query = filter.searchQuery,
                            label = filter.labelFilter,
                            author = filter.authorFilter,
                            sort = filter.sortOption.apiValue,
                            page = page,
                        )
                    } else {
                        repository.getRepoIssuesPaged(
                            owner = key.owner,
                            repo = key.name,
                            state = filter.filterState,
                            includePullRequests = false,
                            page = page,
                        )
                    }
                result.map { WorkItemPage.Issues(it) }
            }
            WorkItemKind.PULL_REQUESTS -> {
                val result: Result<PullRequestsPage> =
                    if (filter.hasActiveFilters) {
                        repository
                            .searchRepoIssuesPaged(
                                owner = key.owner,
                                repo = key.name,
                                isPullRequest = true,
                                state = searchState,
                                query = filter.searchQuery,
                                label = filter.labelFilter,
                                author = filter.authorFilter,
                                sort = filter.sortOption.apiValue,
                                page = page,
                            ).map { paged ->
                                PullRequestsPage(
                                    pullRequests =
                                        paged.items
                                            .map { it.toPullRequestSummary(key.owner, key.name) }
                                            .toImmutableList(),
                                    commentCounts =
                                        paged.items
                                            .associate { it.number to it.commentsCount }
                                            .toImmutableMap(),
                                    page = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                )
                            }
                    } else {
                        repository
                            .getRepoPullRequestsPaged(
                                owner = key.owner,
                                repo = key.name,
                                state = filter.filterState,
                                page = page,
                            ).map { paged ->
                                PullRequestsPage(
                                    pullRequests = paged.items.toImmutableList(),
                                    commentCounts = persistentMapOf(),
                                    page = paged.page,
                                    hasNextPage = paged.hasNextPage,
                                )
                            }
                    }
                result.map { WorkItemPage.PullRequests(it) }
            }
        }
    }

    private fun loadWorkItemsPageOne(
        kind: WorkItemKind,
        state: String = workItemFilterSnapshot(kind).filterState,
        debounceMs: Long = 0L,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        launchLatest(kind.loadSlot) {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val snapshot = workItemFilterSnapshot(kind).copy(filterState = state)
            when (kind) {
                WorkItemKind.ISSUES ->
                    _issuesState.update {
                        it.copy(
                            filterState = state,
                            isLoading = !isRefresh,
                            isRefreshing = isRefresh,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = if (isRefresh) it.errorMessage else null,
                        )
                    }
                WorkItemKind.PULL_REQUESTS ->
                    _pullRequestsState.update {
                        it.copy(
                            filterState = state,
                            isLoading = !isRefresh,
                            isRefreshing = isRefresh,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = if (isRefresh) it.errorMessage else null,
                        )
                    }
            }
            val shouldLoadPinned =
                kind == WorkItemKind.ISSUES &&
                    shouldShowPinnedIssues(
                        filterState = state,
                        searchQuery = snapshot.searchQuery,
                        labelFilter = snapshot.labelFilter,
                        authorFilter = snapshot.authorFilter,
                    )
            val (pageResult, pinnedIssues) =
                coroutineScope {
                    val pageDeferred =
                        async {
                            fetchWorkItemPage(kind = kind, key = key, filter = snapshot, page = 1)
                        }
                    val pinnedDeferred =
                        if (shouldLoadPinned) {
                            async { fetchPinnedIssuesBestEffort(key) }
                        } else {
                            null
                        }
                    pageDeferred.await() to pinnedDeferred?.await().orEmpty()
                }
            pageResult
                .onSuccess { page ->
                    if (repoKey.value != key) return@onSuccess
                    applyWorkItemsPageOneSuccess(page = page, pinnedIssues = pinnedIssues)
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    applyWorkItemsPageOneFailure(kind = kind, isRefresh = isRefresh, error = error)
                }
        }
    }

    private suspend fun fetchPinnedIssuesBestEffort(key: RepoKey): List<IssueSummary> =
        try {
            repository
                .getRepoPinnedIssues(owner = key.owner, repo = key.name)
                .getOrDefault(emptyList())
                .take(MAX_PINNED_ISSUES)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            emptyList()
        }

    private fun applyWorkItemsPageOneSuccess(
        page: WorkItemPage,
        pinnedIssues: List<IssueSummary>,
    ) {
        when (page) {
            is WorkItemPage.Issues ->
                _issuesState.update {
                    it.copy(
                        pinnedIssues = pinnedIssues.toImmutableList(),
                        issues = page.paged.items.toImmutableList(),
                        isLoading = false,
                        isRefreshing = false,
                        page = page.paged.page,
                        hasMore = page.paged.hasNextPage,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = null,
                    )
                }
            is WorkItemPage.PullRequests ->
                _pullRequestsState.update {
                    it.copy(
                        pullRequests = page.paged.pullRequests,
                        commentCounts = page.paged.commentCounts,
                        isLoading = false,
                        isRefreshing = false,
                        page = page.paged.page,
                        hasMore = page.paged.hasNextPage,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = null,
                    )
                }
        }
    }

    private fun applyWorkItemsPageOneFailure(
        kind: WorkItemKind,
        isRefresh: Boolean,
        error: Throwable,
    ) {
        when (kind) {
            WorkItemKind.ISSUES ->
                _issuesState.update { sheet ->
                    val (hasMore, errorMessage) =
                        resolvePagedSheetFailure(
                            isRefresh = isRefresh,
                            currentHasMore = sheet.hasMore,
                            error = error,
                        )
                    sheet.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasMore = hasMore,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = errorMessage,
                    )
                }
            WorkItemKind.PULL_REQUESTS ->
                _pullRequestsState.update { sheet ->
                    val (hasMore, errorMessage) =
                        resolvePagedSheetFailure(
                            isRefresh = isRefresh,
                            currentHasMore = sheet.hasMore,
                            error = error,
                        )
                    sheet.copy(
                        isLoading = false,
                        isRefreshing = false,
                        hasMore = hasMore,
                        isLoadingMore = false,
                        loadMoreError = null,
                        errorMessage = errorMessage,
                    )
                }
        }
    }

    private fun loadMoreWorkItems(kind: WorkItemKind) {
        val key = repoKey.value ?: return
        val canLoadMore: Boolean
        val nextPage: Int
        when (kind) {
            WorkItemKind.ISSUES -> {
                val current = _issuesState.value
                canLoadMore = current.hasMore && !current.isLoading && !current.isLoadingMore
                nextPage = current.page + 1
            }
            WorkItemKind.PULL_REQUESTS -> {
                val current = _pullRequestsState.value
                canLoadMore = current.hasMore && !current.isLoading && !current.isLoadingMore
                nextPage = current.page + 1
            }
        }
        if (!canLoadMore) return
        val snapshot = workItemFilterSnapshot(kind)
        launchLatest(kind.loadMoreSlot) {
            when (kind) {
                WorkItemKind.ISSUES -> _issuesState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
                WorkItemKind.PULL_REQUESTS ->
                    _pullRequestsState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            }
            fetchWorkItemPage(kind = kind, key = key, filter = snapshot, page = nextPage)
                .onSuccess { page ->
                    if (repoKey.value != key || workItemFilterSnapshot(kind) != snapshot) {
                        return@onSuccess
                    }
                    applyWorkItemsLoadMoreSuccess(page)
                }.onFailure { error ->
                    if (repoKey.value != key || workItemFilterSnapshot(kind) != snapshot) {
                        return@onFailure
                    }
                    val classifiedError = GitHubErrorFormatter.classify(error)
                    when (kind) {
                        WorkItemKind.ISSUES ->
                            _issuesState.update { it.copy(isLoadingMore = false, loadMoreError = classifiedError) }
                        WorkItemKind.PULL_REQUESTS ->
                            _pullRequestsState.update {
                                it.copy(isLoadingMore = false, loadMoreError = classifiedError)
                            }
                    }
                }
        }
    }

    private fun applyWorkItemsLoadMoreSuccess(page: WorkItemPage) {
        when (page) {
            is WorkItemPage.Issues ->
                _issuesState.update { sheet ->
                    val existingIds = sheet.issues.mapTo(HashSet()) { it.id }
                    val appended = page.paged.items.filterNot { it.id in existingIds }
                    sheet.copy(
                        issues = (sheet.issues + appended).toImmutableList(),
                        page = page.paged.page,
                        hasMore = page.paged.hasNextPage,
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
            is WorkItemPage.PullRequests ->
                _pullRequestsState.update { sheet ->
                    val existingIds = sheet.pullRequests.mapTo(HashSet()) { it.id }
                    val appended = page.paged.pullRequests.filterNot { it.id in existingIds }
                    val mergedCommentCounts =
                        if (page.paged.commentCounts.isEmpty()) {
                            sheet.commentCounts
                        } else {
                            (sheet.commentCounts + page.paged.commentCounts).toImmutableMap()
                        }
                    sheet.copy(
                        pullRequests = (sheet.pullRequests + appended).toImmutableList(),
                        commentCounts = mergedCommentCounts,
                        page = page.paged.page,
                        hasMore = page.paged.hasNextPage,
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
        }
    }

    private fun IssueSummary.toPullRequestSummary(
        owner: String,
        repo: String,
    ): PullRequestDetail {
        val prState =
            if (state.equals("closed", ignoreCase = true)) {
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

    private data class CommitsLoadRequest(
        val branch: String,
        val pathFilter: String? = null,
        val rawRefAndPath: String? = null,
        val isRefresh: Boolean = false,
        val allowRefResolution: Boolean = false,
        val updateActiveBranchOnSuccess: Boolean = false,
    )

    private sealed interface CommitsNotFoundResolution {
        data class Retry(
            val branch: String,
            val pathFilter: String?,
            val updateActiveBranch: Boolean,
        ) : CommitsNotFoundResolution

        data class Fallback(
            val url: String,
        ) : CommitsNotFoundResolution
    }

    fun consumeCommitsFallbackUrl() {
        _commitsState.update {
            if (it.fallbackExternalUrl == null) {
                it
            } else {
                it.copy(fallbackExternalUrl = null)
            }
        }
    }

    fun clearCommitsPathFilter() {
        val current = _commitsState.value
        if (current.pathFilter == null) return
        val targetBranch = current.loadedBranch?.ifBlank { null } ?: overviewState.value.activeBranch
        loadCommitsInternal(
            CommitsLoadRequest(
                branch = targetBranch,
                pathFilter = null,
                rawRefAndPath = null,
                isRefresh = false,
                allowRefResolution = false,
                updateActiveBranchOnSuccess = false,
            ),
        )
    }

    fun retryCommits() {
        val current = _commitsState.value
        val rawTail =
            current.rawRefAndPath
                ?.trim()
                ?.trim('/')
                ?.ifBlank { null }
        val targetBranch =
            if (rawTail != null && current.loadedBranch == null) {
                rawTail
            } else {
                current.loadedBranch ?: overviewState.value.activeBranch
            }
        loadCommitsInternal(
            CommitsLoadRequest(
                branch = targetBranch,
                pathFilter = current.pathFilter,
                rawRefAndPath = rawTail,
                isRefresh = false,
                allowRefResolution = rawTail != null,
                updateActiveBranchOnSuccess = rawTail != null && current.loadedBranch == null,
            ),
        )
    }

    fun openCommitsSheet(
        branchOverride: String? = null,
        pathFilter: String? = null,
        rawRefAndPath: String? = null,
    ) {
        val normalizedPath = pathFilter?.trim()?.trim('/')?.ifBlank { null }
        val normalizedTail = rawRefAndPath?.trim()?.trim('/')?.ifBlank { null }
        val explicitBranch = branchOverride?.trim()?.ifBlank { null }
        val branch = explicitBranch ?: normalizedTail ?: overviewState.value.activeBranch
        val current = _commitsState.value
        _commitsState.update {
            current.copy(
                selectedCommitSha = null,
                commitDetail = null,
                detailErrorMessage = null,
                fallbackExternalUrl = null,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.COMMITS
        }
        val shouldLoad =
            current.loadedBranch != branch ||
                current.pathFilter != normalizedPath ||
                current.rawRefAndPath != normalizedTail ||
                current.commits.isEmpty()
        if (shouldLoad) {
            loadCommitsInternal(
                CommitsLoadRequest(
                    branch = branch,
                    pathFilter = normalizedPath,
                    rawRefAndPath = normalizedTail,
                    isRefresh = false,
                    allowRefResolution = normalizedTail != null,
                    updateActiveBranchOnSuccess = normalizedTail != null || explicitBranch != null,
                ),
            )
        }
    }

    fun dismissCommitsSheet() {
        _commitsState.update {
            it.copy(
                selectedCommitSha = null,
                commitDetail = null,
                detailErrorMessage = null,
                fallbackExternalUrl = null,
                returnSubpage = null,
            )
        }
        _activeSubpage.update {
            if (it == RepoActiveSubpage.COMMITS) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun refreshCommits() {
        val current = _commitsState.value
        val selectedSha = current.selectedCommitSha
        if (selectedSha != null) {
            openCommitDetail(sha = selectedSha, isRefresh = true)
        } else {
            loadCommitsInternal(
                CommitsLoadRequest(
                    branch = current.loadedBranch ?: overviewState.value.activeBranch,
                    pathFilter = current.pathFilter,
                    rawRefAndPath = current.rawRefAndPath,
                    isRefresh = true,
                    allowRefResolution = false,
                    updateActiveBranchOnSuccess = false,
                ),
            )
        }
    }

    fun loadCommits(
        branch: String = overviewState.value.activeBranch,
        isRefresh: Boolean = false,
        pathFilter: String? = null,
    ) {
        loadCommitsInternal(
            CommitsLoadRequest(
                branch = branch,
                pathFilter = pathFilter,
                rawRefAndPath = null,
                isRefresh = isRefresh,
                allowRefResolution = false,
                updateActiveBranchOnSuccess = false,
            ),
        )
    }

    private fun loadCommitsInternal(request: CommitsLoadRequest) {
        val key = repoKey.value ?: return
        val normalizedPath =
            request.pathFilter
                ?.trim()
                ?.trim('/')
                ?.ifBlank { null }
        val normalizedTail =
            request.rawRefAndPath
                ?.trim()
                ?.trim('/')
                ?.ifBlank { null }
        launchLatest("commits") {
            _commitsState.update {
                it.copy(
                    pathFilter = normalizedPath,
                    rawRefAndPath = normalizedTail,
                    fallbackExternalUrl = null,
                    isLoading = !request.isRefresh,
                    isRefreshing = request.isRefresh,
                    isLoadingMore = false,
                    loadMoreError = null,
                    errorMessage = if (request.isRefresh) it.errorMessage else null,
                )
            }
            fetchCommitsPage(
                key = key,
                branch = request.branch,
                pathFilter = normalizedPath,
                page = 1,
            ).onSuccess { paged ->
                handleCommitsLoadSuccess(
                    key = key,
                    request = request,
                    normalizedPath = normalizedPath,
                    normalizedTail = normalizedTail,
                    paged = paged,
                )
            }.onFailure { error ->
                handleCommitsLoadFailure(
                    key = key,
                    request = request,
                    normalizedPath = normalizedPath,
                    normalizedTail = normalizedTail,
                    error = error,
                )
            }
        }
    }

    private fun handleCommitsLoadSuccess(
        key: RepoKey,
        request: CommitsLoadRequest,
        normalizedPath: String?,
        normalizedTail: String?,
        paged: PagedResult<CommitSummary>,
    ) {
        if (repoKey.value != key) return
        if (request.updateActiveBranchOnSuccess && request.branch.isNotBlank()) {
            localOverrides.update { it.copy(activeBranch = request.branch) }
        }
        _commitsState.update {
            it.copy(
                loadedBranch = request.branch,
                pathFilter = normalizedPath,
                rawRefAndPath = normalizedTail,
                fallbackExternalUrl = null,
                commits = paged.items.toImmutableList(),
                isLoading = false,
                isRefreshing = false,
                page = paged.page,
                hasMore = paged.hasNextPage,
                isLoadingMore = false,
                loadMoreError = null,
                errorMessage = null,
            )
        }
    }

    private suspend fun handleCommitsLoadFailure(
        key: RepoKey,
        request: CommitsLoadRequest,
        normalizedPath: String?,
        normalizedTail: String?,
        error: Throwable,
    ) {
        if (repoKey.value != key) return
        var fallbackUrl: String? = null
        if (normalizedTail != null && GitHubErrorFormatter.isNotFoundError(error)) {
            when (
                val resolution =
                    resolveCommitsNotFound(
                        key = key,
                        cleanTail = normalizedTail,
                        attemptedBranch = request.branch,
                        attemptedPath = normalizedPath,
                        allowRefResolution = request.allowRefResolution,
                    )
            ) {
                is CommitsNotFoundResolution.Retry -> {
                    if (repoKey.value == key) {
                        loadCommitsInternal(
                            CommitsLoadRequest(
                                branch = resolution.branch,
                                pathFilter = resolution.pathFilter,
                                rawRefAndPath = normalizedTail,
                                isRefresh = request.isRefresh,
                                allowRefResolution = false,
                                updateActiveBranchOnSuccess = resolution.updateActiveBranch,
                            ),
                        )
                    }
                    return
                }
                is CommitsNotFoundResolution.Fallback -> {
                    fallbackUrl = resolution.url
                }
            }
        }
        _commitsState.update { sheet ->
            val (hasMore, errorMessage) =
                resolvePagedSheetFailure(
                    isRefresh = request.isRefresh,
                    currentHasMore = sheet.hasMore,
                    error = error,
                )
            sheet.copy(
                fallbackExternalUrl = fallbackUrl,
                isLoading = false,
                isRefreshing = false,
                hasMore = hasMore,
                isLoadingMore = false,
                loadMoreError = null,
                errorMessage = errorMessage,
            )
        }
    }

    private suspend fun fetchCommitsPage(
        key: RepoKey,
        branch: String,
        pathFilter: String?,
        page: Int,
    ): Result<PagedResult<CommitSummary>> {
        val cleanBranch = branch.ifBlank { null }
        val cleanPath = pathFilter?.trim()?.trim('/')?.ifBlank { null }
        return if (cleanPath != null) {
            repository.getRepoFileCommitsPaged(
                owner = key.owner,
                repo = key.name,
                path = cleanPath,
                ref = cleanBranch,
                page = page,
            )
        } else {
            repository.getRepoCommitsPaged(
                owner = key.owner,
                repo = key.name,
                branch = cleanBranch,
                page = page,
            )
        }
    }

    private suspend fun resolveCommitsNotFound(
        key: RepoKey,
        cleanTail: String,
        attemptedBranch: String,
        attemptedPath: String?,
        allowRefResolution: Boolean,
    ): CommitsNotFoundResolution {
        val retryResolution =
            if (allowRefResolution && '/' in cleanTail) {
                val candidates = fetchBranchesAndTagsForRefResolution(key)
                val resolved =
                    candidates?.let {
                        matchLongestRefPrefix(
                            refAndPath = cleanTail,
                            candidates = it,
                            requireNonEmptyPath = false,
                        )
                    }
                if (resolved != null) {
                    val resolvedPath = resolved.second.ifBlank { null }
                    if (resolved.first != attemptedBranch || resolvedPath != attemptedPath) {
                        CommitsNotFoundResolution.Retry(
                            branch = resolved.first,
                            pathFilter = resolvedPath,
                            updateActiveBranch = true,
                        )
                    } else {
                        null
                    }
                } else {
                    val shaSplit = parseCommitShaPrefix(cleanTail)
                    if (shaSplit != null && (shaSplit.first != attemptedBranch || shaSplit.second != attemptedPath)) {
                        CommitsNotFoundResolution.Retry(
                            branch = shaSplit.first,
                            pathFilter = shaSplit.second,
                            updateActiveBranch = false,
                        )
                    } else {
                        null
                    }
                }
            } else {
                null
            }
        return retryResolution
            ?: CommitsNotFoundResolution.Fallback(
                GitHubUrlBuilder.commitsUrlFromTail(
                    owner = key.owner,
                    repo = key.name,
                    refAndPath = cleanTail,
                    webBaseUrl = endpointProvider.webBaseUrl,
                ),
            )
    }

    private fun parseCommitShaPrefix(refAndPath: String): Pair<String, String>? {
        val slashIndex = refAndPath.indexOf('/')
        val sha = if (slashIndex > 0) refAndPath.substring(0, slashIndex) else ""
        val path = if (slashIndex > 0) refAndPath.substring(slashIndex + 1).trim().trim('/') else ""
        return if (path.isNotEmpty() && COMMIT_SHA_PREFIX_REGEX.matches(sha)) sha to path else null
    }

    fun loadMoreCommits() {
        val key = repoKey.value ?: return
        val current = _commitsState.value
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val branch = current.loadedBranch ?: overviewState.value.activeBranch
        val pathFilter =
            current.pathFilter
                ?.trim()
                ?.trim('/')
                ?.ifBlank { null }
        val nextPage = current.page + 1
        launchLatest("commitsMore") {
            _commitsState.update {
                it.copy(isLoadingMore = true, loadMoreError = null)
            }
            fetchCommitsPage(
                key = key,
                branch = branch,
                pathFilter = pathFilter,
                page = nextPage,
            ).onSuccess { paged ->
                val latest = _commitsState.value
                if (repoKey.value != key || latest.loadedBranch != branch || latest.pathFilter != pathFilter) {
                    return@onSuccess
                }
                _commitsState.update { sheet ->
                    val existingShas = sheet.commits.mapTo(HashSet()) { it.sha }
                    val appended = paged.items.filterNot { it.sha in existingShas }
                    sheet.copy(
                        commits = (sheet.commits + appended).toImmutableList(),
                        page = paged.page,
                        hasMore = paged.hasNextPage,
                        isLoadingMore = false,
                        loadMoreError = null,
                    )
                }
            }.onFailure { error ->
                val latest = _commitsState.value
                if (repoKey.value != key || latest.loadedBranch != branch || latest.pathFilter != pathFilter) {
                    return@onFailure
                }
                _commitsState.update {
                    it.copy(
                        isLoadingMore = false,
                        loadMoreError = GitHubErrorFormatter.classify(error),
                    )
                }
            }
        }
    }

    fun openCommitDetail(
        sha: String,
        isRefresh: Boolean = false,
        returnSubpage: RepoActiveSubpage? = null,
    ) {
        val key = repoKey.value ?: return
        launchLatest("commitDetail") {
            val previousSubpage = _activeSubpage.value
            _commitsState.update {
                val resolvedReturnSubpage =
                    returnSubpage ?: when {
                        previousSubpage != RepoActiveSubpage.COMMITS && previousSubpage != RepoActiveSubpage.NONE ->
                            previousSubpage
                        it.selectedCommitSha == sha ->
                            it.returnSubpage
                        else -> null
                    }
                it.copy(
                    selectedCommitSha = sha,
                    commitDetail =
                        if (isRefresh && it.selectedCommitSha == sha) {
                            it.commitDetail
                        } else {
                            null
                        },
                    isLoadingDetail = !isRefresh,
                    isRefreshing = isRefresh,
                    detailErrorMessage = if (isRefresh) it.detailErrorMessage else null,
                    returnSubpage = resolvedReturnSubpage,
                )
            }
            _activeSubpage.value = RepoActiveSubpage.COMMITS
            repository
                .getCommitDetail(key.owner, key.name, sha)
                .onSuccess { detail ->
                    if (repoKey.value != key || _commitsState.value.selectedCommitSha != sha) {
                        return@onSuccess
                    }
                    _commitsState.update {
                        it.copy(
                            commitDetail = detail,
                            isLoadingDetail = false,
                            isRefreshing = false,
                            detailErrorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || _commitsState.value.selectedCommitSha != sha) {
                        return@onFailure
                    }
                    _commitsState.update {
                        it.copy(
                            isLoadingDetail = false,
                            isRefreshing = false,
                            detailErrorMessage =
                                if (isRefresh && it.commitDetail != null) {
                                    it.detailErrorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                        )
                    }
                }
        }
    }

    fun closeCommitDetail() {
        val restoreSubpage = _commitsState.value.returnSubpage
        _commitsState.update {
            it.copy(
                selectedCommitSha = null,
                commitDetail = null,
                isLoadingDetail = false,
                detailErrorMessage = null,
                returnSubpage = null,
            )
        }
        if (restoreSubpage != null) {
            _activeSubpage.value = restoreSubpage
        }
    }

    // --- Compare Refs Subpage ---

    fun openCompare(
        baseRef: String? = null,
        headRef: String? = null,
        returnSubpage: RepoActiveSubpage? = null,
    ) {
        val defaultBranch = resolveCompareDefaultBranch()
        val activeBranch = localOverrides.value.activeBranch?.ifBlank { null } ?: defaultBranch
        val cleanBase = baseRef?.trim()?.ifBlank { null }
        val cleanHead = headRef?.trim()?.ifBlank { null }
        compareBaseWasImplicit = cleanBase == null

        val resolvedBase = cleanBase ?: defaultBranch
        val resolvedHead = cleanHead ?: activeBranch
        val cachedBranches = resolveCachedCompareBranches()
        val cachedTags = _compareState.value.tags.ifEmpty { _branchSheetState.value.tags }
        val resolvedReturnSubpage = resolveCompareReturnSubpage(returnSubpage)

        _branchSheetState.update { it.copy(isOpen = false) }
        _compareState.update { current ->
            val refsChanged = current.baseRef != resolvedBase || current.headRef != resolvedHead
            current.copy(
                baseRef = resolvedBase,
                headRef = resolvedHead,
                comparison = if (refsChanged) null else current.comparison,
                isLoading = if (refsChanged) repoKey.value != null else current.isLoading,
                isRefreshing = if (refsChanged) false else current.isRefreshing,
                branches = cachedBranches,
                tags = cachedTags,
                errorMessage = null,
                returnSubpage = resolvedReturnSubpage,
            )
        }
        _activeSubpage.update { RepoActiveSubpage.COMPARE }
        if (shouldReloadCompareRefs(_compareState.value)) {
            loadCompareRefs()
        }
        loadComparison(base = resolvedBase, head = resolvedHead)
    }

    private fun resolveCompareDefaultBranch(): String =
        overviewState.value.repo
            ?.defaultBranch
            ?.ifBlank { "main" }
            ?: localOverrides.value.loadedRepo
                ?.defaultBranch
                ?.ifBlank { "main" }
            ?: "main"

    private fun resolveCachedCompareBranches(): ImmutableList<RepoBranchItem> =
        _compareState.value.branches.ifEmpty {
            _branchSheetState.value.branches.ifEmpty {
                _pullRequestsState.value.branches
            }
        }

    private fun resolveCompareReturnSubpage(explicitReturnSubpage: RepoActiveSubpage?): RepoActiveSubpage? {
        if (explicitReturnSubpage != null) return explicitReturnSubpage
        val previousSubpage = _activeSubpage.value
        return if (previousSubpage != RepoActiveSubpage.COMPARE && previousSubpage != RepoActiveSubpage.NONE) {
            previousSubpage
        } else {
            _compareState.value.returnSubpage
        }
    }

    fun setCompareBase(ref: String) {
        val cleanRef = ref.trim()
        if (cleanRef.isEmpty()) return
        val current = _compareState.value
        if (current.baseRef == cleanRef && current.comparison != null) return
        val refsChanged = current.baseRef != cleanRef
        compareBaseWasImplicit = false
        _compareState.update {
            it.copy(
                baseRef = cleanRef,
                comparison = if (refsChanged) null else it.comparison,
                isLoading = repoKey.value != null,
                isRefreshing = false,
                errorMessage = null,
            )
        }
        loadComparison(base = cleanRef, head = current.headRef)
    }

    fun setCompareHead(ref: String) {
        val cleanRef = ref.trim()
        if (cleanRef.isEmpty()) return
        val current = _compareState.value
        if (current.headRef == cleanRef && current.comparison != null) return
        val refsChanged = current.headRef != cleanRef
        _compareState.update {
            it.copy(
                headRef = cleanRef,
                comparison = if (refsChanged) null else it.comparison,
                isLoading = repoKey.value != null,
                isRefreshing = false,
                errorMessage = null,
            )
        }
        loadComparison(base = current.baseRef, head = cleanRef)
    }

    fun swapCompareRefs() {
        val current = _compareState.value
        val nextBase = current.headRef
        val nextHead = current.baseRef
        if (nextBase.isBlank() || nextHead.isBlank()) return
        val refsChanged = nextBase != current.baseRef || nextHead != current.headRef
        if (!refsChanged && current.comparison != null) return
        compareBaseWasImplicit = false
        _compareState.update {
            it.copy(
                baseRef = nextBase,
                headRef = nextHead,
                comparison = if (refsChanged) null else it.comparison,
                isLoading = repoKey.value != null,
                isRefreshing = false,
                errorMessage = null,
            )
        }
        loadComparison(base = nextBase, head = nextHead)
    }

    fun selectCompareTab(tab: Int) {
        val clamped = tab.coerceIn(0, 1)
        _compareState.update {
            it.copy(selectedTab = clamped)
        }
    }

    fun refreshCompare() {
        val current = _compareState.value
        if (current.baseRef.isBlank() || current.headRef.isBlank()) return
        if (shouldReloadCompareRefs(current)) {
            loadCompareRefs()
        }
        loadComparison(base = current.baseRef, head = current.headRef, isRefresh = true)
    }

    fun retryCompare() {
        val current = _compareState.value
        if (current.baseRef.isBlank() || current.headRef.isBlank()) return
        if (shouldReloadCompareRefs(current)) {
            loadCompareRefs()
        }
        loadComparison(base = current.baseRef, head = current.headRef, isRefresh = false)
    }

    fun retryCompareRefs() {
        loadCompareRefs()
    }

    fun dismissCompare() {
        compareBaseWasImplicit = false
        val restoreSubpage = _compareState.value.returnSubpage
        _compareState.update { it.copy(returnSubpage = null) }
        _activeSubpage.update { current ->
            if (current == RepoActiveSubpage.COMPARE) {
                restoreSubpage ?: RepoActiveSubpage.NONE
            } else {
                current
            }
        }
    }

    private fun shouldReloadCompareRefs(state: RepoCompareSheetState): Boolean =
        state.branchesError != null ||
            state.tagsError != null ||
            (state.branches.isEmpty() && state.tags.isEmpty())

    private fun loadCompareRefs() {
        val key = repoKey.value ?: return
        launchLatest("compareRefs") {
            _compareState.update {
                it.copy(
                    isLoadingRefs = true,
                    branchesError = null,
                    tagsError = null,
                )
            }
            coroutineScope {
                val branchesDeferred = async { repository.getRepoBranches(key.owner, key.name) }
                val tagsDeferred = async { repository.getRepoTags(key.owner, key.name) }
                val branchesResult = branchesDeferred.await()
                val tagsResult = tagsDeferred.await()
                if (repoKey.value != key) return@coroutineScope
                _compareState.update { current ->
                    val resolvedBranches =
                        branchesResult.getOrNull()?.toImmutableList()
                            ?: current.branches
                    val resolvedTags =
                        tagsResult.getOrNull()?.toImmutableList()
                            ?: current.tags
                    current.copy(
                        branches = resolvedBranches,
                        branchesError = branchesResult.exceptionOrNull()?.let(GitHubErrorFormatter::classify),
                        tags = resolvedTags,
                        tagsError = tagsResult.exceptionOrNull()?.let(GitHubErrorFormatter::classify),
                        isLoadingRefs = false,
                    )
                }
            }
        }
    }

    private fun loadComparison(
        base: String,
        head: String,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        val cleanBase = base.trim()
        val cleanHead = head.trim()
        if (cleanBase.isEmpty() || cleanHead.isEmpty()) return
        val repoFullName = "${key.owner}/${key.name}"
        launchLatest("compareDiff") {
            _compareState.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            val result =
                if (isRefresh) {
                    repository.withForceRefresh {
                        repository.compareRefs(repoFullName, cleanBase, cleanHead)
                    }
                } else {
                    repository.compareRefs(repoFullName, cleanBase, cleanHead)
                }
            if (repoKey.value != key) return@launchLatest
            val latestCompare = _compareState.value
            if (latestCompare.baseRef != cleanBase || latestCompare.headRef != cleanHead) {
                return@launchLatest
            }
            result
                .onSuccess { comparison ->
                    _compareState.update {
                        it.copy(
                            comparison = comparison,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    _compareState.update {
                        it.copy(
                            comparison = if (isRefresh) it.comparison else null,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    // --- Actions Sheet ---

    fun openActionsSheet() {
        val current = _actionsState.value
        val cachedBranches = _branchSheetState.value.branches
        val initialBranches =
            if (current.dispatchBranches.isNotEmpty()) {
                current.dispatchBranches
            } else {
                cachedBranches
            }
        _actionsState.update {
            current.copy(
                errorMessage = null,
                dispatchBranches = initialBranches,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.ACTIONS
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
        pendingActionsWorkflowFile = null
        _actionsState.update {
            it.copy(
                selectedRun = null,
                selectedAttemptNumber = null,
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
            )
        }
        _activeSubpage.update {
            if (it == RepoActiveSubpage.ACTIONS) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun navigateUpInActions() {
        val current = _actionsState.value
        when {
            current.selectedJob != null -> {
                _actionsState.update {
                    it.copy(
                        selectedJob = null,
                        jobLogs = null,
                        isLoadingLogs = false,
                        logsError = null,
                    )
                }
            }
            current.selectedRun != null -> {
                _actionsState.update {
                    it.copy(
                        selectedRun = null,
                        selectedAttemptNumber = null,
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

    fun openWorkflowRun(
        run: WorkflowRunItem,
        targetJobId: Long? = null,
        attemptNumber: Int? = null,
    ) {
        val key = repoKey.value ?: return
        val normalizedAttempt = attemptNumber?.takeIf { it > 0 }
        val runId = run.id.toLongOrNull()
        if (runId == null) {
            selectInvalidWorkflowRun(run = run, attemptNumber = normalizedAttempt)
            return
        }
        val fallbackHtmlUrl =
            GitHubUrlBuilder.workflowRunUrl(
                owner = key.owner,
                repo = key.name,
                runId = runId,
                attemptNumber = normalizedAttempt,
                webBaseUrl = endpointProvider.webBaseUrl,
            )
        val shouldHydrateRun = run.needsMetadataHydration()
        val initialRun = if (run.htmlUrl.isBlank()) run.copy(htmlUrl = fallbackHtmlUrl) else run
        launchLatest("workflowRun") {
            _actionsState.update {
                it.copy(
                    selectedRun = initialRun,
                    selectedAttemptNumber = normalizedAttempt,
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
                )
            }
            if (shouldHydrateRun) {
                launch {
                    fetchWorkflowRunDetails(
                        key = key,
                        run = initialRun,
                        runId = runId,
                        fallbackHtmlUrl = fallbackHtmlUrl,
                    )
                }
            }
            launch {
                fetchWorkflowRunJobs(
                    key = key,
                    run = initialRun,
                    runId = runId,
                    targetJobId = targetJobId,
                    attemptNumber = normalizedAttempt,
                )
            }
            launch { fetchWorkflowRunArtifacts(key = key, run = initialRun, runId = runId) }
        }
    }

    private fun selectInvalidWorkflowRun(
        run: WorkflowRunItem,
        attemptNumber: Int?,
    ) {
        _actionsState.update {
            it.copy(
                selectedRun = run,
                selectedAttemptNumber = attemptNumber,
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
            )
        }
    }

    private fun WorkflowRunItem.needsMetadataHydration(): Boolean =
        displayTitle.isBlank() || updatedAt.isBlank() || htmlUrl.isBlank()

    private suspend fun fetchWorkflowRunDetails(
        key: RepoKey,
        run: WorkflowRunItem,
        runId: Long,
        fallbackHtmlUrl: String,
    ) {
        repository
            .getWorkflowRunById(key.owner, key.name, runId)
            .onSuccess { hydrated ->
                if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                    return@onSuccess
                }
                _actionsState.update { state ->
                    val current = state.selectedRun
                    if (repoKey.value != key || current?.id != run.id) {
                        state
                    } else {
                        val resolvedRun =
                            if (hydrated.htmlUrl.isBlank()) {
                                hydrated.copy(htmlUrl = current.htmlUrl.ifBlank { fallbackHtmlUrl })
                            } else {
                                hydrated
                            }
                        state.copy(selectedRun = resolvedRun)
                    }
                }
            }
    }

    private suspend fun fetchWorkflowRunJobs(
        key: RepoKey,
        run: WorkflowRunItem,
        runId: Long,
        targetJobId: Long?,
        attemptNumber: Int? = null,
    ) {
        val jobsResult =
            if (attemptNumber != null && attemptNumber > 0) {
                repository.getWorkflowRunAttemptJobs(key.owner, key.name, runId, attemptNumber)
            } else {
                repository.getWorkflowRunJobs(key.owner, key.name, runId)
            }
        jobsResult
            .onSuccess { jobs ->
                if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                    return@onSuccess
                }
                val uniqueJobs = jobs.distinctBy { job -> job.id }
                _actionsState.update {
                    it.copy(
                        jobs = uniqueJobs.toImmutableList(),
                        isLoadingJobs = false,
                        jobsError = null,
                    )
                }
                if (targetJobId != null) {
                    uniqueJobs.firstOrNull { job -> job.id == targetJobId }?.let { matchingJob ->
                        openWorkflowJobLogs(matchingJob)
                    }
                }
            }.onFailure { error ->
                if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                    return@onFailure
                }
                _actionsState.update {
                    it.copy(
                        isLoadingJobs = false,
                        jobsError = GitHubErrorFormatter.classify(error),
                    )
                }
            }
    }

    private suspend fun fetchWorkflowRunArtifacts(
        key: RepoKey,
        run: WorkflowRunItem,
        runId: Long,
    ) {
        repository
            .getWorkflowRunArtifacts(key.owner, key.name, runId)
            .onSuccess { artifacts ->
                if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                    return@onSuccess
                }
                _actionsState.update {
                    it.copy(
                        artifacts = artifacts.distinctBy { a -> a.id }.toImmutableList(),
                        isLoadingArtifacts = false,
                        artifactsError = null,
                    )
                }
            }.onFailure { error ->
                if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                    return@onFailure
                }
                _actionsState.update {
                    it.copy(
                        isLoadingArtifacts = false,
                        artifactsError = GitHubErrorFormatter.classify(error),
                    )
                }
            }
    }

    fun resolveArtifactDownloadUrl(
        artifact: WorkflowArtifact,
        onResult: (Result<String>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        if (_actionsState.value.downloadingArtifactId != null) return
        viewModelScope.launch {
            _actionsState.update {
                it.copy(downloadingArtifactId = artifact.id)
            }
            val result = repository.resolveArtifactDownloadUrl(key.owner, key.name, artifact.id)
            if (repoKey.value != key) return@launch
            _actionsState.update {
                it.copy(downloadingArtifactId = null)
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
            val result =
                downloadController.enqueue(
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
        val actions = _actionsState.value
        val run = actions.selectedRun ?: return
        openWorkflowRun(run, attemptNumber = actions.selectedAttemptNumber)
    }

    fun refreshActions(selectedTab: Int = 0) {
        val actions = _actionsState.value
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
            _actionsState.update {
                it.copy(
                    isRefreshing = true,
                )
            }
            val attemptNumber = _actionsState.value.selectedAttemptNumber
            val (jobsResult, artifactsResult) =
                coroutineScope {
                    val jobsDeferred =
                        async {
                            if (attemptNumber != null && attemptNumber > 0) {
                                repository.getWorkflowRunAttemptJobs(key.owner, key.name, runId, attemptNumber)
                            } else {
                                repository.getWorkflowRunJobs(key.owner, key.name, runId)
                            }
                        }
                    val artifactsDeferred = async { repository.getWorkflowRunArtifacts(key.owner, key.name, runId) }
                    jobsDeferred.await() to artifactsDeferred.await()
                }
            if (repoKey.value != key || _actionsState.value.selectedRun?.id != run.id) {
                return@launchLatest
            }
            _actionsState.update { current ->
                var updated = current.copy(isRefreshing = false)
                jobsResult
                    .onSuccess { jobs ->
                        updated =
                            updated.copy(
                                jobs = jobs.distinctBy { job -> job.id }.toImmutableList(),
                                isLoadingJobs = false,
                                jobsError = null,
                            )
                    }.onFailure { error ->
                        updated =
                            updated.copy(
                                isLoadingJobs = false,
                                jobsError =
                                    if (updated.jobs.isNotEmpty()) {
                                        updated.jobsError
                                    } else {
                                        GitHubErrorFormatter.classify(
                                            error,
                                        )
                                    },
                            )
                    }
                artifactsResult
                    .onSuccess { artifacts ->
                        updated =
                            updated.copy(
                                artifacts = artifacts.distinctBy { a -> a.id }.toImmutableList(),
                                isLoadingArtifacts = false,
                                artifactsError = null,
                            )
                    }.onFailure { error ->
                        updated =
                            updated.copy(
                                isLoadingArtifacts = false,
                                artifactsError =
                                    if (updated.artifacts.isNotEmpty()) {
                                        updated.artifactsError
                                    } else {
                                        GitHubErrorFormatter.classify(error)
                                    },
                            )
                    }
                updated
            }
        }
    }

    fun openWorkflowJobLogs(
        job: WorkflowJobItem,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        launchLatest("workflowJobLogs") {
            _actionsState.update {
                it.copy(
                    selectedJob = job,
                    jobLogs =
                        if (isRefresh && it.selectedJob?.id == job.id) {
                            it.jobLogs
                        } else {
                            null
                        },
                    isLoadingLogs = !isRefresh,
                    isRefreshing = isRefresh,
                    logsError = if (isRefresh) it.logsError else null,
                )
            }
            repository
                .getWorkflowJobLogs(key.owner, key.name, job.id)
                .onSuccess { logs ->
                    if (repoKey.value != key || _actionsState.value.selectedJob?.id != job.id) {
                        return@onSuccess
                    }
                    _actionsState.update {
                        it.copy(
                            jobLogs = logs,
                            isLoadingLogs = false,
                            isRefreshing = false,
                            logsError = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || _actionsState.value.selectedJob?.id != job.id) {
                        return@onFailure
                    }
                    _actionsState.update {
                        it.copy(
                            isLoadingLogs = false,
                            isRefreshing = false,
                            logsError =
                                if (isRefresh && !it.jobLogs.isNullOrEmpty()) {
                                    it.logsError
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                        )
                    }
                }
        }
    }

    fun retryJobLogs() {
        val job = _actionsState.value.selectedJob ?: return
        openWorkflowJobLogs(job)
    }

    fun updateActionsWorkflowFilter(workflowId: Long?) {
        pendingActionsWorkflowFile = null
        val current = _actionsState.value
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
        val current = _actionsState.value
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
        val current = _actionsState.value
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
        val current = _actionsState.value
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
        val current = _actionsState.value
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
        val current = _actionsState.value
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
        _actionsState.update {
            it.copy(
                workflowIdFilter = workflowId,
                branchFilter = branch,
                statusFilter = status,
                eventFilter = event,
                actorFilter = actor,
                runs = persistentListOf(),
                page = 1,
                hasMore = false,
                isLoadingMore = false,
                loadMoreError = null,
                errorMessage = null,
            )
        }
        loadWorkflowRuns()
    }

    fun loadWorkflowRuns(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        val snapshot = _actionsState.value
        launchLatest("workflowRuns") {
            _actionsState.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    isLoadingMore = false,
                    loadMoreError = null,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            repository
                .getRepoWorkflowRunsPaged(
                    owner = key.owner,
                    repo = key.name,
                    page = 1,
                    workflowId = snapshot.workflowIdFilter,
                    branch = snapshot.branchFilter,
                    status = snapshot.statusFilter,
                    event = snapshot.eventFilter,
                    actor = snapshot.actorFilter,
                ).onSuccess { paged ->
                    if (repoKey.value != key || !_actionsState.value.matchesFilters(snapshot)) {
                        return@onSuccess
                    }
                    _actionsState.update {
                        val deduped = paged.items.distinctBy { run -> run.id }.toImmutableList()
                        val updatedSelectedRun =
                            it.selectedRun?.let { current ->
                                deduped.firstOrNull { refreshed -> refreshed.id == current.id } ?: current
                            }
                        it.copy(
                            runs = deduped,
                            selectedRun = updatedSelectedRun,
                            isLoading = false,
                            isRefreshing = false,
                            hasLoaded = true,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || !_actionsState.value.matchesFilters(snapshot)) {
                        return@onFailure
                    }
                    _actionsState.update {
                        val sheet = it
                        val (hasMore, errorMessage) =
                            resolvePagedSheetFailure(
                                isRefresh = isRefresh,
                                currentHasMore = sheet.hasMore,
                                error = error,
                            )
                        sheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = errorMessage,
                        )
                    }
                }
        }
    }

    fun loadMoreWorkflowRuns() {
        val key = repoKey.value ?: return
        val current = _actionsState.value
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        launchLatest("workflowRunsMore") {
            _actionsState.update {
                it.copy(isLoadingMore = true, loadMoreError = null)
            }
            repository
                .getRepoWorkflowRunsPaged(
                    owner = key.owner,
                    repo = key.name,
                    page = nextPage,
                    workflowId = current.workflowIdFilter,
                    branch = current.branchFilter,
                    status = current.statusFilter,
                    event = current.eventFilter,
                    actor = current.actorFilter,
                ).onSuccess { paged ->
                    if (repoKey.value != key || !_actionsState.value.matchesFilters(current)) {
                        return@onSuccess
                    }
                    _actionsState.update { sheet ->
                        val existingIds = sheet.runs.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        val combined = (sheet.runs + appended).toImmutableList()
                        val updatedSelectedRun =
                            sheet.selectedRun?.let { selected ->
                                combined.firstOrNull { refreshed -> refreshed.id == selected.id } ?: selected
                            }
                        sheet.copy(
                            runs = combined,
                            selectedRun = updatedSelectedRun,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || !_actionsState.value.matchesFilters(current)) {
                        return@onFailure
                    }
                    _actionsState.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    fun cancelWorkflowRun(
        run: WorkflowRunItem,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        performWorkflowRunAction(run, onResult) { owner, repo, runId ->
            repository.cancelWorkflowRun(owner, repo, runId)
        }
    }

    fun rerunWorkflowRun(
        run: WorkflowRunItem,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        performWorkflowRunAction(run, onResult) { owner, repo, runId ->
            repository.rerunWorkflowRun(owner, repo, runId)
        }
    }

    fun rerunWorkflowFailedJobs(
        run: WorkflowRunItem,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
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
            Timber.w("Invalid workflow run ID: %s", run.id)
            onResult(Result.failure(GitHubErrorException(GitHubError.ValidationFailed, "Invalid workflow run ID.")))
            return
        }
        if (_actionsState.value.isPerformingRunAction) return
        viewModelScope.launch {
            _actionsState.update {
                it.copy(
                    isPerformingRunAction = true,
                    activeRunActionId = run.id,
                )
            }
            val result = action(key.owner, key.name, runId)
            if (repoKey.value != key) return@launch
            _actionsState.update {
                it.copy(
                    isPerformingRunAction = false,
                    activeRunActionId = null,
                )
            }
            result.onSuccess {
                loadWorkflowRuns()
                if (_actionsState.value.selectedRun?.id == run.id) {
                    openWorkflowRun(run)
                }
            }
            onResult(result)
        }
    }

    fun openDispatchWorkflowSheet() {
        val currentActions = _actionsState.value
        val cachedBranches = _branchSheetState.value.branches
        val initialBranches =
            if (currentActions.dispatchBranches.isNotEmpty()) {
                currentActions.dispatchBranches
            } else {
                cachedBranches
            }
        _actionsState.update {
            currentActions.copy(
                isDispatchSheetOpen = true,
                workflowsError = null,
                dispatchBranches = initialBranches,
            )
        }
        if (currentActions.workflows.isEmpty() && !currentActions.isLoadingWorkflows) {
            loadRepoWorkflows()
        }
        if (initialBranches.isEmpty() && !currentActions.isLoadingDispatchBranches) {
            loadDispatchBranches()
        }
        repoKey.value?.let(::loadDispatchEnvironments)
    }

    fun dismissDispatchWorkflowSheet() {
        if (_actionsState.value.isDispatchingWorkflow) return
        dispatchInputsLoadJob?.cancel()
        dispatchEnvironmentsLoadJob?.cancel()
        _actionsState.update {
            it.copy(
                isDispatchSheetOpen = false,
                dispatchInputsState =
                    DispatchWorkflowInputsState(
                        environments = it.dispatchInputsState.environments,
                        hasLoadedEnvironments = it.dispatchInputsState.hasLoadedEnvironments,
                    ),
            )
        }
    }

    fun loadWorkflowDispatchInputs(
        workflowPath: String,
        ref: String,
    ) {
        val key = repoKey.value ?: return
        val cleanPath = workflowPath.trim().trimStart('/')
        val cleanRef = ref.trim()
        dispatchInputsLoadJob?.cancel()
        if (cleanPath.isEmpty() || cleanRef.isEmpty()) {
            resetDispatchInputsState(workflowPath = cleanPath, ref = cleanRef, isLoading = false)
            return
        }
        dispatchInputsLoadJob =
            viewModelScope.launch {
                resetDispatchInputsState(workflowPath = cleanPath, ref = cleanRef, isLoading = true)
                repository
                    .getRepoFileContent(
                        owner = key.owner,
                        repo = key.name,
                        path = cleanPath,
                        ref = cleanRef,
                    ).onSuccess { codeFile ->
                        if (!isActive || repoKey.value != key) return@onSuccess
                        val parsed =
                            withContext(Dispatchers.Default) {
                                WorkflowDispatchParser.parse(codeFile.lines.joinToString("\n"))
                            }
                        if (!isActive || repoKey.value != key) return@onSuccess
                        applyParsedWorkflowDispatchInputs(
                            key = key,
                            workflowPath = cleanPath,
                            ref = cleanRef,
                            parsed = parsed,
                        )
                    }.onFailure { error ->
                        if (!isActive || repoKey.value != key) return@onFailure
                        resetDispatchInputsState(
                            workflowPath = cleanPath,
                            ref = cleanRef,
                            isLoading = false,
                            loadError = GitHubErrorFormatter.classify(error),
                        )
                    }
            }
    }

    private fun resetDispatchInputsState(
        workflowPath: String,
        ref: String,
        isLoading: Boolean,
        loadError: GitHubError? = null,
    ) {
        _actionsState.update { state ->
            state.copy(
                dispatchInputsState =
                    state.dispatchInputsState.copy(
                        workflowPath = workflowPath,
                        ref = ref,
                        isLoading = isLoading,
                        loadError = loadError,
                        parseError = null,
                        hasWorkflowDispatchTrigger = true,
                        inputs = persistentListOf(),
                        truncatedCount = 0,
                    ),
            )
        }
    }

    private fun applyParsedWorkflowDispatchInputs(
        key: RepoKey,
        workflowPath: String,
        ref: String,
        parsed: WorkflowDispatchParseResult,
    ) {
        when (parsed) {
            is WorkflowDispatchParseResult.Ready -> {
                _actionsState.update { state ->
                    state.copy(
                        dispatchInputsState =
                            state.dispatchInputsState.copy(
                                workflowPath = workflowPath,
                                ref = ref,
                                isLoading = false,
                                loadError = null,
                                parseError = null,
                                hasWorkflowDispatchTrigger = true,
                                inputs = parsed.inputs.toImmutableList(),
                                truncatedCount = parsed.truncatedCount,
                            ),
                    )
                }
                if (parsed.inputs.any { it.type == WorkflowDispatchInputType.ENVIRONMENT }) {
                    loadDispatchEnvironments(key)
                }
            }
            WorkflowDispatchParseResult.NoWorkflowDispatchTrigger -> {
                _actionsState.update { state ->
                    state.copy(
                        dispatchInputsState =
                            state.dispatchInputsState.copy(
                                workflowPath = workflowPath,
                                ref = ref,
                                isLoading = false,
                                loadError = null,
                                parseError = null,
                                hasWorkflowDispatchTrigger = false,
                                inputs = persistentListOf(),
                                truncatedCount = 0,
                            ),
                    )
                }
            }
            is WorkflowDispatchParseResult.Malformed -> {
                Timber.w("Malformed workflow YAML (%s): %s", parsed.reason, parsed.diagnosticMessage)
                _actionsState.update { state ->
                    state.copy(
                        dispatchInputsState =
                            state.dispatchInputsState.copy(
                                workflowPath = workflowPath,
                                ref = ref,
                                isLoading = false,
                                loadError = null,
                                parseError = parsed.reason,
                                hasWorkflowDispatchTrigger = true,
                                inputs = persistentListOf(),
                                truncatedCount = 0,
                            ),
                    )
                }
            }
        }
    }

    private fun loadDispatchEnvironments(key: RepoKey) {
        val current = _actionsState.value.dispatchInputsState
        if (current.hasLoadedEnvironments || current.isLoadingEnvironments) return
        dispatchEnvironmentsLoadJob?.cancel()
        dispatchEnvironmentsLoadJob =
            viewModelScope.launch {
                _actionsState.update { state ->
                    state.copy(
                        dispatchInputsState = state.dispatchInputsState.copy(isLoadingEnvironments = true),
                    )
                }
                repository
                    .getRepoEnvironments(key.owner, key.name)
                    .onSuccess { environments ->
                        if (!isActive || repoKey.value != key) return@onSuccess
                        _actionsState.update { state ->
                            state.copy(
                                dispatchInputsState =
                                    state.dispatchInputsState.copy(
                                        environments = environments.toImmutableList(),
                                        isLoadingEnvironments = false,
                                        hasLoadedEnvironments = true,
                                    ),
                            )
                        }
                    }.onFailure {
                        if (!isActive || repoKey.value != key) return@onFailure
                        _actionsState.update { state ->
                            state.copy(
                                dispatchInputsState =
                                    state.dispatchInputsState.copy(
                                        environments = persistentListOf(),
                                        isLoadingEnvironments = false,
                                        hasLoadedEnvironments = true,
                                    ),
                            )
                        }
                    }
            }
    }

    fun loadRepoWorkflows(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            _actionsState.update {
                it.copy(
                    isLoadingWorkflows = !isRefresh,
                    isRefreshing = isRefresh,
                    workflowsError = if (isRefresh) it.workflowsError else null,
                )
            }
            val result =
                if (isRefresh) {
                    repository.withForceRefresh {
                        repository.getRepoWorkflows(key.owner, key.name)
                    }
                } else {
                    repository.getRepoWorkflows(key.owner, key.name)
                }
            result
                .onSuccess { workflows ->
                    if (repoKey.value != key) return@onSuccess
                    val activeFirst =
                        workflows
                            .filter { it.state.equals("active", ignoreCase = true) }
                            .ifEmpty { workflows }
                    _actionsState.update {
                        it.copy(
                            workflows = activeFirst.toImmutableList(),
                            isLoadingWorkflows = false,
                            isRefreshing = false,
                            workflowsError = null,
                        )
                    }
                    applyPendingActionsWorkflowFilter(activeFirst)
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    pendingActionsWorkflowFile = null
                    _actionsState.update {
                        it.copy(
                            isLoadingWorkflows = false,
                            isRefreshing = false,
                            workflowsError =
                                if (isRefresh && it.workflows.isNotEmpty()) {
                                    it.workflowsError
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                        )
                    }
                }
        }
    }

    private fun applyPendingActionsWorkflowFilter(workflows: List<WorkflowSummary>) {
        val targetFile = pendingActionsWorkflowFile?.trim()?.trimStart('/')?.ifBlank { null } ?: return
        pendingActionsWorkflowFile = null
        val matched =
            workflows.firstOrNull { workflow ->
                val workflowPath = workflow.path.trim().trimStart('/')
                workflowPath.equals(targetFile, ignoreCase = true) ||
                    workflowPath.substringAfterLast('/').equals(targetFile, ignoreCase = true)
            }
        if (matched != null) {
            updateActionsWorkflowFilter(matched.id)
        }
    }

    private fun loadDispatchBranches() {
        val key = repoKey.value ?: return
        viewModelScope.launch {
            _actionsState.update {
                it.copy(isLoadingDispatchBranches = true)
            }
            repository
                .getRepoBranches(key.owner, key.name)
                .onSuccess { branches ->
                    if (repoKey.value != key) return@onSuccess
                    _actionsState.update {
                        it.copy(
                            dispatchBranches = branches.toImmutableList(),
                            isLoadingDispatchBranches = false,
                        )
                    }
                }.onFailure {
                    if (repoKey.value != key) return@onFailure
                    _actionsState.update {
                        it.copy(isLoadingDispatchBranches = false)
                    }
                }
        }
    }

    fun dispatchWorkflow(
        workflowId: Long,
        ref: String,
        inputs: Map<String, String> = emptyMap(),
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanRef = ref.trim()
        if (cleanRef.isBlank() || _actionsState.value.isDispatchingWorkflow) return
        viewModelScope.launch {
            _actionsState.update {
                it.copy(isDispatchingWorkflow = true)
            }
            val result =
                repository.dispatchWorkflow(
                    owner = key.owner,
                    repo = key.name,
                    workflowId = workflowId,
                    ref = cleanRef,
                    inputs = inputs,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess {
                    dispatchInputsLoadJob?.cancel()
                    dispatchEnvironmentsLoadJob?.cancel()
                    _actionsState.update {
                        it.copy(
                            isDispatchingWorkflow = false,
                            isDispatchSheetOpen = false,
                            dispatchInputsState =
                                DispatchWorkflowInputsState(
                                    environments = it.dispatchInputsState.environments,
                                    hasLoadedEnvironments = it.dispatchInputsState.hasLoadedEnvironments,
                                ),
                        )
                    }
                    loadWorkflowRuns()
                }.onFailure {
                    _actionsState.update {
                        it.copy(isDispatchingWorkflow = false)
                    }
                }
            onResult(result)
        }
    }

    // --- Releases Sheet ---

    fun openReleasesSheet(
        highlightTag: String? = null,
        releaseId: Long? = null,
        selectLatest: Boolean = false,
    ) {
        val current = _releasesState.value
        val requestedTag = highlightTag?.trim()?.ifBlank { null }
        val effectiveTag = requestedTag ?: current.highlightedTag
        val matchedExistingById =
            releaseId?.let { targetId ->
                current.releases.firstOrNull { it.id == targetId.toString() }
            }
        val matchedExistingByTag =
            if (releaseId == null && requestedTag != null) {
                current.releases.firstOrNull { it.tagName == requestedTag }
                    ?: current.releases.firstOrNull { it.tagName.equals(requestedTag, ignoreCase = true) }
            } else {
                null
            }
        val matchedExisting = matchedExistingById ?: matchedExistingByTag
        val shouldLoadById = releaseId != null && matchedExistingById == null
        val shouldLoadByTag = releaseId == null && requestedTag != null && matchedExistingByTag == null
        val latestExisting =
            if (selectLatest && releaseId == null && requestedTag == null) {
                current.releases.firstOrNull { !it.isDraft && !it.isPrerelease }
                    ?: current.releases.firstOrNull { !it.isDraft }
            } else {
                null
            }
        val shouldDeferSelectLatest =
            selectLatest && releaseId == null && requestedTag == null && latestExisting == null
        _releasesState.update {
            current.copy(
                highlightedTag = matchedExisting?.tagName ?: latestExisting?.tagName ?: effectiveTag,
                selectLatestPending = shouldDeferSelectLatest,
                autoSelectedLatestReleaseId = latestExisting?.id ?: current.autoSelectedLatestReleaseId,
                autoSelectedTagReleaseId =
                    matchedExistingByTag?.id ?: if (shouldLoadByTag) null else current.autoSelectedTagReleaseId,
                selectedRelease =
                    matchedExisting
                        ?: latestExisting
                        ?: if (shouldLoadById || shouldLoadByTag) null else current.selectedRelease,
                releases = prioritizeReleaseByTag(current.releases, effectiveTag).toImmutableList(),
                isLoading = if (shouldLoadById || shouldLoadByTag) true else current.isLoading,
                errorMessage = null,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.RELEASES
        }
        when {
            shouldLoadById -> loadReleaseById(releaseId)
            shouldLoadByTag -> loadReleaseByTag(requestedTag)
            current.releases.isEmpty() && !current.isLoading -> loadReleases()
        }
    }

    private fun loadReleaseById(releaseId: Long) {
        val key = repoKey.value ?: return
        launchLatest("release_by_id") {
            repository
                .getRepoReleaseById(key.owner, key.name, releaseId)
                .onSuccess { release ->
                    if (repoKey.value != key) return@onSuccess
                    _releasesState.update { sheet ->
                        val existing = sheet.releases
                        val updatedList =
                            if (existing.any { it.id == release.id }) {
                                existing
                            } else {
                                (listOf(release) + existing).toImmutableList()
                            }
                        sheet.copy(
                            releases = updatedList,
                            selectedRelease = release,
                            highlightedTag = release.tagName,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    // Warm the list behind it without blocking detail rendering
                    if (_releasesState.value.releases.size <= 1) {
                        loadReleases()
                    }
                }.onFailure {
                    if (repoKey.value != key) return@onFailure
                    _releasesState.update { sheet ->
                        sheet.copy(
                            isLoading = false,
                        )
                    }
                    loadReleases()
                }
        }
    }

    private fun loadReleaseByTag(tag: String) {
        val key = repoKey.value ?: return
        launchLatest("release_by_tag") {
            repository
                .getRepoReleaseByTag(key.owner, key.name, tag)
                .onSuccess { release ->
                    if (repoKey.value != key) return@onSuccess
                    _releasesState.update { sheet ->
                        val existing = sheet.releases
                        val updatedList =
                            if (existing.any { it.id == release.id }) {
                                prioritizeReleaseByTag(existing, release.tagName).toImmutableList()
                            } else {
                                (listOf(release) + existing).toImmutableList()
                            }
                        sheet.copy(
                            releases = updatedList,
                            selectedRelease = release,
                            highlightedTag = release.tagName,
                            autoSelectedTagReleaseId = release.id,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    // Warm the list behind it without blocking detail rendering
                    if (_releasesState.value.releases.size <= 1) {
                        loadReleases()
                    }
                }.onFailure {
                    if (repoKey.value != key) return@onFailure
                    _releasesState.update { sheet ->
                        sheet.copy(
                            selectedRelease = null,
                            autoSelectedTagReleaseId = null,
                            isLoading = false,
                        )
                    }
                    loadReleases()
                }
        }
    }

    fun dismissReleasesSheet() {
        _releasesState.update {
            it.copy(
                highlightedTag = null,
                selectLatestPending = false,
                autoSelectedLatestReleaseId = null,
                autoSelectedTagReleaseId = null,
                selectedRelease = null,
                isComposerOpen = false,
                editingRelease = null,
            )
        }
        _activeSubpage.update {
            if (it == RepoActiveSubpage.RELEASES) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun openReleaseDetail(release: ReleaseItem) {
        _releasesState.update {
            it.copy(selectedRelease = release)
        }
    }

    fun dismissReleaseDetail() {
        _releasesState.update {
            it.copy(selectedRelease = null)
        }
    }

    fun openReleaseComposer(editing: ReleaseItem? = null) {
        _releasesState.update {
            it.copy(
                isComposerOpen = true,
                editingRelease = editing,
            )
        }
    }

    fun dismissReleaseComposer() {
        if (_releasesState.value.isSavingRelease) return
        _releasesState.update {
            it.copy(
                isComposerOpen = false,
                editingRelease = null,
            )
        }
    }

    fun generateReleaseNotes(
        tagName: String,
        onResult: (Result<String>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val cleanTag = tagName.trim()
        if (cleanTag.isBlank() || _releasesState.value.isGeneratingNotes) return
        viewModelScope.launch {
            _releasesState.update {
                it.copy(isGeneratingNotes = true)
            }
            val result = repository.generateReleaseNotes(key.owner, key.name, cleanTag)
            if (repoKey.value != key) return@launch
            _releasesState.update {
                it.copy(isGeneratingNotes = false)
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
        if (cleanTag.isBlank() || _releasesState.value.isSavingRelease) return
        viewModelScope.launch {
            _releasesState.update {
                it.copy(isSavingRelease = true)
            }
            val result =
                repository.createRelease(
                    owner = key.owner,
                    repo = key.name,
                    tagName = cleanTag,
                    name = name.trim().ifBlank { cleanTag },
                    body = body.trim(),
                    draft = draft,
                    prerelease = prerelease,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess { created ->
                    _releasesState.update { state ->
                        val updatedList =
                            (listOf(created) + state.releases.filterNot { it.id == created.id })
                                .toImmutableList()
                        state.copy(
                            releases = updatedList,
                            isSavingRelease = false,
                            isComposerOpen = false,
                            editingRelease = null,
                            selectedRelease = created,
                        )
                    }
                }.onFailure {
                    _releasesState.update {
                        it.copy(isSavingRelease = false)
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
            Timber.w("Invalid release ID for update: %s", release.id)
            onResult(Result.failure(GitHubErrorException(GitHubError.ValidationFailed, "Invalid release ID")))
            return
        }
        if (cleanTag.isBlank() || _releasesState.value.isSavingRelease) return
        viewModelScope.launch {
            _releasesState.update {
                it.copy(isSavingRelease = true)
            }
            val result =
                repository.updateRelease(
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
            result
                .onSuccess { updated ->
                    _releasesState.update { state ->
                        val updatedList =
                            state.releases
                                .map { if (it.id == release.id || it.id == updated.id) updated else it }
                                .toImmutableList()
                        state.copy(
                            releases = updatedList,
                            isSavingRelease = false,
                            isComposerOpen = false,
                            editingRelease = null,
                            selectedRelease =
                                if (state.selectedRelease?.id == release.id) {
                                    updated
                                } else {
                                    state.selectedRelease
                                },
                        )
                    }
                }.onFailure {
                    _releasesState.update {
                        it.copy(isSavingRelease = false)
                    }
                }
            onResult(result)
        }
    }

    fun deleteRelease(
        release: ReleaseItem,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        val key = repoKey.value ?: return
        val releaseId = release.id.toLongOrNull()
        if (releaseId == null) {
            Timber.w("Invalid release ID for delete: %s", release.id)
            onResult(Result.failure(GitHubErrorException(GitHubError.ValidationFailed, "Invalid release ID")))
            return
        }
        if (_releasesState.value.isDeletingRelease) return
        viewModelScope.launch {
            _releasesState.update {
                it.copy(isDeletingRelease = true)
            }
            val result =
                repository.deleteRelease(
                    owner = key.owner,
                    repo = key.name,
                    releaseId = releaseId,
                )
            if (repoKey.value != key) return@launch
            result
                .onSuccess {
                    _releasesState.update { state ->
                        state.copy(
                            releases =
                                state.releases
                                    .filterNot { it.id == release.id }
                                    .toImmutableList(),
                            isDeletingRelease = false,
                            selectedRelease =
                                if (state.selectedRelease?.id == release.id) {
                                    null
                                } else {
                                    state.selectedRelease
                                },
                        )
                    }
                }.onFailure {
                    _releasesState.update {
                        it.copy(isDeletingRelease = false)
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
            _releasesState.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    isLoadingMore = false,
                    loadMoreError = null,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            repository
                .getRepoReleasesPaged(key.owner, key.name, page = 1)
                .onSuccess { paged ->
                    if (repoKey.value != key) return@onSuccess
                    _releasesState.update { sheet ->
                        val baseItems =
                            sheet.selectedRelease
                                ?.takeIf { selected -> paged.items.none { it.id == selected.id } }
                                ?.let { selected -> listOf(selected) + paged.items }
                                ?: paged.items
                        val ordered = prioritizeReleaseByTag(baseItems, sheet.highlightedTag)
                        val autoLatest =
                            if (sheet.selectLatestPending && sheet.selectedRelease == null) {
                                ordered.firstOrNull { !it.isDraft && !it.isPrerelease }
                                    ?: ordered.firstOrNull { !it.isDraft }
                            } else {
                                null
                            }
                        sheet.copy(
                            releases = ordered.toImmutableList(),
                            selectedRelease = autoLatest ?: sheet.selectedRelease,
                            highlightedTag = autoLatest?.tagName ?: sheet.highlightedTag,
                            selectLatestPending = false,
                            autoSelectedLatestReleaseId = autoLatest?.id ?: sheet.autoSelectedLatestReleaseId,
                            isLoading = false,
                            isRefreshing = false,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    _releasesState.update {
                        val sheet = it
                        val (hasMore, errorMessage) =
                            resolvePagedSheetFailure(
                                isRefresh = isRefresh,
                                currentHasMore = sheet.hasMore,
                                error = error,
                            )
                        sheet.copy(
                            isLoading = false,
                            isRefreshing = false,
                            hasMore = hasMore,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage = errorMessage,
                        )
                    }
                }
        }
    }

    fun loadMoreReleases() {
        val key = repoKey.value ?: return
        val current = _releasesState.value
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val nextPage = current.page + 1
        launchLatest("releasesMore") {
            _releasesState.update {
                it.copy(
                    isLoadingMore = true,
                    loadMoreError = null,
                )
            }
            repository
                .getRepoReleasesPaged(key.owner, key.name, page = nextPage)
                .onSuccess { paged ->
                    if (repoKey.value != key) return@onSuccess
                    _releasesState.update { sheet ->
                        val existingIds = sheet.releases.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        val combined =
                            prioritizeReleaseByTag(
                                sheet.releases + appended,
                                sheet.highlightedTag,
                            )
                        sheet.copy(
                            releases = combined.toImmutableList(),
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            isLoadingMore = false,
                            loadMoreError = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    _releasesState.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    private fun prioritizeReleaseByTag(
        releases: List<ReleaseItem>,
        tag: String?,
    ): List<ReleaseItem> {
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
        val current = _peopleState.value
        _peopleState.update {
            current.copy(
                selectedTab = initialTab,
                errorMessage = null,
            )
        }
        _activeSubpage.update {
            RepoActiveSubpage.PEOPLE
        }
        if (initialTab == 0 && current.contributors.isEmpty() && !current.isLoadingContributors) {
            loadContributors()
        } else if (initialTab == 1 && current.stargazers.isEmpty() && !current.isLoadingStargazers) {
            loadStargazers()
        }
    }

    fun dismissPeopleSheet() {
        _activeSubpage.update {
            if (it == RepoActiveSubpage.PEOPLE) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun selectPeopleTab(tabIndex: Int) {
        _peopleState.update {
            it.copy(selectedTab = tabIndex, errorMessage = null)
        }
        val current = _peopleState.value
        if (tabIndex == 0 && current.contributors.isEmpty() && !current.isLoadingContributors) {
            loadContributors()
        } else if (tabIndex == 1 && current.stargazers.isEmpty() && !current.isLoadingStargazers) {
            loadStargazers()
        }
    }

    fun refreshPeople() {
        if (_peopleState.value.selectedTab == 0) {
            loadContributors(isRefresh = true)
        } else {
            loadStargazers(isRefresh = true)
        }
    }

    fun loadContributors(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("contributors") {
            _peopleState.update {
                it.copy(
                    isLoadingContributors = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            val statsResult = repository.getRepoContributorStats(key.owner, key.name)
            if (repoKey.value != key) return@launchLatest
            statsResult
                .onSuccess { stats ->
                    val mappedUsers =
                        stats.map { contributor ->
                            UserSummary(
                                login = contributor.login,
                                name = "",
                                avatarUrl = contributor.avatarUrl,
                                bio =
                                    buildString {
                                        append(contributor.contributions)
                                        append(' ')
                                        append(if (contributor.contributions == 1) "contribution" else "contributions")
                                    },
                            )
                        }
                    _peopleState.update {
                        it.copy(
                            contributorStats = stats.toImmutableList(),
                            contributors = mappedUsers.toImmutableList(),
                            isLoadingContributors = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { statsError ->
                    repository
                        .getRepoContributors(key.owner, key.name)
                        .onSuccess { users ->
                            if (repoKey.value != key) return@onSuccess
                            _peopleState.update {
                                it.copy(
                                    contributors = users.toImmutableList(),
                                    isLoadingContributors = false,
                                    isRefreshing = false,
                                    errorMessage = null,
                                )
                            }
                        }.onFailure { fallbackError ->
                            if (repoKey.value != key) return@onFailure
                            _peopleState.update {
                                it.copy(
                                    isLoadingContributors = false,
                                    isRefreshing = false,
                                    errorMessage =
                                        if (isRefresh && it.contributors.isNotEmpty()) {
                                            it.errorMessage
                                        } else {
                                            GitHubErrorFormatter.classify(fallbackError)
                                        },
                                )
                            }
                        }
                }
        }
    }

    fun loadStargazers(isRefresh: Boolean = false) {
        val key = repoKey.value ?: return
        launchLatest("stargazers") {
            _peopleState.update {
                it.copy(
                    isLoadingStargazers = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            repository
                .getRepoStargazers(key.owner, key.name)
                .onSuccess { users ->
                    if (repoKey.value != key) return@onSuccess
                    _peopleState.update {
                        it.copy(
                            stargazers = users.toImmutableList(),
                            isLoadingStargazers = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key) return@onFailure
                    _peopleState.update {
                        it.copy(
                            isLoadingStargazers = false,
                            isRefreshing = false,
                            errorMessage =
                                if (isRefresh && it.stargazers.isNotEmpty()) {
                                    it.errorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                        )
                    }
                }
        }
    }

    // --- Forks Sheet ---

    fun openForksSheet() {
        val current = _forksState.value
        _forksState.update {
            current.copy(errorMessage = null)
        }
        _activeSubpage.update {
            RepoActiveSubpage.FORKS
        }
        if (!current.hasLoaded && !current.isLoading) {
            loadForks(current.selectedSort)
        }
    }

    fun dismissForksSheet() {
        _activeSubpage.update {
            if (it == RepoActiveSubpage.FORKS) {
                RepoActiveSubpage.NONE
            } else {
                it
            }
        }
    }

    fun selectForksSort(sort: RepoForksSort) {
        val key = repoKey.value ?: return
        val current = _forksState.value
        if (sort == current.selectedSort && (current.hasLoaded || current.isLoading)) return
        slotJobs.remove("forks")?.cancel()
        val cacheKey =
            ForksCacheKey(
                owner = key.owner.lowercase(),
                repo = key.name.lowercase(),
                sort = sort,
            )
        val cached = forksCache[cacheKey]
        if (cached != null) {
            val isFresh = (System.currentTimeMillis() - cached.timestampMs) < FORKS_CACHE_TTL_MS
            _forksState.update {
                RepoForksSheetState(
                    selectedSort = sort,
                    forks = cached.items,
                    isLoading = false,
                    isLoadingMore = false,
                    hasLoaded = true,
                    page = cached.page,
                    hasMore = cached.hasMore,
                    errorMessage = null,
                )
            }
            if (!isFresh) {
                fetchForks(sort = sort, keepExistingItems = true)
            }
            return
        }
        _forksState.update {
            RepoForksSheetState(
                selectedSort = sort,
                isLoading = true,
            )
        }
        fetchForks(sort = sort, keepExistingItems = false)
    }

    fun refreshForks() {
        val sort = _forksState.value.selectedSort
        fetchForks(sort = sort, keepExistingItems = true, isRefresh = true)
    }

    fun loadForks(sort: RepoForksSort = _forksState.value.selectedSort) {
        val current = _forksState.value
        val keepExisting = current.selectedSort == sort && current.forks.isNotEmpty()
        fetchForks(sort = sort, keepExistingItems = keepExisting, isRefresh = false)
    }

    private fun fetchForks(
        sort: RepoForksSort,
        keepExistingItems: Boolean,
        isRefresh: Boolean = false,
    ) {
        val key = repoKey.value ?: return
        val cacheKey =
            ForksCacheKey(
                owner = key.owner.lowercase(),
                repo = key.name.lowercase(),
                sort = sort,
            )
        launchLatest("forks") {
            _forksState.update {
                it.copy(
                    selectedSort = sort,
                    isLoading = !keepExistingItems && !isRefresh,
                    isRefreshing = isRefresh,
                    isLoadingMore = false,
                    loadMoreError = null,
                    errorMessage = if (isRefresh) it.errorMessage else null,
                )
            }
            repository
                .getRepoForksPaged(
                    owner = key.owner,
                    repo = key.name,
                    sort = sort.apiValue,
                    page = 1,
                ).onSuccess { paged ->
                    val items = paged.items.toImmutableList()
                    forksCache[cacheKey] =
                        ForksCacheEntry(
                            items = items,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            timestampMs = System.currentTimeMillis(),
                        )
                    if (repoKey.value != key || _forksState.value.selectedSort != sort) {
                        return@onSuccess
                    }
                    _forksState.update {
                        it.copy(
                            forks = items,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            loadMoreError = null,
                            hasLoaded = true,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            errorMessage = null,
                        )
                    }
                }.onFailure { error ->
                    if (repoKey.value != key || _forksState.value.selectedSort != sort) {
                        return@onFailure
                    }
                    _forksState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            loadMoreError = null,
                            errorMessage =
                                if ((keepExistingItems || isRefresh) && it.forks.isNotEmpty()) {
                                    it.errorMessage
                                } else {
                                    GitHubErrorFormatter.classify(error)
                                },
                        )
                    }
                }
        }
    }

    fun loadMoreForks() {
        val key = repoKey.value ?: return
        val current = _forksState.value
        if (!current.hasMore || current.isLoading || current.isLoadingMore) return
        val sort = current.selectedSort
        val nextPage = current.page + 1
        val cacheKey =
            ForksCacheKey(
                owner = key.owner.lowercase(),
                repo = key.name.lowercase(),
                sort = sort,
            )
        launchLatest("forks") {
            _forksState.update {
                it.copy(isLoadingMore = true, loadMoreError = null)
            }
            repository
                .getRepoForksPaged(
                    owner = key.owner,
                    repo = key.name,
                    sort = sort.apiValue,
                    page = nextPage,
                ).onSuccess { paged ->
                    if (repoKey.value != key || _forksState.value.selectedSort != sort) {
                        return@onSuccess
                    }
                    var updatedItems: ImmutableList<RepoSummary> = persistentListOf()
                    _forksState.update { sheet ->
                        val existingKeys =
                            sheet.forks.mapTo(HashSet()) {
                                it.fullName.lowercase()
                            }
                        val appended = paged.items.filterNot { it.fullName.lowercase() in existingKeys }
                        updatedItems = (sheet.forks + appended).toImmutableList()
                        sheet.copy(
                            forks = updatedItems,
                            isLoadingMore = false,
                            loadMoreError = null,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                        )
                    }
                    val existingTimestamp = forksCache[cacheKey]?.timestampMs ?: System.currentTimeMillis()
                    forksCache[cacheKey] =
                        ForksCacheEntry(
                            items = updatedItems,
                            page = paged.page,
                            hasMore = paged.hasNextPage,
                            timestampMs = existingTimestamp,
                        )
                }.onFailure { error ->
                    if (repoKey.value != key || _forksState.value.selectedSort != sort) {
                        return@onFailure
                    }
                    _forksState.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = GitHubErrorFormatter.classify(error),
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
        error: Throwable,
    ): Pair<Boolean, GitHubError> = (if (isRefresh) currentHasMore else false) to GitHubErrorFormatter.classify(error)

    private companion object {
        const val WORK_ITEM_SEARCH_DEBOUNCE_MS = 300L
        const val FORKS_CACHE_TTL_MS = 2 * 60 * 1000L
        const val MAX_PINNED_ISSUES = 3
        val COMMIT_SHA_PREFIX_REGEX = Regex("^[0-9a-fA-F]{7,40}$")
    }
}

internal fun shouldShowPinnedIssues(
    filterState: String,
    searchQuery: String,
    labelFilter: String?,
    authorFilter: String?,
): Boolean =
    filterState.equals("open", ignoreCase = true) &&
        searchQuery.isBlank() &&
        labelFilter.isNullOrBlank() &&
        authorFilter.isNullOrBlank()
