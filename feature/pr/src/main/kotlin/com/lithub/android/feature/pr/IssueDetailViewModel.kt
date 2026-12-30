package com.lithub.android.feature.pr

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
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TransferableRepo
import com.lithub.android.core.model.TransferredIssue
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class IssueDetailUiState(
    val owner: String = "",
    val repo: String = "",
    val issueNumber: Int = 0,
    val issue: IssueDetail? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val isPostingComment: Boolean = false,
    val isEditSheetOpen: Boolean = false,
    val showEditIssueDiscardDialog: Boolean = false,
    val isSavingEdit: Boolean = false,
    val isUpdatingState: Boolean = false,
    val reactionCounts: ImmutableMap<String, Int> = persistentMapOf(),
    val userReactedContents: ImmutableSet<String> = persistentSetOf(),
    val currentUserLogin: String? = null,
    val commentFocusRequestId: Int = 0,
    val commentCursorToStartId: Int = 0,
    // Triage picker state
    val activeTriagePicker: TriagePickerKind? = null,
    val isLoadingTriageOptions: Boolean = false,
    val triageLoadError: GitHubError? = null,
    val isSavingTriage: Boolean = false,
    val repoLabels: ImmutableList<RepoLabel> = persistentListOf(),
    val repoAssignees: ImmutableList<SimpleUser> = persistentListOf(),
    val repoMilestones: ImmutableList<RepoMilestone> = persistentListOf(),
    val triageSelectedLabels: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedAssignees: ImmutableSet<String> = persistentSetOf(),
    val triageSelectedMilestoneNumber: Int? = null,
    // Comment edit & delete state
    val editingCommentId: Long? = null,
    val showEditCommentDiscardDialog: Boolean = false,
    val isSavingCommentEdit: Boolean = false,
    val deletingCommentId: Long? = null,
    val isDeletingComment: Boolean = false,
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
    // A7: Lock / unlock conversation
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
    // Pin / unpin & transfer issue
    val isUpdatingPin: Boolean = false,
    val isTransferSheetOpen: Boolean = false,
    val isLoadingTransferRepos: Boolean = false,
    val transferReposError: GitHubError? = null,
    val transferableRepos: ImmutableList<TransferableRepo> = persistentListOf(),
    val selectedTransferRepoId: String? = null,
    val transferCreateMissingLabels: Boolean = true,
    val isTransferring: Boolean = false,
    val transferredIssue: TransferredIssue? = null,
    val timelineEvents: ImmutableList<PrTimelineEvent> = persistentListOf(),
    val isLoadingTimeline: Boolean = false,
    val timelineCurrentPage: Int = 0,
    val timelineLastPage: Int? = null,
    val timelineHasMore: Boolean = false,
    val isLoadingMoreTimeline: Boolean = false,
    val timelineError: GitHubError? = null,
    val timelineLoadMoreError: GitHubError? = null,
    val isTracked: Boolean = false,
    val subscriptionState: ThreadSubscriptionState? = null,
    val viewerCanSubscribe: Boolean = false,
    val isUpdatingSubscription: Boolean = false,
    val queuedCommentsCount: Int = 0,
    val failedOfflineActionsCount: Int = 0,
    val relationships: IssueRelationships? = null,
    val isLoadingRelationships: Boolean = false,
    val relationshipsError: GitHubError? = null,
    val isLoadingMoreSubIssues: Boolean = false,
    val subIssuesLoadMoreError: GitHubError? = null,
    val snackbar: DetailSnackbarState<IssueSnackbarUndoAction>? = null,
    val snackbarError: GitHubError? = null,
) {
    val snackbarMessage: UiText?
        get() = snackbar?.message

    val isOpen: Boolean
        get() = !issue?.state.equals("CLOSED", ignoreCase = true)

    val isSubscribed: Boolean
        get() = subscriptionState == ThreadSubscriptionState.SUBSCRIBED

    val canToggleSubscription: Boolean
        get() = !currentUserLogin.isNullOrBlank() && viewerCanSubscribe && !issue?.nodeId.isNullOrBlank()
}

@HiltViewModel
class IssueDetailViewModel internal constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {
    @Inject
    constructor(
        repository: LitHubRepository,
        authRepository: AuthRepository,
    ) : this(
        repository = repository,
        authRepository = authRepository,
        externalScope = null,
    )

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState =
        MutableStateFlow(
            IssueDetailUiState(
                currentUserLogin = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login,
            ),
        )
    val uiState: StateFlow<IssueDetailUiState> = _uiState.asStateFlow()

    private val _commentDraft = MutableStateFlow("")
    val commentDraft: StateFlow<String> = _commentDraft.asStateFlow()

    private val _editTitleDraft = MutableStateFlow("")
    val editTitleDraft: StateFlow<String> = _editTitleDraft.asStateFlow()

    private val _editBodyDraft = MutableStateFlow("")
    val editBodyDraft: StateFlow<String> = _editBodyDraft.asStateFlow()

    private val editInitialTitle = MutableStateFlow("")
    private val editInitialBody = MutableStateFlow("")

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
                _uiState.update {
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
                applyHydratedModerationStatesToIssueComments(states)
            },
            onStateChanged = { timelineState ->
                _uiState.update {
                    it.copy(
                        timelineEvents = timelineState.timelineEvents.toImmutableList(),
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
                _uiState.update {
                    it.copy(
                        activeTriagePicker = triageState.activeTriagePicker,
                        isLoadingTriageOptions = triageState.isLoadingTriageOptions,
                        triageLoadError = triageState.triageLoadError,
                        isSavingTriage = triageState.isSavingTriage,
                        repoLabels = triageState.repoLabels.toImmutableList(),
                        repoAssignees = triageState.repoAssignees.toImmutableList(),
                        repoMilestones = triageState.repoMilestones.toImmutableList(),
                        triageSelectedLabels = triageState.triageSelectedLabels.toImmutableSet(),
                        triageSelectedAssignees = triageState.triageSelectedUsers.toImmutableSet(),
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
                _uiState.update {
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

    val hasUnsavedIssueEdit: StateFlow<Boolean> =
        combine(
            _uiState.map { it.isEditSheetOpen }.distinctUntilChanged(),
            _editTitleDraft,
            editInitialTitle,
            _editBodyDraft,
            editInitialBody,
        ) { isOpen, titleDraft, initialTitle, bodyDraft, initialBody ->
            isOpen && (titleDraft != initialTitle || bodyDraft != initialBody)
        }.distinctUntilChanged()
            .stateIn(
                scope = scope,
                started = draftSharingStarted,
                initialValue = false,
            )

    private var loadJob: Job? = null
    private var reactionsJob: Job? = null
    private var relationshipsJob: Job? = null
    private var loadMoreSubIssuesJob: Job? = null
    private var trackedJob: Job? = null
    private var latestOfflineActions: List<OfflinePendingAction> = emptyList()
    private var isTogglingIssueTaskCheckbox = false
    private var stateMutationVersion: Long = 0L

    private fun plainSnackbar(message: UiText): DetailSnackbarState<IssueSnackbarUndoAction> =
        snackbarController.plain(message)

    init {
        scope.launch {
            authRepository.authState.collect { auth ->
                val login = (auth as? AuthState.SignedIn)?.user?.login
                if (login == null) {
                    subscriptionCoordinator.onSignedOut()
                    relationshipsJob?.cancel()
                    loadMoreSubIssuesJob?.cancel()
                    _uiState.update {
                        it.copy(
                            currentUserLogin = null,
                            relationships = null,
                            isLoadingRelationships = false,
                            relationshipsError = null,
                            isLoadingMoreSubIssues = false,
                            subIssuesLoadMoreError = null,
                        )
                    }
                } else {
                    val previousLogin = _uiState.value.currentUserLogin
                    _uiState.update { it.copy(currentUserLogin = login) }
                    val current = _uiState.value
                    val hasBoundIssue =
                        current.owner.isNotBlank() &&
                            current.repo.isNotBlank() &&
                            current.issueNumber > 0
                    if (previousLogin == null && hasBoundIssue) {
                        loadThreadSubscription(current.owner, current.repo, current.issueNumber)
                        loadRelationships(current.owner, current.repo, current.issueNumber, isRefresh = false)
                    }
                }
            }
        }
        scope.launch {
            runCatching { repository.observePendingActions() }
                .getOrElse { flowOf(emptyList()) }
                .collect { actions ->
                    latestOfflineActions = actions
                    updateOfflineQueueIndicators(actions)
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

    private fun updateOfflineQueueIndicators(actions: List<OfflinePendingAction>) {
        _uiState.update { current ->
            val targetKey =
                if (current.owner.isNotBlank() && current.repo.isNotBlank() && current.issueNumber > 0) {
                    "${current.owner}/${current.repo}#${current.issueNumber}".lowercase()
                } else {
                    null
                }
            val queuedForIssue =
                if (targetKey != null) {
                    actions.count { action ->
                        action.status == OfflinePendingAction.STATUS_PENDING &&
                            action.actionType == OfflinePendingAction.ACTION_ISSUE_COMMENT &&
                            action.targetKey.trim().lowercase() == targetKey
                    }
                } else {
                    0
                }
            val failedTotal = actions.count { it.status == OfflinePendingAction.STATUS_FAILED }
            current.copy(
                queuedCommentsCount = queuedForIssue,
                failedOfflineActionsCount = failedTotal,
            )
        }
    }

    fun bind(
        owner: String,
        repo: String,
        issueNumber: Int,
    ) {
        autocompleteController.bindRepo(owner, repo)
        val current = _uiState.value
        val sameIssue = current.owner == owner && current.repo == repo && current.issueNumber == issueNumber
        if (sameIssue && (current.issue != null || loadJob?.isActive == true)) {
            return
        }
        if (!sameIssue) {
            stateMutationVersion++
            loadJob?.cancel()
            reactionsJob?.cancel()
            relationshipsJob?.cancel()
            loadMoreSubIssuesJob?.cancel()
            trackedJob?.cancel()
            isTogglingIssueTaskCheckbox = false
            val sameRepo = current.owner == owner && current.repo == repo
            commentCoordinator.reset()
            timelineCoordinator.reset()
            triageCoordinator.reset(preserveRepoCache = sameRepo)
            subscriptionCoordinator.reset()
            _uiState.update {
                it.copy(
                    owner = owner,
                    repo = repo,
                    issueNumber = issueNumber,
                    issue = null,
                    isLoading = true,
                    isRefreshing = false,
                    errorMessage = null,
                    isPostingComment = false,
                    isEditSheetOpen = false,
                    showEditIssueDiscardDialog = false,
                    isSavingEdit = false,
                    isUpdatingState = false,
                    reactionCounts = persistentMapOf(),
                    userReactedContents = persistentSetOf(),
                    isLockDialogOpen = false,
                    isUpdatingLock = false,
                    isUpdatingPin = false,
                    isTransferSheetOpen = false,
                    isLoadingTransferRepos = false,
                    transferReposError = null,
                    transferableRepos = persistentListOf(),
                    selectedTransferRepoId = null,
                    transferCreateMissingLabels = true,
                    isTransferring = false,
                    transferredIssue = null,
                    isTracked = false,
                    relationships = null,
                    isLoadingRelationships = false,
                    relationshipsError = null,
                    isLoadingMoreSubIssues = false,
                    subIssuesLoadMoreError = null,
                    snackbar = null,
                    snackbarError = null,
                )
            }
            _commentDraft.value = ""
            _editTitleDraft.value = ""
            _editBodyDraft.value = ""
            editInitialTitle.value = ""
            editInitialBody.value = ""
        } else {
            _uiState.update {
                it.copy(
                    isLoading = it.issue == null,
                    errorMessage = null,
                )
            }
        }
        updateOfflineQueueIndicators(latestOfflineActions)
        loadIssue(owner, repo, issueNumber, isRefresh = false)
        loadTimeline(owner, repo, issueNumber, isRefresh = false)
        loadReactions(owner, repo, issueNumber, isRefresh = false)
        loadThreadSubscription(owner, repo, issueNumber)
        loadRelationships(owner, repo, issueNumber, isRefresh = false)
        trackedJob?.cancel()
        trackedJob =
            scope.launch {
                val targetKey = TrackedItemKey(owner, repo, issueNumber, isPullRequest = false).stableKey
                repository
                    .observeManualTrackedItems()
                    .map { tracked -> tracked.any { item -> item.stableKey == targetKey } }
                    .distinctUntilChanged()
                    .collect { isTracked ->
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
                            state.copy(isTracked = isTracked)
                        }
                    }
            }
    }

    fun toggleTracked() {
        val state = _uiState.value
        subscriptionCoordinator.toggleTracked(
            owner = state.owner,
            repo = state.repo,
            number = state.issueNumber,
            isPullRequest = false,
        ) { nowTracked, message ->
            _uiState.update {
                it.copy(
                    isTracked = nowTracked,
                    snackbar = plainSnackbar(message),
                )
            }
        }
    }

    fun toggleSubscription() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        subscriptionCoordinator.toggleSubscription(
            request =
                ThreadSubscriptionToggleRequest(
                    subscribableId = state.issue?.nodeId,
                    canToggle = state.canToggleSubscription,
                    isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
                ),
            onSuccess = { message ->
                _uiState.update { it.copy(snackbar = plainSnackbar(message), snackbarError = null) }
            },
            onError = { error ->
                _uiState.update { it.copy(snackbar = null, snackbarError = error) }
            },
        )
    }

    private fun loadThreadSubscription(
        owner: String,
        repo: String,
        issueNumber: Int,
    ) {
        subscriptionCoordinator.loadThreadSubscription(
            ThreadSubscriptionLoadRequest(
                owner = owner,
                repo = repo,
                number = issueNumber,
                isPullRequest = false,
                isSignedIn = authRepository.authState.value is AuthState.SignedIn,
                isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
            ),
        )
    }

    fun refresh() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0 || state.isRefreshing) return
        loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadTimeline(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadReactions(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadThreadSubscription(state.owner, state.repo, state.issueNumber)
        loadRelationships(state.owner, state.repo, state.issueNumber, isRefresh = true)
    }

    fun retryRelationships() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0) return
        loadRelationships(state.owner, state.repo, state.issueNumber, isRefresh = true)
    }

    fun loadMoreSubIssues() {
        val state = _uiState.value
        val rel = state.relationships
        val cursor = rel?.subIssuesEndCursor?.takeIf { it.isNotBlank() }
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        val canLoadMore =
            rel != null &&
                cursor != null &&
                rel.subIssuesHasNextPage &&
                !state.isLoadingMoreSubIssues &&
                authRepository.authState.value is AuthState.SignedIn &&
                owner.isNotBlank() &&
                repo.isNotBlank() &&
                issueNumber > 0
        if (!canLoadMore) return

        loadMoreSubIssuesJob?.cancel()
        loadMoreSubIssuesJob =
            scope.launch {
                _uiState.update { it.copy(isLoadingMoreSubIssues = true, subIssuesLoadMoreError = null) }
                repository
                    .getMoreIssueSubIssues(owner = owner, repo = repo, number = issueNumber, after = cursor)
                    .onSuccess { page -> applyMoreSubIssuesPage(owner, repo, issueNumber, page) }
                    .onFailure { error ->
                        _uiState.update { current ->
                            if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update current
                            current.copy(
                                isLoadingMoreSubIssues = false,
                                subIssuesLoadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
    }

    private fun applyMoreSubIssuesPage(
        owner: String,
        repo: String,
        issueNumber: Int,
        page: com.lithub.android.core.model.CursorPagedResult<LinkedIssueSummary>,
    ) {
        _uiState.update { current ->
            if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update current
            val existing =
                current.relationships ?: return@update current.copy(
                    isLoadingMoreSubIssues = false,
                    subIssuesLoadMoreError = null,
                )
            current.copy(
                relationships =
                    existing.copy(
                        subIssues = mergeSubIssues(existing.subIssues, page.items),
                        subIssuesHasNextPage = page.hasNextPage,
                        subIssuesEndCursor = page.endCursor,
                    ),
                isLoadingMoreSubIssues = false,
                subIssuesLoadMoreError = null,
            )
        }
    }

    private fun loadRelationships(
        owner: String,
        repo: String,
        issueNumber: Int,
        isRefresh: Boolean,
    ) {
        if (authRepository.authState.value !is AuthState.SignedIn) {
            relationshipsJob?.cancel()
            loadMoreSubIssuesJob?.cancel()
            _uiState.update {
                if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update it
                it.copy(
                    relationships = null,
                    isLoadingRelationships = false,
                    relationshipsError = null,
                    isLoadingMoreSubIssues = false,
                    subIssuesLoadMoreError = null,
                )
            }
            return
        }
        relationshipsJob?.cancel()
        loadMoreSubIssuesJob?.cancel()
        relationshipsJob =
            scope.launch {
                _uiState.update {
                    if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update it
                    it.copy(
                        isLoadingRelationships = true,
                        relationshipsError = null,
                        isLoadingMoreSubIssues = false,
                        subIssuesLoadMoreError = null,
                    )
                }
                val result =
                    if (isRefresh) {
                        repository.withForceRefresh {
                            repository.getIssueRelationships(owner, repo, issueNumber)
                        }
                    } else {
                        repository.getIssueRelationships(owner, repo, issueNumber)
                    }
                result
                    .onSuccess { relationships ->
                        _uiState.update { current ->
                            if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update current
                            current.copy(
                                relationships = relationships,
                                isLoadingRelationships = false,
                                relationshipsError = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { current ->
                            if (!matchesIssueCoordinates(owner, repo, issueNumber)) return@update current
                            current.copy(
                                isLoadingRelationships = false,
                                relationshipsError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
    }

    private fun mergeSubIssues(
        existing: List<LinkedIssueSummary>,
        incoming: List<LinkedIssueSummary>,
    ): List<LinkedIssueSummary> {
        if (incoming.isEmpty()) return existing
        val seen = HashSet<String>(existing.size + incoming.size)
        val merged = ArrayList<LinkedIssueSummary>(existing.size + incoming.size)
        (existing + incoming).forEach { item ->
            val key = "${item.repoFullName.lowercase()}#${item.number}"
            if (seen.add(key)) {
                merged += item
            }
        }
        return merged
    }

    private fun loadReactions(
        owner: String,
        repo: String,
        issueNumber: Int,
        isRefresh: Boolean,
    ) {
        reactionsJob?.cancel()
        reactionsJob =
            scope.launch {
                val result =
                    if (isRefresh) {
                        repository.withForceRefresh { repository.getIssueReactions(owner, repo, issueNumber) }
                    } else {
                        repository.getIssueReactions(owner, repo, issueNumber)
                    }
                result.onSuccess { reactions ->
                    _uiState.update { state ->
                        if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                            return@update state
                        }
                        val viewerLogin =
                            state.currentUserLogin
                                ?: (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
                        val fetchedCounts = linkedMapOf<String, Int>()
                        val viewerReactions = linkedSetOf<String>()
                        reactions.forEach { item ->
                            val apiKey = reactionKeyToApiContent(item.content)
                            fetchedCounts[apiKey] = (fetchedCounts[apiKey] ?: 0) + 1
                            if (!viewerLogin.isNullOrBlank() && item.userLogin.equals(viewerLogin, ignoreCase = true)) {
                                viewerReactions += apiKey
                            }
                        }
                        val serverRollup = linkedMapOf<String, Int>()
                        state.issue?.reactions.orEmpty().forEach { (rawKey, count) ->
                            if (count > 0) {
                                val apiKey = reactionKeyToApiContent(rawKey)
                                serverRollup[apiKey] = (serverRollup[apiKey] ?: 0) + count
                            }
                        }
                        val mergedCounts = linkedMapOf<String, Int>()
                        val allKeys =
                            linkedSetOf<String>().apply {
                                addAll(serverRollup.keys)
                                addAll(fetchedCounts.keys)
                            }
                        allKeys.forEach { key ->
                            val count = maxOf(serverRollup[key] ?: 0, fetchedCounts[key] ?: 0)
                            if (count > 0) mergedCounts[key] = count
                        }
                        state.copy(
                            reactionCounts = mergedCounts.toImmutableMap(),
                            userReactedContents = viewerReactions.toImmutableSet(),
                        )
                    }
                }
            }
    }

    fun retryTimeline() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        timelineCoordinator.retryTimeline(
            owner = owner,
            repo = repo,
            number = issueNumber,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
        )
    }

    fun loadNextTimelinePage() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        timelineCoordinator.loadNextTimelinePage(
            owner = owner,
            repo = repo,
            number = issueNumber,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
        )
    }

    private fun loadTimeline(
        owner: String,
        repo: String,
        issueNumber: Int,
        isRefresh: Boolean,
    ) {
        timelineCoordinator.loadTimeline(
            owner = owner,
            repo = repo,
            number = issueNumber,
            isRefresh = isRefresh,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
        )
    }

    private fun refreshTimelineTail(
        owner: String,
        repo: String,
        issueNumber: Int,
    ) {
        timelineCoordinator.refreshTimelineTail(
            owner = owner,
            repo = repo,
            number = issueNumber,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
        )
    }

    private fun seedParticipantsFromIssue(detail: IssueDetail) {
        val participants =
            buildList {
                if (detail.author.isNotBlank()) {
                    add(SimpleUser(login = detail.author, avatarUrl = detail.authorAvatarUrl))
                }
                detail.assignees.forEach { login ->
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

    private fun loadIssue(
        owner: String,
        repo: String,
        issueNumber: Int,
        isRefresh: Boolean,
    ) {
        loadJob?.cancel()
        loadJob =
            scope.launch {
                _uiState.update {
                    it.copy(
                        isLoading = !isRefresh && it.issue == null,
                        isRefreshing = isRefresh,
                        errorMessage = null,
                    )
                }
                val result =
                    if (isRefresh) {
                        repository.withForceRefresh { repository.getIssueDetail(owner, repo, issueNumber) }
                    } else {
                        repository.getIssueDetail(owner, repo, issueNumber)
                    }
                result
                    .onSuccess { detail ->
                        seedParticipantsFromIssue(detail)
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
                            state.copy(
                                issue = detail,
                                reactionCounts = detail.reactions.toImmutableMap(),
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = GitHubErrorFormatter.classify(error),
                                snackbarError = null,
                                snackbar = null,
                            )
                        }
                    }
            }
    }

    fun updateCommentDraft(draft: String) {
        _commentDraft.value = draft
    }

    fun startReply(authorLogin: String) {
        _commentDraft.update { current -> appendReplyMention(current, authorLogin) }
        _uiState.update { state ->
            state.copy(
                commentFocusRequestId = state.commentFocusRequestId + 1,
            )
        }
    }

    fun quoteReply(body: String) {
        var appliedUpdate: QuoteReplyDraftUpdate? = null
        _commentDraft.update { current ->
            val next = appendQuoteReplyToDraft(current, body, prefixBlankWithNewlines = false)
            appliedUpdate = next
            next?.draft ?: current
        }
        val update = appliedUpdate ?: return
        _uiState.update { state ->
            state.copy(
                commentFocusRequestId = state.commentFocusRequestId + 1,
                commentCursorToStartId =
                    if (update.wasBlank) {
                        state.commentCursorToStartId + 1
                    } else {
                        state.commentCursorToStartId
                    },
            )
        }
    }

    fun openEditComment(comment: TimelineComment) =
        commentCoordinator.openEditComment(comment, _uiState.value.currentUserLogin)

    fun requestDismissEditComment() = commentCoordinator.requestDismissEditComment()

    fun keepEditingComment() = commentCoordinator.resolveEditCommentDiscard(discard = false)

    fun dismissEditComment() = commentCoordinator.resolveEditCommentDiscard(discard = true)

    fun updateEditCommentDraft(body: String) = commentCoordinator.updateEditCommentDraft(body)

    fun saveCommentEdit() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        commentCoordinator.saveCommentEdit(
            request =
                ThreadCommentMutationRequest(
                    owner = owner,
                    repo = repo,
                    isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
                ),
            callbacks =
                ThreadCommentEditCallbacks(
                    onSaved = { commentId, updatedBody, message ->
                        updateIssueCommentBodyIfMatching(
                            owner = owner,
                            repo = repo,
                            issueNumber = issueNumber,
                            update =
                                IssueCommentBodyUpdate(
                                    commentId = commentId,
                                    body = updatedBody,
                                    snackbarMessage = message,
                                ),
                        )
                    },
                    onError = { error ->
                        _uiState.update { it.copy(snackbarError = error, snackbar = null) }
                    },
                ),
        )
    }

    fun toggleCommentTaskCheckbox(
        comment: TimelineComment,
        checkboxIndex: Int,
        checked: Boolean,
    ) {
        val state = _uiState.value
        val commentId = comment.databaseId
        val commentIdStr = commentId.toString()
        val currentBody =
            state.issue
                ?.comments
                ?.firstOrNull { it.databaseId == commentId }
                ?.body
                ?: state.timelineEvents
                    .firstOrNull { it.eventType.equals("commented", ignoreCase = true) && it.id == commentIdStr }
                    ?.body
                ?: comment.body
        val targetOwner = state.owner
        val targetRepo = state.repo
        val targetNumber = state.issueNumber
        val applyCommentBody: (Long, String, GitHubError?) -> Unit = { id, body, error ->
            updateIssueCommentBodyIfMatching(
                owner = targetOwner,
                repo = targetRepo,
                issueNumber = targetNumber,
                update = IssueCommentBodyUpdate(commentId = id, body = body, snackbarError = error),
            )
        }

        commentCoordinator.toggleCommentTaskCheckbox(
            request =
                ThreadCommentTaskToggleRequest(
                    owner = targetOwner,
                    repo = targetRepo,
                    comment = comment,
                    currentUserLogin = state.currentUserLogin,
                    currentBody = currentBody,
                    checkboxIndex = checkboxIndex,
                    checked = checked,
                    isActiveThread = { matchesIssueCoordinates(targetOwner, targetRepo, targetNumber) },
                ),
            callbacks =
                ThreadCommentTaskToggleCallbacks(
                    onOptimisticBody = { id, updatedBody -> applyCommentBody(id, updatedBody, null) },
                    onConfirmedBody = { id, persistedBody -> applyCommentBody(id, persistedBody, null) },
                    onRollback = { id, error -> applyCommentBody(id, currentBody, error) },
                ),
        )
    }

    private data class IssueCommentBodyUpdate(
        val commentId: Long,
        val body: String,
        val snackbarError: GitHubError? = null,
        val snackbarMessage: UiText? = null,
    )

    private fun updateIssueCommentBodyIfMatching(
        owner: String,
        repo: String,
        issueNumber: Int,
        update: IssueCommentBodyUpdate,
    ) {
        if (!matchesIssueCoordinates(owner, repo, issueNumber)) return
        val targetIdStr = update.commentId.toString()
        timelineCoordinator.updateTimelineEvents { events ->
            events.map { event ->
                if (event.eventType.equals("commented", ignoreCase = true) && event.id == targetIdStr) {
                    event.copy(body = update.body)
                } else {
                    event
                }
            }
        }
        _uiState.update { current ->
            if (current.owner != owner || current.repo != repo || current.issueNumber != issueNumber) {
                current
            } else {
                current.copy(
                    issue =
                        current.issue?.let { existing ->
                            existing.copy(
                                comments =
                                    existing.comments.map { item ->
                                        if (item.databaseId == update.commentId) {
                                            item.copy(body = update.body)
                                        } else {
                                            item
                                        }
                                    },
                            )
                        },
                    snackbarError = update.snackbarError ?: current.snackbarError,
                    snackbar =
                        when {
                            update.snackbarError != null -> null
                            update.snackbarMessage != null -> plainSnackbar(update.snackbarMessage)
                            else -> current.snackbar
                        },
                )
            }
        }
    }

    fun requestDeleteComment(comment: TimelineComment) =
        commentCoordinator.requestDeleteComment(comment, _uiState.value.currentUserLogin)

    fun dismissDeleteComment() = commentCoordinator.dismissDeleteComment()

    fun confirmDeleteComment() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        commentCoordinator.confirmDeleteComment(
            request =
                ThreadCommentMutationRequest(
                    owner = owner,
                    repo = repo,
                    isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
                ),
            callbacks =
                ThreadCommentDeleteCallbacks(
                    onDeleted = { commentId, message ->
                        val deletedIdStr = commentId.toString()
                        timelineCoordinator.updateTimelineEvents { events ->
                            events.filterNot { event ->
                                event.eventType.equals("commented", ignoreCase = true) && event.id == deletedIdStr
                            }
                        }
                        _uiState.update { current ->
                            if (!current.matchesIssue(state)) {
                                return@update current
                            }
                            current.copy(
                                issue =
                                    current.issue?.let { existing ->
                                        existing.copy(
                                            comments = existing.comments.filterNot { it.databaseId == commentId },
                                        )
                                    },
                                snackbar = plainSnackbar(message),
                            )
                        }
                    },
                    onError = { error ->
                        _uiState.update { it.copy(snackbarError = error, snackbar = null) }
                    },
                ),
        )
    }

    fun requestMinimizeComment(comment: TimelineComment) = commentCoordinator.requestMinimizeComment(comment)

    fun dismissMinimizeComment() = commentCoordinator.dismissMinimizeComment()

    fun confirmMinimizeComment(classifier: String) {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        commentCoordinator.confirmMinimizeComment(
            classifier = classifier,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
            callbacks =
                ThreadCommentModerationCallbacks(
                    onUpdated = { moderation, message ->
                        applyIssueCommentModerationUpdate(owner, repo, issueNumber, moderation, message)
                    },
                    onError = { error ->
                        _uiState.update { it.copy(snackbarError = error, snackbar = null) }
                    },
                ),
        )
    }

    fun unminimizeComment(comment: TimelineComment) {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        commentCoordinator.unminimizeComment(
            comment = comment,
            isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
            callbacks =
                ThreadCommentModerationCallbacks(
                    onUpdated = { moderation, message ->
                        applyIssueCommentModerationUpdate(owner, repo, issueNumber, moderation, message)
                    },
                    onError = { error ->
                        _uiState.update { it.copy(snackbarError = error, snackbar = null) }
                    },
                ),
        )
    }

    private fun applyHydratedModerationStatesToIssueComments(states: Map<String, CommentModerationState>) {
        if (states.isEmpty()) return
        _uiState.update { current ->
            current.copy(
                issue =
                    current.issue?.let { existing ->
                        existing.copy(
                            comments =
                                existing.comments.map { item ->
                                    val moderation = item.nodeId.takeIf { it.isNotBlank() }?.let { states[it] }
                                    if (moderation != null) item.applyModerationState(moderation) else item
                                },
                        )
                    },
            )
        }
    }

    private fun applyIssueCommentModerationUpdate(
        owner: String,
        repo: String,
        issueNumber: Int,
        moderation: CommentModerationState,
        message: UiText,
    ) {
        if (!matchesIssueCoordinates(owner, repo, issueNumber)) return
        timelineCoordinator.updateTimelineEvents { events ->
            events.map { event ->
                if (event.eventType.equals("commented", ignoreCase = true) && event.nodeId == moderation.nodeId) {
                    event.applyModerationState(moderation)
                } else {
                    event
                }
            }
        }
        _uiState.update { current ->
            if (current.owner != owner || current.repo != repo || current.issueNumber != issueNumber) {
                current
            } else {
                current.copy(
                    issue =
                        current.issue?.let { existing ->
                            existing.copy(
                                comments =
                                    existing.comments.map { item ->
                                        if (item.nodeId == moderation.nodeId) {
                                            item.applyModerationState(moderation)
                                        } else {
                                            item
                                        }
                                    },
                            )
                        },
                    snackbar = plainSnackbar(message),
                    snackbarError = null,
                )
            }
        }
    }

    fun toggleCommentReaction(
        comment: TimelineComment,
        rawContent: String,
    ) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || comment.databaseId <= 0L) return
        val spec = computeCommentReactionToggle(comment.reactions, comment.viewerReactions, rawContent)
        val targetIdStr = comment.databaseId.toString()

        fun applyCommentReactionChange(
            change: Int,
            nextReacted: Boolean,
            snackbarError: GitHubError? = null,
        ) {
            timelineCoordinator.updateTimelineEvents { events ->
                events.map { event ->
                    if (event.eventType.equals("commented", ignoreCase = true) &&
                        (event.id == targetIdStr || event.id == comment.id)
                    ) {
                        event.withReactionDelta(spec.apiContent, change, nextReacted)
                    } else {
                        event
                    }
                }
            }
            _uiState.update { current ->
                val updatedIssue =
                    current.issue?.let { existing ->
                        existing.copy(
                            comments =
                                existing.comments.map { item ->
                                    if (item.databaseId == comment.databaseId) {
                                        item.withReactionDelta(spec.apiContent, change, nextReacted)
                                    } else {
                                        item
                                    }
                                },
                        )
                    }
                current.copy(
                    issue = updatedIssue,
                    snackbarError = snackbarError ?: current.snackbarError,
                    snackbar = if (snackbarError != null) null else current.snackbar,
                )
            }
        }

        applyCommentReactionChange(change = spec.delta, nextReacted = !spec.wasReacted)
        executeCommentReactionToggle(
            repository = repository,
            scope = scope,
            request =
                CommentReactionToggleRequest(
                    owner = state.owner,
                    repo = state.repo,
                    commentId = comment.databaseId,
                    apiContent = spec.apiContent,
                ),
            onFailure = { error ->
                applyCommentReactionChange(
                    change = -spec.delta,
                    nextReacted = spec.wasReacted,
                    snackbarError = error,
                )
            },
        )
    }

    fun openTriagePicker(kind: TriagePickerKind) {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit) return
        val owner = state.owner
        val repo = state.repo
        triageCoordinator.openPicker(
            TriagePickerOpenRequest(
                kind = kind,
                owner = owner,
                repo = repo,
                initialLabels = issue.labels.toSet(),
                initialUsers = issue.assignees.toSet(),
                initialMilestoneNumber = issue.milestoneNumber,
                isActiveRepo = { _uiState.value.let { it.owner == owner && it.repo == repo } },
            ),
        )
    }

    fun dismissTriagePicker() = triageCoordinator.dismissPicker()

    fun retryLoadTriageOptions() {
        val state = _uiState.value
        val owner = state.owner
        val repo = state.repo
        triageCoordinator.retryLoadOptions(
            owner = owner,
            repo = repo,
            isActiveRepo = { _uiState.value.let { it.owner == owner && it.repo == repo } },
        )
    }

    fun toggleTriageLabel(name: String) = triageCoordinator.toggleLabel(name)

    fun toggleTriageAssignee(login: String) = triageCoordinator.toggleUser(login)

    fun selectTriageMilestone(number: Int?) = triageCoordinator.selectMilestone(number)

    fun saveTriageSelection() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit) return
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber

        triageCoordinator.saveSelection(
            request =
                TriageSaveRequest(
                    owner = owner,
                    repo = repo,
                    number = issueNumber,
                    currentLabels = issue.labels,
                    currentAssignees = issue.assignees,
                    currentMilestone = issue.milestone,
                    currentMilestoneNumber = issue.milestoneNumber,
                    isActiveThread = { matchesIssueCoordinates(owner, repo, issueNumber) },
                ),
            callbacks =
                TriageSaveCallbacks(
                    onOptimisticLabels = { nextLabels ->
                        _uiState.update { it.copy(issue = it.issue?.copy(labels = nextLabels)) }
                    },
                    onLabelsSaved = { labels, message ->
                        _uiState.update {
                            it.copy(issue = it.issue?.copy(labels = labels), snackbar = plainSnackbar(message))
                        }
                        refreshTimelineTail(owner, repo, issueNumber)
                    },
                    onLabelsFailed = { previousLabels, error ->
                        _uiState.update {
                            it.copy(
                                issue = it.issue?.copy(labels = previousLabels),
                                snackbarError = error,
                                snackbar = null,
                            )
                        }
                    },
                    onOptimisticAssignees = { nextAssignees ->
                        _uiState.update { it.copy(issue = it.issue?.copy(assignees = nextAssignees)) }
                    },
                    onAssigneesSaved = { assignees, message ->
                        _uiState.update {
                            it.copy(issue = it.issue?.copy(assignees = assignees), snackbar = plainSnackbar(message))
                        }
                        refreshTimelineTail(owner, repo, issueNumber)
                    },
                    onAssigneesFailed = { previousAssignees, error ->
                        _uiState.update {
                            it.copy(
                                issue = it.issue?.copy(assignees = previousAssignees),
                                snackbarError = error,
                                snackbar = null,
                            )
                        }
                    },
                    onOptimisticMilestone = { title, number ->
                        _uiState.update {
                            it.copy(issue = it.issue?.copy(milestone = title, milestoneNumber = number))
                        }
                    },
                    onMilestoneSaved = { title, number, message ->
                        _uiState.update {
                            it.copy(
                                issue = it.issue?.copy(milestone = title, milestoneNumber = number),
                                snackbar = plainSnackbar(message),
                            )
                        }
                        refreshTimelineTail(owner, repo, issueNumber)
                    },
                    onMilestoneFailed = { previousTitle, previousNumber, error ->
                        _uiState.update {
                            it.copy(
                                issue = it.issue?.copy(milestone = previousTitle, milestoneNumber = previousNumber),
                                snackbarError = error,
                                snackbar = null,
                            )
                        }
                    },
                ),
        )
    }

    fun postComment() {
        val state = _uiState.value
        val body = _commentDraft.value.trim()
        if (body.isEmpty() || state.isPostingComment || state.owner.isBlank() || state.repo.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isPostingComment = true) }
            repository
                .postIssueComment(state.owner, state.repo, state.issueNumber, body)
                .onSuccess { newComment ->
                    var matched = false
                    _uiState.update { current ->
                        if (!current.matchesIssue(state)) {
                            return@update current
                        }
                        matched = true
                        val updatedIssue =
                            current.issue?.let { existing ->
                                existing.copy(comments = existing.comments + newComment)
                            }
                        current.copy(
                            issue = updatedIssue,
                            isPostingComment = false,
                            snackbar =
                                plainSnackbar(
                                    UiText.StringResource(R.string.pr_comment_posted, current.issueNumber),
                                ),
                        )
                    }
                    if (matched) {
                        _commentDraft.value = ""
                        refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                    }
                }.onFailure { error ->
                    handlePostCommentFailure(state, error)
                }
        }
    }

    private fun handlePostCommentFailure(
        state: IssueDetailUiState,
        error: Throwable,
    ) {
        if (error is OfflineActionQueuedException) {
            val queuedMessage =
                UiText.StringResource(
                    if (error.isTimeout) {
                        R.string.pr_comment_queued_timeout
                    } else {
                        R.string.pr_comment_queued_offline
                    },
                )
            var matched = false
            _uiState.update { current ->
                if (!current.matchesIssue(state)) {
                    return@update current.copy(isPostingComment = false)
                }
                matched = true
                current.copy(
                    isPostingComment = false,
                    snackbar = plainSnackbar(queuedMessage),
                    snackbarError = null,
                )
            }
            if (matched) {
                _commentDraft.value = ""
            }
        } else {
            _uiState.update {
                it.copy(
                    isPostingComment = false,
                    snackbarError = GitHubErrorFormatter.classify(error),
                    snackbar = null,
                )
            }
        }
    }

    fun addReaction(content: String) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0) return
        val apiContent = reactionKeyToApiContent(content)
        val wasReacted = apiContent in state.userReactedContents
        val delta = if (wasReacted) -1 else 1

        // Optimistic update
        _uiState.update { current ->
            val updatedCounts = current.reactionCounts.toMutableMap()
            val nextCount = (updatedCounts[apiContent] ?: 0) + delta
            if (nextCount <= 0) updatedCounts.remove(apiContent) else updatedCounts[apiContent] = nextCount
            val nextViewer =
                if (wasReacted) {
                    current.userReactedContents - apiContent
                } else {
                    current.userReactedContents + apiContent
                }
            current.copy(
                reactionCounts = updatedCounts.toImmutableMap(),
                userReactedContents = nextViewer.toImmutableSet(),
            )
        }

        scope.launch {
            repository
                .toggleIssueReaction(state.owner, state.repo, state.issueNumber, apiContent)
                .onSuccess { added ->
                    val expectedAdded = !wasReacted
                    if (added != expectedAdded) {
                        val correction = if (added) 2 else -2
                        _uiState.update { current ->
                            if (!current.matchesIssue(state)) {
                                return@update current
                            }
                            val adjusted = current.reactionCounts.toMutableMap()
                            val correctedCount = (adjusted[apiContent] ?: 0) + correction
                            if (correctedCount <=
                                0
                            ) {
                                adjusted.remove(apiContent)
                            } else {
                                adjusted[apiContent] = correctedCount
                            }
                            val nextViewer =
                                if (added) {
                                    current.userReactedContents + apiContent
                                } else {
                                    current.userReactedContents - apiContent
                                }
                            current.copy(
                                reactionCounts = adjusted.toImmutableMap(),
                                userReactedContents = nextViewer.toImmutableSet(),
                            )
                        }
                    }
                }.onFailure { error ->
                    // Revert optimistic update on failure
                    _uiState.update { current ->
                        if (!current.matchesIssue(state)) {
                            return@update current
                        }
                        val reverted = current.reactionCounts.toMutableMap()
                        val next = (reverted[apiContent] ?: 0) - delta
                        if (next <= 0) reverted.remove(apiContent) else reverted[apiContent] = next
                        val nextViewer =
                            if (wasReacted) {
                                current.userReactedContents + apiContent
                            } else {
                                current.userReactedContents - apiContent
                            }
                        current.copy(
                            reactionCounts = reverted.toImmutableMap(),
                            userReactedContents = nextViewer.toImmutableSet(),
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun openEditSheet() {
        val issue = _uiState.value.issue ?: return
        if (!issue.viewerCanEdit) return
        editInitialTitle.value = issue.title
        editInitialBody.value = issue.body
        _editTitleDraft.value = issue.title
        _editBodyDraft.value = issue.body
        _uiState.update {
            it.copy(
                isEditSheetOpen = true,
                showEditIssueDiscardDialog = false,
            )
        }
    }

    fun requestDismissEditSheet() {
        val state = _uiState.value
        if (!state.isEditSheetOpen || state.isSavingEdit) return
        if (_editTitleDraft.value != editInitialTitle.value ||
            _editBodyDraft.value != editInitialBody.value
        ) {
            _uiState.update { it.copy(showEditIssueDiscardDialog = true) }
        } else {
            dismissEditSheet()
        }
    }

    fun keepEditingIssue() {
        _uiState.update { it.copy(showEditIssueDiscardDialog = false) }
    }

    fun dismissEditSheet() {
        if (_uiState.value.isSavingEdit) return
        _uiState.update {
            it.copy(
                isEditSheetOpen = false,
                showEditIssueDiscardDialog = false,
            )
        }
        _editTitleDraft.value = ""
        _editBodyDraft.value = ""
        editInitialTitle.value = ""
        editInitialBody.value = ""
    }

    fun updateEditTitle(title: String) {
        _editTitleDraft.value = title
    }

    fun updateEditBody(body: String) {
        _editBodyDraft.value = body
    }

    fun saveIssueEdit() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit) return
        val title = _editTitleDraft.value.trim()
        val body = _editBodyDraft.value
        if (title.isEmpty() || state.isSavingEdit || state.owner.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isSavingEdit = true, showEditIssueDiscardDialog = false) }
            repository
                .updateIssue(
                    owner = state.owner,
                    repo = state.repo,
                    number = state.issueNumber,
                    title = title,
                    body = body,
                ).onSuccess { updated ->
                    var matched = false
                    _uiState.update { current ->
                        if (!current.matchesIssue(state)) {
                            return@update current
                        }
                        matched = true
                        val merged =
                            updated.copy(
                                comments = updated.comments.ifEmpty { current.issue?.comments.orEmpty() },
                                reactions = updated.reactions.ifEmpty { current.reactionCounts },
                                viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                            )
                        current.copy(
                            issue = merged,
                            isSavingEdit = false,
                            isEditSheetOpen = false,
                            showEditIssueDiscardDialog = false,
                            snackbar =
                                plainSnackbar(
                                    UiText.StringResource(R.string.pr_issue_updated, current.issueNumber),
                                ),
                        )
                    }
                    if (matched) {
                        _editTitleDraft.value = ""
                        _editBodyDraft.value = ""
                        editInitialTitle.value = ""
                        editInitialBody.value = ""
                    }
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSavingEdit = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun toggleIssueTaskCheckbox(
        checkboxIndex: Int,
        checked: Boolean,
    ) {
        val state = _uiState.value
        val issue = state.issue
        val canToggle =
            issue != null &&
                issue.viewerCanEdit &&
                state.owner.isNotBlank() &&
                state.repo.isNotBlank() &&
                !isTogglingIssueTaskCheckbox &&
                !state.isSavingEdit
        if (!canToggle) return

        val previousBody = issue.body
        val updatedBody = toggleMarkdownTaskCheckbox(previousBody, checkboxIndex, checked)
        if (updatedBody == previousBody) return

        val targetOwner = state.owner
        val targetRepo = state.repo
        val targetNumber = state.issueNumber
        isTogglingIssueTaskCheckbox = true
        _uiState.update { current ->
            if (current.owner == targetOwner && current.repo == targetRepo && current.issueNumber == targetNumber) {
                current.copy(issue = current.issue?.copy(body = updatedBody))
            } else {
                current
            }
        }

        scope.launch {
            try {
                repository
                    .updateIssue(
                        owner = targetOwner,
                        repo = targetRepo,
                        number = targetNumber,
                        body = updatedBody,
                    ).onSuccess { updated ->
                        _uiState.update { current ->
                            if (current.owner == targetOwner &&
                                current.repo == targetRepo &&
                                current.issueNumber == targetNumber
                            ) {
                                val merged =
                                    updated.copy(
                                        comments = updated.comments.ifEmpty { current.issue?.comments.orEmpty() },
                                        reactions = updated.reactions.ifEmpty { current.reactionCounts },
                                        viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                                    )
                                current.copy(issue = merged)
                            } else {
                                current
                            }
                        }
                    }.onFailure { error ->
                        _uiState.update { current ->
                            if (current.owner == targetOwner &&
                                current.repo == targetRepo &&
                                current.issueNumber == targetNumber
                            ) {
                                current.copy(
                                    issue = current.issue?.copy(body = previousBody),
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            } else {
                                current
                            }
                        }
                    }
            } finally {
                isTogglingIssueTaskCheckbox = false
            }
        }
    }

    fun toggleIssueState(stateReason: String? = null) {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit || state.isUpdatingState) return

        val nextState = if (state.isOpen) "closed" else "open"
        val effectiveReason = if (nextState == "closed") stateReason else null
        val mutationVersion = ++stateMutationVersion
        scope.launch {
            _uiState.update { it.copy(isUpdatingState = true) }
            repository
                .updateIssue(
                    owner = state.owner,
                    repo = state.repo,
                    number = state.issueNumber,
                    state = nextState,
                    stateReason = effectiveReason,
                ).onSuccess { updated ->
                    val stillSameIssue =
                        _uiState.value.let {
                            it.owner == state.owner && it.repo == state.repo && it.issueNumber == state.issueNumber
                        }
                    if (!stillSameIssue) return@onSuccess
                    _uiState.update { current ->
                        val merged =
                            updated.copy(
                                comments = updated.comments.ifEmpty { issue.comments },
                                reactions = updated.reactions.ifEmpty { current.reactionCounts },
                                viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                            )
                        val resId =
                            when {
                                nextState == "closed" && effectiveReason == "not_planned" ->
                                    R.string.pr_issue_closed_not_planned
                                nextState == "closed" && effectiveReason == "completed" ->
                                    R.string.pr_issue_closed_completed
                                nextState == "closed" && effectiveReason == "duplicate" ->
                                    R.string.pr_issue_closed_duplicate
                                nextState == "closed" ->
                                    R.string.pr_issue_closed_number
                                else ->
                                    R.string.pr_issue_reopened_number
                            }
                        val message = UiText.StringResource(resId, current.issueNumber)
                        val snackbar =
                            if (nextState == "closed") {
                                snackbarController.withUndo(
                                    message = message,
                                    undoAction =
                                        IssueSnackbarUndoAction.ReopenIssue(
                                            owner = state.owner,
                                            repo = state.repo,
                                            issueNumber = state.issueNumber,
                                            mutationVersion = mutationVersion,
                                        ),
                                )
                            } else {
                                plainSnackbar(message)
                            }
                        current.copy(
                            issue = merged,
                            isUpdatingState = false,
                            snackbar = snackbar,
                            snackbarError = null,
                        )
                    }
                    refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                }.onFailure { error ->
                    val stillSameIssue =
                        _uiState.value.let {
                            it.owner == state.owner && it.repo == state.repo && it.issueNumber == state.issueNumber
                        }
                    if (!stillSameIssue) return@onFailure
                    _uiState.update {
                        it.copy(
                            isUpdatingState = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun performSnackbarUndo(action: IssueSnackbarUndoAction) {
        when (action) {
            is IssueSnackbarUndoAction.ReopenIssue -> reopenIssueFromUndo(action)
        }
    }

    private fun reopenIssueFromUndo(action: IssueSnackbarUndoAction.ReopenIssue) {
        val state = _uiState.value
        val issue = state.issue
        val canReopen =
            state.owner == action.owner &&
                state.repo == action.repo &&
                state.issueNumber == action.issueNumber &&
                action.mutationVersion == stateMutationVersion &&
                issue != null &&
                issue.viewerCanEdit &&
                !state.isUpdatingState &&
                !state.isOpen
        if (!canReopen) return

        stateMutationVersion++
        scope.launch {
            _uiState.update { it.copy(isUpdatingState = true) }
            repository
                .updateIssue(
                    owner = action.owner,
                    repo = action.repo,
                    number = action.issueNumber,
                    state = "open",
                    stateReason = null,
                ).onSuccess { updated ->
                    val stillSameIssue =
                        _uiState.value.let {
                            it.owner == action.owner && it.repo == action.repo && it.issueNumber == action.issueNumber
                        }
                    if (!stillSameIssue) return@onSuccess
                    _uiState.update { current ->
                        val merged =
                            updated.copy(
                                comments = updated.comments.ifEmpty { issue.comments },
                                reactions = updated.reactions.ifEmpty { current.reactionCounts },
                                viewerCanEdit = updated.viewerCanEdit || issue.viewerCanEdit,
                            )
                        current.copy(
                            issue = merged,
                            isUpdatingState = false,
                            snackbar =
                                plainSnackbar(
                                    UiText.StringResource(R.string.pr_issue_reopened_number, current.issueNumber),
                                ),
                            snackbarError = null,
                        )
                    }
                    refreshTimelineTail(action.owner, action.repo, action.issueNumber)
                }.onFailure { error ->
                    val stillSameIssue =
                        _uiState.value.let {
                            it.owner == action.owner && it.repo == action.repo && it.issueNumber == action.issueNumber
                        }
                    if (!stillSameIssue) return@onFailure
                    _uiState.update {
                        it.copy(
                            isUpdatingState = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun openLockDialog() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!canOpenLockDialog(issue.viewerCanEdit, issue.locked, state.isUpdatingLock)) return
        _uiState.update { it.copy(isLockDialogOpen = true) }
    }

    fun dismissLockDialog() {
        if (!canDismissLockDialog(_uiState.value.isUpdatingLock)) return
        _uiState.update { it.copy(isLockDialogOpen = false) }
    }

    fun lockIssue(reason: String?) {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit || state.isUpdatingLock || state.owner.isBlank() || state.repo.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isUpdatingLock = true) }
            repository
                .lockIssue(state.owner, state.repo, state.issueNumber, lockReason = reason)
                .onSuccess {
                    val isSameIssue =
                        _uiState.value.let {
                            it.owner == state.owner && it.repo == state.repo && it.issueNumber == state.issueNumber
                        }
                    if (!isSameIssue) return@onSuccess
                    _uiState.update { current ->
                        current.copy(
                            issue = current.issue?.copy(locked = true, activeLockReason = reason),
                            isUpdatingLock = false,
                            isLockDialogOpen = false,
                            snackbar =
                                plainSnackbar(
                                    UiText.StringResource(
                                        R.string.pr_issue_conversation_locked,
                                        current.issueNumber,
                                    ),
                                ),
                        )
                    }
                    loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
                    refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingLock = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun unlockIssue() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit || state.isUpdatingLock || state.owner.isBlank() || state.repo.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isUpdatingLock = true) }
            repository
                .unlockIssue(state.owner, state.repo, state.issueNumber)
                .onSuccess {
                    val isSameIssue =
                        _uiState.value.let {
                            it.owner == state.owner && it.repo == state.repo && it.issueNumber == state.issueNumber
                        }
                    if (!isSameIssue) return@onSuccess
                    _uiState.update { current ->
                        current.copy(
                            issue = current.issue?.copy(locked = false, activeLockReason = null),
                            isUpdatingLock = false,
                            snackbar =
                                plainSnackbar(
                                    UiText.StringResource(
                                        R.string.pr_issue_conversation_unlocked,
                                        current.issueNumber,
                                    ),
                                ),
                        )
                    }
                    loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
                    refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingLock = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun pinIssue() {
        updateIssuePinState(pin = true)
    }

    fun unpinIssue() {
        updateIssuePinState(pin = false)
    }

    private fun updateIssuePinState(pin: Boolean) {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!canMutateIssue(state, issue) || state.isUpdatingPin) return

        scope.launch {
            _uiState.update { it.copy(isUpdatingPin = true) }
            val issueNodeId = issue.nodeId.ifBlank { null }
            val result =
                if (pin) {
                    repository.pinIssue(state.owner, state.repo, state.issueNumber, issueNodeId = issueNodeId)
                } else {
                    repository.unpinIssue(state.owner, state.repo, state.issueNumber, issueNodeId = issueNodeId)
                }
            result
                .onSuccess {
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onSuccess
                    val messageRes = if (pin) R.string.pr_issue_pinned else R.string.pr_issue_unpinned
                    _uiState.update { current ->
                        current.copy(
                            issue = current.issue?.copy(isPinned = pin),
                            isUpdatingPin = false,
                            snackbar = plainSnackbar(UiText.StringResource(messageRes, current.issueNumber)),
                        )
                    }
                    loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
                    refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                }.onFailure { error ->
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onFailure
                    _uiState.update {
                        it.copy(
                            isUpdatingPin = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun openTransferSheet() {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!canTransferIssue(state, issue)) return
        _uiState.update {
            it.copy(
                isTransferSheetOpen = true,
                transferReposError = null,
                selectedTransferRepoId = null,
                transferCreateMissingLabels = true,
            )
        }
        loadTransferableRepos()
    }

    fun loadTransferableRepos() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.isLoadingTransferRepos) return

        scope.launch {
            _uiState.update { it.copy(isLoadingTransferRepos = true, transferReposError = null) }
            repository
                .getTransferableRepos(owner = state.owner, currentRepo = state.repo)
                .onSuccess { repos ->
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onSuccess
                    _uiState.update { current ->
                        val retainedSelection =
                            current.selectedTransferRepoId?.takeIf { id -> repos.any { it.id == id } }
                        current.copy(
                            transferableRepos = repos.toImmutableList(),
                            selectedTransferRepoId = retainedSelection,
                            isLoadingTransferRepos = false,
                            transferReposError = null,
                        )
                    }
                }.onFailure { error ->
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onFailure
                    _uiState.update {
                        it.copy(
                            isLoadingTransferRepos = false,
                            transferReposError = GitHubErrorFormatter.classify(error),
                        )
                    }
                }
        }
    }

    fun dismissTransferSheet() {
        if (_uiState.value.isTransferring) return
        _uiState.update {
            it.copy(
                isTransferSheetOpen = false,
                transferReposError = null,
                selectedTransferRepoId = null,
            )
        }
    }

    fun selectTransferRepo(repoId: String) {
        _uiState.update { it.copy(selectedTransferRepoId = repoId) }
    }

    fun setTransferCreateMissingLabels(enabled: Boolean) {
        _uiState.update { it.copy(transferCreateMissingLabels = enabled) }
    }

    fun confirmTransferIssue() {
        val state = _uiState.value
        val issue = state.issue ?: return
        val targetRepoId = state.selectedTransferRepoId
        if (targetRepoId == null || !canTransferIssue(state, issue) || state.isTransferring) {
            return
        }

        scope.launch {
            _uiState.update { it.copy(isTransferring = true) }
            repository
                .transferIssue(
                    owner = state.owner,
                    repo = state.repo,
                    number = state.issueNumber,
                    issueNodeId = issue.nodeId.ifBlank { null },
                    targetRepositoryId = targetRepoId,
                    createLabelsIfMissing = state.transferCreateMissingLabels,
                ).onSuccess { transferred ->
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onSuccess
                    _uiState.update {
                        it.copy(
                            isTransferring = false,
                            isTransferSheetOpen = false,
                            transferredIssue = transferred,
                        )
                    }
                }.onFailure { error ->
                    if (!matchesIssueCoordinates(state.owner, state.repo, state.issueNumber)) return@onFailure
                    _uiState.update {
                        it.copy(
                            isTransferring = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun consumeTransferredIssue() {
        _uiState.update { it.copy(transferredIssue = null) }
    }

    private fun canMutateIssue(
        state: IssueDetailUiState,
        issue: IssueDetail,
    ): Boolean = issue.viewerCanEdit && state.owner.isNotBlank() && state.repo.isNotBlank()

    private fun canTransferIssue(
        state: IssueDetailUiState,
        issue: IssueDetail,
    ): Boolean = canMutateIssue(state, issue) && state.isOpen && !issue.isPullRequest

    fun clearSnackbar(expectedId: Long? = null) {
        _uiState.update { current ->
            current.copy(snackbar = current.snackbar.clearIfMatching(expectedId), snackbarError = null)
        }
    }

    private fun matchesIssueCoordinates(
        owner: String,
        repo: String,
        issueNumber: Int,
    ): Boolean = _uiState.value.let { it.owner == owner && it.repo == repo && it.issueNumber == issueNumber }

    private fun IssueDetailUiState.matchesIssue(target: IssueDetailUiState): Boolean =
        owner == target.owner && repo == target.repo && issueNumber == target.issueNumber

    companion object {
        internal fun createForTest(
            repository: LitHubRepository,
            authRepository: AuthRepository,
            scope: CoroutineScope,
        ): IssueDetailViewModel =
            IssueDetailViewModel(
                repository = repository,
                authRepository = authRepository,
                externalScope = scope,
            )
    }
}
