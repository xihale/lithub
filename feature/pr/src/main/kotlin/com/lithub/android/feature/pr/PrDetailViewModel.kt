package com.lithub.android.feature.pr

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import javax.inject.Inject

enum class PrReviewAction(val label: String) {
    APPROVE("Approve"),
    REQUEST_CHANGES("Request Changes"),
    SQUASH_AND_MERGE("Squash & Merge"),
}

enum class PrMergeMethod(val apiValue: String, val label: String, val subtitle: String) {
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
)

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
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val reviewSummaryDraft: String = "",
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val isLoadingTimeline: Boolean = false,
    // A6: Check run drilldown
    val selectedCheckRun: PrCheckRunItem? = null,
    val checkAnnotations: ImmutableList<CheckRunAnnotation> = persistentListOf(),
    val isLoadingCheckAnnotations: Boolean = false,
    val checkAnnotationsError: String? = null,
    val checkJobLogs: String? = null,
    val checkJobLogsTruncated: Boolean = false,
    val isLoadingCheckJobLogs: Boolean = false,
    val checkJobLogsError: String? = null,
    // A7: Lock / unlock conversation
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
    val isTracked: Boolean = false,
    val descriptionReactions: ImmutableMap<String, Int> = persistentMapOf(),
    val descriptionViewerReactions: ImmutableSet<String> = persistentSetOf(),
    val currentUserLogin: String? = null,
    val isCommentSheetOpen: Boolean = false,
    val commentDraft: String = "",
    val isPostingComment: Boolean = false,
    val commentFocusRequestId: Int = 0,
    val commentCursorToStartId: Int = 0,
    val replyToAuthor: String? = null,
    val isMergeSheetOpen: Boolean = false,
    val selectedMergeMethod: PrMergeMethod = PrMergeMethod.SQUASH,
    val isMerging: Boolean = false,
    val isCommitsSheetOpen: Boolean = false,
    val commits: ImmutableList<CommitSummary> = persistentListOf(),
    val isLoadingCommits: Boolean = false,
    val commitsError: String? = null,
    val isUpdatingState: Boolean = false,
    val isUpdatingDraft: Boolean = false,
    // Triage picker state
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: String? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: ImmutableList<RepoLabel> = persistentListOf(),
    val repoAssignees: ImmutableList<SimpleUser> = persistentListOf(),
    val repoMilestones: ImmutableList<RepoMilestone> = persistentListOf(),
    val triageSelectedLabels: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedUsers: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedMilestoneNumber: Int? = null,
    // Comment edit & delete state
    val editingCommentId: Long? = null,
    val editCommentDraft: String = "",
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
) {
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
        get() = effectivePrState == PrState.DRAFT || (pr?.isDraft == true && effectivePrState != PrState.OPEN)

    val hasPendingReview: Boolean
        get() = pendingReview != null

    val pendingCommentCount: Int
        get() = pendingReview?.commentCount ?: 0
}

private data class PrKey(val repoFullName: String, val prNumber: Int)

private data class CommentReactionOverride(
    val reactions: Map<String, Int>,
    val viewerReactions: Set<String>,
)

private data class PrLocalOverrides(
    val loadedPr: PullRequestDetail? = null,
    val stateOverride: PrState? = null,
    val isDraftOverride: Boolean? = null,
    val lockedOverride: Pair<Boolean, String?>? = null,
    val labelsOverride: List<String>? = null,
    val assigneesOverride: List<String>? = null,
    val milestoneOverride: Pair<String?, Int?>? = null,
    val requestedReviewersOverride: List<String>? = null,
    val reviewDecision: PrReviewAction? = null,
    val checksExpanded: Boolean = false,
    val timelineEvents: List<PrTimelineEvent> = emptyList(),
    val reviews: List<PrReviewSummary> = emptyList(),
    val pendingReview: PendingPullRequestReview? = null,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val reviewSummaryDraft: String = "",
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val isLoadingTimeline: Boolean = false,
    val selectedCheckRun: PrCheckRunItem? = null,
    val checkAnnotations: List<CheckRunAnnotation> = emptyList(),
    val isLoadingCheckAnnotations: Boolean = false,
    val checkAnnotationsError: String? = null,
    val checkJobLogs: String? = null,
    val checkJobLogsTruncated: Boolean = false,
    val isLoadingCheckJobLogs: Boolean = false,
    val checkJobLogsError: String? = null,
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
    val descriptionReactions: Map<String, Int> = emptyMap(),
    val descriptionViewerReactions: Set<String> = emptySet(),
    val commentReactionOverrides: Map<Long, CommentReactionOverride> = emptyMap(),
    val editedCommentBodies: Map<Long, String> = emptyMap(),
    val deletedCommentIds: Set<Long> = emptySet(),
    val isCommentSheetOpen: Boolean = false,
    val commentDraft: String = "",
    val isPostingComment: Boolean = false,
    val commentFocusRequestId: Int = 0,
    val commentCursorToStartId: Int = 0,
    val replyToAuthor: String? = null,
    val isMergeSheetOpen: Boolean = false,
    val selectedMergeMethod: PrMergeMethod = PrMergeMethod.SQUASH,
    val isMerging: Boolean = false,
    val isCommitsSheetOpen: Boolean = false,
    val commits: List<CommitSummary> = emptyList(),
    val isLoadingCommits: Boolean = false,
    val commitsError: String? = null,
    val isUpdatingState: Boolean = false,
    val isUpdatingDraft: Boolean = false,
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: String? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: List<RepoLabel> = emptyList(),
    val repoAssignees: List<SimpleUser> = emptyList(),
    val repoMilestones: List<RepoMilestone> = emptyList(),
    val triageSelectedLabels: Set<String> = emptySet(),
    val triageSelectedUsers: Set<String> = emptySet(),
    val triageSelectedMilestoneNumber: Int? = null,
    val editingCommentId: Long? = null,
    val editCommentDraft: String = "",
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PrDetailViewModel @VisibleForTesting internal constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val customScope: CoroutineScope?,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        repository: LitHubRepository,
        authRepository: AuthRepository,
    ) : this(
        repository = repository,
        authRepository = authRepository,
        customScope = null,
        computeDispatcher = Dispatchers.Default,
    )

    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val prKey = MutableStateFlow<PrKey?>(null)
    private val localState = MutableStateFlow(PrLocalOverrides())
    private var detailJob: Job? = null
    private var timelineJob: Job? = null
    private var reviewsJob: Job? = null
    private var pendingReviewJob: Job? = null
    private var pendingReviewObserveJob: Job? = null
    private var triageLoadJob: Job? = null
    private var checkAnnotationsJob: Job? = null
    private var checkLogsJob: Job? = null
    private val prSnapshots = mutableMapOf<PrKey, PullRequestDetail>()

    private val observedPr = prKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observePullRequest(key.repoFullName, key.prNumber)
                .onStart { emit(null) }
        }

    val uiState: StateFlow<PrDetailUiState> = combine(
        prKey,
        observedPr,
        localState,
        authRepository.authState,
        repository.observeManualTrackedItems(),
    ) { key, pr, local, auth, trackedItems ->
        val isCurrentTracked = key != null && trackedItems.any {
            it.repoFullName.equals(key.repoFullName, ignoreCase = true) && it.number == key.prNumber
        }
        val currentLogin = (auth as? AuthState.SignedIn)?.user?.login
        val matchingObservedPr = pr?.takeIf {
            key != null &&
                it.repoFullName.equals(key.repoFullName, ignoreCase = true) &&
                it.number == key.prNumber
        }
        val matchingLoadedPr = local.loadedPr?.takeIf {
            key != null &&
                it.repoFullName.equals(key.repoFullName, ignoreCase = true) &&
                it.number == key.prNumber
        }
        val basePr = matchingObservedPr ?: matchingLoadedPr
        val mergedPr = basePr?.let { loaded ->
            val mergedComments = loaded.comments
                .filterNot { it.databaseId > 0L && it.databaseId in local.deletedCommentIds }
                .map { comment ->
                    val editedBody = local.editedCommentBodies[comment.databaseId]
                    val reactionOverride = local.commentReactionOverrides[comment.databaseId]
                    if (editedBody != null || reactionOverride != null) {
                        comment.copy(
                            body = editedBody ?: comment.body,
                            reactions = reactionOverride?.reactions ?: comment.reactions,
                            viewerReactions = reactionOverride?.viewerReactions ?: comment.viewerReactions,
                        )
                    } else {
                        comment
                    }
                }
            loaded.copy(
                labels = local.labelsOverride ?: loaded.labels,
                assignees = local.assigneesOverride ?: loaded.assignees,
                milestone = if (local.milestoneOverride != null) local.milestoneOverride.first else loaded.milestone,
                milestoneNumber = if (local.milestoneOverride != null) local.milestoneOverride.second else loaded.milestoneNumber,
                requestedReviewers = local.requestedReviewersOverride ?: loaded.requestedReviewers,
                isDraft = local.isDraftOverride ?: loaded.isDraft,
                locked = local.lockedOverride?.first ?: loaded.locked,
                activeLockReason = if (local.lockedOverride != null) local.lockedOverride.second else loaded.activeLockReason,
                comments = mergedComments,
            )
        }
        val effectiveState = local.stateOverride ?: mergedPr?.state ?: PrState.OPEN
        val deduplicatedReviewers = computeLatestReviewerSummaries(local.reviews)
        val filteredTimeline = local.timelineEvents.filterNot { event ->
            event.eventType.equals("commented", ignoreCase = true) &&
                (event.id.toLongOrNull() ?: 0L).let { id -> id > 0L && id in local.deletedCommentIds }
        }
        PrDetailUiState(
            pr = mergedPr,
            effectivePrState = effectiveState,
            reviewDecision = local.reviewDecision,
            checksExpanded = local.checksExpanded,
            checkRuns = mergedPr?.checks?.toCheckRuns().orEmpty().toImmutableList(),
            timelineEvents = filteredTimeline.toImmutableList(),
            reviewerSummaries = deduplicatedReviewers.toImmutableList(),
            pendingReview = local.pendingReview,
            isReviewSheetOpen = local.isReviewSheetOpen,
            selectedReviewOption = local.selectedReviewOption,
            reviewSummaryDraft = local.reviewSummaryDraft,
            isSubmittingReview = local.isSubmittingReview,
            isDiscardingReview = local.isDiscardingReview,
            isLoadingTimeline = local.isLoadingTimeline,
            selectedCheckRun = local.selectedCheckRun,
            checkAnnotations = local.checkAnnotations.toImmutableList(),
            isLoadingCheckAnnotations = local.isLoadingCheckAnnotations,
            checkAnnotationsError = local.checkAnnotationsError,
            checkJobLogs = local.checkJobLogs,
            checkJobLogsTruncated = local.checkJobLogsTruncated,
            isLoadingCheckJobLogs = local.isLoadingCheckJobLogs,
            checkJobLogsError = local.checkJobLogsError,
            isLockDialogOpen = local.isLockDialogOpen,
            isUpdatingLock = local.isUpdatingLock,
            isTracked = isCurrentTracked,
            descriptionReactions = local.descriptionReactions.toImmutableMap(),
            descriptionViewerReactions = local.descriptionViewerReactions.toImmutableSet(),
            currentUserLogin = currentLogin,
            isCommentSheetOpen = local.isCommentSheetOpen,
            commentDraft = local.commentDraft,
            isPostingComment = local.isPostingComment,
            commentFocusRequestId = local.commentFocusRequestId,
            commentCursorToStartId = local.commentCursorToStartId,
            replyToAuthor = local.replyToAuthor,
            isMergeSheetOpen = local.isMergeSheetOpen,
            selectedMergeMethod = local.selectedMergeMethod,
            isMerging = local.isMerging,
            isCommitsSheetOpen = local.isCommitsSheetOpen,
            commits = local.commits.toImmutableList(),
            isLoadingCommits = local.isLoadingCommits,
            commitsError = local.commitsError,
            isUpdatingState = local.isUpdatingState,
            isUpdatingDraft = local.isUpdatingDraft,
            activeTriagePicker = local.activeTriagePicker,
            isLoadingTriageOptions = local.isLoadingTriageOptions,
            triageLoadError = local.triageLoadError,
            isSavingTriage = local.isSavingTriage,
            repoLabels = local.repoLabels.toImmutableList(),
            repoAssignees = local.repoAssignees.toImmutableList(),
            repoMilestones = local.repoMilestones.toImmutableList(),
            triageSelectedLabels = local.triageSelectedLabels.toImmutableSet(),
            triageSelectedUsers = local.triageSelectedUsers.toImmutableSet(),
            triageSelectedMilestoneNumber = local.triageSelectedMilestoneNumber,
            editingCommentId = local.editingCommentId,
            editCommentDraft = local.editCommentDraft,
            isSavingCommentEdit = local.isSavingCommentEdit,
            deletingCommentId = local.deletingCommentId,
            isDeletingComment = local.isDeletingComment,
            snackbarMessage = local.snackbarMessage,
            isLoading = local.isLoading && mergedPr == null,
            isRefreshing = local.isRefreshing,
            errorMessage = local.errorMessage,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PrDetailUiState(),
        )

    fun bind(repoFullName: String, prNumber: Int) {
        val next = PrKey(repoFullName, prNumber)
        if (prKey.value != next) {
            detailJob?.cancel()
            timelineJob?.cancel()
            reviewsJob?.cancel()
            pendingReviewJob?.cancel()
            pendingReviewObserveJob?.cancel()
            triageLoadJob?.cancel()
            checkAnnotationsJob?.cancel()
            checkLogsJob?.cancel()
            val snapshot = prSnapshots[next]
            prKey.value = next
            localState.update {
                PrLocalOverrides(loadedPr = snapshot, isLoading = false)
            }
            pendingReviewObserveJob = scope.launch {
                repository.observePendingPullRequestReview(repoFullName, prNumber)
                    .drop(1)
                    .collect { observedPending ->
                        if (prKey.value != next) return@collect
                        localState.update { it.copy(pendingReview = observedPending) }
                    }
            }
            detailJob = scope.launch {
                val cachedFromRepository = repository.observePullRequest(repoFullName, prNumber).first()
                if (prKey.value != next) return@launch
                val seeded = cachedFromRepository ?: snapshot
                if (seeded != null) {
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
                if (loaded != null) prSnapshots[next] = loaded
                localState.update {
                    it.copy(
                        loadedPr = loaded ?: it.loadedPr,
                        isLoading = false,
                        errorMessage = if (loaded == null) "Could not load PR #$prNumber" else null,
                    )
                }
            }
            loadTimelineAndReviews(repoFullName, prNumber)
        }
    }

    fun refresh() {
        val key = prKey.value ?: return
        if (localState.value.isRefreshing) return
        detailJob?.cancel()
        detailJob = scope.launch {
            localState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val loaded = repository.withForceRefresh {
                repository.getPullRequestDetail(key.repoFullName, key.prNumber)
            }
            if (prKey.value != key) return@launch
            if (loaded != null) prSnapshots[key] = loaded
            localState.update {
                it.copy(
                    loadedPr = loaded ?: it.loadedPr,
                    isRefreshing = false,
                    isLoading = false,
                    stateOverride = null,
                    isDraftOverride = null,
                    lockedOverride = null,
                    labelsOverride = null,
                    assigneesOverride = null,
                    milestoneOverride = null,
                    requestedReviewersOverride = null,
                    commentReactionOverrides = emptyMap(),
                    editedCommentBodies = emptyMap(),
                    deletedCommentIds = emptySet(),
                    errorMessage = if (loaded == null) "Unable to refresh PR #${key.prNumber}" else null,
                )
            }
        }
        loadTimelineAndReviews(key.repoFullName, key.prNumber)
    }

    private fun loadTimelineAndReviews(repoFullName: String, prNumber: Int) {
        val parts = repoFullName.split("/")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
        val owner = parts[0]
        val repo = parts[1]
        val expectedKey = PrKey(repoFullName, prNumber)

        timelineJob?.cancel()
        timelineJob = scope.launch {
            localState.update { it.copy(isLoadingTimeline = true) }
            repository.getIssueTimeline(owner, repo, prNumber)
                .onSuccess { events ->
                    if (prKey.value == expectedKey) {
                        localState.update { it.copy(timelineEvents = events, isLoadingTimeline = false) }
                    }
                }
                .onFailure {
                    if (prKey.value == expectedKey) {
                        localState.update { it.copy(isLoadingTimeline = false) }
                    }
                }
        }
        reviewsJob?.cancel()
        reviewsJob = scope.launch {
            repository.getPullRequestReviews(owner, repo, prNumber)
                .onSuccess { reviews ->
                    if (prKey.value == expectedKey) {
                        localState.update { it.copy(reviews = reviews) }
                    }
                }
        }
        pendingReviewJob?.cancel()
        pendingReviewJob = scope.launch {
            repository.getPendingPullRequestReview(owner, repo, prNumber)
                .onSuccess { pending ->
                    if (prKey.value == expectedKey) {
                        localState.update { state ->
                            val nextDraft = if (
                                pending != null &&
                                pending.body.isNotBlank() &&
                                state.reviewSummaryDraft.isBlank()
                            ) {
                                pending.body
                            } else {
                                state.reviewSummaryDraft
                            }
                            state.copy(
                                pendingReview = pending,
                                reviewSummaryDraft = nextDraft,
                            )
                        }
                    }
                }
        }
    }

    fun openCheckRunDetail(item: PrCheckRunItem) {
        val (owner, repo) = repoOwnerAndName() ?: return
        val shouldFetchLogs = item.appSlug.equals("github-actions", ignoreCase = true) && item.checkRunId > 0L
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
        checkAnnotationsJob = scope.launch {
            repository.getCheckRunAnnotations(owner, repo, targetId)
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
                }
                .onFailure { error ->
                    if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                        localState.update {
                            it.copy(
                                isLoadingCheckAnnotations = false,
                                checkAnnotationsError = GitHubErrorFormatter.format(error),
                            )
                        }
                    }
                }
        }

        if (shouldFetchLogs) {
            checkLogsJob = scope.launch {
                repository.getWorkflowJobLogs(owner, repo, targetId)
                    .onSuccess { rawLogs ->
                        if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                            val lines = rawLogs.lineSequence().take(MAX_JOB_LOG_LINES + 1).toList()
                            val truncated = lines.size > MAX_JOB_LOG_LINES
                            val displayLogs = if (truncated) {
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
                    }
                    .onFailure { error ->
                        if (localState.value.selectedCheckRun?.checkRunId == targetId) {
                            localState.update {
                                it.copy(
                                    isLoadingCheckJobLogs = false,
                                    checkJobLogsError = GitHubErrorFormatter.format(error),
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

    fun onCheckLogsCopied() {
        localState.update { it.copy(snackbarMessage = "Job logs copied to clipboard") }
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
            repository.lockIssue(owner, repo, pr.number, lockReason = reason)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isUpdatingLock = false,
                            isLockDialogOpen = false,
                            lockedOverride = true to reason,
                            snackbarMessage = "Locked conversation on PR #${pr.number}",
                        )
                    }
                    loadTimelineAndReviews(key.repoFullName, key.prNumber)
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isUpdatingLock = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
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
            val nowTracked = repository.toggleManualTrackedItem(
                TrackedItemKey(
                    owner = owner,
                    repo = repo,
                    number = key.prNumber,
                    isPullRequest = true,
                ),
            )
            localState.update {
                it.copy(
                    snackbarMessage = if (nowTracked) "Tracking PR #${key.prNumber}" else "Stopped tracking PR #${key.prNumber}",
                )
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
            repository.unlockIssue(owner, repo, pr.number)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isUpdatingLock = false,
                            lockedOverride = false to null,
                            snackbarMessage = "Unlocked conversation on PR #${pr.number}",
                        )
                    }
                    loadTimelineAndReviews(key.repoFullName, key.prNumber)
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isUpdatingLock = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                }
        }
    }

    fun toggleChecksExpanded() {
        localState.update { it.copy(checksExpanded = !it.checksExpanded) }
    }

    fun toggleDescriptionReaction(rawContent: String) {
        val apiContent = reactionKeyToApiContent(rawContent)
        val alreadyReacted = apiContent in localState.value.descriptionViewerReactions
        if (alreadyReacted) {
            localState.update { it.copy(snackbarMessage = "Already reacted") }
            return
        }
        val (owner, repo) = repoOwnerAndName() ?: return
        val number = uiState.value.pr?.number ?: prKey.value?.prNumber ?: return

        localState.update { state ->
            val next = state.descriptionReactions.toMutableMap()
            next[apiContent] = (next[apiContent] ?: 0) + 1
            state.copy(
                descriptionReactions = next,
                descriptionViewerReactions = state.descriptionViewerReactions + apiContent,
            )
        }

        scope.launch {
            repository.addIssueReaction(
                owner = owner,
                repo = repo,
                number = number,
                content = apiContent,
            ).onFailure { error ->
                localState.update { state ->
                    val reverted = state.descriptionReactions.toMutableMap()
                    val nextCount = (reverted[apiContent] ?: 1) - 1
                    if (nextCount <= 0) reverted.remove(apiContent) else reverted[apiContent] = nextCount
                    state.copy(
                        descriptionReactions = reverted,
                        descriptionViewerReactions = state.descriptionViewerReactions - apiContent,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun toggleCommentReaction(comment: TimelineComment, rawContent: String) {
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
        val optimisticViewer = if (wasReacted) baseViewerReactions - apiContent else baseViewerReactions + apiContent

        localState.update { state ->
            state.copy(
                commentReactionOverrides = state.commentReactionOverrides + (
                    comment.databaseId to CommentReactionOverride(
                        reactions = optimisticCounts,
                        viewerReactions = optimisticViewer,
                    )
                ),
            )
        }

        scope.launch {
            repository.toggleIssueCommentReaction(owner, repo, comment.databaseId, apiContent)
                .onFailure { error ->
                    localState.update { state ->
                        state.copy(
                            commentReactionOverrides = state.commentReactionOverrides + (
                                comment.databaseId to CommentReactionOverride(
                                    reactions = baseReactions,
                                    viewerReactions = baseViewerReactions,
                                )
                            ),
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                }
        }
    }

    fun quoteReply(body: String) {
        val quote = formatQuoteReply(body)
        if (quote.isEmpty()) return
        localState.update { state ->
            val nextDraft = if (state.commentDraft.isBlank()) {
                "\n\n$quote"
            } else {
                "${state.commentDraft.trimEnd()}\n\n$quote"
            }
            state.copy(
                commentDraft = nextDraft,
                commentCursorToStartId = state.commentCursorToStartId + 1,
                commentFocusRequestId = state.commentFocusRequestId + 1,
            )
        }
    }

    fun openEditComment(comment: TimelineComment) {
        val currentLogin = uiState.value.currentUserLogin
        if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentLogin, ignoreCase = true)) return
        localState.update {
            it.copy(
                editingCommentId = comment.databaseId,
                editCommentDraft = comment.body,
                isSavingCommentEdit = false,
            )
        }
    }

    fun dismissEditComment() {
        localState.update {
            it.copy(
                editingCommentId = null,
                editCommentDraft = "",
                isSavingCommentEdit = false,
            )
        }
    }

    fun updateEditCommentDraft(body: String) {
        localState.update { it.copy(editCommentDraft = body) }
    }

    fun saveCommentEdit() {
        val (owner, repo) = repoOwnerAndName() ?: return
        val commentId = localState.value.editingCommentId ?: return
        val body = localState.value.editCommentDraft.trim()
        if (body.isEmpty() || localState.value.isSavingCommentEdit) return

        scope.launch {
            localState.update { it.copy(isSavingCommentEdit = true) }
            repository.updateIssueComment(owner, repo, commentId, body)
                .onSuccess { updated ->
                    localState.update { state ->
                        state.copy(
                            editedCommentBodies = state.editedCommentBodies + (commentId to updated.body),
                            editingCommentId = null,
                            editCommentDraft = "",
                            isSavingCommentEdit = false,
                            snackbarMessage = "Comment updated",
                        )
                    }
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isSavingCommentEdit = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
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
            repository.deleteIssueComment(owner, repo, commentId)
                .onSuccess {
                    localState.update { state ->
                        state.copy(
                            deletedCommentIds = state.deletedCommentIds + commentId,
                            deletingCommentId = null,
                            isDeletingComment = false,
                            snackbarMessage = "Comment deleted",
                        )
                    }
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isDeletingComment = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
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

        scope.launch {
            localState.update { it.copy(isUpdatingDraft = true) }
            val result = if (wasDraft) {
                repository.markPullRequestReadyForReview(pr.nodeId)
            } else {
                repository.convertPullRequestToDraft(pr.nodeId)
            }
            result.onSuccess {
                localState.update {
                    it.copy(
                        isUpdatingDraft = false,
                        isDraftOverride = !wasDraft,
                        stateOverride = if (wasDraft) PrState.OPEN else PrState.DRAFT,
                        snackbarMessage = if (wasDraft) {
                            "Marked PR #${pr.number} ready for review"
                        } else {
                            "Converted PR #${pr.number} to draft"
                        },
                    )
                }
                repository.getPullRequestDetail(key.repoFullName, key.prNumber)
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isUpdatingDraft = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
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
                triageSelectedUsers = when (kind) {
                    TriagePickerKind.REVIEWERS -> pr.requestedReviewers.toSet()
                    else -> pr.assignees.toSet()
                },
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

    private fun loadTriageOptionsIfNeeded(kind: TriagePickerKind, force: Boolean) {
        val (owner, repo) = repoOwnerAndName() ?: return
        val local = localState.value
        val alreadyLoaded = when (kind) {
            TriagePickerKind.LABELS -> local.repoLabels.isNotEmpty()
            TriagePickerKind.ASSIGNEES, TriagePickerKind.REVIEWERS -> local.repoAssignees.isNotEmpty()
            TriagePickerKind.MILESTONE -> local.repoMilestones.isNotEmpty()
        }
        if (alreadyLoaded && !force) return
        val expectedKey = prKey.value ?: return

        triageLoadJob?.cancel()
        triageLoadJob = scope.launch {
            localState.update { it.copy(isLoadingTriageOptions = true, triageLoadError = null) }
            when (kind) {
                TriagePickerKind.LABELS -> {
                    repository.getRepoLabels(owner, repo)
                        .onSuccess { labels ->
                            if (prKey.value != expectedKey) return@onSuccess
                            localState.update { it.copy(repoLabels = labels, isLoadingTriageOptions = false) }
                        }
                        .onFailure { error ->
                            if (prKey.value != expectedKey) return@onFailure
                            localState.update {
                                it.copy(
                                    isLoadingTriageOptions = false,
                                    triageLoadError = GitHubErrorFormatter.format(error),
                                )
                            }
                        }
                }

                TriagePickerKind.ASSIGNEES, TriagePickerKind.REVIEWERS -> {
                    repository.getRepoAssignees(owner, repo)
                        .onSuccess { users ->
                            if (prKey.value != expectedKey) return@onSuccess
                            localState.update { it.copy(repoAssignees = users, isLoadingTriageOptions = false) }
                        }
                        .onFailure { error ->
                            if (prKey.value != expectedKey) return@onFailure
                            localState.update {
                                it.copy(
                                    isLoadingTriageOptions = false,
                                    triageLoadError = GitHubErrorFormatter.format(error),
                                )
                            }
                        }
                }

                TriagePickerKind.MILESTONE -> {
                    repository.getRepoMilestones(owner, repo)
                        .onSuccess { milestones ->
                            if (prKey.value != expectedKey) return@onSuccess
                            localState.update { it.copy(repoMilestones = milestones, isLoadingTriageOptions = false) }
                        }
                        .onFailure { error ->
                            if (prKey.value != expectedKey) return@onFailure
                            localState.update {
                                it.copy(
                                    isLoadingTriageOptions = false,
                                    triageLoadError = GitHubErrorFormatter.format(error),
                                )
                            }
                        }
                }
            }
        }
    }

    fun toggleTriageLabel(name: String) {
        localState.update { state ->
            val next = if (name in state.triageSelectedLabels) {
                state.triageSelectedLabels - name
            } else {
                state.triageSelectedLabels + name
            }
            state.copy(triageSelectedLabels = next)
        }
    }

    fun toggleTriageUser(login: String) {
        localState.update { state ->
            val next = if (login in state.triageSelectedUsers) {
                state.triageSelectedUsers - login
            } else {
                state.triageSelectedUsers + login
            }
            state.copy(triageSelectedUsers = next)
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
                    repository.setIssueLabels(owner, repo, number, next)
                        .onSuccess { updated ->
                            localState.update {
                                it.copy(
                                    labelsOverride = updated.map { label -> label.name },
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbarMessage = "Updated labels",
                                )
                            }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(
                                    labelsOverride = previous,
                                    isSavingTriage = false,
                                    snackbarMessage = GitHubErrorFormatter.format(error),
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
                    repository.setIssueAssignees(owner, repo, number, next)
                        .onSuccess { updated ->
                            localState.update {
                                it.copy(
                                    assigneesOverride = updated.assignees,
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbarMessage = "Updated assignees",
                                )
                            }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(
                                    assigneesOverride = previous,
                                    isSavingTriage = false,
                                    snackbarMessage = GitHubErrorFormatter.format(error),
                                )
                            }
                        }
                }
            }

            TriagePickerKind.MILESTONE -> {
                val previous = pr.milestone to pr.milestoneNumber
                val nextNumber = localState.value.triageSelectedMilestoneNumber
                val nextTitle = nextNumber?.let { num ->
                    localState.value.repoMilestones.firstOrNull { it.number == num }?.title
                }
                localState.update {
                    it.copy(
                        milestoneOverride = nextTitle to nextNumber,
                        isSavingTriage = true,
                    )
                }
                scope.launch {
                    repository.setIssueMilestone(owner, repo, number, nextNumber)
                        .onSuccess { updated ->
                            localState.update {
                                it.copy(
                                    milestoneOverride = updated.milestone to updated.milestoneNumber,
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbarMessage = if (nextNumber == null) "Cleared milestone" else "Updated milestone",
                                )
                            }
                        }
                        .onFailure { error ->
                            localState.update {
                                it.copy(
                                    milestoneOverride = previous,
                                    isSavingTriage = false,
                                    snackbarMessage = GitHubErrorFormatter.format(error),
                                )
                            }
                        }
                }
            }

            TriagePickerKind.REVIEWERS -> {
                val previousSet = pr.requestedReviewers.toSet()
                val nextSet = localState.value.triageSelectedUsers
                val toAdd = (nextSet - previousSet).toList()
                val toRemove = (previousSet - nextSet).toList()
                if (toAdd.isEmpty() && toRemove.isEmpty()) {
                    dismissTriagePicker()
                    return
                }
                localState.update {
                    it.copy(
                        requestedReviewersOverride = nextSet.toList(),
                        isSavingTriage = true,
                    )
                }
                scope.launch {
                    val addResult = if (toAdd.isNotEmpty()) {
                        repository.requestPullRequestReviewers(owner, repo, number, toAdd)
                    } else {
                        Result.success(Unit)
                    }
                    val removeResult = if (addResult.isSuccess && toRemove.isNotEmpty()) {
                        repository.removePullRequestReviewers(owner, repo, number, toRemove)
                    } else {
                        Result.success(Unit)
                    }
                    val failure = addResult.exceptionOrNull() ?: removeResult.exceptionOrNull()
                    if (failure == null) {
                        localState.update {
                            it.copy(
                                isSavingTriage = false,
                                activeTriagePicker = null,
                                snackbarMessage = "Updated reviewers",
                            )
                        }
                    } else {
                        localState.update {
                            it.copy(
                                requestedReviewersOverride = pr.requestedReviewers,
                                isSavingTriage = false,
                                snackbarMessage = GitHubErrorFormatter.format(failure),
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
        localState.update { state ->
            val initialDraft = if (replyTo != null && state.commentDraft.isBlank()) {
                "@$replyTo "
            } else {
                state.commentDraft
            }
            state.copy(
                replyToAuthor = replyTo,
                commentDraft = initialDraft,
                commentFocusRequestId = state.commentFocusRequestId + 1,
            )
        }
    }

    fun dismissCommentSheet() {
        localState.update { it.copy(isCommentSheetOpen = false, replyToAuthor = null) }
    }

    fun updateCommentDraft(text: String) {
        localState.update { it.copy(commentDraft = text) }
    }

    fun submitComment() {
        val key = prKey.value ?: return
        val pr = uiState.value.pr
        val repoName = pr?.repoFullName ?: key.repoFullName
        val number = pr?.number ?: key.prNumber
        val body = localState.value.commentDraft.trim()
        if (body.isEmpty() || localState.value.isPostingComment) return

        localState.update { it.copy(isPostingComment = true) }
        scope.launch {
            repository.postPullRequestComment(repoName, number, body)
                .onSuccess {
                    localState.update {
                        it.copy(
                            isCommentSheetOpen = false,
                            isPostingComment = false,
                            commentDraft = "",
                            replyToAuthor = null,
                            snackbarMessage = "Comment posted to #$number",
                        )
                    }
                    loadTimelineAndReviews(repoName, number)
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isPostingComment = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                }
        }
    }

    fun openMergeSheet() {
        val state = uiState.value
        if (state.pr?.viewerCanMerge != true || state.effectivePrState != PrState.OPEN) return
        localState.update { it.copy(isMergeSheetOpen = true) }
    }

    fun dismissMergeSheet() {
        localState.update { it.copy(isMergeSheetOpen = false) }
    }

    fun selectMergeMethod(method: PrMergeMethod) {
        localState.update { it.copy(selectedMergeMethod = method) }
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

        scope.launch {
            localState.update { it.copy(isMerging = true) }
            repository.mergePullRequest(
                repoFullName = repoName,
                prNumber = number,
                mergeMethod = method.apiValue,
            ).onSuccess {
                localState.update {
                    it.copy(
                        isMerging = false,
                        isMergeSheetOpen = false,
                        stateOverride = PrState.MERGED,
                        reviewDecision = PrReviewAction.SQUASH_AND_MERGE,
                        snackbarMessage = "Merged #$number (${method.label})",
                    )
                }
                loadTimelineAndReviews(repoName, number)
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isMerging = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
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

        scope.launch {
            localState.update { it.copy(isUpdatingState = true) }
            repository.updatePullRequest(
                repoFullName = repoName,
                prNumber = number,
                state = nextApiState,
            ).onSuccess {
                localState.update {
                    it.copy(
                        isUpdatingState = false,
                        stateOverride = nextPrState,
                        snackbarMessage = if (nextApiState == "closed") {
                            "Closed PR #$number"
                        } else {
                            "Reopened PR #$number"
                        },
                    )
                }
                loadTimelineAndReviews(repoName, number)
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isUpdatingState = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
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
            repository.getPullRequestCommits(repoName, number)
                .onSuccess { loaded ->
                    localState.update {
                        it.copy(
                            commits = loaded,
                            isLoadingCommits = false,
                            commitsError = null,
                        )
                    }
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isLoadingCommits = false,
                            commitsError = GitHubErrorFormatter.format(error),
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
        val canReview = state.effectivePrState == PrState.OPEN &&
            (pr?.viewerCanReview == true || state.pendingReview != null)
        if (!canReview) return
        localState.update {
            it.copy(
                isReviewSheetOpen = true,
                selectedReviewOption = initialOption ?: it.selectedReviewOption,
            )
        }
    }

    fun dismissReviewSheet() {
        localState.update { it.copy(isReviewSheetOpen = false) }
    }

    fun setReviewOption(option: DiffReviewSubmitOption) {
        localState.update { it.copy(selectedReviewOption = option) }
    }

    fun updateReviewSummaryDraft(text: String) {
        localState.update { it.copy(reviewSummaryDraft = text) }
    }

    fun performReviewAction(action: PrReviewAction) {
        when (action) {
            PrReviewAction.SQUASH_AND_MERGE -> openMergeSheet()
            PrReviewAction.APPROVE -> openReviewSheet(DiffReviewSubmitOption.APPROVE)
            PrReviewAction.REQUEST_CHANGES -> openReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
        }
    }

    fun submitReview() {
        val key = prKey.value ?: return
        val currentLocal = localState.value
        if (currentLocal.isSubmittingReview || currentLocal.isDiscardingReview) return

        val state = uiState.value
        val pr = state.pr
        val canReview = state.effectivePrState == PrState.OPEN &&
            (pr?.viewerCanReview == true || currentLocal.pendingReview != null)
        if (!canReview) return

        val option = currentLocal.selectedReviewOption
        val summary = currentLocal.reviewSummaryDraft.trim()
        val activePending = currentLocal.pendingReview
        val effectivePendingCount = activePending?.commentCount ?: 0
        if (!canSubmitPrReview(option, summary, effectivePendingCount)) {
            localState.update {
                it.copy(
                    snackbarMessage = reviewSummaryValidationMessage(option, summary, effectivePendingCount)
                        ?: "Add a summary comment to submit this review.",
                )
            }
            return
        }

        val repoName = pr?.repoFullName ?: key.repoFullName
        val number = pr?.number ?: key.prNumber
        val event = when (option) {
            DiffReviewSubmitOption.APPROVE -> "APPROVE"
            DiffReviewSubmitOption.COMMENT -> "COMMENT"
            DiffReviewSubmitOption.REQUEST_CHANGES -> "REQUEST_CHANGES"
        }

        localState.update { it.copy(isSubmittingReview = true) }
        scope.launch {
            val result = if (activePending != null) {
                repository.submitPendingPullRequestReview(
                    repoFullName = repoName,
                    prNumber = number,
                    pullRequestReviewId = activePending.reviewId,
                    event = event,
                    body = summary,
                )
            } else {
                repository.submitPullRequestReview(
                    repoFullName = repoName,
                    prNumber = number,
                    event = event,
                    body = summary,
                )
            }
            result.onSuccess {
                localState.update { local ->
                    val nextDecision = when (option) {
                        DiffReviewSubmitOption.APPROVE -> PrReviewAction.APPROVE
                        DiffReviewSubmitOption.REQUEST_CHANGES -> PrReviewAction.REQUEST_CHANGES
                        DiffReviewSubmitOption.COMMENT -> local.reviewDecision
                    }
                    local.copy(
                        isSubmittingReview = false,
                        isReviewSheetOpen = false,
                        reviewSummaryDraft = "",
                        pendingReview = null,
                        reviewDecision = nextDecision,
                        snackbarMessage = "Review submitted (${option.label})",
                    )
                }
                loadTimelineAndReviews(repoName, number)
            }.onFailure { error ->
                if (activePending != null) {
                    val parts = repoName.split("/")
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        val refreshed = repository.getPendingPullRequestReview(parts[0], parts[1], number)
                        if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                            localState.update {
                                it.copy(
                                    isSubmittingReview = false,
                                    pendingReview = null,
                                    snackbarMessage = "Your pending review was already submitted or discarded on GitHub. Your summary draft was kept so you can submit a new review.",
                                )
                            }
                            loadTimelineAndReviews(repoName, number)
                            return@onFailure
                        }
                    }
                }
                localState.update {
                    it.copy(
                        isSubmittingReview = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun discardPendingReview() {
        val key = prKey.value ?: return
        val currentLocal = localState.value
        val activePending = currentLocal.pendingReview ?: return
        if (currentLocal.isSubmittingReview || currentLocal.isDiscardingReview) return

        val pr = uiState.value.pr
        val repoName = pr?.repoFullName ?: key.repoFullName
        val number = pr?.number ?: key.prNumber

        localState.update { it.copy(isDiscardingReview = true) }
        scope.launch {
            repository.deletePendingPullRequestReview(
                repoFullName = repoName,
                prNumber = number,
                pullRequestReviewId = activePending.reviewId,
            ).onSuccess {
                localState.update {
                    it.copy(
                        isDiscardingReview = false,
                        isReviewSheetOpen = false,
                        pendingReview = null,
                        snackbarMessage = "Pending review discarded",
                    )
                }
                loadTimelineAndReviews(repoName, number)
            }.onFailure { error ->
                val parts = repoName.split("/")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    val refreshed = repository.getPendingPullRequestReview(parts[0], parts[1], number)
                    if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                        localState.update {
                            it.copy(
                                isDiscardingReview = false,
                                isReviewSheetOpen = false,
                                pendingReview = null,
                                snackbarMessage = "Your pending review was already submitted or discarded on GitHub.",
                            )
                        }
                        loadTimelineAndReviews(repoName, number)
                        return@onFailure
                    }
                }
                localState.update {
                    it.copy(
                        isDiscardingReview = false,
                        snackbarMessage = GitHubErrorFormatter.format(error),
                    )
                }
            }
        }
    }

    fun clearSnackbar() {
        localState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        const val DESCRIPTION_REACTION_ID = "pr-description"
        private const val MAX_JOB_LOG_LINES = 1000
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
        )
    }
