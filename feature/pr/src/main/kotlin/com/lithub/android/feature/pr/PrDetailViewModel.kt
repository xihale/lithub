package com.lithub.android.feature.pr

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.toggleMarkdownTaskCheckbox
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentModerationState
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
import com.lithub.android.core.model.PullRequestRelationships
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.TimelineComment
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
    @param:StringRes val labelRes: Int,
    @param:StringRes val subtitleRes: Int,
) {
    MERGE(
        "merge",
        R.string.pr_merge_method_merge_label,
        R.string.pr_merge_method_merge_subtitle,
    ),
    SQUASH(
        "squash",
        R.string.pr_merge_method_squash_label,
        R.string.pr_merge_method_squash_subtitle,
    ),
    REBASE(
        "rebase",
        R.string.pr_merge_method_rebase_label,
        R.string.pr_merge_method_rebase_subtitle,
    ),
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
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
    val dismissingReview: PrReviewSummary? = null,
    val isDismissingReview: Boolean = false,
    val relationships: PullRequestRelationships? = null,
    val isLoadingRelationships: Boolean = false,
    val relationshipsError: GitHubError? = null,
    val snackbar: DetailSnackbarState<PrSnackbarUndoAction>? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
) {
    val canEditPr: Boolean
        get() = pr?.let { it.isViewerAuthor || it.viewerCanWrite || it.viewerCanClose } == true

    val snackbarMessage: UiText?
        get() = snackbar?.message

    val canTriage: Boolean
        get() = pr?.let { it.viewerCanClose || it.viewerCanMerge } == true

    val canDismissReviews: Boolean
        get() = canTriage || pr?.viewerCanWrite == true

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
    val commentModerationOverrides: Map<String, CommentModerationState> = emptyMap(),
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
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
    val dismissingReview: PrReviewSummary? = null,
    val isDismissingReview: Boolean = false,
    val relationships: PullRequestRelationships? = null,
    val isLoadingRelationships: Boolean = false,
    val relationshipsError: GitHubError? = null,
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
        private val _mergeCommitTitle = MutableStateFlow("")
        val mergeCommitTitle: StateFlow<String> = _mergeCommitTitle.asStateFlow()
        private val _mergeCommitMessage = MutableStateFlow("")
        val mergeCommitMessage: StateFlow<String> = _mergeCommitMessage.asStateFlow()

        private val draftSharingStarted: SharingStarted =
            if (externalScope != null) {
                SharingStarted.Eagerly
            } else {
                SharingStarted.WhileSubscribed(5_000)
            }

        private val _savedReplies = MutableStateFlow<List<SavedReply>>(emptyList())
        val savedReplies: StateFlow<List<SavedReply>> = _savedReplies.asStateFlow()

        private val autocompleteController =
            ComposerAutocompleteController(
                repository = repository,
                scope = scope,
            )
        val composerAutocomplete: StateFlow<ComposerAutocompleteUiState> = autocompleteController.state

        private val snackbarController = DetailSnackbarController()

        private val commentCoordinator =
            ThreadCommentLifecycleCoordinator(
                repository = repository,
                scope = scope,
                sharingStarted = draftSharingStarted,
                onStateChanged = { commentState ->
                    localState.update {
                        it.copy(
                            editingCommentId = commentState.editingCommentId,
                            showEditCommentDiscardDialog = commentState.showEditCommentDiscardDialog,
                            isSavingCommentEdit = commentState.isSavingCommentEdit,
                            deletingCommentId = commentState.deletingCommentId,
                            isDeletingComment = commentState.isDeletingComment,
                            minimizingCommentNodeId = commentState.minimizingCommentNodeId,
                            isMinimizingComment = commentState.isMinimizingComment,
                        )
                    }
                },
            )
        val editCommentDraft: StateFlow<String> = commentCoordinator.editCommentDraft
        val hasUnsavedCommentEdit: StateFlow<Boolean> = commentCoordinator.hasUnsavedCommentEdit

        private val timelineCoordinator =
            ThreadTimelineCoordinator(
                repository = repository,
                scope = scope,
                onSeedParticipants = autocompleteController::seedParticipants,
                onModerationStatesHydrated = { states ->
                    localState.update { current ->
                        current.copy(commentModerationOverrides = current.commentModerationOverrides + states)
                    }
                },
                onStateChanged = { timelineState ->
                    localState.update {
                        it.copy(
                            timelineEvents = timelineState.timelineEvents,
                            isLoadingTimeline = timelineState.isLoadingTimeline,
                            timelineCurrentPage = timelineState.timelineCurrentPage,
                            timelineLastPage = timelineState.timelineLastPage,
                            timelineHasMore = timelineState.timelineHasMore,
                            isLoadingMoreTimeline = timelineState.isLoadingMoreTimeline,
                            timelineError = timelineState.timelineError,
                            timelineLoadMoreError = timelineState.timelineLoadMoreError,
                        )
                    }
                },
            )

        private val triageCoordinator =
            ThreadTriageCoordinator(
                repository = repository,
                scope = scope,
                onStateChanged = { triageState ->
                    localState.update {
                        it.copy(
                            activeTriagePicker = triageState.activeTriagePicker,
                            isLoadingTriageOptions = triageState.isLoadingTriageOptions,
                            triageLoadError = triageState.triageLoadError,
                            isSavingTriage = triageState.isSavingTriage,
                            repoLabels = triageState.repoLabels,
                            repoAssignees = triageState.repoAssignees,
                            repoOrgTeams = triageState.repoOrgTeams,
                            orgTeamsLoaded = triageState.orgTeamsLoaded,
                            repoMilestones = triageState.repoMilestones,
                            triageSelectedLabels = triageState.triageSelectedLabels,
                            triageSelectedUsers = triageState.triageSelectedUsers,
                            triageSelectedTeams = triageState.triageSelectedTeams,
                            triageSelectedMilestoneNumber = triageState.triageSelectedMilestoneNumber,
                        )
                    }
                },
            )

        private val subscriptionCoordinator =
            ThreadSubscriptionCoordinator(
                repository = repository,
                scope = scope,
                onStateChanged = { subscriptionState ->
                    localState.update {
                        it.copy(
                            subscriptionState = subscriptionState.subscriptionState,
                            viewerCanSubscribe = subscriptionState.viewerCanSubscribe,
                            isUpdatingSubscription = subscriptionState.isUpdatingSubscription,
                        )
                    }
                },
            )

        val hasCommentDraft: StateFlow<Boolean> =
            _commentDraft
                .map { it.isNotBlank() }
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = draftSharingStarted,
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
                    started = draftSharingStarted,
                    initialValue = false,
                )

        private var detailJob: Job? = null
        private var reviewsJob: Job? = null
        private var pendingReviewJob: Job? = null
        private var stateMutationVersion: Long = 0L

        private fun plainSnackbar(message: UiText): DetailSnackbarState<PrSnackbarUndoAction> =
            snackbarController.plain(message)

        private var pendingReviewObserveJob: Job? = null
        private var descriptionReactionsJob: Job? = null
        private var checkAnnotationsJob: Job? = null
        private var checkLogsJob: Job? = null
        private var rerunWorkflowJob: Job? = null
        private var repoSettingsJob: Job? = null
        private var relationshipsJob: Job? = null
        private var isTogglingPrTaskCheckbox = false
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
                                    val moderationOverride =
                                        comment.nodeId.takeIf { it.isNotBlank() }?.let {
                                            local.commentModerationOverrides[it]
                                        }
                                    val base =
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
                                    if (moderationOverride != null) {
                                        base.applyModerationState(moderationOverride)
                                    } else {
                                        base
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
                                val moderationOverride =
                                    event.nodeId.takeIf { it.isNotBlank() }?.let {
                                        local.commentModerationOverrides[it]
                                    }
                                val base =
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
                                if (moderationOverride != null) {
                                    base.applyModerationState(moderationOverride)
                                } else {
                                    base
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
                    minimizingCommentNodeId = local.minimizingCommentNodeId,
                    isMinimizingComment = local.isMinimizingComment,
                    dismissingReview = local.dismissingReview,
                    isDismissingReview = local.isDismissingReview,
                    relationships = if (currentLogin != null) local.relationships else null,
                    isLoadingRelationships = currentLogin != null && local.isLoadingRelationships,
                    relationshipsError = if (currentLogin != null) local.relationshipsError else null,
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

        init {
            scope.launch {
                var previousLogin = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
                authRepository.authState.collect { auth ->
                    val login = (auth as? AuthState.SignedIn)?.user?.login
                    if (login == null) {
                        subscriptionCoordinator.onSignedOut()
                        relationshipsJob?.cancel()
                        localState.update {
                            it.copy(
                                relationships = null,
                                isLoadingRelationships = false,
                                relationshipsError = null,
                            )
                        }
                    } else if (previousLogin == null) {
                        prKey.value?.let { key ->
                            loadPrDetailExtras(key.repoFullName, key.prNumber, isRefresh = false)
                            loadRelationships(key.repoFullName, key.prNumber, isRefresh = false)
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
            forwardComposerTriggerChanged(autocompleteController, kind, query)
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
                reviewsJob?.cancel()
                pendingReviewJob?.cancel()
                pendingReviewObserveJob?.cancel()
                descriptionReactionsJob?.cancel()
                checkAnnotationsJob?.cancel()
                checkLogsJob?.cancel()
                rerunWorkflowJob?.cancel()
                repoSettingsJob?.cancel()
                relationshipsJob?.cancel()
                isTogglingPrTaskCheckbox = false
                val snapshot = prSnapshots[next]
                stateMutationVersion++
                prKey.value = next
                _commentDraft.value = ""
                reviewCoordinator.reset()
                commentCoordinator.reset()
                timelineCoordinator.reset()
                triageCoordinator.reset(preserveRepoCache = false)
                subscriptionCoordinator.reset()
                _editPrTitleDraft.value = ""
                _editPrBodyDraft.value = ""
                editPrInitialTitle.value = ""
                editPrInitialBody.value = ""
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
                loadPrDetailExtras(repoFullName, prNumber, isRefresh = false)
                loadRelationships(repoFullName, prNumber, isRefresh = false)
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
            loadPrDetailExtras(key.repoFullName, key.prNumber, isRefresh = true)
            loadRelationships(key.repoFullName, key.prNumber, isRefresh = true)
        }

        fun retryRelationships() {
            val key = prKey.value ?: return
            loadRelationships(key.repoFullName, key.prNumber, isRefresh = true)
        }

        private fun loadRelationships(
            repoFullName: String,
            prNumber: Int,
            isRefresh: Boolean,
        ) {
            val key = PrKey(repoFullName, prNumber)
            val (owner, repo) = splitRepoFullName(repoFullName) ?: return
            if (authRepository.authState.value !is AuthState.SignedIn) {
                relationshipsJob?.cancel()
                localState.update {
                    if (prKey.value != key) return@update it
                    it.copy(
                        relationships = null,
                        isLoadingRelationships = false,
                        relationshipsError = null,
                    )
                }
                return
            }
            relationshipsJob?.cancel()
            relationshipsJob =
                scope.launch {
                    localState.update {
                        if (prKey.value != key) return@update it
                        it.copy(
                            isLoadingRelationships = true,
                            relationshipsError = null,
                        )
                    }
                    val result =
                        if (isRefresh) {
                            repository.withForceRefresh {
                                repository.getPullRequestRelationships(owner, repo, prNumber)
                            }
                        } else {
                            repository.getPullRequestRelationships(owner, repo, prNumber)
                        }
                    if (prKey.value != key) return@launch
                    result
                        .onSuccess { relationships ->
                            localState.update { current ->
                                if (prKey.value != key) return@update current
                                current.copy(
                                    relationships = relationships,
                                    isLoadingRelationships = false,
                                    relationshipsError = null,
                                )
                            }
                        }.onFailure { error ->
                            localState.update { current ->
                                if (prKey.value != key) return@update current
                                current.copy(
                                    isLoadingRelationships = false,
                                    relationshipsError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        fun retryTimeline() {
            val key = prKey.value ?: return
            val (owner, repo) = splitRepoFullName(key.repoFullName) ?: return
            timelineCoordinator.retryTimeline(
                owner = owner,
                repo = repo,
                number = key.prNumber,
                isActiveThread = { prKey.value == key },
            )
        }

        fun loadNextTimelinePage() {
            val key = prKey.value ?: return
            val (owner, repo) = splitRepoFullName(key.repoFullName) ?: return
            timelineCoordinator.loadNextTimelinePage(
                owner = owner,
                repo = repo,
                number = key.prNumber,
                isActiveThread = { prKey.value == key },
            )
        }

        private fun loadTimeline(
            repoFullName: String,
            prNumber: Int,
            isRefresh: Boolean = false,
        ) {
            val (owner, repo) = splitRepoFullName(repoFullName) ?: return
            val expectedKey = PrKey(repoFullName, prNumber)
            timelineCoordinator.loadTimeline(
                owner = owner,
                repo = repo,
                number = prNumber,
                isRefresh = isRefresh,
                isActiveThread = { prKey.value == expectedKey },
            )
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
            val (owner, repo) = splitRepoFullName(repoFullName) ?: return
            val expectedKey = PrKey(repoFullName, prNumber)
            timelineCoordinator.refreshTimelineTail(
                owner = owner,
                repo = repo,
                number = prNumber,
                isActiveThread = { prKey.value == expectedKey },
            )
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
                                            UiText.StringResource(
                                                if (failedJobsOnly) {
                                                    R.string.pr_rerun_failed_jobs_requested
                                                } else {
                                                    R.string.pr_rerun_requested
                                                },
                                            ),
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
            if (!canOpenLockDialog(state.canTriage, state.pr?.locked == true, localState.value.isUpdatingLock)) return
            localState.update { it.copy(isLockDialogOpen = true) }
        }

        fun dismissLockDialog() {
            if (!canDismissLockDialog(localState.value.isUpdatingLock)) return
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
                                snackbar =
                                    plainSnackbar(
                                        UiText.StringResource(R.string.pr_conversation_locked, pr.number),
                                    ),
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
            val (owner, repo) = splitRepoFullName(key.repoFullName) ?: return
            subscriptionCoordinator.toggleTracked(
                owner = owner,
                repo = repo,
                number = key.prNumber,
                isPullRequest = true,
            ) { _, message ->
                localState.update { it.copy(snackbar = plainSnackbar(message)) }
            }
        }

        fun toggleSubscription() {
            val state = uiState.value
            val key = prKey.value ?: return
            subscriptionCoordinator.toggleSubscription(
                request =
                    ThreadSubscriptionToggleRequest(
                        subscribableId = state.pr?.pullRequestNodeId,
                        canToggle = state.canToggleSubscription,
                        isActiveThread = { prKey.value == key },
                    ),
                onSuccess = { message ->
                    localState.update { it.copy(snackbar = plainSnackbar(message), snackbarError = null) }
                },
                onError = { error ->
                    localState.update { it.copy(snackbar = null, snackbarError = error) }
                },
            )
        }

        private fun loadPrDetailExtras(
            repoFullName: String,
            prNumber: Int,
            isRefresh: Boolean,
        ) {
            pendingReviewJob?.cancel()
            subscriptionCoordinator.cancelLoad()
            if (authRepository.authState.value !is AuthState.SignedIn) return
            val (owner, repo) = splitRepoFullName(repoFullName) ?: return
            val expectedKey = PrKey(repoFullName, prNumber)
            val capturedSubscriptionVersion = subscriptionCoordinator.captureMutationVersion()
            pendingReviewJob =
                scope.launch {
                    val extrasResult =
                        if (isRefresh) {
                            repository.withForceRefresh {
                                repository.getPullRequestDetailExtras(owner, repo, prNumber)
                            }
                        } else {
                            repository.getPullRequestDetailExtras(owner, repo, prNumber)
                        }
                    extrasResult.onSuccess { extras ->
                        if (prKey.value != expectedKey) return@onSuccess
                        extras.subscription?.let { status ->
                            subscriptionCoordinator.applyLoadedStatus(
                                status = status,
                                capturedVersion = capturedSubscriptionVersion,
                                isActiveThread = { prKey.value == expectedKey },
                            )
                        }
                        reviewCoordinator.prefillSummaryDraftIfBlank(extras.pendingReview?.body)
                        localState.update { state ->
                            state.copy(pendingReview = extras.pendingReview)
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
                                snackbar =
                                    plainSnackbar(
                                        UiText.StringResource(R.string.pr_conversation_unlocked, pr.number),
                                    ),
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
            val currentOverride = localState.value.commentReactionOverrides[comment.databaseId]
            val baseReactions = currentOverride?.reactions ?: comment.reactions
            val baseViewerReactions = currentOverride?.viewerReactions ?: comment.viewerReactions
            val spec = computeCommentReactionToggle(baseReactions, baseViewerReactions, rawContent)

            localState.update { state ->
                state.copy(
                    commentReactionOverrides =
                        state.commentReactionOverrides + (
                            comment.databaseId to
                                CommentReactionOverride(
                                    reactions = spec.optimisticReactions,
                                    viewerReactions = spec.optimisticViewerReactions,
                                )
                        ),
                )
            }

            executeCommentReactionToggle(
                repository = repository,
                scope = scope,
                request =
                    CommentReactionToggleRequest(
                        owner = owner,
                        repo = repo,
                        commentId = comment.databaseId,
                        apiContent = spec.apiContent,
                    ),
                onFailure = { error ->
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
                            snackbarError = error,
                            snackbar = null,
                        )
                    }
                },
            )
        }

        fun quoteReply(body: String) {
            var appliedUpdate: QuoteReplyDraftUpdate? = null
            _commentDraft.update { current ->
                val next = appendQuoteReplyToDraft(current, body, prefixBlankWithNewlines = true)
                appliedUpdate = next
                next?.draft ?: current
            }
            if (appliedUpdate == null) return
            localState.update { state ->
                state.copy(
                    commentCursorToStartId = state.commentCursorToStartId + 1,
                    commentFocusRequestId = state.commentFocusRequestId + 1,
                )
            }
        }

        fun openEditComment(comment: TimelineComment) =
            commentCoordinator.openEditComment(comment, uiState.value.currentUserLogin)

        fun requestDismissEditComment() = commentCoordinator.requestDismissEditComment()

        fun keepEditingComment() = commentCoordinator.resolveEditCommentDiscard(discard = false)

        fun dismissEditComment() = commentCoordinator.resolveEditCommentDiscard(discard = true)

        fun updateEditCommentDraft(body: String) = commentCoordinator.updateEditCommentDraft(body)

        fun saveCommentEdit() {
            val key = prKey.value ?: return
            val (owner, repo) = repoOwnerAndName() ?: return
            commentCoordinator.saveCommentEdit(
                request =
                    ThreadCommentMutationRequest(
                        owner = owner,
                        repo = repo,
                        isActiveThread = { prKey.value == key },
                    ),
                callbacks =
                    ThreadCommentEditCallbacks(
                        onSaved = { commentId, updatedBody, message ->
                            localState.update { state ->
                                state.copy(
                                    editedCommentBodies = state.editedCommentBodies + (commentId to updatedBody),
                                    snackbar = plainSnackbar(message),
                                )
                            }
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun toggleCommentTaskCheckbox(
            comment: TimelineComment,
            checkboxIndex: Int,
            checked: Boolean,
        ) {
            val key = prKey.value ?: return
            val (owner, repo) = repoOwnerAndName() ?: return
            val commentId = comment.databaseId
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
            val previousOverride = localState.value.editedCommentBodies[commentId]

            commentCoordinator.toggleCommentTaskCheckbox(
                request =
                    ThreadCommentTaskToggleRequest(
                        owner = owner,
                        repo = repo,
                        comment = comment,
                        currentUserLogin = uiState.value.currentUserLogin,
                        currentBody = currentBody,
                        checkboxIndex = checkboxIndex,
                        checked = checked,
                        isActiveThread = { prKey.value == key },
                    ),
                callbacks =
                    ThreadCommentTaskToggleCallbacks(
                        onOptimisticBody = { id, updatedBody ->
                            localState.update { state ->
                                state.copy(editedCommentBodies = state.editedCommentBodies + (id to updatedBody))
                            }
                        },
                        onConfirmedBody = { id, persistedBody ->
                            localState.update { state ->
                                state.copy(editedCommentBodies = state.editedCommentBodies + (id to persistedBody))
                            }
                        },
                        onRollback = { id, error ->
                            localState.update { state ->
                                val restoredBodies =
                                    if (previousOverride != null) {
                                        state.editedCommentBodies + (id to previousOverride)
                                    } else {
                                        state.editedCommentBodies - id
                                    }
                                state.copy(
                                    editedCommentBodies = restoredBodies,
                                    snackbarError = error,
                                    snackbar = null,
                                )
                            }
                        },
                    ),
            )
        }

        fun requestDeleteComment(comment: TimelineComment) =
            commentCoordinator.requestDeleteComment(comment, uiState.value.currentUserLogin)

        fun dismissDeleteComment() = commentCoordinator.dismissDeleteComment()

        fun confirmDeleteComment() {
            val key = prKey.value ?: return
            val (owner, repo) = repoOwnerAndName() ?: return
            commentCoordinator.confirmDeleteComment(
                request =
                    ThreadCommentMutationRequest(
                        owner = owner,
                        repo = repo,
                        isActiveThread = { prKey.value == key },
                    ),
                callbacks =
                    ThreadCommentDeleteCallbacks(
                        onDeleted = { commentId, message ->
                            localState.update { state ->
                                state.copy(
                                    deletedCommentIds = state.deletedCommentIds + commentId,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun requestMinimizeComment(comment: TimelineComment) = commentCoordinator.requestMinimizeComment(comment)

        fun dismissMinimizeComment() = commentCoordinator.dismissMinimizeComment()

        fun confirmMinimizeComment(classifier: String) {
            val key = prKey.value ?: return
            commentCoordinator.confirmMinimizeComment(
                classifier = classifier,
                isActiveThread = { prKey.value == key },
                callbacks =
                    ThreadCommentModerationCallbacks(
                        onUpdated = { moderation, message ->
                            localState.update { state ->
                                state.copy(
                                    commentModerationOverrides =
                                        state.commentModerationOverrides + (moderation.nodeId to moderation),
                                    snackbar = plainSnackbar(message),
                                    snackbarError = null,
                                )
                            }
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun unminimizeComment(comment: TimelineComment) {
            val key = prKey.value ?: return
            commentCoordinator.unminimizeComment(
                comment = comment,
                isActiveThread = { prKey.value == key },
                callbacks =
                    ThreadCommentModerationCallbacks(
                        onUpdated = { moderation, message ->
                            localState.update { state ->
                                state.copy(
                                    commentModerationOverrides =
                                        state.commentModerationOverrides + (moderation.nodeId to moderation),
                                    snackbar = plainSnackbar(message),
                                    snackbarError = null,
                                )
                            }
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun requestDismissReview(review: PrReviewSummary) {
            val canDismiss =
                uiState.value.canDismissReviews &&
                    review.nodeId.isNotBlank() &&
                    isDismissibleReviewState(review.state) &&
                    !localState.value.isDismissingReview
            if (!canDismiss) return
            localState.update { it.copy(dismissingReview = review, isDismissingReview = false) }
        }

        fun dismissDismissReviewDialog() {
            if (localState.value.isDismissingReview) return
            localState.update { it.copy(dismissingReview = null, isDismissingReview = false) }
        }

        fun confirmDismissReview(message: String) {
            val key = prKey.value
            val review = localState.value.dismissingReview
            if (key == null || review == null) return
            val cleanMessage = message.trim()
            val canSubmit =
                uiState.value.canDismissReviews &&
                    review.nodeId.isNotBlank() &&
                    cleanMessage.isNotEmpty() &&
                    !localState.value.isDismissingReview
            if (!canSubmit) return

            scope.launch {
                localState.update { it.copy(isDismissingReview = true) }
                repository
                    .dismissPullRequestReview(review.nodeId, cleanMessage)
                    .onSuccess {
                        if (prKey.value != key) return@onSuccess
                        localState.update { state ->
                            state.copy(
                                dismissingReview = null,
                                isDismissingReview = false,
                                reviews =
                                    state.reviews.map { item ->
                                        if (item.nodeId == review.nodeId || item.id == review.id) {
                                            item.copy(state = "DISMISSED")
                                        } else {
                                            item
                                        }
                                    },
                                snackbar = plainSnackbar(UiText.StringResource(R.string.pr_review_dismissed)),
                                snackbarError = null,
                            )
                        }
                        refreshTimelineTail(key.repoFullName, key.prNumber, refreshReviews = true)
                    }.onFailure { error ->
                        if (prKey.value != key) return@onFailure
                        localState.update {
                            it.copy(
                                isDismissingReview = false,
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
                        val messageRes =
                            if (wasDraft) R.string.pr_marked_ready_for_review else R.string.pr_converted_to_draft
                        localState.update {
                            it.copy(
                                isUpdatingDraft = false,
                                isDraftOverride = !wasDraft,
                                stateOverride = if (wasDraft) PrState.OPEN else PrState.DRAFT,
                                snackbar =
                                    snackbarController.withUndo(
                                        message = UiText.StringResource(messageRes, pr.number),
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
                            UiText.StringResource(
                                if (action.targetIsDraft) {
                                    R.string.pr_converted_back_to_draft
                                } else {
                                    R.string.pr_marked_ready_for_review
                                },
                                pr.number,
                            )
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
            val pr = state.pr.takeIf { state.canTriage } ?: return
            val (owner, repo) = repoOwnerAndName() ?: return
            val expectedKey = prKey.value
            if (expectedKey != null) {
                triageCoordinator.openPicker(
                    TriagePickerOpenRequest(
                        kind = kind,
                        owner = owner,
                        repo = repo,
                        initialLabels = pr.labels.toSet(),
                        initialUsers =
                            when (kind) {
                                TriagePickerKind.REVIEWERS -> pr.requestedReviewers.toSet()
                                else -> pr.assignees.toSet()
                            },
                        initialTeams = pr.requestedTeamReviewers.toSet(),
                        initialMilestoneNumber = pr.milestoneNumber,
                        isActiveRepo = { prKey.value == expectedKey },
                    ),
                )
            }
        }

        fun dismissTriagePicker() = triageCoordinator.dismissPicker()

        fun retryLoadTriageOptions() {
            val (owner, repo) = repoOwnerAndName() ?: return
            val expectedKey = prKey.value ?: return
            triageCoordinator.retryLoadOptions(
                owner = owner,
                repo = repo,
                isActiveRepo = { prKey.value == expectedKey },
            )
        }

        fun toggleTriageLabel(name: String) = triageCoordinator.toggleLabel(name)

        fun toggleTriageUser(login: String) = triageCoordinator.toggleUser(login)

        fun toggleTriageTeam(slug: String) = triageCoordinator.toggleTeam(slug)

        fun selectTriageMilestone(number: Int?) = triageCoordinator.selectMilestone(number)

        fun saveTriageSelection() {
            val state = uiState.value
            val pr = state.pr ?: return
            val key = prKey.value ?: return
            if (!state.canTriage) return
            val (owner, repo) = repoOwnerAndName() ?: return
            val number = pr.number

            triageCoordinator.saveSelection(
                request =
                    TriageSaveRequest(
                        owner = owner,
                        repo = repo,
                        number = number,
                        currentLabels = pr.labels,
                        currentAssignees = pr.assignees,
                        currentMilestone = pr.milestone,
                        currentMilestoneNumber = pr.milestoneNumber,
                        isActiveThread = { prKey.value == key },
                    ),
                callbacks =
                    TriageSaveCallbacks(
                        onOptimisticLabels = { next -> localState.update { it.copy(labelsOverride = next) } },
                        onLabelsSaved = { labels, message ->
                            localState.update {
                                it.copy(labelsOverride = labels, snackbar = plainSnackbar(message))
                            }
                        },
                        onLabelsFailed = { previous, error ->
                            localState.update {
                                it.copy(labelsOverride = previous, snackbarError = error, snackbar = null)
                            }
                        },
                        onOptimisticAssignees = { next -> localState.update { it.copy(assigneesOverride = next) } },
                        onAssigneesSaved = { assignees, message ->
                            localState.update {
                                it.copy(assigneesOverride = assignees, snackbar = plainSnackbar(message))
                            }
                        },
                        onAssigneesFailed = { previous, error ->
                            localState.update {
                                it.copy(assigneesOverride = previous, snackbarError = error, snackbar = null)
                            }
                        },
                        onOptimisticMilestone = { title, milestoneNumber ->
                            localState.update { it.copy(milestoneOverride = title to milestoneNumber) }
                        },
                        onMilestoneSaved = { title, milestoneNumber, message ->
                            localState.update {
                                it.copy(
                                    milestoneOverride = title to milestoneNumber,
                                    snackbar = plainSnackbar(message),
                                )
                            }
                        },
                        onMilestoneFailed = { previousTitle, previousNumber, error ->
                            localState.update {
                                it.copy(
                                    milestoneOverride = previousTitle to previousNumber,
                                    snackbarError = error,
                                    snackbar = null,
                                )
                            }
                        },
                        onSaveReviewers = { selectedUsers, selectedTeams, setSaving, completePicker ->
                            saveReviewerSelection(
                                key = key,
                                pr = pr,
                                params =
                                    ReviewerSelectionSaveParams(
                                        owner = owner,
                                        repo = repo,
                                        selectedUsers = selectedUsers,
                                        selectedTeams = selectedTeams,
                                        setSaving = setSaving,
                                        completePicker = completePicker,
                                    ),
                            )
                        },
                    ),
            )
        }

        private data class ReviewerSelectionSaveParams(
            val owner: String,
            val repo: String,
            val selectedUsers: Set<String>,
            val selectedTeams: Set<String>,
            val setSaving: (Boolean) -> Unit,
            val completePicker: () -> Unit,
        )

        private fun saveReviewerSelection(
            key: PrKey,
            pr: PullRequestDetail,
            params: ReviewerSelectionSaveParams,
        ) {
            val previousUsers = pr.requestedReviewers.toSet()
            val previousTeams = pr.requestedTeamReviewers.toSet()
            val usersToAdd = (params.selectedUsers - previousUsers).toList()
            val usersToRemove = (previousUsers - params.selectedUsers).toList()
            val teamsToAdd = (params.selectedTeams - previousTeams).toList()
            val teamsToRemove = (previousTeams - params.selectedTeams).toList()
            if (usersToAdd.isEmpty() && usersToRemove.isEmpty() && teamsToAdd.isEmpty() && teamsToRemove.isEmpty()) {
                dismissTriagePicker()
                return
            }
            params.setSaving(true)
            localState.update {
                it.copy(
                    requestedReviewersOverride = params.selectedUsers.toList(),
                    requestedTeamReviewersOverride = params.selectedTeams.toList(),
                )
            }
            val owner = params.owner
            val repo = params.repo
            scope.launch {
                val addResult =
                    if (usersToAdd.isNotEmpty() || teamsToAdd.isNotEmpty()) {
                        repository.requestPullRequestReviewers(owner, repo, pr.number, usersToAdd, teamsToAdd)
                    } else {
                        Result.success(Unit)
                    }
                val removeResult =
                    if (addResult.isSuccess && (usersToRemove.isNotEmpty() || teamsToRemove.isNotEmpty())) {
                        repository.removePullRequestReviewers(owner, repo, pr.number, usersToRemove, teamsToRemove)
                    } else {
                        Result.success(Unit)
                    }
                if (prKey.value != key) return@launch
                val failure = addResult.exceptionOrNull() ?: removeResult.exceptionOrNull()
                if (failure == null) {
                    params.completePicker()
                    localState.update {
                        it.copy(
                            snackbar = plainSnackbar(UiText.StringResource(R.string.pr_triage_reviewers_updated)),
                        )
                    }
                } else {
                    params.setSaving(false)
                    localState.update {
                        it.copy(
                            requestedReviewersOverride = pr.requestedReviewers,
                            requestedTeamReviewersOverride = pr.requestedTeamReviewers,
                            snackbarError = GitHubErrorFormatter.classify(failure),
                            snackbar = null,
                        )
                    }
                }
            }
        }

        private fun splitRepoFullName(repoFullName: String): Pair<String, String>? {
            val parts = repoFullName.split("/")
            return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                parts[0] to parts[1]
            } else {
                null
            }
        }

        private fun repoOwnerAndName(): Pair<String, String>? {
            val repoFullName = uiState.value.pr?.repoFullName ?: prKey.value?.repoFullName ?: return null
            return splitRepoFullName(repoFullName)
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
                                snackbar =
                                    plainSnackbar(UiText.StringResource(R.string.pr_comment_posted, number)),
                            )
                        }
                        refreshTimelineTail(repoName, number)
                    }.onFailure { error ->
                        if (error is OfflineActionQueuedException) {
                            val queuedMessage =
                                UiText.StringResource(
                                    if (error.isTimeout) {
                                        R.string.pr_comment_queued_timeout
                                    } else {
                                        R.string.pr_comment_queued_offline
                                    },
                                )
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
                _mergeCommitTitle.value.trim().takeIf { method != PrMergeMethod.REBASE && it.isNotEmpty() }
            val commitMessage =
                _mergeCommitMessage.value.trim().takeIf { method != PrMergeMethod.REBASE && it.isNotEmpty() }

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
                                snackbar =
                                    plainSnackbar(
                                        UiText.StringResource(
                                            R.string.pr_merged_with_method,
                                            number,
                                            UiText.StringResource(method.labelRes),
                                        ),
                                    ),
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
                                snackbar = plainSnackbar(UiText.StringResource(R.string.pr_branch_updated)),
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
                                snackbar =
                                    plainSnackbar(
                                        UiText.StringResource(R.string.pr_branch_deleted_name, branchName),
                                    ),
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
                                    snackbar =
                                        plainSnackbar(
                                            UiText.StringResource(R.string.pr_branch_already_deleted, branchName),
                                        ),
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
                                snackbar = plainSnackbar(UiText.StringResource(R.string.pr_updated, number)),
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
                            UiText.StringResource(
                                if (nextApiState == "closed") {
                                    R.string.pr_closed_number
                                } else {
                                    R.string.pr_reopened_number
                                },
                                number,
                            )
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
                current.copy(snackbar = current.snackbar.clearIfMatching(expectedId), snackbarError = null)
            }
        }

        companion object {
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
