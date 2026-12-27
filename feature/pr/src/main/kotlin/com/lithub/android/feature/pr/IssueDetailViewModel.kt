package com.lithub.android.feature.pr

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.toggleMarkdownTaskCheckbox
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.IssueDetail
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
    // A7: Lock / unlock conversation
    val isLockDialogOpen: Boolean = false,
    val isUpdatingLock: Boolean = false,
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
    val snackbar: DetailSnackbarState<IssueSnackbarUndoAction>? = null,
    val snackbarError: GitHubError? = null,
) {
    val snackbarMessage: String?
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

    private val _editCommentDraft = MutableStateFlow("")
    val editCommentDraft: StateFlow<String> = _editCommentDraft.asStateFlow()

    private val editCommentInitialDraft = MutableStateFlow("")

    private val draftSharingStarted: SharingStarted =
        if (externalScope != null) {
            SharingStarted.Eagerly
        } else {
            SharingStarted.WhileSubscribed(5_000)
        }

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

    val hasUnsavedCommentEdit: StateFlow<Boolean> =
        combine(
            _uiState.map { it.editingCommentId }.distinctUntilChanged(),
            _editCommentDraft,
            editCommentInitialDraft,
        ) { editingId, draft, initial ->
            editingId != null && draft != initial
        }.distinctUntilChanged()
            .stateIn(
                scope = scope,
                started = draftSharingStarted,
                initialValue = false,
            )

    private val _savedReplies = MutableStateFlow<List<SavedReply>>(emptyList())
    val savedReplies: StateFlow<List<SavedReply>> = _savedReplies.asStateFlow()

    private val autocompleteController =
        ComposerAutocompleteController(
            repository = repository,
            scope = scope,
        )
    val composerAutocomplete: StateFlow<ComposerAutocompleteUiState> = autocompleteController.state

    private var loadJob: Job? = null
    private var timelineJob: Job? = null
    private var loadMoreTimelineJob: Job? = null
    private var reactionsJob: Job? = null
    private var triageLoadJob: Job? = null
    private var trackedJob: Job? = null
    private var subscriptionJob: Job? = null
    private var latestOfflineActions: List<OfflinePendingAction> = emptyList()
    private var isTogglingIssueTaskCheckbox = false
    private val togglingCommentTaskIds = mutableSetOf<Long>()
    private var snackbarCounter: Long = 0L
    private var stateMutationVersion: Long = 0L
    private var subscriptionMutationVersion: Long = 0L

    private fun plainSnackbar(message: String): DetailSnackbarState<IssueSnackbarUndoAction> =
        DetailSnackbarState(id = ++snackbarCounter, message = message)

    init {
        scope.launch {
            authRepository.authState.collect { auth ->
                val login = (auth as? AuthState.SignedIn)?.user?.login
                if (login == null) {
                    subscriptionJob?.cancel()
                    subscriptionMutationVersion++
                    _uiState.update {
                        it.copy(
                            currentUserLogin = null,
                            subscriptionState = null,
                            viewerCanSubscribe = false,
                            isUpdatingSubscription = false,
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
        autocompleteController.onTriggerChanged(kind, query)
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
            subscriptionMutationVersion++
            loadJob?.cancel()
            timelineJob?.cancel()
            loadMoreTimelineJob?.cancel()
            reactionsJob?.cancel()
            triageLoadJob?.cancel()
            trackedJob?.cancel()
            subscriptionJob?.cancel()
            isTogglingIssueTaskCheckbox = false
            togglingCommentTaskIds.clear()
            val sameRepo = current.owner == owner && current.repo == repo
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
                    activeTriagePicker = null,
                    isLoadingTriageOptions = false,
                    triageLoadError = null,
                    isSavingTriage = false,
                    repoLabels = if (sameRepo) it.repoLabels else persistentListOf(),
                    repoAssignees = if (sameRepo) it.repoAssignees else persistentListOf(),
                    repoMilestones = if (sameRepo) it.repoMilestones else persistentListOf(),
                    triageSelectedLabels = persistentSetOf(),
                    triageSelectedAssignees = persistentSetOf(),
                    triageSelectedMilestoneNumber = null,
                    editingCommentId = null,
                    showEditCommentDiscardDialog = false,
                    isSavingCommentEdit = false,
                    deletingCommentId = null,
                    isDeletingComment = false,
                    isLockDialogOpen = false,
                    isUpdatingLock = false,
                    timelineEvents = persistentListOf(),
                    isLoadingTimeline = false,
                    timelineCurrentPage = 0,
                    timelineLastPage = null,
                    timelineHasMore = false,
                    isLoadingMoreTimeline = false,
                    timelineError = null,
                    timelineLoadMoreError = null,
                    isTracked = false,
                    subscriptionState = null,
                    viewerCanSubscribe = false,
                    isUpdatingSubscription = false,
                    snackbar = null,
                    snackbarError = null,
                )
            }
            _commentDraft.value = ""
            _editTitleDraft.value = ""
            _editBodyDraft.value = ""
            editInitialTitle.value = ""
            editInitialBody.value = ""
            _editCommentDraft.value = ""
            editCommentInitialDraft.value = ""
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
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0) return
        viewModelScope.launch {
            val key =
                TrackedItemKey(
                    owner = state.owner,
                    repo = state.repo,
                    number = state.issueNumber,
                    isPullRequest = false,
                )
            val nowTracked = repository.toggleManualTrackedItem(key)
            _uiState.update {
                it.copy(
                    isTracked = nowTracked,
                    snackbar =
                        plainSnackbar(
                            if (nowTracked) {
                                "Tracking #${state.issueNumber}"
                            } else {
                                "Stopped tracking #${state.issueNumber}"
                            },
                        ),
                )
            }
        }
    }

    fun toggleSubscription() {
        val state = _uiState.value
        val nodeId = state.issue?.nodeId?.takeIf { it.isNotBlank() } ?: return
        if (!state.canToggleSubscription || state.isUpdatingSubscription) return
        val previousState = state.subscriptionState
        val targetState = nextThreadSubscriptionState(previousState)
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber
        subscriptionMutationVersion++
        val mutationVersion = subscriptionMutationVersion
        _uiState.update {
            it.copy(
                subscriptionState = targetState,
                isUpdatingSubscription = true,
            )
        }
        scope.launch {
            repository
                .updateThreadSubscription(subscribableId = nodeId, state = targetState)
                .onSuccess { confirmedState ->
                    _uiState.update { current ->
                        val isCurrent =
                            current.owner == owner &&
                                current.repo == repo &&
                                current.issueNumber == issueNumber &&
                                subscriptionMutationVersion == mutationVersion
                        if (isCurrent) {
                            current.copy(
                                subscriptionState = confirmedState,
                                isUpdatingSubscription = false,
                                snackbar = plainSnackbar(threadSubscriptionSnackbarMessage(confirmedState)),
                                snackbarError = null,
                            )
                        } else {
                            current
                        }
                    }
                }.onFailure { error ->
                    _uiState.update { current ->
                        val isCurrent =
                            current.owner == owner &&
                                current.repo == repo &&
                                current.issueNumber == issueNumber &&
                                subscriptionMutationVersion == mutationVersion
                        if (isCurrent) {
                            current.copy(
                                subscriptionState = previousState,
                                isUpdatingSubscription = false,
                                snackbar = null,
                                snackbarError = GitHubErrorFormatter.classify(error),
                            )
                        } else {
                            current
                        }
                    }
                }
        }
    }

    private fun loadThreadSubscription(
        owner: String,
        repo: String,
        issueNumber: Int,
    ) {
        subscriptionJob?.cancel()
        if (authRepository.authState.value !is AuthState.SignedIn) return
        val capturedVersion = subscriptionMutationVersion
        subscriptionJob =
            scope.launch {
                val result =
                    runCatching {
                        repository.getThreadSubscription(owner, repo, issueNumber, isPullRequest = false)
                    }.fold(
                        onSuccess = { it },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            Result.failure(error)
                        },
                    )
                result.onSuccess { status ->
                    _uiState.update { state ->
                        val isCurrent =
                            state.owner == owner &&
                                state.repo == repo &&
                                state.issueNumber == issueNumber &&
                                subscriptionMutationVersion == capturedVersion
                        if (isCurrent) {
                            state.copy(
                                subscriptionState = status.state,
                                viewerCanSubscribe = status.viewerCanSubscribe,
                            )
                        } else {
                            state
                        }
                    }
                }
            }
    }

    fun refresh() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0 || state.isRefreshing) return
        loadIssue(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadTimeline(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadReactions(state.owner, state.repo, state.issueNumber, isRefresh = true)
        loadThreadSubscription(state.owner, state.repo, state.issueNumber)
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
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0 || state.isLoadingTimeline) return
        loadTimeline(state.owner, state.repo, state.issueNumber, isRefresh = false)
    }

    fun loadNextTimelinePage() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || state.issueNumber <= 0) return
        if (!state.timelineHasMore || state.isLoadingTimeline || state.isLoadingMoreTimeline) return
        val nextPage = state.timelineCurrentPage.coerceAtLeast(1) + 1
        val owner = state.owner
        val repo = state.repo
        val issueNumber = state.issueNumber

        loadMoreTimelineJob?.cancel()
        loadMoreTimelineJob =
            scope.launch {
                _uiState.update { it.copy(isLoadingMoreTimeline = true, timelineLoadMoreError = null) }
                repository
                    .getIssueTimelinePaged(owner, repo, issueNumber, page = nextPage)
                    .onSuccess { pageResult ->
                        seedParticipantsFromTimeline(pageResult.items)
                        _uiState.update { current ->
                            if (current.owner != owner || current.repo != repo || current.issueNumber != issueNumber) {
                                return@update current
                            }
                            current.copy(
                                timelineEvents =
                                    mergeTimelineEvents(
                                        current.timelineEvents,
                                        pageResult.items,
                                    ).toImmutableList(),
                                timelineCurrentPage = pageResult.page,
                                timelineLastPage = pageResult.lastPage ?: current.timelineLastPage,
                                timelineHasMore = pageResult.hasNextPage,
                                isLoadingMoreTimeline = false,
                                timelineLoadMoreError = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { current ->
                            if (current.owner != owner || current.repo != repo || current.issueNumber != issueNumber) {
                                return@update current
                            }
                            current.copy(
                                isLoadingMoreTimeline = false,
                                timelineLoadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
    }

    private fun loadTimeline(
        owner: String,
        repo: String,
        issueNumber: Int,
        isRefresh: Boolean,
    ) {
        timelineJob?.cancel()
        loadMoreTimelineJob?.cancel()
        timelineJob =
            scope.launch {
                _uiState.update {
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
                            repository.getIssueTimelinePaged(
                                owner,
                                repo,
                                issueNumber,
                                page = 1,
                            )
                        }
                    } else {
                        repository.getIssueTimelinePaged(owner, repo, issueNumber, page = 1)
                    }
                result
                    .onSuccess { pageResult ->
                        seedParticipantsFromTimeline(pageResult.items)
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
                            state.copy(
                                timelineEvents = pageResult.items.toImmutableList(),
                                isLoadingTimeline = false,
                                timelineCurrentPage = pageResult.page,
                                timelineLastPage = pageResult.lastPage,
                                timelineHasMore = pageResult.hasNextPage,
                                isLoadingMoreTimeline = false,
                                timelineError = null,
                                timelineLoadMoreError = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
                            state.copy(
                                isLoadingTimeline = false,
                                timelineError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
    }

    private fun refreshTimelineTail(
        owner: String,
        repo: String,
        issueNumber: Int,
    ) {
        val current = _uiState.value
        val targetPage = resolveTimelineTailTargetPage(current.timelineCurrentPage, current.timelineLastPage)
        timelineJob?.cancel()
        timelineJob =
            scope.launch {
                fetchTimelineTailPage(repository, owner, repo, issueNumber, targetPage)
                    .onSuccess { pageResult ->
                        seedParticipantsFromTimeline(pageResult.items)
                        _uiState.update { state ->
                            if (state.owner != owner || state.repo != repo || state.issueNumber != issueNumber) {
                                return@update state
                            }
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
                                timelineEvents = merged.timelineEvents.toImmutableList(),
                                timelineCurrentPage = merged.timelineCurrentPage,
                                timelineLastPage = merged.timelineLastPage,
                                timelineHasMore = merged.timelineHasMore,
                            )
                        }
                    }
            }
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
                                errorMessage =
                                    if (state.issue == null) {
                                        GitHubErrorFormatter.classify(error)
                                    } else {
                                        null
                                    },
                                snackbarError =
                                    if (state.issue != null) {
                                        GitHubErrorFormatter.classify(error)
                                    } else {
                                        null
                                    },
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
        val quote = formatQuoteReply(body)
        if (quote.isEmpty()) return
        var wasBlank = false
        _commentDraft.update { current ->
            wasBlank = current.isBlank()
            if (wasBlank) {
                quote
            } else {
                "${current.trimEnd()}\n\n$quote"
            }
        }
        _uiState.update { state ->
            state.copy(
                commentFocusRequestId = state.commentFocusRequestId + 1,
                commentCursorToStartId =
                    if (wasBlank) {
                        state.commentCursorToStartId + 1
                    } else {
                        state.commentCursorToStartId
                    },
            )
        }
    }

    fun openEditComment(comment: TimelineComment) {
        val currentLogin = _uiState.value.currentUserLogin
        if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentLogin, ignoreCase = true)) return
        editCommentInitialDraft.value = comment.body
        _editCommentDraft.value = comment.body
        _uiState.update {
            it.copy(
                editingCommentId = comment.databaseId,
                showEditCommentDiscardDialog = false,
                isSavingCommentEdit = false,
            )
        }
    }

    fun requestDismissEditComment() {
        val state = _uiState.value
        if (state.editingCommentId == null || state.isSavingCommentEdit) return
        if (_editCommentDraft.value != editCommentInitialDraft.value) {
            _uiState.update { it.copy(showEditCommentDiscardDialog = true) }
        } else {
            dismissEditComment()
        }
    }

    fun keepEditingComment() {
        _uiState.update { it.copy(showEditCommentDiscardDialog = false) }
    }

    fun dismissEditComment() {
        if (_uiState.value.isSavingCommentEdit) return
        _uiState.update {
            it.copy(
                editingCommentId = null,
                showEditCommentDiscardDialog = false,
                isSavingCommentEdit = false,
            )
        }
        _editCommentDraft.value = ""
        editCommentInitialDraft.value = ""
    }

    fun updateEditCommentDraft(body: String) {
        _editCommentDraft.value = body
    }

    fun saveCommentEdit() {
        val state = _uiState.value
        val commentId = state.editingCommentId ?: return
        val body = _editCommentDraft.value.trim()
        if (body.isEmpty() || state.isSavingCommentEdit || state.owner.isBlank() || state.repo.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isSavingCommentEdit = true, showEditCommentDiscardDialog = false) }
            repository
                .updateIssueComment(state.owner, state.repo, commentId, body)
                .onSuccess { updated ->
                    var matched = false
                    _uiState.update { current ->
                        if (!current.matchesIssue(state)) {
                            return@update current
                        }
                        matched = true
                        val updatedIssue =
                            current.issue?.let { existing ->
                                existing.copy(
                                    comments =
                                        existing.comments.map { item ->
                                            if (item.databaseId == commentId) {
                                                item.copy(body = updated.body)
                                            } else {
                                                item
                                            }
                                        },
                                )
                            }
                        val editedIdStr = commentId.toString()
                        val updatedTimeline =
                            current.timelineEvents
                                .map { event ->
                                    if (event.eventType.equals("commented", ignoreCase = true) &&
                                        event.id == editedIdStr
                                    ) {
                                        event.copy(body = updated.body)
                                    } else {
                                        event
                                    }
                                }.toImmutableList()
                        current.copy(
                            issue = updatedIssue,
                            timelineEvents = updatedTimeline,
                            editingCommentId = null,
                            showEditCommentDiscardDialog = false,
                            isSavingCommentEdit = false,
                            snackbar = plainSnackbar("Comment updated"),
                        )
                    }
                    if (matched) {
                        _editCommentDraft.value = ""
                        editCommentInitialDraft.value = ""
                    }
                }.onFailure { error ->
                    _uiState.update {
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
        val state = _uiState.value
        val commentId = comment.databaseId
        val canToggle =
            commentId > 0L &&
                comment.authorLogin.equals(state.currentUserLogin, ignoreCase = true) &&
                state.owner.isNotBlank() &&
                state.repo.isNotBlank() &&
                commentId !in togglingCommentTaskIds
        if (!canToggle) return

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
        val updatedBody = toggleMarkdownTaskCheckbox(currentBody, checkboxIndex, checked)
        if (updatedBody == currentBody) return

        val targetOwner = state.owner
        val targetRepo = state.repo
        val targetNumber = state.issueNumber
        togglingCommentTaskIds.add(commentId)
        updateIssueCommentBodyIfMatching(targetOwner, targetRepo, targetNumber, commentId, updatedBody)

        scope.launch {
            try {
                repository
                    .updateIssueComment(targetOwner, targetRepo, commentId, updatedBody)
                    .onSuccess { updated ->
                        updateIssueCommentBodyIfMatching(
                            targetOwner,
                            targetRepo,
                            targetNumber,
                            commentId,
                            updated.body,
                        )
                    }.onFailure { error ->
                        updateIssueCommentBodyIfMatching(
                            owner = targetOwner,
                            repo = targetRepo,
                            issueNumber = targetNumber,
                            commentId = commentId,
                            body = currentBody,
                            snackbarError = GitHubErrorFormatter.classify(error),
                        )
                    }
            } finally {
                togglingCommentTaskIds.remove(commentId)
            }
        }
    }

    private fun updateIssueCommentBodyIfMatching(
        owner: String,
        repo: String,
        issueNumber: Int,
        commentId: Long,
        body: String,
        snackbarError: GitHubError? = null,
    ) {
        _uiState.update { current ->
            if (current.owner != owner || current.repo != repo || current.issueNumber != issueNumber) {
                current
            } else {
                val targetIdStr = commentId.toString()
                current.copy(
                    issue =
                        current.issue?.let { existing ->
                            existing.copy(
                                comments =
                                    existing.comments.map { item ->
                                        if (item.databaseId == commentId) item.copy(body = body) else item
                                    },
                            )
                        },
                    timelineEvents =
                        current.timelineEvents
                            .map { event ->
                                if (event.eventType.equals("commented", ignoreCase = true) && event.id == targetIdStr) {
                                    event.copy(body = body)
                                } else {
                                    event
                                }
                            }.toImmutableList(),
                    snackbarError = snackbarError ?: current.snackbarError,
                    snackbar = if (snackbarError != null) null else current.snackbar,
                )
            }
        }
    }

    fun requestDeleteComment(comment: TimelineComment) {
        val currentLogin = _uiState.value.currentUserLogin
        if (comment.databaseId <= 0L || !comment.authorLogin.equals(currentLogin, ignoreCase = true)) return
        _uiState.update {
            it.copy(
                deletingCommentId = comment.databaseId,
                isDeletingComment = false,
            )
        }
    }

    fun dismissDeleteComment() {
        _uiState.update {
            it.copy(
                deletingCommentId = null,
                isDeletingComment = false,
            )
        }
    }

    fun confirmDeleteComment() {
        val state = _uiState.value
        val commentId = state.deletingCommentId ?: return
        if (state.isDeletingComment || state.owner.isBlank() || state.repo.isBlank()) return

        scope.launch {
            _uiState.update { it.copy(isDeletingComment = true) }
            repository
                .deleteIssueComment(state.owner, state.repo, commentId)
                .onSuccess {
                    _uiState.update { current ->
                        if (!current.matchesIssue(state)) {
                            return@update current
                        }
                        val updatedIssue =
                            current.issue?.let { existing ->
                                existing.copy(
                                    comments = existing.comments.filterNot { it.databaseId == commentId },
                                )
                            }
                        val deletedIdStr = commentId.toString()
                        val updatedTimeline =
                            current.timelineEvents
                                .filterNot { event ->
                                    event.eventType.equals("commented", ignoreCase = true) && event.id == deletedIdStr
                                }.toImmutableList()
                        current.copy(
                            issue = updatedIssue,
                            timelineEvents = updatedTimeline,
                            deletingCommentId = null,
                            isDeletingComment = false,
                            snackbar = plainSnackbar("Comment deleted"),
                        )
                    }
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isDeletingComment = false,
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
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank() || comment.databaseId <= 0L) return
        val apiContent = reactionKeyToApiContent(rawContent)
        val wasReacted = apiContent in comment.viewerReactions
        val delta = if (wasReacted) -1 else 1

        fun applyDelta(
            target: TimelineComment,
            change: Int,
            nextReacted: Boolean,
        ): TimelineComment {
            val nextCounts = target.reactions.toMutableMap()
            val nextVal = (nextCounts[apiContent] ?: 0) + change
            if (nextVal <= 0) nextCounts.remove(apiContent) else nextCounts[apiContent] = nextVal
            val nextViewer =
                if (nextReacted) {
                    target.viewerReactions + apiContent
                } else {
                    target.viewerReactions - apiContent
                }
            return target.copy(reactions = nextCounts, viewerReactions = nextViewer)
        }

        fun applyTimelineDelta(
            target: PrTimelineEvent,
            change: Int,
            nextReacted: Boolean,
        ): PrTimelineEvent {
            val nextCounts = target.reactions.toMutableMap()
            val nextVal = (nextCounts[apiContent] ?: 0) + change
            if (nextVal <= 0) nextCounts.remove(apiContent) else nextCounts[apiContent] = nextVal
            val nextViewer =
                if (nextReacted) {
                    target.viewerReactions + apiContent
                } else {
                    target.viewerReactions - apiContent
                }
            return target.copy(reactions = nextCounts, viewerReactions = nextViewer)
        }

        val targetIdStr = comment.databaseId.toString()

        _uiState.update { current ->
            val updatedIssue =
                current.issue?.let { existing ->
                    existing.copy(
                        comments =
                            existing.comments.map { item ->
                                if (item.databaseId == comment.databaseId) {
                                    applyDelta(item, delta, !wasReacted)
                                } else {
                                    item
                                }
                            },
                    )
                }
            val updatedTimeline =
                current.timelineEvents
                    .map { event ->
                        if (event.eventType.equals("commented", ignoreCase = true) &&
                            (event.id == targetIdStr || event.id == comment.id)
                        ) {
                            applyTimelineDelta(event, delta, !wasReacted)
                        } else {
                            event
                        }
                    }.toImmutableList()
            current.copy(issue = updatedIssue, timelineEvents = updatedTimeline)
        }

        scope.launch {
            repository
                .toggleIssueCommentReaction(state.owner, state.repo, comment.databaseId, apiContent)
                .onFailure { error ->
                    _uiState.update { current ->
                        val revertedIssue =
                            current.issue?.let { existing ->
                                existing.copy(
                                    comments =
                                        existing.comments.map { item ->
                                            if (item.databaseId == comment.databaseId) {
                                                applyDelta(item, -delta, wasReacted)
                                            } else {
                                                item
                                            }
                                        },
                                )
                            }
                        val revertedTimeline =
                            current.timelineEvents
                                .map { event ->
                                    if (event.eventType.equals("commented", ignoreCase = true) &&
                                        (event.id == targetIdStr || event.id == comment.id)
                                    ) {
                                        applyTimelineDelta(event, -delta, wasReacted)
                                    } else {
                                        event
                                    }
                                }.toImmutableList()
                        current.copy(
                            issue = revertedIssue,
                            timelineEvents = revertedTimeline,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbar = null,
                        )
                    }
                }
        }
    }

    fun openTriagePicker(kind: TriagePickerKind) {
        val state = _uiState.value
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit) return
        _uiState.update {
            it.copy(
                activeTriagePicker = kind,
                triageLoadError = null,
                triageSelectedLabels = issue.labels.toImmutableSet(),
                triageSelectedAssignees = issue.assignees.toImmutableSet(),
                triageSelectedMilestoneNumber = issue.milestoneNumber,
            )
        }
        loadTriageOptionsIfNeeded(kind, force = false)
    }

    fun dismissTriagePicker() {
        _uiState.update {
            it.copy(
                activeTriagePicker = null,
                isLoadingTriageOptions = false,
                triageLoadError = null,
                isSavingTriage = false,
            )
        }
    }

    fun retryLoadTriageOptions() {
        val kind = _uiState.value.activeTriagePicker ?: return
        loadTriageOptionsIfNeeded(kind, force = true)
    }

    private fun loadTriageOptionsIfNeeded(
        kind: TriagePickerKind,
        force: Boolean,
    ) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank()) return
        val alreadyLoaded = hasLoadedTriageOptions(kind, state.repoLabels, state.repoAssignees, state.repoMilestones)
        if (alreadyLoaded && !force) return

        val owner = state.owner
        val repo = state.repo
        triageLoadJob?.cancel()
        triageLoadJob =
            scope.launch {
                _uiState.update { it.copy(isLoadingTriageOptions = true, triageLoadError = null) }
                val result = fetchTriageOptions(repository, owner, repo, kind)
                _uiState.update {
                    if (it.owner != owner || it.repo != repo) return@update it
                    when (result) {
                        is TriageOptionsFetchResult.Labels ->
                            it.copy(
                                repoLabels = result.items.toImmutableList(),
                                isLoadingTriageOptions = false,
                            )

                        is TriageOptionsFetchResult.Assignees ->
                            it.copy(
                                repoAssignees = result.items.toImmutableList(),
                                isLoadingTriageOptions = false,
                            )

                        is TriageOptionsFetchResult.Reviewers ->
                            it.copy(
                                repoAssignees = result.users.toImmutableList(),
                                isLoadingTriageOptions = false,
                            )

                        is TriageOptionsFetchResult.Milestones ->
                            it.copy(
                                repoMilestones = result.items.toImmutableList(),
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
        _uiState.update { state ->
            val next =
                if (name in state.triageSelectedLabels) {
                    (state.triageSelectedLabels - name).toImmutableSet()
                } else {
                    (state.triageSelectedLabels + name).toImmutableSet()
                }
            state.copy(triageSelectedLabels = next)
        }
    }

    fun toggleTriageAssignee(login: String) {
        _uiState.update { state ->
            val next =
                if (login in state.triageSelectedAssignees) {
                    (state.triageSelectedAssignees - login).toImmutableSet()
                } else {
                    (state.triageSelectedAssignees + login).toImmutableSet()
                }
            state.copy(triageSelectedAssignees = next)
        }
    }

    fun selectTriageMilestone(number: Int?) {
        _uiState.update { it.copy(triageSelectedMilestoneNumber = number) }
    }

    fun saveTriageSelection() {
        val state = _uiState.value
        val kind = state.activeTriagePicker ?: return
        val issue = state.issue ?: return
        if (!issue.viewerCanEdit || state.isSavingTriage || state.owner.isBlank()) return

        when (kind) {
            TriagePickerKind.LABELS -> {
                val previousLabels = issue.labels
                val nextLabels = state.triageSelectedLabels.toList()
                _uiState.update {
                    it.copy(
                        issue = issue.copy(labels = nextLabels),
                        isSavingTriage = true,
                    )
                }
                scope.launch {
                    repository
                        .setIssueLabels(state.owner, state.repo, state.issueNumber, nextLabels)
                        .onSuccess { updated ->
                            _uiState.update { current ->
                                current.copy(
                                    issue = current.issue?.copy(labels = updated.map { it.name }),
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbar = plainSnackbar("Updated labels"),
                                )
                            }
                            refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                        }.onFailure { error ->
                            _uiState.update { current ->
                                current.copy(
                                    issue = current.issue?.copy(labels = previousLabels),
                                    isSavingTriage = false,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                }
            }

            TriagePickerKind.ASSIGNEES, TriagePickerKind.REVIEWERS -> {
                val previousAssignees = issue.assignees
                val nextAssignees = state.triageSelectedAssignees.toList()
                _uiState.update {
                    it.copy(
                        issue = issue.copy(assignees = nextAssignees),
                        isSavingTriage = true,
                    )
                }
                scope.launch {
                    repository
                        .setIssueAssignees(state.owner, state.repo, state.issueNumber, nextAssignees)
                        .onSuccess { updated ->
                            _uiState.update { current ->
                                current.copy(
                                    issue = current.issue?.copy(assignees = updated.assignees),
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbar = plainSnackbar("Updated assignees"),
                                )
                            }
                            refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                        }.onFailure { error ->
                            _uiState.update { current ->
                                current.copy(
                                    issue = current.issue?.copy(assignees = previousAssignees),
                                    isSavingTriage = false,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                }
            }

            TriagePickerKind.MILESTONE -> {
                val previousMilestone = issue.milestone
                val previousMilestoneNumber = issue.milestoneNumber
                val nextNumber = state.triageSelectedMilestoneNumber
                val nextTitle =
                    nextNumber?.let { num ->
                        state.repoMilestones.firstOrNull { it.number == num }?.title
                    }
                _uiState.update {
                    it.copy(
                        issue = issue.copy(milestone = nextTitle, milestoneNumber = nextNumber),
                        isSavingTriage = true,
                    )
                }
                scope.launch {
                    repository
                        .setIssueMilestone(state.owner, state.repo, state.issueNumber, nextNumber)
                        .onSuccess { updated ->
                            _uiState.update { current ->
                                current.copy(
                                    issue =
                                        current.issue?.copy(
                                            milestone = updated.milestone,
                                            milestoneNumber = updated.milestoneNumber,
                                        ),
                                    isSavingTriage = false,
                                    activeTriagePicker = null,
                                    snackbar =
                                        plainSnackbar(
                                            if (nextNumber == null) "Cleared milestone" else "Updated milestone",
                                        ),
                                )
                            }
                            refreshTimelineTail(state.owner, state.repo, state.issueNumber)
                        }.onFailure { error ->
                            _uiState.update { current ->
                                current.copy(
                                    issue =
                                        current.issue?.copy(
                                            milestone = previousMilestone,
                                            milestoneNumber = previousMilestoneNumber,
                                        ),
                                    isSavingTriage = false,
                                    snackbarError = GitHubErrorFormatter.classify(error),
                                    snackbar = null,
                                )
                            }
                        }
                }
            }
        }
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
                            snackbar = plainSnackbar("Comment posted to #${current.issueNumber}"),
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
                if (error.isTimeout) {
                    "Request timed out — comment queued for sync. Check the thread once online to avoid duplicates."
                } else {
                    "Offline — comment queued and will post when online"
                }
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
                            snackbar = plainSnackbar("Updated issue #${current.issueNumber}"),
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
                        val message =
                            when {
                                nextState == "closed" && effectiveReason == "not_planned" ->
                                    "Closed issue #${current.issueNumber} as not planned"
                                nextState == "closed" && effectiveReason == "completed" ->
                                    "Closed issue #${current.issueNumber} as completed"
                                nextState == "closed" && effectiveReason == "duplicate" ->
                                    "Closed issue #${current.issueNumber} as duplicate"
                                nextState == "closed" ->
                                    "Closed issue #${current.issueNumber}"
                                else ->
                                    "Reopened issue #${current.issueNumber}"
                            }
                        val snackbar =
                            if (nextState == "closed") {
                                DetailSnackbarState(
                                    id = ++snackbarCounter,
                                    message = message,
                                    actionLabel = "Undo",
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
                            snackbar = plainSnackbar("Reopened issue #${current.issueNumber}"),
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
        if (!issue.viewerCanEdit || issue.locked || state.isUpdatingLock) return
        _uiState.update { it.copy(isLockDialogOpen = true) }
    }

    fun dismissLockDialog() {
        if (_uiState.value.isUpdatingLock) return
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
                            snackbar = plainSnackbar("Locked conversation on #${current.issueNumber}"),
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
                            snackbar = plainSnackbar("Unlocked conversation on #${current.issueNumber}"),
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

    fun clearSnackbar(expectedId: Long? = null) {
        _uiState.update { current ->
            val nextSnackbar =
                if (expectedId == null || current.snackbar?.id == expectedId) {
                    null
                } else {
                    current.snackbar
                }
            current.copy(snackbar = nextSnackbar, snackbarError = null)
        }
    }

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
