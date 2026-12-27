package com.lithub.android.feature.pr

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.toggleMarkdownTaskCheckbox
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TrackedItemKey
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import javax.inject.Inject

enum class PrReviewAction(
    val label: String,
) {
    APPROVE("Approve"),
    REQUEST_CHANGES("Request Changes"),
    SQUASH_AND_MERGE("Squash & Merge"),
}

enum class PrMergeMethod(
    val apiValue: String,
    val label: String,
    val subtitle: String,
) {
    MERGE("merge", "Create a merge commit", "All commits will be added to the base branch via a merge commit."),
    SQUASH("squash", "Squash and merge", "All commits will be combined into one commit in the base branch."),
    REBASE("rebase", "Rebase and merge", "All commits will be rebased and added to the base branch."),
}

@Immutable
data class PrCheckRunItem(
    val id: String,
    val name: String,
    val status: CheckStatus,
    val duration: String,
    val checkRunId: Long = 0L,
    val appSlug: String? = null,
    val outputTitle: String? = null,
    val outputSummary: String? = null,
    val workflowRunId: Long? = null,
)

internal fun PrCheckRunItem.canRerunWorkflow(): Boolean =
    appSlug.equals("github-actions", ignoreCase = true) &&
        workflowRunId != null &&
        workflowRunId > 0L &&
        status != CheckStatus.RUNNING &&
        status != CheckStatus.PENDING

enum class PrDetailInitialSection {
    CONVERSATION,
    COMMITS,
    CHECKS,
}

@Immutable
data class PrDetailUiState(
    val pr: PullRequestDetail? = null,
    val effectivePrState: PrState = PrState.OPEN,
    val reviewDecision: PrReviewAction? = null,
    val checksExpanded: Boolean = false,
    val checkRuns: ImmutableList<PrCheckRunItem> = persistentListOf(),
    // A4: Timeline & Reviewers summary
    val timelineEvents: ImmutableList<PrTimelineEvent> = persistentListOf(),
    val reviewerSummaries: ImmutableList<PrReviewSummary> = persistentListOf(),
    val pendingReview: PendingPullRequestReview? = null,
    val isReviewSheetOpen: Boolean = false,
    val showReviewDiscardDialog: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val isLoadingTimeline: Boolean = false,
    val timelineCurrentPage: Int = 0,
    val timelineLastPage: Int? = null,
    val timelineHasMore: Boolean = false,
    val isLoadingMoreTimeline: Boolean = false,
    val timelineError: GitHubError? = null,
    val timelineLoadMoreError: GitHubError? = null,
    // A6: Check run drilldown
    val selectedCheckRun: PrCheckRunItem? = null,
    val checkAnnotations: ImmutableList<CheckRunAnnotation> = persistentListOf(),
    val isLoadingCheckAnnotations: Boolean = false,
    val checkAnnotationsError: GitHubError? = null,
    val checkJobLogs: String? = null,
    val checkJobLogsTruncated: Boolean = false,
    val isLoadingCheckJobLogs: Boolean = false,
    val checkJobLogsError: GitHubError? = null,
    val rerunningWorkflowRunId: Long? = null,
    // A7: Lock / unlock conversation
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
    val isTracked: Boolean = false,
    val subscriptionState: ThreadSubscriptionState? = null,
    val viewerCanSubscribe: Boolean = false,
    val isUpdatingSubscription: Boolean = false,
    val descriptionReactions: ImmutableMap<String, Int> = persistentMapOf(),
    val descriptionViewerReactions: ImmutableSet<String> = persistentSetOf(),
    val currentUserLogin: String? = null,
    val isPostingComment: Boolean = false,
    val commentFocusRequestId: Int = 0,
    val commentCursorToStartId: Int = 0,
    val replyToAuthor: String? = null,
    val isMergeSheetOpen: Boolean = false,
    val allowedMergeMethods: ImmutableList<PrMergeMethod> = PrMergeMethod.entries.toImmutableList(),
    val isLoadingMergeSettings: Boolean = false,
    val selectedMergeMethod: PrMergeMethod = PrMergeMethod.SQUASH,
    val isMerging: Boolean = false,
    val deleteBranchOnMerge: Boolean = false,
    val isLoadingRepoSettings: Boolean = false,
    val isDeleteBranchDialogOpen: Boolean = false,
    val isDeletingHeadBranch: Boolean = false,
    val isHeadBranchDeleted: Boolean = false,
    val isUpdatingBranch: Boolean = false,
    val isCommitsSheetOpen: Boolean = false,
    val commits: ImmutableList<CommitSummary> = persistentListOf(),
    val isLoadingCommits: Boolean = false,
    val commitsError: GitHubError? = null,
    val isUpdatingState: Boolean = false,
    val isUpdatingDraft: Boolean = false,
    val isClosePrDialogOpen: Boolean = false,
    // Triage picker state
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: GitHubError? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: ImmutableList<RepoLabel> = persistentListOf(),
    val repoAssignees: ImmutableList<SimpleUser> = persistentListOf(),
    val repoOrgTeams: ImmutableList<OrgTeamSummary> = persistentListOf(),
    val repoMilestones: ImmutableList<RepoMilestone> = persistentListOf(),
    val triageSelectedLabels: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedUsers: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedTeams: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedMilestoneNumber: Int? = null,
    // PR title & body edit state
    val isEditPrSheetOpen: Boolean = false,
    val showEditPrDiscardDialog: Boolean = false,
    val isSavingPrEdit: Boolean = false,
    // Comment edit & delete state
    val editingCommentId: Long? = null,
    val showEditCommentDiscardDialog: Boolean = false,
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val snackbar: DetailSnackbarState<PrSnackbarUndoAction>? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
) {
    val canEditPr: Boolean
        get() = pr?.let { it.isViewerAuthor || it.viewerCanWrite || it.viewerCanClose } == true

    val snackbarMessage: String?
        get() = snackbar?.message

    val canTriage: Boolean
        get() = pr?.let { it.viewerCanClose || it.viewerCanMerge } == true

    val canToggleDraft: Boolean
        get() {
            val loaded = pr ?: return false
            return loaded.viewerCanClose &&
                loaded.nodeId.isNotBlank() &&
                effectivePrState != PrState.MERGED &&
                effectivePrState != PrState.CLOSED
        }

    val effectiveIsDraft: Boolean
        get() =
            effectivePrState == PrState.DRAFT || (pr?.isDraft == true && effectivePrState != PrState.OPEN)

    val hasPendingReview: Boolean
        get() = pendingReview != null

    val pendingCommentCount: Int
        get() = pendingReview?.commentCount ?: 0

    val canDeleteHeadBranch: Boolean
        get() =
            canDeletePullRequestHeadBranch(
                pr = pr,
                effectiveState = effectivePrState,
                deleteBranchOnMerge = deleteBranchOnMerge,
                isLoadingRepoSettings = isLoadingRepoSettings,
                isHeadBranchDeleted = isHeadBranchDeleted,
            )

    val isSubscribed: Boolean
        get() = subscriptionState == ThreadSubscriptionState.SUBSCRIBED

    val canToggleSubscription: Boolean
        get() =
            !currentUserLogin.isNullOrBlank() && viewerCanSubscribe && !pr?.pullRequestNodeId.isNullOrBlank()

    val isBranchOutOfDate: Boolean
        get() =
            (effectivePrState == PrState.OPEN || effectivePrState == PrState.DRAFT) &&
                pr?.mergeableState.equals("behind", ignoreCase = true)

    val canUpdateBranch: Boolean
        get() = isBranchOutOfDate && pr?.let { it.viewerCanWrite || it.isViewerAuthor } == true
}

internal fun allowedMergeMethodsFor(settings: RepoSettings?): List<PrMergeMethod> {
    if (settings == null) return PrMergeMethod.entries
    val allowed =
        buildList {
            if (settings.allowMergeCommit) add(PrMergeMethod.MERGE)
            if (settings.allowSquashMerge) add(PrMergeMethod.SQUASH)
            if (settings.allowRebaseMerge) add(PrMergeMethod.REBASE)
        }
    return allowed.ifEmpty { PrMergeMethod.entries }
}

internal fun defaultMergeCommitTitle(pr: PullRequestDetail): String {
    val cleanTitle = pr.title.trim()
    return if (cleanTitle.isNotEmpty()) "$cleanTitle (#${pr.number})" else "Merge pull request #${pr.number}"
}

internal fun canDeletePullRequestHeadBranch(
    pr: PullRequestDetail?,
    effectiveState: PrState,
    deleteBranchOnMerge: Boolean,
    isLoadingRepoSettings: Boolean,
    isHeadBranchDeleted: Boolean,
): Boolean {
    val loaded = pr ?: return false
    if (effectiveState != PrState.MERGED) return false
    if (isHeadBranchDeleted || isLoadingRepoSettings || deleteBranchOnMerge) return false
    if (!loaded.viewerCanMerge && !loaded.viewerCanWrite) return false
    val headRepo = loaded.headRepoFullName?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    if (!headRepo.equals(loaded.repoFullName.trim(), ignoreCase = true)) return false
    val source = loaded.sourceBranch.trim()
    val target = loaded.targetBranch.trim()
    return source.isNotEmpty() && !source.equals(target, ignoreCase = true)
}

private data class PrKey(
    val repoFullName: String,
    val prNumber: Int,
)

private data class CommentReactionOverride(
    val reactions: Map<String, Int>,
    val viewerReactions: Set<String>,
)

private data class PrLocalOverrides(
    val loadedPr: PullRequestDetail? = null,
    val titleOverride: String? = null,
    val bodyOverride: String? = null,
    val stateOverride: PrState? = null,
    val isDraftOverride: Boolean? = null,
    val lockedOverride: Pair<Boolean, String?>? = null,
    val labelsOverride: List<String>? = null,
    val assigneesOverride: List<String>? = null,
    val milestoneOverride: Pair<String?, Int?>? = null,
    val requestedReviewersOverride: List<String>? = null,
    val requestedTeamReviewersOverride: List<String>? = null,
    val reviewDecision: PrReviewAction? = null,
    val checksExpanded: Boolean = false,
    val timelineEvents: List<PrTimelineEvent> = emptyList(),
    val reviews: List<PrReviewSummary> = emptyList(),
    val pendingReview: PendingPullRequestReview? = null,
    val showReviewDiscardDialog: Boolean = false,
    val isLoadingTimeline: Boolean = false,
    val timelineCurrentPage: Int = 0,
    val timelineLastPage: Int? = null,
    val timelineHasMore: Boolean = false,
    val isLoadingMoreTimeline: Boolean = false,
    val timelineError: GitHubError? = null,
    val timelineLoadMoreError: GitHubError? = null,
    val selectedCheckRun: PrCheckRunItem? = null,
    val checkAnnotations: List<CheckRunAnnotation> = emptyList(),
    val isLoadingCheckAnnotations: Boolean = false,
    val checkAnnotationsError: GitHubError? = null,
    val checkJobLogs: String? = null,
    val checkJobLogsTruncated: Boolean = false,
    val isLoadingCheckJobLogs: Boolean = false,
    val checkJobLogsError: GitHubError? = null,
    val rerunningWorkflowRunId: Long? = null,
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
    val subscriptionState: ThreadSubscriptionState? = null,
    val viewerCanSubscribe: Boolean = false,
    val isUpdatingSubscription: Boolean = false,
    val descriptionReactions: Map<String, Int> = emptyMap(),
    val descriptionViewerReactions: Set<String> = emptySet(),
    val commentReactionOverrides: Map<Long, CommentReactionOverride> = emptyMap(),
    val editedCommentBodies: Map<Long, String> = emptyMap(),
    val deletedCommentIds: Set<Long> = emptySet(),
    val isPostingComment: Boolean = false,
    val commentFocusRequestId: Int = 0,
    val commentCursorToStartId: Int = 0,
    val replyToAuthor: String? = null,
    val isMergeSheetOpen: Boolean = false,
    val allowedMergeMethods: List<PrMergeMethod> = PrMergeMethod.entries,
    val isLoadingMergeSettings: Boolean = false,
    val selectedMergeMethod: PrMergeMethod = PrMergeMethod.SQUASH,
    val isMerging: Boolean = false,
    val deleteBranchOnMerge: Boolean = false,
    val isLoadingRepoSettings: Boolean = false,
    val repoSettingsLoadedForRepo: String? = null,
    val isDeleteBranchDialogOpen: Boolean = false,
    val isDeletingHeadBranch: Boolean = false,
    val isHeadBranchDeleted: Boolean = false,
    val isUpdatingBranch: Boolean = false,
    val isCommitsSheetOpen: Boolean = false,
    val commits: List<CommitSummary> = emptyList(),
    val isLoadingCommits: Boolean = false,
    val commitsError: GitHubError? = null,
    val isUpdatingState: Boolean = false,
    val isUpdatingDraft: Boolean = false,
    val isClosePrDialogOpen: Boolean = false,
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: GitHubError? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: List<RepoLabel> = emptyList(),
    val repoAssignees: List<SimpleUser> = emptyList(),
    val repoOrgTeams: List<OrgTeamSummary> = emptyList(),
    val orgTeamsLoaded: Boolean = false,
    val repoMilestones: List<RepoMilestone> = emptyList(),
    val triageSelectedLabels: Set<String> = emptySet(),
    val triageSelectedUsers: Set<String> = emptySet(),
    val triageSelectedTeams: Set<String> = emptySet(),
    val triageSelectedMilestoneNumber: Int? = null,
    val isEditPrSheetOpen: Boolean = false,
    val showEditPrDiscardDialog: Boolean = false,
    val isSavingPrEdit: Boolean = false,
    val editingCommentId: Long? = null,
    val showEditCommentDiscardDialog: Boolean = false,
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val snackbar: DetailSnackbarState<PrSnackbarUndoAction>? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PrDetailViewModel
    @VisibleForTesting
    internal constructor(
        private val repository: LitHubRepository,
        private val authRepository: AuthRepository,
        private val externalScope: CoroutineScope? = null,
        private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    ) : ViewModel() {
        @Inject
        constructor(
            repository: LitHubRepository,
            authRepository: AuthRepository,
        ) : this(
            repository = repository,
            authRepository = authRepository,
            externalScope = null,
            computeDispatcher = Dispatchers.Default,
        )

        private val scope: CoroutineScope
            get() = externalScope ?: viewModelScope

        private val prKey = MutableStateFlow<PrKey?>(null)
        private var appliedInitialSection: Pair<PrKey, PrDetailInitialSection>? = null
        private val localState = MutableStateFlow(PrLocalOverrides())
        private val _commentDraft = MutableStateFlow("")
        val commentDraft: StateFlow<String> = _commentDraft.asStateFlow()
        private val reviewCoordinator =
            PrReviewSubmissionCoordinator(
                repository = repository,
                scope = scope,
            )
        val reviewSummaryDraft: StateFlow<String> = reviewCoordinator.reviewSummaryDraft
        private val _editPrTitleDraft = MutableStateFlow("")
        val editPrTitleDraft: StateFlow<String> = _editPrTitleDraft.asStateFlow()
        private val _editPrBodyDraft = MutableStateFlow("")
        val editPrBodyDraft: StateFlow<String> = _editPrBodyDraft.asStateFlow()
        private val editPrInitialTitle = MutableStateFlow("")
        private val editPrInitialBody = MutableStateFlow("")
        private val _editCommentDraft = MutableStateFlow("")
        val editCommentDraft: StateFlow<String> = _editCommentDraft.asStateFlow()
        private val editCommentInitialDraft = MutableStateFlow("")
        private val _mergeCommitTitle = MutableStateFlow("")
        val mergeCommitTitle: StateFlow<String> = _mergeCommitTitle.asStateFlow()
        private val _mergeCommitMessage = MutableStateFlow("")
        val mergeCommitMessage: StateFlow<String> = _mergeCommitMessage.asStateFlow()

        val hasCommentDraft: StateFlow<Boolean> =
            _commentDraft
                .map { it.isNotBlank() }
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started =
                        if (externalScope != null) {
                            SharingStarted.Eagerly
                        } else {
                            SharingStarted.WhileSubscribed(5_000)
                        },
                    initialValue = false,
                )

        val hasUnsavedPrEdit: StateFlow<Boolean> =
            combine(
                localState.map { it.isEditPrSheetOpen }.distinctUntilChanged(),
                _editPrTitleDraft,
                editPrInitialTitle,
                _editPrBodyDraft,
                editPrInitialBody,
            ) { isOpen, titleDraft, initialTitle, bodyDraft, initialBody ->
                isOpen && (titleDraft != initialTitle || bodyDraft != initialBody)
            }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started =
                        if (externalScope != null) {
                            SharingStarted.Eagerly
                        } else {
                            SharingStarted.WhileSubscribed(5_000)
                        },
                    initialValue = false,
                )

        val hasUnsavedCommentEdit: StateFlow<Boolean> =
            combine(
                localState.map { it.editingCommentId }.distinctUntilChanged(),
                _editCommentDraft,
                editCommentInitialDraft,
            ) { editingId, draft, initial ->
                editingId != null && draft != initial
            }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started =
                        if (externalScope != null) {
                            SharingStarted.Eagerly
                        } else {
                            SharingStarted.WhileSubscribed(5_000)
                        },
                    initialValue = false,
                )
        private var detailJob: Job? = null
        private var timelineJob: Job? = null
        private var loadMoreTimelineJob: Job? = null
        private var reviewsJob: Job? = null
        private var pendingReviewJob: Job? = null
        private var snackbarCounter: Long = 0L
        private var stateMutationVersion: Long = 0L
        private var subscriptionMutationVersion: Long = 0L

        private fun plainSnackbar(message: String): DetailSnackbarState<PrSnackbarUndoAction> =
            DetailSnackbarState(id = ++snackbarCounter, message = message)

        private var pendingReviewObserveJob: Job? = null
        private var descriptionReactionsJob: Job? = null
        private var triageLoadJob: Job? = null
        private var checkAnnotationsJob: Job? = null
        private var checkLogsJob: Job? = null
        private var rerunWorkflowJob: Job? = null
        private var repoSettingsJob: Job? = null
        private var subscriptionJob: Job? = null
        private var isTogglingPrTaskCheckbox = false
        private val togglingCommentTaskIds = mutableSetOf<Long>()
        private val prSnapshots = mutableMapOf<PrKey, PullRequestDetail>()

        private val observedPr =
            prKey
                .filterNotNull()
                .flatMapLatest { key ->
                    repository
                        .observePullRequest(key.repoFullName, key.prNumber)
                        .onStart { emit(null) }
                }

        val uiState: StateFlow<PrDetailUiState> =
            combine(
                prKey,
                observedPr,
                localState,
                authRepository.authState,
                repository.observeManualTrackedItems(),
            ) { key, pr, local, auth, trackedItems ->
                val isCurrentTracked =
                    key != null &&
                        trackedItems.any {
                            it.repoFullName.equals(key.repoFullName, ignoreCase = true) && it.number == key.prNumber
                        }
                val currentLogin = (auth as? AuthState.SignedIn)?.user?.login
                val matchingObservedPr =
                    pr?.takeIf {
                        key != null &&
                            it.repoFullName.equals(key.repoFullName, ignoreCase = true) &&
                            it.number == key.prNumber
                    }
                val matchingLoadedPr =
                    local.loadedPr?.takeIf {
                        key != null &&
                            it.repoFullName.equals(key.repoFullName, ignoreCase = true) &&
                            it.number == key.prNumber
                    }
                val basePr = matchingObservedPr ?: matchingLoadedPr
                val mergedPr =
                    basePr?.let { loaded ->
                        val mergedComments =
                            loaded.comments
                                .filterNot { it.databaseId > 0L && it.databaseId in local.deletedCommentIds }
                                .map { comment ->
                                    val editedBody = local.editedCommentBodies[comment.databaseId]
                                    val reactionOverride = local.commentReactionOverrides[comment.databaseId]
                                    if (editedBody != null || reactionOverride != null) {
                                        comment.copy(
                                            body = editedBody ?: comment.body,
                                            reactions = reactionOverride?.reactions ?: comment.reactions,
                                            viewerReactions =
                                                reactionOverride?.viewerReactions ?: comment.viewerReactions,
                                        )
                                    } else {
                                        comment
                                    }
                                }
                        loaded.copy(
                            title = local.titleOverride ?: loaded.title,
                            body = local.bodyOverride ?: loaded.body,
                            labels = local.labelsOverride ?: loaded.labels,
                            assignees = local.assigneesOverride ?: loaded.assignees,
                            milestone =
                                if (local.milestoneOverride != null) {
                                    local.milestoneOverride.first
                                } else {
                                    loaded.milestone
                                },
                            milestoneNumber =
                                if (local.milestoneOverride != null) {
                                    local.milestoneOverride.second
                                } else {
                                    loaded.milestoneNumber
                                },
                            requestedReviewers = local.requestedReviewersOverride ?: loaded.requestedReviewers,
                            requestedTeamReviewers =
                                local.requestedTeamReviewersOverride ?: loaded.requestedTeamReviewers,
                            isDraft = local.isDraftOverride ?: loaded.isDraft,
                            locked = local.lockedOverride?.first ?: loaded.locked,
                            activeLockReason =
                                if (local.lockedOverride != null) {
                                    local.lockedOverride.second
                                } else {
                                    loaded.activeLockReason
                                },
                            comments = mergedComments,
                        )
                    }
                val effectiveState = local.stateOverride ?: mergedPr?.state ?: PrState.OPEN
                val deduplicatedReviewers = computeLatestReviewerSummaries(local.reviews)
                val filteredTimeline =
                    local.timelineEvents
                        .filterNot { event ->
                            event.eventType.equals("commented", ignoreCase = true) &&
                                (event.id.toLongOrNull() ?: 0L).let { id ->
                                    id > 0L && id in local.deletedCommentIds
                                }
                        }.map { event ->
                            if (!event.eventType.equals("commented", ignoreCase = true)) {
                                event
                            } else {
                                val dbId = event.id.toLongOrNull() ?: 0L
                                val editedBody = dbId.takeIf { it > 0L }?.let { local.editedCommentBodies[it] }
                                val reactionOverride =
                                    dbId.takeIf { it > 0L }?.let { local.commentReactionOverrides[it] }
                                if (editedBody != null || reactionOverride != null) {
                                    event.copy(
                                        body = editedBody ?: event.body,
                                        reactions = reactionOverride?.reactions ?: event.reactions,
                                        viewerReactions =
                                            reactionOverride?.viewerReactions ?: event.viewerReactions,
                                    )
                                } else {
                                    event
                                }
                            }
                        }
                PrDetailUiState(
                    pr = mergedPr,
                    effectivePrState = effectiveState,
                    reviewDecision = local.reviewDecision,
                    checksExpanded = local.checksExpanded,
                    checkRuns =
                        mergedPr
                            ?.checks
                            ?.toCheckRuns()
                            .orEmpty()
                            .toImmutableList(),
                    timelineEvents = filteredTimeline.toImmutableList(),
                    reviewerSummaries = deduplicatedReviewers.toImmutableList(),
                    pendingReview = local.pendingReview,
                    showReviewDiscardDialog = local.showReviewDiscardDialog,
                    isLoadingTimeline = local.isLoadingTimeline,
                    timelineCurrentPage = local.timelineCurrentPage,
                    timelineLastPage = local.timelineLastPage,
                    timelineHasMore = local.timelineHasMore,
                    isLoadingMoreTimeline = local.isLoadingMoreTimeline,
                    timelineError = local.timelineError,
                    timelineLoadMoreError = local.timelineLoadMoreError,
                    selectedCheckRun = local.selectedCheckRun,
                    checkAnnotations = local.checkAnnotations.toImmutableList(),
                    isLoadingCheckAnnotations = local.isLoadingCheckAnnotations,
                    checkAnnotationsError = local.checkAnnotationsError,
                    checkJobLogs = local.checkJobLogs,
                    checkJobLogsTruncated = local.checkJobLogsTruncated,
                    isLoadingCheckJobLogs = local.isLoadingCheckJobLogs,
                    checkJobLogsError = local.checkJobLogsError,
                    rerunningWorkflowRunId = local.rerunningWorkflowRunId,
                    isLockDialogOpen = local.isLockDialogOpen,
                    isUpdatingLock = local.isUpdatingLock,
                    isTracked = isCurrentTracked,
                    subscriptionState = if (currentLogin != null) local.subscriptionState else null,
                    viewerCanSubscribe = currentLogin != null && local.viewerCanSubscribe,
                    isUpdatingSubscription = local.isUpdatingSubscription,
                    descriptionReactions = local.descriptionReactions.toImmutableMap(),
                    descriptionViewerReactions = local.descriptionViewerReactions.toImmutableSet(),
                    currentUserLogin = currentLogin,
                    isPostingComment = local.isPostingComment,
                    commentFocusRequestId = local.commentFocusRequestId,
                    commentCursorToStartId = local.commentCursorToStartId,
                    replyToAuthor = local.replyToAuthor,
                    isMergeSheetOpen = local.isMergeSheetOpen,
                    allowedMergeMethods = local.allowedMergeMethods.toImmutableList(),
                    isLoadingMergeSettings = local.isLoadingMergeSettings,
                    selectedMergeMethod = local.selectedMergeMethod,
                    isMerging = local.isMerging,
                    deleteBranchOnMerge = local.deleteBranchOnMerge,
                    isLoadingRepoSettings = local.isLoadingRepoSettings,
                    isDeleteBranchDialogOpen = local.isDeleteBranchDialogOpen,
                    isDeletingHeadBranch = local.isDeletingHeadBranch,
                    isHeadBranchDeleted = local.isHeadBranchDeleted,
                    isUpdatingBranch = local.isUpdatingBranch,
                    isCommitsSheetOpen = local.isCommitsSheetOpen,
                    commits = local.commits.toImmutableList(),
                    isLoadingCommits = local.isLoadingCommits,
                    commitsError = local.commitsError,
                    isUpdatingState = local.isUpdatingState,
                    isUpdatingDraft = local.isUpdatingDraft,
                    isClosePrDialogOpen = local.isClosePrDialogOpen,
                    activeTriagePicker = local.activeTriagePicker,
                    isLoadingTriageOptions = local.isLoadingTriageOptions,
                    triageLoadError = local.triageLoadError,
                    isSavingTriage = local.isSavingTriage,
                    repoLabels = local.repoLabels.toImmutableList(),
                    repoAssignees = local.repoAssignees.toImmutableList(),
                    repoOrgTeams = local.repoOrgTeams.toImmutableList(),
                    repoMilestones = local.repoMilestones.toImmutableList(),
                    triageSelectedLabels = local.triageSelectedLabels.toImmutableSet(),
                    triageSelectedUsers = local.triageSelectedUsers.toImmutableSet(),
                    triageSelectedTeams = local.triageSelectedTeams.toImmutableSet(),
                    triageSelectedMilestoneNumber = local.triageSelectedMilestoneNumber,
                    isEditPrSheetOpen = local.isEditPrSheetOpen,
                    showEditPrDiscardDialog = local.showEditPrDiscardDialog,
                    isSavingPrEdit = local.isSavingPrEdit,
                    editingCommentId = local.editingCommentId,
                    showEditCommentDiscardDialog = local.showEditCommentDiscardDialog,
                    isSavingCommentEdit = local.isSavingCommentEdit,
                    deletingCommentId = local.deletingCommentId,
                    isDeletingComment = local.isDeletingComment,
                    snackbar = local.snackbar,
                    snackbarError = local.snackbarError,
                    isLoading = local.isLoading && mergedPr == null,
                    isRefreshing = local.isRefreshing,
                    errorMessage = local.errorMessage,
                )
            }.flowOn(computeDispatcher)
                .combine(reviewCoordinator.state) { state, reviewState ->
                    state.copy(
                        isReviewSheetOpen = reviewState.isReviewSheetOpen,
                        selectedReviewOption = reviewState.selectedReviewOption,
                        isSubmittingReview = reviewState.isSubmittingReview,
                        isDiscardingReview = reviewState.isDiscardingReview,
                    )
                }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started =
                        if (externalScope != null) {
                            SharingStarted.Eagerly
                        } else {
                            SharingStarted.WhileSubscribed(5_000)
                        },
                    initialValue = PrDetailUiState(),
                )

        private val _savedReplies = MutableStateFlow<List<SavedReply>>(emptyList())
        val savedReplies: StateFlow<List<SavedReply>> = _savedReplies.asStateFlow()

        private val autocompleteController =
            ComposerAutocompleteController(
                repository = repository,
                scope = scope,
            )
        val composerAutocomplete: StateFlow<ComposerAutocompleteUiState> = autocompleteController.state

        init {
            scope.launch {
                var previousLogin = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
                authRepository.authState.collect { auth ->
                    val login = (auth as? AuthState.SignedIn)?.user?.login
                    if (login == null) {
                        subscriptionJob?.cancel()
                        subscriptionMutationVersion++
                        localState.update {
                            it.copy(
                                subscriptionState = null,
                                viewerCanSubscribe = false,
                                isUpdatingSubscription = false,
                            )
                        }
                    } else if (previousLogin == null) {
                        prKey.value?.let { key ->
                            loadThreadSubscription(key.repoFullName, key.prNumber)
                        }
                    }
                    previousLogin = login
                }
            }
            scope.launch {
                repository.observeSavedReplies().collect { replies ->
                    _savedReplies.value = replies
                }
            }
        }

        fun onComposerTriggerChanged(
            kind: ComposerTriggerKind?,
            query: String,
        ) {
            autocompleteController.onTriggerChanged(kind, query)
        }

        private fun seedParticipantsFromPr(detail: PullRequestDetail) {
            val participants =
                buildList {
                    if (detail.authorLogin.isNotBlank()) {
                        add(SimpleUser(login = detail.authorLogin, avatarUrl = detail.authorAvatarUrl))
                    }
                    detail.assignees.forEach { login ->
                        if (login.isNotBlank()) add(SimpleUser(login = login))
                    }
                    detail.requestedReviewers.forEach { login ->
                        if (login.isNotBlank()) add(SimpleUser(login = login))
                    }
                    detail.comments.forEach { comment ->
                        if (comment.authorLogin.isNotBlank()) {
                            add(SimpleUser(login = comment.authorLogin, avatarUrl = comment.authorAvatarUrl))
                        }
                    }
                }
            autocompleteController.seedParticipants(participants)
        }

        private fun seedParticipantsFromTimeline(events: List<PrTimelineEvent>) {
            val participants =
                events.mapNotNull { event ->
                    if (event.eventType.equals("commented", ignoreCase = true) && event.actorLogin.isNotBlank()) {
                        SimpleUser(login = event.actorLogin, avatarUrl = event.actorAvatarUrl)
                    } else {
                        null
                    }
                }
            if (participants.isNotEmpty()) {
                autocompleteController.seedParticipants(participants)
            }
        }

        fun bind(
            repoFullName: String,
            prNumber: Int,
            initialSection: PrDetailInitialSection = PrDetailInitialSection.CONVERSATION,
        ) {
            val parts = repoFullName.split('/', limit = 2)
            if (parts.size == 2) {
                autocompleteController.bindRepo(parts[0], parts[1])
            }
            val next = PrKey(repoFullName, prNumber)
            if (prKey.value != next) {
                appliedInitialSection = null
                detailJob?.cancel()
                timelineJob?.cancel()
                loadMoreTimelineJob?.cancel()
                reviewsJob?.cancel()
                pendingReviewJob?.cancel()
                pendingReviewObserveJob?.cancel()
                descriptionReactionsJob?.cancel()
                triageLoadJob?.cancel()
                checkAnnotationsJob?.cancel()
                checkLogsJob?.cancel()
                rerunWorkflowJob?.cancel()
                repoSettingsJob?.cancel()
                subscriptionJob?.cancel()
                isTogglingPrTaskCheckbox = false
                togglingCommentTaskIds.clear()
                val snapshot = prSnapshots[next]
                stateMutationVersion++
                subscriptionMutationVersion++
                prKey.value = next
                _commentDraft.value = ""
                reviewCoordinator.reset()
                _editPrTitleDraft.value = ""
                _editPrBodyDraft.value = ""
                editPrInitialTitle.value = ""
                editPrInitialBody.value = ""
                _editCommentDraft.value = ""
                editCommentInitialDraft.value = ""
                _mergeCommitTitle.value = ""
                _mergeCommitMessage.value = ""
                localState.update {
                    PrLocalOverrides(
                        loadedPr = snapshot,
                        isLoading = false,
                        isLoadingRepoSettings = true,
                    )
                }
                prKey.value = next
                pendingReviewObserveJob =
                    scope.launch {
                        repository
                            .observePendingPullRequestReview(repoFullName, prNumber)
                            .drop(1)
                            .collect { observedPending ->
                                if (prKey.value != next) return@collect
                                localState.update { it.copy(pendingReview = observedPending) }
                            }
                    }
                detailJob =
                    scope.launch {
                        val cachedFromRepository = repository.observePullRequest(repoFullName, prNumber).first()
                        if (prKey.value != next) return@launch
                        val seeded = cachedFromRepository ?: snapshot
                        if (seeded != null) {
                            seedParticipantsFromPr(seeded)
                            prSnapshots[next] = seeded
                            localState.update {
                                it.copy(loadedPr = seeded, isLoading = false, errorMessage = null)
                            }
                        }
                        val deferred = async { repository.getPullRequestDetail(repoFullName, prNumber) }
                        if (seeded == null) {
                            yield()
                            if (!deferred.isCompleted) {
                                if (prKey.value != next) {
                                    deferred.cancel()
                                    return@launch
                                }
                                localState.update { it.copy(isLoading = true, errorMessage = null) }
                            }
                        }
                        val loaded = deferred.await()
                        if (prKey.value != next) return@launch
                        if (loaded != null) {
                            seedParticipantsFromPr(loaded)
                            prSnapshots[next] = loaded
                        }
                        localState.update {
                            it.copy(
                                loadedPr = loaded ?: it.loadedPr,
                                isLoading = false,
                                errorMessage = if (loaded == null) GitHubError.Unknown else null,
                            )
                        }
                    }
                loadTimelineAndReviews(repoFullName, prNumber, isRefresh = false)
                loadRepoSettings(repoFullName)
                loadThreadSubscription(repoFullName, prNumber)
            }
            if (initialSection != PrDetailInitialSection.CONVERSATION &&
                appliedInitialSection != (next to initialSection)
            ) {
                appliedInitialSection = next to initialSection
                when (initialSection) {
                    PrDetailInitialSection.CONVERSATION -> Unit
                    PrDetailInitialSection.COMMITS -> openCommitsSheet()
                    PrDetailInitialSection.CHECKS -> setChecksExpanded(true)
                }
            }
        }

        fun refresh() {
            val key = prKey.value ?: return
            if (localState.value.isRefreshing) return
            detailJob?.cancel()
            detailJob =
                scope.launch {
                    localState.update {
                        it.copy(
                            isRefreshing = true,
                            errorMessage = null,
                            repoSettingsLoadedForRepo = null,
                        )
                    }
                    val result =
                        repository.withForceRefresh {
                            repository.getPullRequestDetailResult(key.repoFullName, key.prNumber)
                        }
                    if (prKey.value != key) return@launch
                    result.fold(
                        onSuccess = { loaded ->
                            prSnapshots[key] = loaded
                            localState.update {
                                it.copy(
                                    loadedPr = loaded,
                                    isRefreshing = false,
                                    isLoading = false,
                                    titleOverride = null,
                                    bodyOverride = null,
                                    stateOverride = null,
                                    isDraftOverride = null,
                                    lockedOverride = null,
                                    labelsOverride = null,
                                    assigneesOverride = null,
                                    milestoneOverride = null,
                                    requestedReviewersOverride = null,
                                    requestedTeamReviewersOverride = null,
                                    commentReactionOverrides = emptyMap(),
                                    editedCommentBodies = emptyMap(),
                                    deletedCommentIds = emptySet(),
                                    errorMessage = null,
                                )
                            }
                        },
                        onFailure = { error ->
                            localState.update {
                                it.copy(
                                    isRefreshing = false,
                                    isLoading = false,
                                    errorMessage = GitHubErrorFormatter.classify(error),
                                )
                            }
                        },
                    )
                }
            loadTimelineAndReviews(key.repoFullName, key.prNumber, isRefresh = true)
            loadRepoSettings(key.repoFullName)
            loadThreadSubscription(key.repoFullName, key.prNumber)
        }

        fun retryTimeline() {
            val key = prKey.value ?: return
            if (localState.value.isLoadingTimeline) return
            loadTimeline(key.repoFullName, key.prNumber, isRefresh = false)
        }

        fun loadNextTimelinePage() {
            val key = prKey.value ?: return
            val local = localState.value
            if (!local.timelineHasMore || local.isLoadingTimeline || local.isLoadingMoreTimeline) return
            val parts = key.repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            val owner = parts[0]
            val repo = parts[1]
            val nextPage = local.timelineCurrentPage.coerceAtLeast(1) + 1

            loadMoreTimelineJob?.cancel()
            loadMoreTimelineJob =
                scope.launch {
                    localState.update { it.copy(isLoadingMoreTimeline = true, timelineLoadMoreError = null) }
                    repository
                        .getIssueTimelinePaged(owner, repo, key.prNumber, page = nextPage)
                        .onSuccess { pageResult ->
                            if (prKey.value == key) {
                                seedParticipantsFromTimeline(pageResult.items)
                                localState.update {
                                    it.copy(
                                        timelineEvents = mergeTimelineEvents(it.timelineEvents, pageResult.items),
                                        timelineCurrentPage = pageResult.page,
                                        timelineLastPage = pageResult.lastPage ?: it.timelineLastPage,
                                        timelineHasMore = pageResult.hasNextPage,
                                        isLoadingMoreTimeline = false,
                                        timelineLoadMoreError = null,
                                    )
                                }
                            }
                        }.onFailure { error ->
                            if (prKey.value == key) {
                                localState.update {
                                    it.copy(
                                        isLoadingMoreTimeline = false,
                                        timelineLoadMoreError = GitHubErrorFormatter.classify(error),
                                    )
                                }
                            }
                        }
                }
        }

        private fun loadTimeline(
            repoFullName: String,
            prNumber: Int,
            isRefresh: Boolean = false,
        ) {
            val parts = repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            val owner = parts[0]
            val repo = parts[1]
            val expectedKey = PrKey(repoFullName, prNumber)

            timelineJob?.cancel()
            loadMoreTimelineJob?.cancel()
            timelineJob =
                scope.launch {
                    localState.update {
                        it.copy(
                            isLoadingTimeline = true,
                            isLoadingMoreTimeline = false,
                            timelineError = null,
                            timelineLoadMoreError = null,
                        )
                    }
                    val result =
                        if (isRefresh) {
                            repository.withForceRefresh {
                                repository.getIssueTimelinePaged(owner, repo, prNumber, page = 1)
                            }
                        } else {
                            repository.getIssueTimelinePaged(owner, repo, prNumber, page = 1)
                        }
                    result
                        .onSuccess { pageResult ->
                            if (prKey.value == expectedKey) {
                                seedParticipantsFromTimeline(pageResult.items)
                                localState.update {
                                    it.copy(
                                        timelineEvents = pageResult.items,
                                        isLoadingTimeline = false,
                                        timelineCurrentPage = pageResult.page,
                                        timelineLastPage = pageResult.lastPage,
                                        timelineHasMore = pageResult.hasNextPage,
                                        isLoadingMoreTimeline = false,
                                        timelineError = null,
                                        timelineLoadMoreError = null,
                                    )
                                }
                            }
                        }.onFailure { error ->
                            if (prKey.value == expectedKey) {
                                localState.update {
                                    it.copy(
                                        isLoadingTimeline = false,
                                        timelineError = GitHubErrorFormatter.classify(error),
                                    )
                                }
                            }
                        }
                }
        }

        private fun loadTimelineAndReviews(
            repoFullName: String,
            prNumber: Int,
            isRefresh: Boolean = false,
        ) {
            val parts = repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            val owner = parts[0]
            val repo = parts[1]
            val expectedKey = PrKey(repoFullName, prNumber)

            loadTimeline(repoFullName, prNumber, isRefresh)
            reviewsJob?.cancel()
            reviewsJob =
                scope.launch {
                    val reviewResult =
                        if (isRefresh) {
                            repository.withForceRefresh { repository.getPullRequestReviews(owner, repo, prNumber) }
                        } else {
                            repository.getPullRequestReviews(owner, repo, prNumber)
                        }
                    reviewResult
                        .onSuccess { reviews ->
                            if (prKey.value == expectedKey) {
                                localState.update { it.copy(reviews = reviews) }
                            }
                        }
                }
            pendingReviewJob?.cancel()
            pendingReviewJob =
                scope.launch {
                    repository
                        .getPendingPullRequestReview(owner, repo, prNumber)
                        .onSuccess { pending ->
                            if (prKey.value == expectedKey) {
                                reviewCoordinator.prefillSummaryDraftIfBlank(pending?.body)
                                localState.update { state ->
                                    state.copy(pendingReview = pending)
                                }
                            }
                        }
                }
            descriptionReactionsJob?.cancel()
            descriptionReactionsJob =
                scope.launch {
                    repository
                        .getIssueReactions(owner, repo, prNumber)
                        .onSuccess { reactions ->
                            if (prKey.value != expectedKey) return@onSuccess
                            val viewerLogin = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
                            val counts = linkedMapOf<String, Int>()
                            val viewerSet = linkedSetOf<String>()
                            reactions.forEach { item ->
                                val apiKey = reactionKeyToApiContent(item.content)
                                counts[apiKey] = (counts[apiKey] ?: 0) + 1
                                if (!viewerLogin.isNullOrBlank() &&
                                    item.userLogin.equals(viewerLogin, ignoreCase = true)
                                ) {
                                    viewerSet += apiKey
                                }
                            }
                            localState.update {
                                it.copy(
                                    descriptionReactions = counts,
                                    descriptionViewerReactions = viewerSet,
                                )
                            }
                        }
                }
        }

        private fun refreshTimelineTail(
            repoFullName: String,
            prNumber: Int,
            refreshReviews: Boolean = false,
        ) {
            val parts = repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            val owner = parts[0]
            val repo = parts[1]
            val expectedKey = PrKey(repoFullName, prNumber)
            val current = localState.value
            val targetPage =
                resolveTimelineTailTargetPage(current.timelineCurrentPage, current.timelineLastPage)

            timelineJob?.cancel()
            timelineJob =
                scope.launch {
                    fetchTimelineTailPage(repository, owner, repo, prNumber, targetPage)
                        .onSuccess { pageResult ->
                            if (prKey.value == expectedKey) {
                                seedParticipantsFromTimeline(pageResult.items)
                                localState.update { state ->
                                    val merged =
                                        mergeTimelineTailPage(
                                            existingEvents = state.timelineEvents,
                                            currentPage = state.timelineCurrentPage,
                                            lastPage = state.timelineLastPage,
                                            hasMore = state.timelineHasMore,
                                            targetPage = targetPage,
                                            pageResult = pageResult,
                                        )
                                    state.copy(
                                        timelineEvents = merged.timelineEvents,
                                        timelineCurrentPage = merged.timelineCurrentPage,
                                        timelineLastPage = merged.timelineLastPage,
                                        timelineHasMore = merged.timelineHasMore,
                                    )
                                }
                            }
                        }
                }
            if (refreshReviews) {
                reviewsJob?.cancel()
                reviewsJob =
                    scope.launch {
                        repository
                            .withForceRefresh {
                                repository.getPullRequestReviews(owner, repo, prNumber)
                            }.onSuccess { reviews ->
                                if (prKey.value == expectedKey) {
                                    localState.update { it.copy(reviews = reviews) }
                                }
                            }
                    }
            }
        }

        fun openCheckRunDetail(item: PrCheckRunItem) {
            val (owner, repo) = repoOwnerAndName() ?: return
            val shouldFetchLogs =
                item.appSlug.equals("github-actions", ignoreCase = true) && item.checkRunId > 0L
            localState.update {
                it.copy(
                    selectedCheckRun = item,
                    checkAnnotations = emptyList(),
                    isLoadingCheckAnnotations = item.checkRunId > 0L,
                    checkAnnotationsError = null,
                    checkJobLogs = null,
                    checkJobLogsTruncated = false,
                    isLoadingCheckJobLogs = shouldFetchLogs,
                    checkJobLogsError = null,
                )
            }
            if (item.checkRunId <= 0L) return

            val targetId = item.checkRunId
            checkAnnotationsJob?.cancel()
            checkLogsJob?.cancel()
            checkAnnotationsJob =
                scope.launch {
                    repository
                        .getCheckRunAnnotations(owner, repo, targetId)
                        .onSuccess { annotations ->
                            if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                                localState.update {
                                    it.copy(
                                        checkAnnotations = annotations,
                                        isLoadingCheckAnnotations = false,
                                        checkAnnotationsError = null,
                                    )
                                }
                            }
                        }.onFailure { error ->
                            if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                                localState.update {
                                    it.copy(
                                        isLoadingCheckAnnotations = false,
                                        checkAnnotationsError = GitHubErrorFormatter.classify(error),
                                    )
                                }
                            }
                        }
                }

            if (shouldFetchLogs) {
                checkLogsJob =
                    scope.launch {
                        repository
                            .getWorkflowJobLogs(owner, repo, targetId)
                            .onSuccess { rawLogs ->
                                if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                                    val lines = rawLogs.lineSequence().take(MAX_JOB_LOG_LINES + 1).toList()
                                    val truncated = lines.size > MAX_JOB_LOG_LINES
                                    val displayLogs =
                                        if (truncated) {
                                            lines.take(MAX_JOB_LOG_LINES).joinToString("\n")
                                        } else {
                                            rawLogs
                                        }
                                    localState.update {
                                        it.copy(
                                            checkJobLogs = displayLogs,
                                            checkJobLogsTruncated = truncated,
                                            isLoadingCheckJobLogs = false,
                                            checkJobLogsError = null,
                                        )
                                    }
                                }
                            }.onFailure { error ->
                                if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                                    localState.update {
                                        it.copy(
                                            isLoadingCheckJobLogs = false,
                                            checkJobLogsError = GitHubErrorFormatter.classify(error),
                                        )
                                    }
                                }
                            }
                    }
            }
        }

        fun retryCheckRunDetail() {
            val selected = localState.value.selectedCheckRun ?: return
            openCheckRunDetail(selected)
        }

        fun dismissCheckRunDetail() {
            checkAnnotationsJob?.cancel()
            checkLogsJob?.cancel()
            localState.update {
                it.copy(
                    selectedCheckRun = null,
                    checkAnnotations = emptyList(),
                    isLoadingCheckAnnotations = false,
                    checkAnnotationsError = null,
                    checkJobLogs = null,
                    checkJobLogsTruncated = false,
                    isLoadingCheckJobLogs = false,
                    checkJobLogsError = null,
                )
            }
        }

        fun onCheckLogsCopied(
            copied: Boolean = true,
            truncated: Boolean = false,
        ) {
            val message =
                when {
                    !copied -> "Failed to copy job logs"
                    truncated -> "Copied job logs (truncated to 256 KB)"
                    else -> "Copied job logs"
                }
            localState.update { it.copy(snackbar = plainSnackbar(message)) }
        }

        fun rerunCheckWorkflow(
            runId: Long,
            failedJobsOnly: Boolean,
        ) {
            val key = prKey.value
            val ownerAndRepo = repoOwnerAndName()
            if (runId <= 0L ||
                key == null ||
                ownerAndRepo == null ||
                localState.value.rerunningWorkflowRunId != null
            ) {
                return
            }
            val (owner, repo) = ownerAndRepo

            rerunWorkflowJob?.cancel()
            rerunWorkflowJob =
                scope.launch {
                    localState.update { it.copy(rerunningWorkflowRunId = runId) }
                    val result =
                        if (failedJobsOnly) {
                            repository.rerunWorkflowFailedJobs(owner, repo, runId)
                        } else {
                            repository.rerunWorkflowRun(owner, repo, runId)
                        }
                    if (prKey.value != key) return@launch
                    result
                        .onSuccess {
                            localState.update {
                                it.copy(
                                    rerunningWorkflowRunId = null,
                                    snackbar =
                                        plainSnackbar(
                                            if (failedJobsOnly) "Re-running failed jobs" else "Re-run requested",
                                        ),
                                    snackbarError = null,
                                )
                            }
                            refresh()
                        }.onFailure { error ->
                            localState.update {
                                it.copy(
                                    rerunningWorkflowRunId = null,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                }
        }

        fun openLockDialog() {
            val state = uiState.value
            if (!state.canTriage || state.pr?.locked == true || localState.value.isUpdatingLock) return
            localState.update { it.copy(isLockDialogOpen = true) }
        }

        fun dismissLockDialog() {
            if (localState.value.isUpdatingLock) return
            localState.update { it.copy(isLockDialogOpen = false) }
        }

        fun lockPullRequest(reason: String?) {
            val state = uiState.value
            val pr = state.pr ?: return
            val key = prKey.value ?: return
            if (!state.canTriage || localState.value.isUpdatingLock) return
            val (owner, repo) = repoOwnerAndName() ?: return

            scope.launch {
                localState.update { it.copy(isUpdatingLock = true) }
                repository
                    .lockIssue(owner, repo, pr.number, lockReason = reason)
                    .onSuccess {
                        localState.update {
                            it.copy(
                                isUpdatingLock = false,
                                isLockDialogOpen = false,
                                lockedOverride = true to reason,
                                snackbar = plainSnackbar("Locked conversation on PR #${pr.number}"),
                            )
                        }
                        refreshTimelineTail(key.repoFullName, key.prNumber)
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isUpdatingLock = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleTracked() {
            val key = prKey.value ?: return
            val owner = key.repoFullName.substringBefore("/", "")
            val repo = key.repoFullName.substringAfter("/", "")
            if (owner.isBlank() || repo.isBlank() || key.prNumber <= 0) return
            scope.launch {
                val nowTracked =
                    repository.toggleManualTrackedItem(
                        TrackedItemKey(
                            owner = owner,
                            repo = repo,
                            number = key.prNumber,
                            isPullRequest = true,
                        ),
                    )
                localState.update {
                    it.copy(
                        snackbar =
                            plainSnackbar(
                                if (nowTracked) {
                                    "Tracking PR #${key.prNumber}"
                                } else {
                                    "Stopped tracking PR #${key.prNumber}"
                                },
                            ),
                    )
                }
            }
        }

        fun toggleSubscription() {
            val state = uiState.value
            val canSubmit = state.canToggleSubscription && !localState.value.isUpdatingSubscription
            val nodeId = state.pr?.pullRequestNodeId
            val key = prKey.value
            if (!canSubmit || nodeId == null || key == null) return
            val previousState = localState.value.subscriptionState
            val targetState = nextThreadSubscriptionState(previousState)
            subscriptionMutationVersion++
            val mutationVersion = subscriptionMutationVersion
            localState.update {
                it.copy(
                    subscriptionState = targetState,
                    isUpdatingSubscription = true,
                )
            }
            scope.launch {
                repository
                    .updateThreadSubscription(subscribableId = nodeId, state = targetState)
                    .onSuccess { confirmedState ->
                        if (prKey.value == key && subscriptionMutationVersion == mutationVersion) {
                            localState.update {
                                it.copy(
                                    subscriptionState = confirmedState,
                                    isUpdatingSubscription = false,
                                    snackbar = plainSnackbar(threadSubscriptionSnackbarMessage(confirmedState)),
                                    snackbarError = null,
                                )
                            }
                        }
                    }.onFailure { error ->
                        if (prKey.value == key && subscriptionMutationVersion == mutationVersion) {
                            localState.update {
                                it.copy(
                                    subscriptionState = previousState,
                                    isUpdatingSubscription = false,
                                    snackbar = null,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                    }
            }
        }

        private fun loadThreadSubscription(
            repoFullName: String,
            prNumber: Int,
        ) {
            subscriptionJob?.cancel()
            if (authRepository.authState.value !is AuthState.SignedIn) return
            val owner = repoFullName.substringBefore("/", "")
            val repo = repoFullName.substringAfter("/", "")
            if (owner.isBlank() || repo.isBlank() || prNumber <= 0) return
            val key = PrKey(repoFullName, prNumber)
            val capturedVersion = subscriptionMutationVersion
            subscriptionJob =
                scope.launch {
                    val result =
                        runCatching {
                            repository.getThreadSubscription(owner, repo, prNumber, isPullRequest = true)
                        }.fold(
                            onSuccess = { it },
                            onFailure = { error ->
                                if (error is CancellationException) throw error
                                Result.failure(error)
                            },
                        )
                    result.onSuccess { status ->
                        if (prKey.value == key && subscriptionMutationVersion == capturedVersion) {
                            localState.update {
                                it.copy(
                                    subscriptionState = status.state,
                                    viewerCanSubscribe = status.viewerCanSubscribe,
                                )
                            }
                        }
                    }
                }
        }

        fun unlockPullRequest() {
            val state = uiState.value
            val pr = state.pr ?: return
            val key = prKey.value ?: return
            if (!state.canTriage || localState.value.isUpdatingLock) return
            val (owner, repo) = repoOwnerAndName() ?: return

            scope.launch {
                localState.update { it.copy(isUpdatingLock = true) }
                repository
                    .unlockIssue(owner, repo, pr.number)
                    .onSuccess {
                        localState.update {
                            it.copy(
                                isUpdatingLock = false,
                                lockedOverride = false to null,
                                snackbar = plainSnackbar("Unlocked conversation on PR #${pr.number}"),
                            )
                        }
                        refreshTimelineTail(key.repoFullName, key.prNumber)
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isUpdatingLock = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleChecksExpanded() {
            localState.update { it.copy(checksExpanded = !it.checksExpanded) }
        }

        fun setChecksExpanded(expanded: Boolean) {
            localState.update { it.copy(checksExpanded = expanded) }
        }

        fun toggleDescriptionReaction(rawContent: String) {
            val apiContent = reactionKeyToApiContent(rawContent)
            val (owner, repo) = repoOwnerAndName() ?: return
            val expectedKey = prKey.value ?: return
            val number = uiState.value.pr?.number ?: expectedKey.prNumber
            val wasReacted = apiContent in localState.value.descriptionViewerReactions
            val delta = if (wasReacted) -1 else 1

            localState.update { state ->
                val next = state.descriptionReactions.toMutableMap()
                val nextCount = (next[apiContent] ?: 0) + delta
                if (nextCount <= 0) next.remove(apiContent) else next[apiContent] = nextCount
                state.copy(
                    descriptionReactions = next,
                    descriptionViewerReactions =
                        if (wasReacted) {
                            state.descriptionViewerReactions - apiContent
                        } else {
                            state.descriptionViewerReactions + apiContent
                        },
                )
            }

            scope.launch {
                repository
                    .toggleIssueReaction(
                        owner = owner,
                        repo = repo,
                        number = number,
                        content = apiContent,
                    ).onSuccess { added ->
                        if (prKey.value != expectedKey) return@onSuccess
                        val expectedAdded = !wasReacted
                        if (added != expectedAdded) {
                            val correction = if (added) 2 else -2
                            localState.update { state ->
                                val adjusted = state.descriptionReactions.toMutableMap()
                                val correctedCount = (adjusted[apiContent] ?: 0) + correction
                                if (correctedCount <= 0) {
                                    adjusted.remove(apiContent)
                                } else {
                                    adjusted[apiContent] = correctedCount
                                }
                                state.copy(
                                    descriptionReactions = adjusted,
                                    descriptionViewerReactions =
                                        if (added) {
                                            state.descriptionViewerReactions + apiContent
                                        } else {
                                            state.descriptionViewerReactions - apiContent
                                        },
                                )
                            }
                        }
                    }.onFailure { error ->
                        if (prKey.value != expectedKey) return@onFailure
                        localState.update { state ->
                            val reverted = state.descriptionReactions.toMutableMap()
                            val nextCount = (reverted[apiContent] ?: 0) - delta
                            if (nextCount <= 0) reverted.remove(apiContent) else reverted[apiContent] = nextCount
                            state.copy(
                                descriptionReactions = reverted,
                                descriptionViewerReactions =
                                    if (wasReacted) {
                                        state.descriptionViewerReactions + apiContent
                                    } else {
                                        state.descriptionViewerReactions - apiContent
                                    },
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleCommentReaction(
            comment: TimelineComment,
            rawContent: String,
        ) {
            val (owner, repo) = repoOwnerAndName() ?: return
            if (comment.databaseId <= 0L) return
            val apiContent = reactionKeyToApiContent(rawContent)
            val currentOverride = localState.value.commentReactionOverrides[comment.databaseId]
            val baseReactions = currentOverride?.reactions ?: comment.reactions
            val baseViewerReactions = currentOverride?.viewerReactions ?: comment.viewerReactions
            val wasReacted = apiContent in baseViewerReactions
            val delta = if (wasReacted) -1 else 1

            val optimisticCounts = baseReactions.toMutableMap()
            val nextCount = (optimisticCounts[apiContent] ?: 0) + delta
            if (nextCount <= 0) optimisticCounts.remove(apiContent) else optimisticCounts[apiContent] = nextCount
            val optimisticViewer =
                if (wasReacted) baseViewerReactions - apiContent else baseViewerReactions + apiContent

            localState.update { state ->
                state.copy(
                    commentReactionOverrides =
                        state.commentReactionOverrides + (
                            comment.databaseId to
                                CommentReactionOverride(
                                    reactions = optimisticCounts,
                                    viewerReactions = optimisticViewer,
                                )
                        ),
                )
            }

            scope.launch {
                repository
                    .toggleIssueCommentReaction(owner, repo, comment.databaseId, apiContent)
                    .onFailure { error ->
                        localState.update { state ->
                            state.copy(
                                commentReactionOverrides =
                                    state.commentReactionOverrides + (
                                        comment.databaseId to
                                            CommentReactionOverride(
                                                reactions = baseReactions,
                                                viewerReactions = baseViewerReactions,
                                            )
                                    ),
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun quoteReply(body: String) {
            val quote = formatQuoteReply(body)
            if (quote.isEmpty()) return
            _commentDraft.update { current ->
                if (current.isBlank()) {
                    "\n\n$quote"
                } else {
                    "${current.trimEnd()}\n\n$quote"
                }
            }
            localState.update { state ->
                state.copy(
                    commentCursorToStartId = state.commentCursorToStartId + 1,
                    commentFocusRequestId = state.commentFocusRequestId + 1,
                )
            }
        }

        fun openEditComment(comment: TimelineComment) {
            val currentLogin = uiState.value.currentUserLogin
            if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentLogin, ignoreCase = true)) return
            editCommentInitialDraft.value = comment.body
            _editCommentDraft.value = comment.body
            localState.update {
                it.copy(
                    editingCommentId = comment.databaseId,
                    showEditCommentDiscardDialog = false,
                    isSavingCommentEdit = false,
                )
            }
        }

        fun requestDismissEditComment() {
            val state = localState.value
            if (state.editingCommentId == null || state.isSavingCommentEdit) return
            if (_editCommentDraft.value != editCommentInitialDraft.value) {
                localState.update { it.copy(showEditCommentDiscardDialog = true) }
            } else {
                dismissEditComment()
            }
        }

        fun keepEditingComment() {
            localState.update { it.copy(showEditCommentDiscardDialog = false) }
        }

        fun dismissEditComment() {
            if (localState.value.isSavingCommentEdit) return
            _editCommentDraft.value = ""
            editCommentInitialDraft.value = ""
            localState.update {
                it.copy(
                    editingCommentId = null,
                    showEditCommentDiscardDialog = false,
                    isSavingCommentEdit = false,
                )
            }
        }

        fun updateEditCommentDraft(body: String) {
            _editCommentDraft.value = body
        }

        fun saveCommentEdit() {
            val (owner, repo) = repoOwnerAndName() ?: return
            val commentId = localState.value.editingCommentId ?: return
            val body = _editCommentDraft.value.trim()
            if (body.isEmpty() || localState.value.isSavingCommentEdit) return

            scope.launch {
                localState.update { it.copy(isSavingCommentEdit = true, showEditCommentDiscardDialog = false) }
                repository
                    .updateIssueComment(owner, repo, commentId, body)
                    .onSuccess { updated ->
                        _editCommentDraft.value = ""
                        editCommentInitialDraft.value = ""
                        localState.update { state ->
                            state.copy(
                                editedCommentBodies = state.editedCommentBodies + (commentId to updated.body),
                                editingCommentId = null,
                                showEditCommentDiscardDialog = false,
                                isSavingCommentEdit = false,
                                snackbar = plainSnackbar("Comment updated"),
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isSavingCommentEdit = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleCommentTaskCheckbox(
            comment: TimelineComment,
            checkboxIndex: Int,
            checked: Boolean,
        ) {
            val key = prKey.value
            val ownerRepo = repoOwnerAndName()
            val currentLogin = uiState.value.currentUserLogin
            val commentId = comment.databaseId
            val canToggle =
                key != null &&
                    ownerRepo != null &&
                    commentId > 0L &&
                    comment.authorLogin.equals(currentLogin, ignoreCase = true) &&
                    commentId !in togglingCommentTaskIds
            if (!canToggle) return

            val (owner, repo) = ownerRepo
            val commentIdStr = commentId.toString()
            val currentBody =
                uiState.value.pr
                    ?.comments
                    ?.firstOrNull { it.databaseId == commentId }
                    ?.body
                    ?: localState.value.editedCommentBodies[commentId]
                    ?: uiState.value.timelineEvents
                        .firstOrNull { it.eventType.equals("commented", ignoreCase = true) && it.id == commentIdStr }
                        ?.body
                    ?: comment.body
            val updatedBody = toggleMarkdownTaskCheckbox(currentBody, checkboxIndex, checked)
            if (updatedBody == currentBody) return

            val previousOverride = localState.value.editedCommentBodies[commentId]
            togglingCommentTaskIds.add(commentId)
            localState.update { state ->
                state.copy(editedCommentBodies = state.editedCommentBodies + (commentId to updatedBody))
            }

            scope.launch {
                try {
                    repository
                        .updateIssueComment(owner, repo, commentId, updatedBody)
                        .onSuccess { updated ->
                            if (prKey.value == key) {
                                localState.update { state ->
                                    state.copy(
                                        editedCommentBodies =
                                            state.editedCommentBodies + (commentId to updated.body),
                                    )
                                }
                            }
                        }.onFailure { error ->
                            if (prKey.value == key) {
                                localState.update { state ->
                                    val restoredBodies =
                                        if (previousOverride != null) {
                                            state.editedCommentBodies + (commentId to previousOverride)
                                        } else {
                                            state.editedCommentBodies - commentId
                                        }
                                    state.copy(
                                        editedCommentBodies = restoredBodies,
                                        snackbarError = GitHubErrorFormatter.classify(error),
                                        snackbar = null,
                                    )
                                }
                            }
                        }
                } finally {
                    togglingCommentTaskIds.remove(commentId)
                }
            }
        }

        fun requestDeleteComment(comment: TimelineComment) {
            val currentLogin = uiState.value.currentUserLogin
            if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentLogin, ignoreCase = true)) return
            localState.update {
                it.copy(
                    deletingCommentId = comment.databaseId,
                    isDeletingComment = false,
                )
            }
        }

        fun dismissDeleteComment() {
            localState.update {
                it.copy(
                    deletingCommentId = null,
                    isDeletingComment = false,
                )
            }
        }

        fun confirmDeleteComment() {
            val (owner, repo) = repoOwnerAndName() ?: return
            val commentId = localState.value.deletingCommentId ?: return
            if (localState.value.isDeletingComment) return

            scope.launch {
                localState.update { it.copy(isDeletingComment = true) }
                repository
                    .deleteIssueComment(owner, repo, commentId)
                    .onSuccess {
                        localState.update { state ->
                            state.copy(
                                deletedCommentIds = state.deletedCommentIds + commentId,
                                deletingCommentId = null,
                                isDeletingComment = false,
                                snackbar = plainSnackbar("Comment deleted"),
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isDeletingComment = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleDraftState() {
            val state = uiState.value
            val pr = state.pr ?: return
            if (!state.canToggleDraft || localState.value.isUpdatingDraft) return
            val wasDraft = state.effectiveIsDraft
            val key = prKey.value ?: return
            val mutationVersion = ++stateMutationVersion

            scope.launch {
                localState.update { it.copy(isUpdatingDraft = true) }
                val result =
                    if (wasDraft) {
                        repository.markPullRequestReadyForReview(pr.nodeId)
                    } else {
                        repository.convertPullRequestToDraft(pr.nodeId)
                    }
                if (prKey.value != key) return@launch
                result
                    .onSuccess {
                        val message =
                            if (wasDraft) {
                                "Marked PR #${pr.number} ready for review"
                            } else {
                                "Converted PR #${pr.number} to draft"
                            }
                        localState.update {
                            it.copy(
                                isUpdatingDraft = false,
                                isDraftOverride = !wasDraft,
                                stateOverride = if (wasDraft) PrState.OPEN else PrState.DRAFT,
                                snackbar =
                                    DetailSnackbarState(
                                        id = ++snackbarCounter,
                                        message = message,
                                        actionLabel = "Undo",
                                        undoAction =
                                            PrSnackbarUndoAction.RevertDraftState(
                                                repoFullName = key.repoFullName,
                                                prNumber = key.prNumber,
                                                nodeId = pr.nodeId,
                                                targetIsDraft = wasDraft,
                                                mutationVersion = mutationVersion,
                                            ),
                                    ),
                                snackbarError = null,
                            )
                        }
                        repository.getPullRequestDetail(key.repoFullName, key.prNumber)
                        refreshTimelineTail(key.repoFullName, key.prNumber)
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isUpdatingDraft = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun performSnackbarUndo(action: PrSnackbarUndoAction) {
            when (action) {
                is PrSnackbarUndoAction.RevertDraftState -> revertDraftState(action)
            }
        }

        private fun revertDraftState(action: PrSnackbarUndoAction.RevertDraftState) {
            val key = prKey.value
            val state = uiState.value
            val pr = state.pr
            val canRevert =
                key != null &&
                    key.repoFullName == action.repoFullName &&
                    key.prNumber == action.prNumber &&
                    action.mutationVersion == stateMutationVersion &&
                    pr != null &&
                    pr.nodeId == action.nodeId &&
                    state.canToggleDraft &&
                    !localState.value.isUpdatingDraft &&
                    !localState.value.isUpdatingState &&
                    state.effectiveIsDraft != action.targetIsDraft
            if (!canRevert) return

            stateMutationVersion++
            scope.launch {
                localState.update { it.copy(isUpdatingDraft = true) }
                val result =
                    if (action.targetIsDraft) {
                        repository.convertPullRequestToDraft(action.nodeId)
                    } else {
                        repository.markPullRequestReadyForReview(action.nodeId)
                    }
                if (prKey.value != key) return@launch
                result
                    .onSuccess {
                        val message =
                            if (action.targetIsDraft) {
                                "Converted PR #${pr.number} back to draft"
                            } else {
                                "Marked PR #${pr.number} ready for review"
                            }
                        localState.update {
                            it.copy(
                                isUpdatingDraft = false,
                                isDraftOverride = action.targetIsDraft,
                                stateOverride = if (action.targetIsDraft) PrState.DRAFT else PrState.OPEN,
                                snackbar = plainSnackbar(message),
                                snackbarError = null,
                            )
                        }
                        repository.getPullRequestDetail(key.repoFullName, key.prNumber)
                        refreshTimelineTail(key.repoFullName, key.prNumber)
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isUpdatingDraft = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun openTriagePicker(kind: TriagePickerKind) {
            val state = uiState.value
            val pr = state.pr ?: return
            if (!state.canTriage) return
            localState.update {
                it.copy(
                    activeTriagePicker = kind,
                    triageLoadError = null,
                    triageSelectedLabels = pr.labels.toSet(),
                    triageSelectedUsers =
                        when (kind) {
                            TriagePickerKind.REVIEWERS -> pr.requestedReviewers.toSet()
                            else -> pr.assignees.toSet()
                        },
                    triageSelectedTeams = pr.requestedTeamReviewers.toSet(),
                    triageSelectedMilestoneNumber = pr.milestoneNumber,
                )
            }
            loadTriageOptionsIfNeeded(kind, force = false)
        }

        fun dismissTriagePicker() {
            localState.update {
                it.copy(
                    activeTriagePicker = null,
                    isLoadingTriageOptions = false,
                    triageLoadError = null,
                    isSavingTriage = false,
                )
            }
        }

        fun retryLoadTriageOptions() {
            val kind = localState.value.activeTriagePicker ?: return
            loadTriageOptionsIfNeeded(kind, force = true)
        }

        private fun loadTriageOptionsIfNeeded(
            kind: TriagePickerKind,
            force: Boolean,
        ) {
            val (owner, repo) = repoOwnerAndName() ?: return
            val local = localState.value
            val alreadyLoaded =
                hasLoadedTriageOptions(
                    kind = kind,
                    labels = local.repoLabels,
                    assignees = local.repoAssignees,
                    milestones = local.repoMilestones,
                    orgTeamsLoaded = local.orgTeamsLoaded,
                )
            if (alreadyLoaded && !force) return
            val expectedKey = prKey.value ?: return

            triageLoadJob?.cancel()
            triageLoadJob =
                scope.launch {
                    localState.update { it.copy(isLoadingTriageOptions = true, triageLoadError = null) }
                    val result = fetchTriageOptions(repository, owner, repo, kind)
                    if (prKey.value != expectedKey) return@launch
                    localState.update {
                        when (result) {
                            is TriageOptionsFetchResult.Labels ->
                                it.copy(
                                    repoLabels = result.items,
                                    isLoadingTriageOptions = false,
                                )

                            is TriageOptionsFetchResult.Assignees ->
                                it.copy(
                                    repoAssignees = result.items,
                                    isLoadingTriageOptions = false,
                                )

                            is TriageOptionsFetchResult.Reviewers ->
                                it.copy(
                                    repoAssignees = result.users,
                                    repoOrgTeams = result.teams,
                                    orgTeamsLoaded = true,
                                    isLoadingTriageOptions = false,
                                )

                            is TriageOptionsFetchResult.Milestones ->
                                it.copy(
                                    repoMilestones = result.items,
                                    isLoadingTriageOptions = false,
                                )

                            is TriageOptionsFetchResult.Failure ->
                                it.copy(
                                    isLoadingTriageOptions = false,
                                    triageLoadError = result.error,
                                )
                        }
                    }
                }
        }

        fun toggleTriageLabel(name: String) {
            localState.update { state ->
                val next =
                    if (name in state.triageSelectedLabels) {
                        state.triageSelectedLabels - name
                    } else {
                        state.triageSelectedLabels + name
                    }
                state.copy(triageSelectedLabels = next)
            }
        }

        fun toggleTriageUser(login: String) {
            localState.update { state ->
                val next =
                    if (login in state.triageSelectedUsers) {
                        state.triageSelectedUsers - login
                    } else {
                        state.triageSelectedUsers + login
                    }
                state.copy(triageSelectedUsers = next)
            }
        }

        fun toggleTriageTeam(slug: String) {
            localState.update { state ->
                val next =
                    if (slug in state.triageSelectedTeams) {
                        state.triageSelectedTeams - slug
                    } else {
                        state.triageSelectedTeams + slug
                    }
                state.copy(triageSelectedTeams = next)
            }
        }

        fun selectTriageMilestone(number: Int?) {
            localState.update { it.copy(triageSelectedMilestoneNumber = number) }
        }

        fun saveTriageSelection() {
            val state = uiState.value
            val pr = state.pr ?: return
            val kind = localState.value.activeTriagePicker ?: return
            if (!state.canTriage || localState.value.isSavingTriage) return
            val (owner, repo) = repoOwnerAndName() ?: return
            val number = pr.number

            when (kind) {
                TriagePickerKind.LABELS -> {
                    val previous = pr.labels
                    val next = localState.value.triageSelectedLabels.toList()
                    localState.update { it.copy(labelsOverride = next, isSavingTriage = true) }
                    scope.launch {
                        repository
                            .setIssueLabels(owner, repo, number, next)
                            .onSuccess { updated ->
                                localState.update {
                                    it.copy(
                                        labelsOverride = updated.map { label -> label.name },
                                        isSavingTriage = false,
                                        activeTriagePicker = null,
                                        snackbar = plainSnackbar("Updated labels"),
                                    )
                                }
                            }.onFailure { error ->
                                localState.update {
                                    it.copy(
                                        labelsOverride = previous,
                                        isSavingTriage = false,
                                        snackbarError = GitHubErrorFormatter.classify(error),
                                        snackbar = null,
                                    )
                                }
                            }
                    }
                }

                TriagePickerKind.ASSIGNEES -> {
                    val previous = pr.assignees
                    val next = localState.value.triageSelectedUsers.toList()
                    localState.update { it.copy(assigneesOverride = next, isSavingTriage = true) }
                    scope.launch {
                        repository
                            .setIssueAssignees(owner, repo, number, next)
                            .onSuccess { updated ->
                                localState.update {
                                    it.copy(
                                        assigneesOverride = updated.assignees,
                                        isSavingTriage = false,
                                        activeTriagePicker = null,
                                        snackbar = plainSnackbar("Updated assignees"),
                                    )
                                }
                            }.onFailure { error ->
                                localState.update {
                                    it.copy(
                                        assigneesOverride = previous,
                                        isSavingTriage = false,
                                        snackbarError = GitHubErrorFormatter.classify(error),
                                        snackbar = null,
                                    )
                                }
                            }
                    }
                }

                TriagePickerKind.MILESTONE -> {
                    val previous = pr.milestone to pr.milestoneNumber
                    val nextNumber = localState.value.triageSelectedMilestoneNumber
                    val nextTitle =
                        nextNumber?.let { num ->
                            localState.value.repoMilestones
                                .firstOrNull { it.number == num }
                                ?.title
                        }
                    localState.update {
                        it.copy(
                            milestoneOverride = nextTitle to nextNumber,
                            isSavingTriage = true,
                        )
                    }
                    scope.launch {
                        repository
                            .setIssueMilestone(owner, repo, number, nextNumber)
                            .onSuccess { updated ->
                                localState.update {
                                    it.copy(
                                        milestoneOverride = updated.milestone to updated.milestoneNumber,
                                        isSavingTriage = false,
                                        activeTriagePicker = null,
                                        snackbar =
                                            plainSnackbar(
                                                if (nextNumber == null) "Cleared milestone" else "Updated milestone",
                                            ),
                                    )
                                }
                            }.onFailure { error ->
                                localState.update {
                                    it.copy(
                                        milestoneOverride = previous,
                                        isSavingTriage = false,
                                        snackbarError = GitHubErrorFormatter.classify(error),
                                        snackbar = null,
                                    )
                                }
                            }
                    }
                }

                TriagePickerKind.REVIEWERS -> {
                    val previousUsers = pr.requestedReviewers.toSet()
                    val nextUsers = localState.value.triageSelectedUsers
                    val previousTeams = pr.requestedTeamReviewers.toSet()
                    val nextTeams = localState.value.triageSelectedTeams
                    val usersToAdd = (nextUsers - previousUsers).toList()
                    val usersToRemove = (previousUsers - nextUsers).toList()
                    val teamsToAdd = (nextTeams - previousTeams).toList()
                    val teamsToRemove = (previousTeams - nextTeams).toList()
                    if (
                        usersToAdd.isEmpty() &&
                        usersToRemove.isEmpty() &&
                        teamsToAdd.isEmpty() &&
                        teamsToRemove.isEmpty()
                    ) {
                        dismissTriagePicker()
                        return
                    }
                    localState.update {
                        it.copy(
                            requestedReviewersOverride = nextUsers.toList(),
                            requestedTeamReviewersOverride = nextTeams.toList(),
                            isSavingTriage = true,
                        )
                    }
                    scope.launch {
                        val addResult =
                            if (usersToAdd.isNotEmpty() || teamsToAdd.isNotEmpty()) {
                                repository.requestPullRequestReviewers(owner, repo, number, usersToAdd, teamsToAdd)
                            } else {
                                Result.success(Unit)
                            }
                        val removeResult =
                            if (
                                addResult.isSuccess && (usersToRemove.isNotEmpty() || teamsToRemove.isNotEmpty())
                            ) {
                                repository.removePullRequestReviewers(
                                    owner,
                                    repo,
                                    number,
                                    usersToRemove,
                                    teamsToRemove,
                                )
                            } else {
                                Result.success(Unit)
                            }
                        val failure = addResult.exceptionOrNull() ?: removeResult.exceptionOrNull()
                        if (failure == null) {
                            localState.update {
                                it.copy(
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbar = plainSnackbar("Updated reviewers"),
                                )
                            }
                        } else {
                            localState.update {
                                it.copy(
                                    requestedReviewersOverride = pr.requestedReviewers,
                                    requestedTeamReviewersOverride = pr.requestedTeamReviewers,
                                    isSavingTriage = false,
                                    snackbarError = GitHubErrorFormatter.classify(failure),
                                    snackbar = null,
                                )
                            }
                        }
                    }
                }
            }
        }

        private fun repoOwnerAndName(): Pair<String, String>? {
            val repoFullName = uiState.value.pr?.repoFullName ?: prKey.value?.repoFullName ?: return null
            val parts = repoFullName.split("/")
            return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                parts[0] to parts[1]
            } else {
                null
            }
        }

        fun openCommentSheet(replyTo: String? = null) {
            _commentDraft.update { current -> appendReplyMention(current, replyTo) }
            localState.update { state ->
                state.copy(
                    replyToAuthor = replyTo,
                    commentFocusRequestId = state.commentFocusRequestId + 1,
                )
            }
        }

        fun updateCommentDraft(text: String) {
            _commentDraft.value = text
        }

        fun submitComment() {
            val key = prKey.value ?: return
            val pr = uiState.value.pr
            val repoName = pr?.repoFullName ?: key.repoFullName
            val number = pr?.number ?: key.prNumber
            val body = _commentDraft.value.trim()
            if (body.isEmpty() || localState.value.isPostingComment) return

            localState.update { it.copy(isPostingComment = true) }
            scope.launch {
                repository
                    .postPullRequestComment(repoName, number, body)
                    .onSuccess {
                        _commentDraft.value = ""
                        localState.update {
                            it.copy(
                                isPostingComment = false,
                                replyToAuthor = null,
                                snackbar = plainSnackbar("Comment posted to #$number"),
                            )
                        }
                        refreshTimelineTail(repoName, number)
                    }.onFailure { error ->
                        if (error is OfflineActionQueuedException) {
                            val queuedMessage =
                                if (error.isTimeout) {
                                    "Request timed out — comment queued for sync. " +
                                        "Check the thread once online to avoid duplicates."
                                } else {
                                    "Offline — comment queued and will post when online"
                                }
                            if (prKey.value == key) {
                                _commentDraft.value = ""
                            }
                            localState.update { current ->
                                if (prKey.value != key) {
                                    current.copy(isPostingComment = false)
                                } else {
                                    current.copy(
                                        isPostingComment = false,
                                        replyToAuthor = null,
                                        snackbar = plainSnackbar(queuedMessage),
                                        snackbarError = null,
                                    )
                                }
                            }
                        } else {
                            localState.update {
                                it.copy(
                                    isPostingComment = false,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                    }
            }
        }

        private fun loadRepoSettings(
            repoFullName: String,
            forMergeSheet: Boolean = false,
        ) {
            val parts = repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                localState.update {
                    it.copy(
                        allowedMergeMethods = PrMergeMethod.entries,
                        isLoadingRepoSettings = false,
                        isLoadingMergeSettings = false,
                    )
                }
                return
            }
            val owner = parts[0]
            val repo = parts[1]
            val expectedKey = prKey.value
            repoSettingsJob?.cancel()
            localState.update {
                it.copy(
                    isLoadingRepoSettings = true,
                    isLoadingMergeSettings = forMergeSheet || it.isLoadingMergeSettings,
                )
            }
            repoSettingsJob =
                scope.launch {
                    repository
                        .getRepoSettings(owner, repo)
                        .onSuccess { settings ->
                            if (prKey.value != expectedKey) return@onSuccess
                            val allowed = allowedMergeMethodsFor(settings)
                            localState.update { current ->
                                val nextSelected =
                                    if (current.selectedMergeMethod in allowed) {
                                        current.selectedMergeMethod
                                    } else {
                                        allowed.first()
                                    }
                                current.copy(
                                    allowedMergeMethods = allowed,
                                    selectedMergeMethod = nextSelected,
                                    deleteBranchOnMerge = settings.deleteBranchOnMerge,
                                    isLoadingRepoSettings = false,
                                    isLoadingMergeSettings = false,
                                    repoSettingsLoadedForRepo = repoFullName.trim().lowercase(),
                                )
                            }
                        }.onFailure {
                            if (prKey.value != expectedKey) return@onFailure
                            localState.update { current ->
                                current.copy(
                                    allowedMergeMethods = PrMergeMethod.entries,
                                    isLoadingRepoSettings = false,
                                    isLoadingMergeSettings = false,
                                )
                            }
                        }
                }
        }

        fun openMergeSheet() {
            val state = uiState.value
            val pr = state.pr ?: return
            if (!pr.viewerCanMerge || state.effectivePrState != PrState.OPEN) return
            val normalizedRepo = pr.repoFullName.trim().lowercase()
            var shouldLoadSettings = false
            _mergeCommitTitle.value = defaultMergeCommitTitle(pr)
            _mergeCommitMessage.value = ""
            localState.update { current ->
                val hasFreshSettings = current.repoSettingsLoadedForRepo == normalizedRepo
                val hasInFlightSettings =
                    !hasFreshSettings &&
                        (repoSettingsJob?.isActive == true || current.isLoadingRepoSettings)
                shouldLoadSettings = !hasFreshSettings && !hasInFlightSettings
                val allowed = current.allowedMergeMethods.ifEmpty { PrMergeMethod.entries }
                val nextSelected =
                    if (current.selectedMergeMethod in allowed) {
                        current.selectedMergeMethod
                    } else {
                        allowed.first()
                    }
                current.copy(
                    isMergeSheetOpen = true,
                    selectedMergeMethod = nextSelected,
                    isLoadingMergeSettings = hasInFlightSettings || shouldLoadSettings,
                )
            }
            if (shouldLoadSettings) {
                loadRepoSettings(pr.repoFullName, forMergeSheet = true)
            }
        }

        fun dismissMergeSheet() {
            localState.update { it.copy(isMergeSheetOpen = false) }
        }

        fun selectMergeMethod(method: PrMergeMethod) {
            if (method !in localState.value.allowedMergeMethods) return
            localState.update { it.copy(selectedMergeMethod = method) }
        }

        fun updateMergeCommitTitle(title: String) {
            _mergeCommitTitle.value = title
        }

        fun updateMergeCommitMessage(message: String) {
            _mergeCommitMessage.value = message
        }

        fun confirmMerge() {
            val key = prKey.value ?: return
            if (localState.value.isMerging) return
            val state = uiState.value
            val pr = state.pr
            if (pr?.viewerCanMerge != true || state.effectivePrState != PrState.OPEN) return
            val repoName = pr.repoFullName
            val number = pr.number
            val method = localState.value.selectedMergeMethod
            val commitTitle =
                if (method == PrMergeMethod.REBASE) {
                    null
                } else {
                    _mergeCommitTitle.value.trim().takeIf { it.isNotEmpty() }
                }
            val commitMessage =
                if (method == PrMergeMethod.REBASE) {
                    null
                } else {
                    _mergeCommitMessage.value.trim().takeIf { it.isNotEmpty() }
                }

            scope.launch {
                localState.update { it.copy(isMerging = true) }
                repository
                    .mergePullRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        mergeMethod = method.apiValue,
                        commitTitle = commitTitle,
                        commitMessage = commitMessage,
                    ).onSuccess {
                        stateMutationVersion++
                        localState.update {
                            it.copy(
                                isMerging = false,
                                isMergeSheetOpen = false,
                                isClosePrDialogOpen = false,
                                stateOverride = PrState.MERGED,
                                reviewDecision = PrReviewAction.SQUASH_AND_MERGE,
                                snackbar = plainSnackbar("Merged #$number (${method.label})"),
                                snackbarError = null,
                            )
                        }
                        refreshTimelineTail(repoName, number)
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isMerging = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun updatePullRequestBranch() {
            if (localState.value.isUpdatingBranch) return
            val state = uiState.value
            val pr = state.pr ?: return
            if (!state.canUpdateBranch) return
            val (owner, repo) = repoOwnerAndName() ?: return
            val expectedKey = prKey.value ?: return

            scope.launch {
                localState.update { it.copy(isUpdatingBranch = true) }
                repository
                    .updatePullRequestBranch(
                        owner = owner,
                        repo = repo,
                        pullNumber = pr.number,
                        expectedHeadSha = pr.headSha,
                    ).onSuccess {
                        if (prKey.value != expectedKey) return@onSuccess
                        localState.update {
                            it.copy(
                                isUpdatingBranch = false,
                                snackbar = plainSnackbar("Branch updated"),
                                snackbarError = null,
                            )
                        }
                        refresh()
                    }.onFailure { error ->
                        if (prKey.value != expectedKey) return@onFailure
                        localState.update {
                            it.copy(
                                isUpdatingBranch = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun requestDeleteHeadBranch() {
            if (localState.value.isDeletingHeadBranch) return
            if (!uiState.value.canDeleteHeadBranch) return
            localState.update { it.copy(isDeleteBranchDialogOpen = true) }
        }

        fun dismissDeleteHeadBranch() {
            if (localState.value.isDeletingHeadBranch) return
            localState.update { it.copy(isDeleteBranchDialogOpen = false) }
        }

        fun confirmDeleteHeadBranch() {
            if (localState.value.isDeletingHeadBranch) return
            val state = uiState.value
            val pr = state.pr ?: return
            if (!state.canDeleteHeadBranch) return
            val parts = pr.repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            val owner = parts[0]
            val repo = parts[1]
            val branchName = pr.sourceBranch.trim()
            if (branchName.isEmpty() || branchName.equals(pr.targetBranch.trim(), ignoreCase = true)) return

            scope.launch {
                localState.update { it.copy(isDeletingHeadBranch = true) }
                repository
                    .deleteBranch(
                        owner = owner,
                        repo = repo,
                        branchName = branchName,
                    ).onSuccess {
                        localState.update {
                            it.copy(
                                isDeletingHeadBranch = false,
                                isDeleteBranchDialogOpen = false,
                                isHeadBranchDeleted = true,
                                snackbar = plainSnackbar("Deleted branch $branchName"),
                            )
                        }
                    }.onFailure { error ->
                        val statusCode = GitHubErrorFormatter.httpStatusCode(error)
                        if (statusCode == 404 || statusCode == 422) {
                            localState.update {
                                it.copy(
                                    isDeletingHeadBranch = false,
                                    isDeleteBranchDialogOpen = false,
                                    isHeadBranchDeleted = true,
                                    snackbar = plainSnackbar("Branch $branchName was already deleted"),
                                )
                            }
                        } else {
                            localState.update {
                                it.copy(
                                    isDeletingHeadBranch = false,
                                    isDeleteBranchDialogOpen = false,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                    }
            }
        }

        fun togglePullRequestTaskCheckbox(
            checkboxIndex: Int,
            checked: Boolean,
        ) {
            val key = prKey.value
            val pr = uiState.value.pr
            val canToggle =
                key != null &&
                    pr != null &&
                    (pr.viewerCanClose || pr.viewerCanWrite) &&
                    !isTogglingPrTaskCheckbox
            if (!canToggle) return

            val previousBody = pr.body
            val updatedBody = toggleMarkdownTaskCheckbox(previousBody, checkboxIndex, checked)
            if (updatedBody == previousBody) return

            val previousBodyOverride = localState.value.bodyOverride
            val repoName = pr.repoFullName.ifBlank { key.repoFullName }
            val number = pr.number.takeIf { it > 0 } ?: key.prNumber
            isTogglingPrTaskCheckbox = true
            localState.update { it.copy(bodyOverride = updatedBody) }

            scope.launch {
                try {
                    repository
                        .updatePullRequest(
                            repoFullName = repoName,
                            prNumber = number,
                            body = updatedBody,
                        ).onSuccess { updated ->
                            if (prKey.value == key) {
                                val persistedBody = updated.body
                                prSnapshots[key]?.let { snapshot ->
                                    prSnapshots[key] = snapshot.copy(body = persistedBody)
                                }
                                localState.update { it.copy(bodyOverride = persistedBody) }
                            }
                        }.onFailure { error ->
                            if (prKey.value == key) {
                                localState.update {
                                    it.copy(
                                        bodyOverride = previousBodyOverride,
                                        snackbarError = GitHubErrorFormatter.classify(error),
                                        snackbar = null,
                                    )
                                }
                            }
                        }
                } finally {
                    isTogglingPrTaskCheckbox = false
                }
            }
        }

        fun openEditPrSheet() {
            val state = uiState.value
            val pr = state.pr ?: return
            if (!state.canEditPr || localState.value.isSavingPrEdit) return
            editPrInitialTitle.value = pr.title
            editPrInitialBody.value = pr.body
            _editPrTitleDraft.value = pr.title
            _editPrBodyDraft.value = pr.body
            localState.update {
                it.copy(
                    isEditPrSheetOpen = true,
                    showEditPrDiscardDialog = false,
                    isSavingPrEdit = false,
                )
            }
        }

        fun updateEditPrTitle(title: String) {
            _editPrTitleDraft.value = title
        }

        fun updateEditPrBody(body: String) {
            _editPrBodyDraft.value = body
        }

        fun requestDismissEditPrSheet() {
            val state = localState.value
            if (!state.isEditPrSheetOpen || state.isSavingPrEdit) return
            if (_editPrTitleDraft.value != editPrInitialTitle.value ||
                _editPrBodyDraft.value != editPrInitialBody.value
            ) {
                localState.update { it.copy(showEditPrDiscardDialog = true) }
            } else {
                dismissEditPrSheet()
            }
        }

        fun keepEditingPr() {
            localState.update { it.copy(showEditPrDiscardDialog = false) }
        }

        fun dismissEditPrSheet() {
            if (localState.value.isSavingPrEdit) return
            _editPrTitleDraft.value = ""
            _editPrBodyDraft.value = ""
            editPrInitialTitle.value = ""
            editPrInitialBody.value = ""
            localState.update {
                it.copy(
                    isEditPrSheetOpen = false,
                    showEditPrDiscardDialog = false,
                    isSavingPrEdit = false,
                )
            }
        }

        fun savePullRequestEdit() {
            val key = prKey.value
            val state = uiState.value
            val pr = state.pr
            val trimmedTitle = _editPrTitleDraft.value.trim()
            val canSave =
                key != null &&
                    pr != null &&
                    state.canEditPr &&
                    trimmedTitle.isNotEmpty() &&
                    !localState.value.isSavingPrEdit
            if (!canSave) return

            val body = _editPrBodyDraft.value
            val repoName = pr.repoFullName.ifBlank { key.repoFullName }
            val number = pr.number.takeIf { it > 0 } ?: key.prNumber

            localState.update { it.copy(isSavingPrEdit = true, showEditPrDiscardDialog = false) }
            scope.launch {
                repository
                    .updatePullRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        title = trimmedTitle,
                        body = body,
                    ).onSuccess { updated ->
                        if (prKey.value != key) return@onSuccess
                        _editPrTitleDraft.value = ""
                        _editPrBodyDraft.value = ""
                        editPrInitialTitle.value = ""
                        editPrInitialBody.value = ""
                        localState.update { current ->
                            current.copy(
                                titleOverride = updated.title,
                                bodyOverride = updated.body,
                                isEditPrSheetOpen = false,
                                showEditPrDiscardDialog = false,
                                isSavingPrEdit = false,
                                snackbar = plainSnackbar("Updated PR #$number"),
                            )
                        }
                        refreshTimelineTail(repoName, number)
                    }.onFailure { error ->
                        if (prKey.value != key) return@onFailure
                        localState.update {
                            it.copy(
                                isSavingPrEdit = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun openClosePrDialog() {
            val state = uiState.value
            val canOpen =
                state.pr?.viewerCanClose == true &&
                    state.effectivePrState != PrState.CLOSED &&
                    state.effectivePrState != PrState.MERGED &&
                    !localState.value.isUpdatingState
            if (canOpen) {
                localState.update { it.copy(isClosePrDialogOpen = true) }
            }
        }

        fun dismissClosePrDialog() {
            localState.update { it.copy(isClosePrDialogOpen = false) }
        }

        fun confirmClosePullRequest() {
            localState.update { it.copy(isClosePrDialogOpen = false) }
            val state = uiState.value
            if (state.effectivePrState == PrState.CLOSED || state.effectivePrState == PrState.MERGED) return
            togglePullRequestState()
        }

        fun togglePullRequestState() {
            val key = prKey.value ?: return
            if (localState.value.isUpdatingState) return
            val state = uiState.value
            if (state.pr?.viewerCanClose != true) return
            val currentState = state.effectivePrState
            if (currentState == PrState.MERGED) return

            val repoName = uiState.value.pr?.repoFullName ?: key.repoFullName
            val number = uiState.value.pr?.number ?: key.prNumber
            val nextApiState = if (currentState == PrState.CLOSED) "open" else "closed"
            val nextPrState = if (nextApiState == "open") PrState.OPEN else PrState.CLOSED
            stateMutationVersion++

            scope.launch {
                localState.update { it.copy(isUpdatingState = true, isClosePrDialogOpen = false) }
                repository
                    .updatePullRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        state = nextApiState,
                    ).onSuccess {
                        if (prKey.value != key) return@onSuccess
                        val message =
                            if (nextApiState == "closed") {
                                "Closed PR #$number"
                            } else {
                                "Reopened PR #$number"
                            }
                        localState.update {
                            it.copy(
                                isUpdatingState = false,
                                stateOverride = nextPrState,
                                snackbar = plainSnackbar(message),
                                snackbarError = null,
                            )
                        }
                        refreshTimelineTail(repoName, number)
                    }.onFailure { error ->
                        if (prKey.value != key) return@onFailure
                        localState.update {
                            it.copy(
                                isUpdatingState = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun openCommitsSheet() {
            val key = prKey.value ?: return
            val repoName = uiState.value.pr?.repoFullName ?: key.repoFullName
            val number = uiState.value.pr?.number ?: key.prNumber
            localState.update {
                it.copy(
                    isCommitsSheetOpen = true,
                    isLoadingCommits = true,
                    commitsError = null,
                )
            }
            scope.launch {
                repository
                    .getPullRequestCommits(repoName, number)
                    .onSuccess { loaded ->
                        localState.update {
                            it.copy(
                                commits = loaded,
                                isLoadingCommits = false,
                                commitsError = null,
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isLoadingCommits = false,
                                commitsError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
        }

        fun dismissCommitsSheet() {
            localState.update { it.copy(isCommitsSheetOpen = false) }
        }

        fun openReviewSheet(initialOption: DiffReviewSubmitOption? = null) {
            val state = uiState.value
            val pr = state.pr
            val canReview =
                state.effectivePrState == PrState.OPEN &&
                    (pr?.viewerCanReview == true || state.pendingReview != null)
            reviewCoordinator.openReviewSheet(
                initialOption = initialOption,
                canReview = canReview,
            )
        }

        fun dismissReviewSheet() {
            reviewCoordinator.dismissReviewSheet(
                onDirtyDraft = {
                    localState.update { it.copy(showReviewDiscardDialog = true) }
                },
                onDismissed = {
                    localState.update { it.copy(showReviewDiscardDialog = false) }
                },
            )
        }

        fun keepEditingReview() {
            localState.update { it.copy(showReviewDiscardDialog = false) }
        }

        fun confirmDiscardReviewSheet() {
            reviewCoordinator.dismissReviewSheet(
                clearDraft = true,
                onDismissed = {
                    localState.update { it.copy(showReviewDiscardDialog = false) }
                },
            )
        }

        fun setReviewOption(option: DiffReviewSubmitOption) {
            reviewCoordinator.setReviewOption(option)
        }

        fun updateReviewSummaryDraft(text: String) {
            reviewCoordinator.updateReviewSummaryDraft(text)
        }

        fun submitReview() {
            val key = prKey.value ?: return
            val currentLocal = localState.value
            val state = uiState.value
            val pr = state.pr
            val canReview =
                state.effectivePrState == PrState.OPEN &&
                    (pr?.viewerCanReview == true || currentLocal.pendingReview != null)
            val activePending = currentLocal.pendingReview
            val repoName = pr?.repoFullName?.ifBlank { key.repoFullName } ?: key.repoFullName
            val number = pr?.number?.takeIf { it > 0 } ?: key.prNumber

            reviewCoordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        pendingReview = activePending,
                        pendingCommentCount = activePending?.commentCount ?: 0,
                        canReview = canReview,
                        isActivePullRequest = { prKey.value == key },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = { message ->
                            localState.update { it.copy(snackbar = plainSnackbar(message)) }
                        },
                        onSubmitted = { option, message ->
                            localState.update { local ->
                                val nextDecision =
                                    when (option) {
                                        DiffReviewSubmitOption.APPROVE -> PrReviewAction.APPROVE
                                        DiffReviewSubmitOption.REQUEST_CHANGES -> PrReviewAction.REQUEST_CHANGES
                                        DiffReviewSubmitOption.COMMENT -> local.reviewDecision
                                    }
                                local.copy(
                                    showReviewDiscardDialog = false,
                                    pendingReview = null,
                                    reviewDecision = nextDecision,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            refreshTimelineTail(repoName, number, refreshReviews = true)
                        },
                        onStalePendingReview = { message ->
                            localState.update {
                                it.copy(
                                    pendingReview = null,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            refreshTimelineTail(repoName, number, refreshReviews = true)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun discardPendingReview() {
            val key = prKey.value ?: return
            val activePending = localState.value.pendingReview ?: return
            val pr = uiState.value.pr
            val repoName = pr?.repoFullName?.ifBlank { key.repoFullName } ?: key.repoFullName
            val number = pr?.number?.takeIf { it > 0 } ?: key.prNumber

            reviewCoordinator.discardPendingReview(
                request =
                    PrPendingReviewDiscardRequest(
                        repoFullName = repoName,
                        prNumber = number,
                        pendingReview = activePending,
                        isActivePullRequest = { prKey.value == key },
                    ),
                callbacks =
                    PrPendingReviewDiscardCallbacks(
                        onDiscarded = { message ->
                            localState.update {
                                it.copy(
                                    showReviewDiscardDialog = false,
                                    pendingReview = null,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            refreshTimelineTail(repoName, number, refreshReviews = true)
                        },
                        onStalePendingReview = { message ->
                            localState.update {
                                it.copy(
                                    showReviewDiscardDialog = false,
                                    pendingReview = null,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            refreshTimelineTail(repoName, number, refreshReviews = true)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun clearSnackbar(expectedId: Long? = null) {
            localState.update { current ->
                val nextSnackbar =
                    if (expectedId == null || current.snackbar?.id == expectedId) {
                        null
                    } else {
                        current.snackbar
                    }
                current.copy(snackbar = nextSnackbar, snackbarError = null)
            }
        }

        companion object {
            const val DESCRIPTION_REACTION_ID = "pr-description"
            private const val MAX_JOB_LOG_LINES = 1000

            internal fun createForTest(
                repository: LitHubRepository,
                authRepository: AuthRepository,
                scope: CoroutineScope,
                computeDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
            ): PrDetailViewModel =
                PrDetailViewModel(
                    repository = repository,
                    authRepository = authRepository,
                    externalScope = scope,
                    computeDispatcher = computeDispatcher,
                )
        }
    }

private fun computeLatestReviewerSummaries(reviews: List<PrReviewSummary>): List<PrReviewSummary> {
    if (reviews.isEmpty()) return emptyList()
    val latestByReviewer = LinkedHashMap<String, PrReviewSummary>()
    for (review in reviews) {
        val login = review.reviewerLogin.trim()
        if (login.isEmpty()) continue
        if (review.state.equals("PENDING", ignoreCase = true)) continue
        latestByReviewer[login.lowercase()] = review
    }
    return latestByReviewer.values.toList()
}

private fun PrCheckSummary.toCheckRuns(): List<PrCheckRunItem> =
    runs.map { run ->
        PrCheckRunItem(
            id = run.id,
            name = run.name,
            status = run.status,
            duration = run.duration,
            checkRunId = run.checkRunId,
            appSlug = run.appSlug,
            outputTitle = run.outputTitle,
            outputSummary = run.outputSummary,
            workflowRunId = run.workflowRunId,
        )
    }
