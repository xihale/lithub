package com.lithub.android.feature.pr

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.InlineReviewComment
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PullRequestReviewThread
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

enum class DiffViewMode(val label: String) {
    UNIFIED("Unified"),
    SPLIT("Split"),
}

enum class DiffReviewSubmitOption(val label: String) {
    APPROVE("Approve"),
    COMMENT("Comment"),
    REQUEST_CHANGES("Request Changes"),
}

@Immutable
data class DiffReviewUiState(
    val repoFullName: String = "",
    val prNumber: Int = 0,
    val baseSha: String? = null,
    val headSha: String? = null,
    val isRangeFallback: Boolean = false,
    val files: ImmutableList<DiffFile> = persistentListOf(),
    val selectedFileIndex: Int = 0,
    val diffMode: DiffViewMode = DiffViewMode.UNIFIED,
    val wrapLines: Boolean = false,
    val activeComposerLine: Int? = null,
    val composerStartLine: Int? = null,
    val composerSide: String = "RIGHT",
    val isSubmittingInlineComment: Boolean = false,
    val isSelectingRange: Boolean = false,
    val rangeAnchorLine: Int? = null,
    val rangeAnchorSide: String = "RIGHT",
    val threadsByFile: ImmutableMap<String, ImmutableList<PullRequestReviewThread>> = persistentMapOf(),
    val resolvingThreadIds: ImmutableSet<String> = persistentSetOf(),
    val activeReplyThreadId: String? = null,
    val isSubmittingReply: Boolean = false,
    val isFileTreeSheetOpen: Boolean = false,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val pendingReview: PendingPullRequestReview? = null,
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val loadState: LoadState<ImmutableList<DiffFile>> = LoadState.Loading,
    val hasMoreFiles: Boolean = false,
    val isLoadingMoreFiles: Boolean = false,
    val showDiscardDialog: Boolean = false,
) {
    val isSubmittingDraft: Boolean
        get() = isSubmittingInlineComment || isSubmittingReply

    val currentFile: DiffFile?
        get() = files.getOrNull(selectedFileIndex)

    val currentFileThreads: ImmutableList<PullRequestReviewThread>
        get() = currentFile?.let { threadsByFile[it.path] } ?: persistentListOf()

    val hasPendingReview: Boolean
        get() = pendingReview != null

    val pendingCommentCount: Int
        get() {
            val active = pendingReview ?: return 0
            val localPendingComments = threadsByFile.values.sumOf { threads ->
                threads.sumOf { thread -> thread.comments.count { it.isPending } }
            }
            return maxOf(active.commentCount, localPendingComments)
        }

    val activeComposerLineRange: IntRange?
        get() = activeComposerLine?.let { end ->
            val start = composerStartLine ?: end
            minOf(start, end)..maxOf(start, end)
        }

    val viewedCount: Int
        get() = files.count { it.isViewed }

    val totalFiles: Int
        get() = files.size

    val canGoPrev: Boolean
        get() = selectedFileIndex > 0

    val canGoNext: Boolean
        get() = selectedFileIndex < files.lastIndex || (hasMoreFiles && !isLoadingMoreFiles)
}

private data class DiffKey(
    val repoFullName: String,
    val prNumber: Int,
    val baseSha: String? = null,
    val headSha: String? = null,
) {
    val isCommitRange: Boolean
        get() = !baseSha.isNullOrBlank() && !headSha.isNullOrBlank()
}

internal sealed interface PendingDiffDiscardAction {
    data class SelectFile(val index: Int) : PendingDiffDiscardAction
    data object PreviousFile : PendingDiffDiscardAction
    data object NextFile : PendingDiffDiscardAction
    data class ClickDiffLine(val lineNumber: Int, val side: String) : PendingDiffDiscardAction
    data class OpenLineComposer(val lineNumber: Int, val replyTo: String?) : PendingDiffDiscardAction
    data class OpenThreadReply(val threadId: String) : PendingDiffDiscardAction
    data object DismissLineComposer : PendingDiffDiscardAction
    data object DismissThreadReply : PendingDiffDiscardAction
    data object NavigateBack : PendingDiffDiscardAction
}

private fun isComposerDraftDirty(draft: String, initialDraft: String): Boolean = draft.isNotBlank() &&
    (initialDraft.isBlank() || draft.trim() != initialDraft.trim())
private data class DiffSnapshot(
    val files: List<DiffFile> = emptyList(),
    val threads: List<PullRequestReviewThread> = emptyList(),
    val headCommitSha: String? = null,
    val pendingReview: PendingPullRequestReview? = null,
)

private data class MergedDiffDomainState(
    val key: DiffKey?,
    val mergedFiles: ImmutableList<DiffFile>,
    val threadsByFile: ImmutableMap<String, ImmutableList<PullRequestReviewThread>>,
    val local: DiffLocalState,
)

private data class DiffLocalState(
    val selectedFileIndex: Int = 0,
    val diffMode: DiffViewMode = DiffViewMode.UNIFIED,
    val wrapLines: Boolean = false,
    val activeComposerLine: Int? = null,
    val composerStartLine: Int? = null,
    val composerSide: String = "RIGHT",
    val isSelectingRange: Boolean = false,
    val rangeAnchorLine: Int? = null,
    val rangeAnchorSide: String = "RIGHT",
    val activeReplyThreadId: String? = null,
    val isSubmittingReply: Boolean = false,
    val isFileTreeSheetOpen: Boolean = false,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val pendingReview: PendingPullRequestReview? = null,
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val addedInlineComments: Map<String, List<InlineReviewComment>> = emptyMap(),
    val reviewThreads: List<PullRequestReviewThread> = emptyList(),
    val threadResolvedOverrides: Map<String, Boolean> = emptyMap(),
    val resolvingThreadIds: Set<String> = emptySet(),
    val viewedOverrides: Map<String, Boolean> = emptyMap(),
    val syncingViewedPaths: Set<String> = emptySet(),
    val headCommitSha: String? = null,
    val isSubmittingInlineComment: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null,
    val loadError: GitHubError? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val loadedFilesKey: DiffKey? = null,
    val loadedFiles: List<DiffFile> = emptyList(),
    val filesPage: Int = 1,
    val hasMoreFiles: Boolean = false,
    val isLoadingMoreFiles: Boolean = false,
    val isRangeFallback: Boolean = false,
    val pendingDiscardAction: PendingDiffDiscardAction? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiffReviewViewModel @VisibleForTesting internal constructor(
    private val repository: LitHubRepository,
    private val customScope: CoroutineScope?,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    @Inject
    constructor(repository: LitHubRepository) : this(
        repository = repository,
        customScope = null,
        computeDispatcher = Dispatchers.Default,
    )

    private val scope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val diffKey = MutableStateFlow<DiffKey?>(null)
    private val localState = MutableStateFlow(DiffLocalState())
    private val _composerDraft = MutableStateFlow("")
    val composerDraft: StateFlow<String> = _composerDraft.asStateFlow()
    private val composerInitialDraft = MutableStateFlow("")
    private val _replyDraft = MutableStateFlow("")
    val replyDraft: StateFlow<String> = _replyDraft.asStateFlow()
    private val _reviewSummaryDraft = MutableStateFlow("")
    val reviewSummaryDraft: StateFlow<String> = _reviewSummaryDraft.asStateFlow()

    private fun hasDirtyComposerDraft(): Boolean =
        isComposerDraftDirty(_composerDraft.value, composerInitialDraft.value)

    private fun hasDirtyReplyDraft(): Boolean = _replyDraft.value.isNotBlank()

    private fun hasUnsavedDraft(): Boolean = hasDirtyComposerDraft() || hasDirtyReplyDraft()

    val hasUnsavedDraft: StateFlow<Boolean> = combine(
        _composerDraft,
        composerInitialDraft,
        _replyDraft,
    ) { composer, initial, reply ->
        isComposerDraftDirty(composer, initial) || reply.isNotBlank()
    }
        .distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )
    private var filesMetadataJob: Job? = null
    private var commitsMetadataJob: Job? = null
    private var threadsMetadataJob: Job? = null
    private var pendingReviewJob: Job? = null
    private var pendingReviewObserveJob: Job? = null
    private val diffSnapshots = mutableMapOf<DiffKey, DiffSnapshot>()

    private val observedFiles = diffKey
        .filterNotNull()
        .flatMapLatest { key ->
            repository.observeDiffFiles(key.repoFullName, key.prNumber)
                .onStart { emit(emptyList()) }
        }

    private val mergedDomainState = combine(
        diffKey,
        observedFiles,
        localState,
    ) { key, observed, local ->
        val files = if (key != null && key.isCommitRange && !local.isRangeFallback) {
            if (local.loadedFilesKey == key) local.loadedFiles else emptyList()
        } else {
            observed.ifEmpty {
                if (key != null && local.loadedFilesKey == key) local.loadedFiles else emptyList()
            }
        }
        val threadsByPathFromGraphQl = local.reviewThreads
            .map { thread ->
                val resolvedOverride = local.threadResolvedOverrides[thread.threadId]
                if (resolvedOverride != null && resolvedOverride != thread.isResolved) {
                    thread.copy(isResolved = resolvedOverride)
                } else {
                    thread
                }
            }
            .groupBy { it.path }

        val threadsByFile = LinkedHashMap<String, ImmutableList<PullRequestReviewThread>>()
        val mergedFiles = files.map { file ->
            val effectiveViewed = local.viewedOverrides[file.path] ?: file.isViewed
            val graphqlThreads = threadsByPathFromGraphQl[file.path].orEmpty()

            val coveredDbIds = buildSet {
                graphqlThreads.forEach { thread ->
                    thread.commentDatabaseIds.forEach { if (it > 0L) add(it) }
                    thread.comments.forEach { if (it.databaseId > 0L) add(it.databaseId) }
                }
            }
            val coveredThreadIds = graphqlThreads.mapTo(mutableSetOf()) { it.threadId }

            val legacyComments = (
                file.hunks.flatMap { it.inlineComments } +
                    local.addedInlineComments[file.path].orEmpty()
                )
                .filter { comment ->
                    val coveredByDb = comment.databaseId > 0L && comment.databaseId in coveredDbIds
                    val coveredByThread = !comment.threadId.isNullOrBlank() && comment.threadId in coveredThreadIds
                    !coveredByDb && !coveredByThread
                }

            val fallbackThreads = legacyComments
                .groupBy { it.threadId?.takeIf { id -> id.isNotBlank() } ?: "legacy-${it.id}" }
                .map { (groupKey, groupComments) ->
                    val first = groupComments.first()
                    val resolvedThreadId = first.threadId?.takeIf { it.isNotBlank() } ?: ""
                    val effectiveResolved = if (resolvedThreadId.isNotBlank() &&
                        resolvedThreadId in local.threadResolvedOverrides
                    ) {
                        local.threadResolvedOverrides.getValue(resolvedThreadId)
                    } else {
                        first.isResolved
                    }
                    PullRequestReviewThread(
                        threadId = resolvedThreadId.ifBlank { groupKey },
                        isResolved = effectiveResolved,
                        commentDatabaseIds = groupComments.mapNotNull { it.databaseId.takeIf { id -> id > 0L } },
                        path = file.path,
                        line = first.lineNumber,
                        startLine = null,
                        diffSide = "RIGHT",
                        isOutdated = false,
                        comments = groupComments.map { c ->
                            PrReviewThreadComment(
                                id = c.id,
                                databaseId = c.databaseId,
                                authorLogin = c.authorLogin,
                                authorAvatarUrl = "",
                                body = c.body,
                                createdAt = c.createdAtRelative,
                            )
                        },
                    )
                }

            threadsByFile[file.path] = (graphqlThreads + fallbackThreads).toImmutableList()
            if (effectiveViewed != file.isViewed) {
                file.copy(isViewed = effectiveViewed)
            } else {
                file
            }
        }.toImmutableList()

        MergedDiffDomainState(
            key = key,
            mergedFiles = mergedFiles,
            threadsByFile = threadsByFile.toImmutableMap(),
            local = local,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<DiffReviewUiState> = mergedDomainState
        .map { domain ->
            val local = domain.local
            val mergedFiles = domain.mergedFiles
            val clampedIndex = if (mergedFiles.isEmpty()) {
                0
            } else {
                local.selectedFileIndex.coerceIn(
                    0,
                    mergedFiles.lastIndex,
                )
            }
            val isLoading = local.isLoading && mergedFiles.isEmpty()
            val loadState: LoadState<ImmutableList<DiffFile>> = when {
                isLoading -> LoadState.Loading
                mergedFiles.isEmpty() && local.errorMessage != null -> LoadState.Error(
                    local.errorMessage,
                    local.loadError,
                )
                mergedFiles.isEmpty() -> LoadState.Empty
                local.errorMessage != null -> LoadState.StaleContent(
                    data = mergedFiles,
                    errorMessage = local.errorMessage,
                    isRefreshing = local.isLoading,
                    error = local.loadError,
                )
                else -> LoadState.Content(
                    data = mergedFiles,
                    isRefreshing = local.isLoading,
                )
            }
            DiffReviewUiState(
                repoFullName = domain.key?.repoFullName.orEmpty(),
                prNumber = domain.key?.prNumber ?: 0,
                baseSha = domain.key?.baseSha,
                headSha = domain.key?.headSha,
                isRangeFallback = local.isRangeFallback,
                files = mergedFiles,
                selectedFileIndex = clampedIndex,
                diffMode = local.diffMode,
                wrapLines = local.wrapLines,
                activeComposerLine = local.activeComposerLine,
                composerStartLine = local.composerStartLine,
                composerSide = local.composerSide,
                isSubmittingInlineComment = local.isSubmittingInlineComment,
                isSelectingRange = local.isSelectingRange,
                rangeAnchorLine = local.rangeAnchorLine,
                rangeAnchorSide = local.rangeAnchorSide,
                threadsByFile = domain.threadsByFile,
                resolvingThreadIds = local.resolvingThreadIds.toImmutableSet(),
                activeReplyThreadId = local.activeReplyThreadId,
                isSubmittingReply = local.isSubmittingReply,
                isFileTreeSheetOpen = local.isFileTreeSheetOpen,
                isReviewSheetOpen = local.isReviewSheetOpen,
                selectedReviewOption = local.selectedReviewOption,
                pendingReview = local.pendingReview,
                isSubmittingReview = local.isSubmittingReview,
                isDiscardingReview = local.isDiscardingReview,
                snackbarMessage = local.snackbarMessage,
                errorMessage = local.errorMessage,
                snackbarError = local.snackbarError,
                isLoading = isLoading,
                loadState = loadState,
                hasMoreFiles = local.hasMoreFiles,
                isLoadingMoreFiles = local.isLoadingMoreFiles,
                showDiscardDialog = local.pendingDiscardAction != null,
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DiffReviewUiState(),
        )

    fun bind(repoFullName: String, prNumber: Int, baseSha: String? = null, headSha: String? = null) {
        val normalizedBase = baseSha?.takeIf { it.isNotBlank() }
        val normalizedHead = headSha?.takeIf { it.isNotBlank() }
        val next = DiffKey(repoFullName, prNumber, normalizedBase, normalizedHead)
        if (diffKey.value != next) {
            filesMetadataJob?.cancel()
            commitsMetadataJob?.cancel()
            threadsMetadataJob?.cancel()
            pendingReviewJob?.cancel()
            pendingReviewObserveJob?.cancel()
            val snapshot = diffSnapshots[next]
            val seededFiles = snapshot?.files.orEmpty()
            val seededThreads = snapshot?.threads.orEmpty()
            val hasCachedFiles = seededFiles.isNotEmpty()
            diffKey.value = next
            _composerDraft.value = ""
            composerInitialDraft.value = ""
            _replyDraft.value = ""
            _reviewSummaryDraft.value = ""
            localState.update {
                it.copy(
                    selectedFileIndex = 0,
                    isLoading = !hasCachedFiles,
                    errorMessage = null,
                    loadedFilesKey = if (hasCachedFiles) next else null,
                    loadedFiles = seededFiles,
                    addedInlineComments = emptyMap(),
                    snackbarMessage = null,
                    snackbarError = null,
                    filesPage = 1,
                    hasMoreFiles = false,
                    isLoadingMoreFiles = false,
                    isRangeFallback = false,
                    headCommitSha = snapshot?.headCommitSha,
                    reviewThreads = seededThreads,
                    pendingReview = snapshot?.pendingReview,
                    isSubmittingReview = false,
                    isDiscardingReview = false,
                    threadResolvedOverrides = emptyMap(),
                    resolvingThreadIds = emptySet(),
                    viewedOverrides = emptyMap(),
                    syncingViewedPaths = emptySet(),
                    activeComposerLine = null,
                    composerStartLine = null,
                    isSelectingRange = false,
                    rangeAnchorLine = null,
                    activeReplyThreadId = null,
                    isSubmittingReply = false,
                    pendingDiscardAction = null,
                )
            }
            pendingReviewObserveJob = scope.launch {
                repository.observePendingPullRequestReview(repoFullName, prNumber)
                    .drop(1)
                    .collect { observedPending ->
                        if (diffKey.value != next) return@collect
                        localState.update { it.copy(pendingReview = observedPending) }
                        rememberDiffSnapshot(next)
                    }
            }
            loadDiffMetadata(repoFullName, prNumber, normalizedBase, normalizedHead)
        }
    }

    fun retry() {
        val key = diffKey.value ?: return
        localState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                filesPage = 1,
                hasMoreFiles = false,
                isLoadingMoreFiles = false,
                isRangeFallback = false,
            )
        }
        loadDiffMetadata(key.repoFullName, key.prNumber, key.baseSha, key.headSha)
    }

    private fun rememberDiffSnapshot(key: DiffKey) {
        if (diffKey.value != key) return
        val state = localState.value
        diffSnapshots[key] = DiffSnapshot(
            files = if (state.loadedFilesKey == key) state.loadedFiles else emptyList(),
            threads = state.reviewThreads,
            headCommitSha = state.headCommitSha,
            pendingReview = state.pendingReview,
        )
    }

    private fun loadDiffMetadata(
        repoFullName: String,
        prNumber: Int,
        baseSha: String? = null,
        headSha: String? = null,
    ) {
        val expectedKey = DiffKey(repoFullName, prNumber, baseSha, headSha)
        filesMetadataJob?.cancel()
        filesMetadataJob = scope.launch {
            if (expectedKey.isCommitRange) {
                repository.getCommitRangeDiffFiles(repoFullName, baseSha!!, headSha!!)
                    .onSuccess { rangeFiles ->
                        if (diffKey.value != expectedKey) return@launch
                        localState.update {
                            it.copy(
                                loadedFilesKey = expectedKey,
                                loadedFiles = rangeFiles,
                                isLoading = false,
                                errorMessage = null,
                                loadError = null,
                                filesPage = 1,
                                hasMoreFiles = false,
                                isLoadingMoreFiles = false,
                                isRangeFallback = false,
                            )
                        }
                        rememberDiffSnapshot(expectedKey)
                    }
                    .onFailure {
                        if (diffKey.value != expectedKey) return@launch
                        localState.update {
                            it.copy(
                                isRangeFallback = true,
                                snackbarMessage = "Could not load commit range diff; showing full PR changes",
                            )
                        }
                        loadFullPrFiles(expectedKey, repoFullName, prNumber)
                    }
            } else {
                loadFullPrFiles(expectedKey, repoFullName, prNumber)
            }
        }
        commitsMetadataJob?.cancel()
        commitsMetadataJob = scope.launch {
            repository.getPullRequestCommits(repoFullName, prNumber)
                .onSuccess { commits ->
                    if (diffKey.value != expectedKey) return@launch
                    val headSha = commits.lastOrNull()?.sha?.takeIf { it.isNotBlank() }
                    if (headSha != null) {
                        localState.update { it.copy(headCommitSha = headSha) }
                        rememberDiffSnapshot(expectedKey)
                    }
                }
        }
        val parts = repoFullName.split("/")
        threadsMetadataJob?.cancel()
        pendingReviewJob?.cancel()
        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            threadsMetadataJob = scope.launch {
                repository.getPullRequestReviewThreads(parts[0], parts[1], prNumber)
                    .onSuccess { threads ->
                        if (diffKey.value != expectedKey) return@launch
                        localState.update { state ->
                            state.copy(reviewThreads = threads)
                        }
                        rememberDiffSnapshot(expectedKey)
                    }
            }
            pendingReviewJob = scope.launch {
                repository.getPendingPullRequestReview(parts[0], parts[1], prNumber)
                    .onSuccess { pending ->
                        if (diffKey.value != expectedKey) return@launch
                        if (pending != null && pending.body.isNotBlank() && _reviewSummaryDraft.value.isBlank()) {
                            _reviewSummaryDraft.value = pending.body
                        }
                        localState.update { state ->
                            state.copy(pendingReview = pending)
                        }
                        rememberDiffSnapshot(expectedKey)
                    }
            }
        }
    }

    private suspend fun loadFullPrFiles(expectedKey: DiffKey, repoFullName: String, prNumber: Int) =
        kotlinx.coroutines.coroutineScope {
            val cachedFilesDeferred = async {
                repository.observeDiffFiles(repoFullName, prNumber).first()
            }
            val pagedDeferred = async {
                repository.getPullRequestFilesPaged(repoFullName, prNumber, page = 1)
            }
            yield()
            if (cachedFilesDeferred.isCompleted && diffKey.value == expectedKey) {
                val cachedFiles = cachedFilesDeferred.getCompleted()
                if (cachedFiles.isNotEmpty()) {
                    localState.update { state ->
                        if (state.loadedFilesKey == expectedKey && state.loadedFiles.isNotEmpty()) {
                            state
                        } else {
                            state.copy(
                                loadedFilesKey = expectedKey,
                                loadedFiles = cachedFiles,
                                isLoading = false,
                                errorMessage = null,
                                loadError = null,
                            )
                        }
                    }
                    rememberDiffSnapshot(expectedKey)
                }
            }
            cachedFilesDeferred.cancel()
            pagedDeferred.await()
                .onSuccess { paged ->
                    if (diffKey.value != expectedKey) return@coroutineScope
                    localState.update {
                        it.copy(
                            loadedFilesKey = expectedKey,
                            loadedFiles = paged.items,
                            isLoading = false,
                            errorMessage = null,
                            loadError = null,
                            filesPage = paged.page,
                            hasMoreFiles = paged.hasNextPage,
                            isLoadingMoreFiles = false,
                        )
                    }
                    rememberDiffSnapshot(expectedKey)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    if (diffKey.value != expectedKey) return@coroutineScope
                    val formattedError = GitHubErrorFormatter.format(error)
                    val fallbackFiles = repository.getDiffFiles(repoFullName, prNumber)
                    if (diffKey.value != expectedKey) return@coroutineScope
                    localState.update { state ->
                        val cachedFiles = if (state.loadedFilesKey == expectedKey) state.loadedFiles else emptyList()
                        val resolvedFiles = fallbackFiles.ifEmpty { cachedFiles }
                        state.copy(
                            loadedFilesKey = expectedKey,
                            loadedFiles = resolvedFiles,
                            isLoading = false,
                            errorMessage = formattedError,
                            loadError = GitHubErrorFormatter.classify(error),
                            filesPage = 1,
                            hasMoreFiles = false,
                            isLoadingMoreFiles = false,
                        )
                    }
                    rememberDiffSnapshot(expectedKey)
                }
        }

    private fun isSubmittingDraft(): Boolean =
        localState.value.isSubmittingInlineComment || localState.value.isSubmittingReply

    private fun performSelectFile(index: Int) {
        _composerDraft.value = ""
        composerInitialDraft.value = ""
        _replyDraft.value = ""
        localState.update {
            it.copy(
                selectedFileIndex = index,
                activeComposerLine = null,
                composerStartLine = null,
                isSelectingRange = false,
                rangeAnchorLine = null,
                activeReplyThreadId = null,
                isFileTreeSheetOpen = false,
                pendingDiscardAction = null,
            )
        }
    }

    private fun performNextFile() {
        val current = uiState.value
        if (current.selectedFileIndex < current.files.lastIndex) {
            performSelectFile(current.selectedFileIndex + 1)
        } else if (current.hasMoreFiles && !current.isLoadingMoreFiles) {
            loadMoreFiles(advanceToNextAfterLoad = true)
        }
    }

    fun selectFile(index: Int) {
        if (index == uiState.value.selectedFileIndex) {
            localState.update { it.copy(isFileTreeSheetOpen = false) }
            return
        }
        if (isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update {
                it.copy(
                    isFileTreeSheetOpen = false,
                    pendingDiscardAction = PendingDiffDiscardAction.SelectFile(index),
                )
            }
            return
        }
        performSelectFile(index)
    }

    fun previousFile() {
        val current = uiState.value
        if (!current.canGoPrev || isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.PreviousFile) }
            return
        }
        performSelectFile(current.selectedFileIndex - 1)
    }

    fun nextFile() {
        val current = uiState.value
        if (!current.canGoNext || isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.NextFile) }
            return
        }
        performNextFile()
    }

    fun requestNavigateBack(): Boolean {
        if (isSubmittingDraft()) return false
        if (hasUnsavedDraft()) {
            localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.NavigateBack) }
            return false
        }
        return true
    }

    fun cancelDiscardDialog() {
        localState.update { it.copy(pendingDiscardAction = null) }
    }

    fun confirmDiscardAction(onNavigateBack: () -> Unit = {}) {
        if (isSubmittingDraft()) return
        val action = localState.value.pendingDiscardAction ?: return
        localState.update { it.copy(pendingDiscardAction = null) }
        when (action) {
            is PendingDiffDiscardAction.SelectFile -> performSelectFile(action.index)
            PendingDiffDiscardAction.PreviousFile -> {
                val current = uiState.value
                if (current.canGoPrev) {
                    performSelectFile(current.selectedFileIndex - 1)
                } else {
                    performDismissLineComposer()
                    performDismissThreadReply()
                }
            }
            PendingDiffDiscardAction.NextFile -> {
                _composerDraft.value = ""
                composerInitialDraft.value = ""
                _replyDraft.value = ""
                performNextFile()
            }
            is PendingDiffDiscardAction.ClickDiffLine -> performDiffLineClick(action.lineNumber, action.side)
            is PendingDiffDiscardAction.OpenLineComposer -> performOpenLineComposer(action.lineNumber, action.replyTo)
            is PendingDiffDiscardAction.OpenThreadReply -> performOpenThreadReply(action.threadId)
            PendingDiffDiscardAction.DismissLineComposer -> performDismissLineComposer()
            PendingDiffDiscardAction.DismissThreadReply -> performDismissThreadReply()
            PendingDiffDiscardAction.NavigateBack -> {
                performDismissLineComposer()
                performDismissThreadReply()
                onNavigateBack()
            }
        }
    }

    fun loadMoreFiles(advanceToNextAfterLoad: Boolean = false) {
        val key = diffKey.value ?: return
        val state = localState.value
        if (!state.hasMoreFiles || state.isLoadingMoreFiles) return
        val nextPage = state.filesPage + 1
        val previousLastIndex = uiState.value.files.lastIndex
        localState.update { it.copy(isLoadingMoreFiles = true) }
        scope.launch {
            repository.getPullRequestFilesPaged(
                repoFullName = key.repoFullName,
                prNumber = key.prNumber,
                page = nextPage,
            ).onSuccess { paged ->
                if (diffKey.value != key) return@launch
                localState.update { current ->
                    val nextSelectedIndex = if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                        previousLastIndex + 1
                    } else {
                        current.selectedFileIndex
                    }
                    if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                        _composerDraft.value = ""
                        composerInitialDraft.value = ""
                        _replyDraft.value = ""
                    }
                    current.copy(
                        selectedFileIndex = nextSelectedIndex,
                        filesPage = paged.page,
                        hasMoreFiles = paged.hasNextPage,
                        isLoadingMoreFiles = false,
                        activeComposerLine = if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                            null
                        } else {
                            current.activeComposerLine
                        },
                        composerStartLine = if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                            null
                        } else {
                            current.composerStartLine
                        },
                        activeReplyThreadId = if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                            null
                        } else {
                            current.activeReplyThreadId
                        },
                    )
                }
            }.onFailure { error ->
                if (diffKey.value != key) return@launch
                localState.update {
                    it.copy(
                        isLoadingMoreFiles = false,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    fun toggleCurrentFileViewed() {
        val file = uiState.value.currentFile ?: return
        toggleFileViewed(file.path)
    }

    fun toggleFileViewed(filePath: String) {
        val key = diffKey.value ?: return
        val targetFile = uiState.value.files.firstOrNull { it.path == filePath } ?: return
        if (filePath in localState.value.syncingViewedPaths) return
        val nextViewed = !targetFile.isViewed

        localState.update { state ->
            state.copy(
                viewedOverrides = state.viewedOverrides + (filePath to nextViewed),
                syncingViewedPaths = state.syncingViewedPaths + filePath,
            )
        }

        scope.launch {
            repository.toggleDiffFileViewed(key.repoFullName, key.prNumber, filePath)
            val parts = key.repoFullName.split("/")
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                repository.setPullRequestFileViewed(
                    owner = parts[0],
                    repo = parts[1],
                    number = key.prNumber,
                    path = filePath,
                    viewed = nextViewed,
                ).onSuccess {
                    localState.update { state ->
                        state.copy(
                            viewedOverrides = state.viewedOverrides - filePath,
                            syncingViewedPaths = state.syncingViewedPaths - filePath,
                        )
                    }
                }.onFailure { error ->
                    repository.toggleDiffFileViewed(key.repoFullName, key.prNumber, filePath)
                    localState.update { state ->
                        state.copy(
                            viewedOverrides = state.viewedOverrides - filePath,
                            syncingViewedPaths = state.syncingViewedPaths - filePath,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                }
            } else {
                localState.update { state ->
                    state.copy(
                        viewedOverrides = state.viewedOverrides - filePath,
                        syncingViewedPaths = state.syncingViewedPaths - filePath,
                    )
                }
            }
        }
    }

    fun setDiffMode(mode: DiffViewMode) {
        localState.update { it.copy(diffMode = mode) }
    }

    fun toggleWrapLines() {
        localState.update { it.copy(wrapLines = !it.wrapLines) }
    }

    fun toggleRangeSelectionMode() {
        localState.update { state ->
            val entering = !state.isSelectingRange
            state.copy(
                isSelectingRange = entering,
                rangeAnchorLine = null,
                activeComposerLine = if (entering) null else state.activeComposerLine,
                composerStartLine = if (entering) null else state.composerStartLine,
            )
        }
    }

    fun startRangeSelectionFromComposer() {
        localState.update { state ->
            val anchor = state.activeComposerLine ?: return@update state
            state.copy(
                isSelectingRange = true,
                rangeAnchorLine = anchor,
                rangeAnchorSide = state.composerSide,
                activeComposerLine = null,
                composerStartLine = null,
            )
        }
    }

    fun cancelRangeSelection() {
        localState.update {
            it.copy(
                isSelectingRange = false,
                rangeAnchorLine = null,
            )
        }
    }

    private fun performDiffLineClick(lineNumber: Int, side: String) {
        _composerDraft.value = ""
        composerInitialDraft.value = ""
        _replyDraft.value = ""
        localState.update { state ->
            state.copy(
                activeComposerLine = lineNumber,
                composerStartLine = null,
                composerSide = side,
                activeReplyThreadId = null,
                pendingDiscardAction = null,
            )
        }
    }

    private fun performOpenLineComposer(lineNumber: Int, replyTo: String?) {
        val draft = if (replyTo != null) "@$replyTo " else ""
        _composerDraft.value = draft
        composerInitialDraft.value = draft
        _replyDraft.value = ""
        localState.update { state ->
            state.copy(
                activeComposerLine = lineNumber,
                composerStartLine = null,
                composerSide = "RIGHT",
                isSelectingRange = false,
                rangeAnchorLine = null,
                activeReplyThreadId = null,
                pendingDiscardAction = null,
            )
        }
    }

    private fun performDismissLineComposer() {
        _composerDraft.value = ""
        composerInitialDraft.value = ""
        localState.update {
            it.copy(
                activeComposerLine = null,
                composerStartLine = null,
                pendingDiscardAction = null,
            )
        }
    }

    private fun performOpenThreadReply(threadId: String) {
        _composerDraft.value = ""
        composerInitialDraft.value = ""
        _replyDraft.value = ""
        localState.update {
            it.copy(
                activeReplyThreadId = threadId,
                activeComposerLine = null,
                composerStartLine = null,
                pendingDiscardAction = null,
            )
        }
    }

    private fun performDismissThreadReply() {
        _replyDraft.value = ""
        localState.update {
            it.copy(
                activeReplyThreadId = null,
                pendingDiscardAction = null,
            )
        }
    }

    fun onDiffLineClicked(lineNumber: Int, side: String = "RIGHT") {
        val current = localState.value
        if (current.isSelectingRange) {
            localState.update { state ->
                val anchor = state.rangeAnchorLine
                if (anchor == null) {
                    state.copy(
                        rangeAnchorLine = lineNumber,
                        rangeAnchorSide = side,
                    )
                } else {
                    val start = minOf(anchor, lineNumber)
                    val end = maxOf(anchor, lineNumber)
                    state.copy(
                        isSelectingRange = false,
                        rangeAnchorLine = null,
                        activeComposerLine = end,
                        composerStartLine = if (start != end) start else null,
                        composerSide = side,
                        activeReplyThreadId = null,
                    )
                }
            }
            return
        }
        if (current.activeComposerLine == lineNumber &&
            current.composerSide == side &&
            current.activeReplyThreadId == null
        ) {
            return
        }
        if (isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update {
                it.copy(pendingDiscardAction = PendingDiffDiscardAction.ClickDiffLine(lineNumber, side))
            }
            return
        }
        performDiffLineClick(lineNumber, side)
    }

    fun openLineComposer(lineNumber: Int, replyTo: String? = null) {
        if (isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update {
                it.copy(pendingDiscardAction = PendingDiffDiscardAction.OpenLineComposer(lineNumber, replyTo))
            }
            return
        }
        performOpenLineComposer(lineNumber, replyTo)
    }

    fun dismissLineComposer() {
        if (localState.value.isSubmittingInlineComment) return
        if (hasDirtyComposerDraft()) {
            localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.DismissLineComposer) }
            return
        }
        performDismissLineComposer()
    }

    fun updateComposerDraft(text: String) {
        _composerDraft.value = text
    }

    fun insertSuggestion(selectedLines: List<String>) {
        val block = buildSuggestionMarkdownBlock(selectedLines)
        _composerDraft.update { current ->
            when {
                current.isBlank() -> block
                current.endsWith("\n") -> "$current$block"
                else -> "$current\n$block"
            }
        }
    }

    fun openThreadReply(threadId: String) {
        if (threadId.isBlank() || threadId.startsWith("legacy-")) {
            localState.update {
                it.copy(snackbarMessage = "Thread cannot be replied to yet — refresh to sync review threads")
            }
            return
        }
        if (localState.value.activeReplyThreadId == threadId) return
        if (isSubmittingDraft()) return
        if (hasUnsavedDraft()) {
            localState.update {
                it.copy(pendingDiscardAction = PendingDiffDiscardAction.OpenThreadReply(threadId))
            }
            return
        }
        performOpenThreadReply(threadId)
    }

    fun dismissThreadReply() {
        if (localState.value.isSubmittingReply) return
        if (hasDirtyReplyDraft()) {
            localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.DismissThreadReply) }
            return
        }
        performDismissThreadReply()
    }

    fun updateReplyDraft(text: String) {
        _replyDraft.value = text
    }

    fun submitThreadReply(threadId: String) {
        val body = _replyDraft.value.trim()
        if (body.isEmpty() || localState.value.isSubmittingReply) return

        scope.launch {
            localState.update { it.copy(isSubmittingReply = true, pendingDiscardAction = null) }
            repository.replyToReviewThread(
                threadId = threadId,
                body = body,
            ).onSuccess { createdComment ->
                localState.update { state ->
                    val updatedThreads = state.reviewThreads.map { thread ->
                        if (thread.threadId == threadId) {
                            val alreadyPresent = thread.comments.any { it.id == createdComment.id }
                            val nextComments = if (alreadyPresent) thread.comments else thread.comments + createdComment
                            val nextDbIds = if (createdComment.databaseId > 0L &&
                                createdComment.databaseId !in thread.commentDatabaseIds
                            ) {
                                thread.commentDatabaseIds + createdComment.databaseId
                            } else {
                                thread.commentDatabaseIds
                            }
                            thread.copy(
                                comments = nextComments,
                                commentDatabaseIds = nextDbIds,
                            )
                        } else {
                            thread
                        }
                    }
                    _replyDraft.value = ""
                    state.copy(
                        reviewThreads = updatedThreads,
                        activeReplyThreadId = null,
                        isSubmittingReply = false,
                        pendingDiscardAction = null,
                        snackbarMessage = "Reply posted",
                    )
                }
            }.onFailure { error ->
                localState.update {
                    it.copy(
                        isSubmittingReply = false,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    fun submitInlineComment(addToReview: Boolean = true) {
        val key = diffKey.value ?: return
        val currentFile = uiState.value.currentFile ?: return
        val endLineRaw = localState.value.activeComposerLine ?: return
        val startLineRaw = localState.value.composerStartLine
        val side = localState.value.composerSide
        val body = _composerDraft.value.trim()
        if (body.isEmpty() || localState.value.isSubmittingInlineComment) return

        val effectiveStartLine = if (startLineRaw != null && startLineRaw != endLineRaw) {
            minOf(startLineRaw, endLineRaw)
        } else {
            null
        }
        val effectiveEndLine = if (startLineRaw != null) {
            maxOf(startLineRaw, endLineRaw)
        } else {
            endLineRaw
        }
        val lineLabel = if (effectiveStartLine != null) {
            "lines $effectiveStartLine–$effectiveEndLine"
        } else {
            "line $effectiveEndLine"
        }

        val parts = key.repoFullName.split("/")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            localState.update {
                it.copy(snackbarMessage = "Invalid repository name: ${key.repoFullName}")
            }
            return
        }

        localState.update { it.copy(isSubmittingInlineComment = true) }
        scope.launch {
            localState.update { it.copy(isSubmittingInlineComment = true, pendingDiscardAction = null) }
            val owner = parts[0]
            val repo = parts[1]
            var activePending = if (addToReview) localState.value.pendingReview else null
            if (addToReview && activePending == null) {
                val started = repository.startPendingPullRequestReview(
                    owner = owner,
                    repo = repo,
                    number = key.prNumber,
                    commitOid = localState.value.headCommitSha,
                )
                val startedReview = started.getOrNull()
                if (startedReview == null) {
                    val error = started.exceptionOrNull()
                    localState.update {
                        it.copy(
                            isSubmittingInlineComment = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                    return@launch
                }
                activePending = startedReview
                localState.update { it.copy(pendingReview = startedReview) }
            }
            repository.createPullRequestReviewThread(
                owner = owner,
                repo = repo,
                number = key.prNumber,
                path = currentFile.path,
                startLine = effectiveStartLine,
                line = effectiveEndLine,
                side = side,
                body = body,
                pullRequestReviewId = activePending?.reviewId,
            ).onSuccess { createdThread ->
                localState.update { state ->
                    val normalizedThread = createdThread.copy(
                        path = createdThread.path.ifBlank { currentFile.path },
                        line = createdThread.line ?: effectiveEndLine,
                        startLine = createdThread.startLine ?: effectiveStartLine,
                        diffSide = createdThread.diffSide.ifBlank { side },
                        isPending = createdThread.isPending || addToReview,
                        comments = if (addToReview) {
                            createdThread.comments.map { it.copy(isPending = true) }
                        } else {
                            createdThread.comments
                        },
                    )
                    val filtered = state.reviewThreads.filterNot { it.threadId == normalizedThread.threadId }
                    val updatedPending = if (addToReview && activePending != null) {
                        val currentPending = state.pendingReview ?: activePending
                        currentPending.copy(commentCount = currentPending.commentCount + 1)
                    } else {
                        state.pendingReview
                    }
                    _composerDraft.value = ""
                    composerInitialDraft.value = ""
                    state.copy(
                        isSubmittingInlineComment = false,
                        reviewThreads = filtered + normalizedThread,
                        pendingReview = updatedPending,
                        activeComposerLine = null,
                        composerStartLine = null,
                        pendingDiscardAction = null,
                        snackbarMessage = if (addToReview) {
                            "Added to pending review on $lineLabel"
                        } else {
                            "Comment posted on $lineLabel"
                        },
                    )
                }
                rememberDiffSnapshot(key)
            }.onFailure { error ->
                if (addToReview && activePending != null) {
                    val refreshed = repository.getPendingPullRequestReview(owner, repo, key.prNumber)
                    if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                        localState.update {
                            it.copy(
                                isSubmittingInlineComment = false,
                                pendingReview = null,
                                snackbarMessage = "Your pending review was already submitted or discarded on " +
                                    "GitHub. Your comment draft was kept.",
                            )
                        }
                        refreshReviewThreads(key)
                        return@onFailure
                    }
                }
                localState.update {
                    it.copy(
                        isSubmittingInlineComment = false,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    fun toggleResolveThread(threadId: String) {
        if (threadId.isBlank() || threadId.startsWith("legacy-")) {
            localState.update {
                it.copy(snackbarMessage = "Thread cannot be resolved yet — refresh to sync review threads")
            }
            return
        }
        val targetThread = uiState.value.threadsByFile.values
            .asSequence()
            .flatten()
            .firstOrNull { it.threadId == threadId }
            ?: return

        if (threadId in localState.value.resolvingThreadIds) return

        val previousResolved = targetThread.isResolved
        val nextResolved = !previousResolved

        localState.update { state ->
            state.copy(
                threadResolvedOverrides = state.threadResolvedOverrides + (threadId to nextResolved),
                resolvingThreadIds = state.resolvingThreadIds + threadId,
            )
        }

        scope.launch {
            val result = if (nextResolved) {
                repository.resolveReviewThread(threadId)
            } else {
                repository.unresolveReviewThread(threadId)
            }
            result.onSuccess {
                localState.update { state ->
                    val updatedThreads = state.reviewThreads.map { thread ->
                        if (thread.threadId == threadId) thread.copy(isResolved = nextResolved) else thread
                    }
                    state.copy(
                        reviewThreads = updatedThreads,
                        resolvingThreadIds = state.resolvingThreadIds - threadId,
                        snackbarMessage = if (nextResolved) {
                            "Conversation resolved"
                        } else {
                            "Conversation unresolved"
                        },
                    )
                }
            }.onFailure { error ->
                localState.update { state ->
                    state.copy(
                        threadResolvedOverrides = state.threadResolvedOverrides + (threadId to previousResolved),
                        resolvingThreadIds = state.resolvingThreadIds - threadId,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    fun openFileTreeSheet() {
        localState.update { it.copy(isFileTreeSheetOpen = true) }
    }

    fun dismissFileTreeSheet() {
        localState.update { it.copy(isFileTreeSheetOpen = false) }
    }

    fun openReviewSheet() {
        if (localState.value.isSubmittingReview || localState.value.isDiscardingReview) return
        localState.update { it.copy(isReviewSheetOpen = true) }
    }

    fun dismissReviewSheet() {
        if (localState.value.isSubmittingReview || localState.value.isDiscardingReview) return
        localState.update { it.copy(isReviewSheetOpen = false) }
    }

    fun setReviewOption(option: DiffReviewSubmitOption) {
        if (localState.value.isSubmittingReview || localState.value.isDiscardingReview) return
        localState.update { it.copy(selectedReviewOption = option) }
    }

    fun updateReviewSummaryDraft(text: String) {
        if (localState.value.isSubmittingReview || localState.value.isDiscardingReview) return
        _reviewSummaryDraft.value = text
    }

    fun submitReview() {
        val key = diffKey.value ?: return
        val currentLocal = localState.value
        val option = currentLocal.selectedReviewOption
        val summary = _reviewSummaryDraft.value.trim()
        val activePending = currentLocal.pendingReview
        val effectivePendingCount = if (activePending != null) {
            maxOf(
                activePending.commentCount,
                currentLocal.reviewThreads.sumOf { thread -> thread.comments.count { it.isPending } },
            )
        } else {
            0
        }

        if (!canSubmitPrReview(option, summary, effectivePendingCount)) {
            localState.update {
                it.copy(
                    snackbarMessage = reviewSummaryValidationMessage(option, summary, effectivePendingCount)
                        ?: "Add a summary comment to submit this review.",
                )
            }
            return
        }

        var acquired = false
        localState.update { current ->
            if (current.isSubmittingReview || current.isDiscardingReview) {
                current
            } else {
                acquired = true
                current.copy(isSubmittingReview = true)
            }
        }
        if (!acquired) return

        val event = when (option) {
            DiffReviewSubmitOption.APPROVE -> "APPROVE"
            DiffReviewSubmitOption.COMMENT -> "COMMENT"
            DiffReviewSubmitOption.REQUEST_CHANGES -> "REQUEST_CHANGES"
        }

        scope.launch {
            val result = if (activePending != null) {
                repository.submitPendingPullRequestReview(
                    repoFullName = key.repoFullName,
                    prNumber = key.prNumber,
                    pullRequestReviewId = activePending.reviewId,
                    event = event,
                    body = summary,
                )
            } else {
                repository.submitPullRequestReview(
                    repoFullName = key.repoFullName,
                    prNumber = key.prNumber,
                    event = event,
                    body = summary,
                )
            }
            result.onSuccess {
                if (diffKey.value != key) return@onSuccess
                _reviewSummaryDraft.value = ""
                localState.update { state ->
                    val settledThreads = state.reviewThreads.map { thread ->
                        if (thread.isPending) {
                            thread.copy(
                                isPending = false,
                                comments = thread.comments.map { it.copy(isPending = false) },
                            )
                        } else {
                            thread
                        }
                    }
                    state.copy(
                        isSubmittingReview = false,
                        isReviewSheetOpen = false,
                        pendingReview = null,
                        reviewThreads = settledThreads,
                        snackbarMessage = "Review submitted (${option.label})",
                    )
                }
                rememberDiffSnapshot(key)
                refreshReviewThreads(key)
            }.onFailure { error ->
                if (diffKey.value != key) return@onFailure
                if (activePending != null) {
                    val parts = key.repoFullName.split("/")
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        val refreshed = repository.getPendingPullRequestReview(parts[0], parts[1], key.prNumber)
                        if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                            localState.update { state ->
                                state.copy(
                                    isSubmittingReview = false,
                                    pendingReview = null,
                                    reviewThreads = state.reviewThreads.filterNot { it.isPending },
                                    snackbarMessage = "Your pending review was already submitted or discarded on " +
                                        "GitHub. Your summary draft was kept so you can submit a new review.",
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                            return@onFailure
                        }
                    }
                }
                localState.update {
                    it.copy(
                        isSubmittingReview = false,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    fun discardPendingReview() {
        val key = diffKey.value ?: return
        val currentLocal = localState.value
        val activePending = currentLocal.pendingReview ?: return
        if (currentLocal.isSubmittingReview || currentLocal.isDiscardingReview) return

        localState.update { it.copy(isDiscardingReview = true) }
        scope.launch {
            repository.deletePendingPullRequestReview(
                repoFullName = key.repoFullName,
                prNumber = key.prNumber,
                pullRequestReviewId = activePending.reviewId,
            ).onSuccess {
                localState.update { state ->
                    state.copy(
                        isDiscardingReview = false,
                        isReviewSheetOpen = false,
                        pendingReview = null,
                        reviewThreads = state.reviewThreads.filterNot { it.isPending },
                        snackbarMessage = "Pending review discarded",
                    )
                }
                rememberDiffSnapshot(key)
                refreshReviewThreads(key)
            }.onFailure { error ->
                val parts = key.repoFullName.split("/")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    val refreshed = repository.getPendingPullRequestReview(parts[0], parts[1], key.prNumber)
                    if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                        localState.update { state ->
                            state.copy(
                                isDiscardingReview = false,
                                isReviewSheetOpen = false,
                                pendingReview = null,
                                reviewThreads = state.reviewThreads.filterNot { it.isPending },
                                snackbarMessage = "Your pending review was already submitted or discarded on GitHub.",
                            )
                        }
                        rememberDiffSnapshot(key)
                        refreshReviewThreads(key)
                        return@onFailure
                    }
                }
                localState.update {
                    it.copy(
                        isDiscardingReview = false,
                        snackbarError = GitHubErrorFormatter.classify(error),
                        snackbarMessage = null,
                    )
                }
            }
        }
    }

    private fun refreshReviewThreads(expectedKey: DiffKey) {
        val parts = expectedKey.repoFullName.split("/")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
        threadsMetadataJob?.cancel()
        threadsMetadataJob = scope.launch {
            repository.getPullRequestReviewThreads(parts[0], parts[1], expectedKey.prNumber)
                .onSuccess { threads ->
                    if (diffKey.value != expectedKey) return@launch
                    localState.update { it.copy(reviewThreads = threads) }
                    rememberDiffSnapshot(expectedKey)
                }
        }
    }

    fun clearSnackbar() {
        localState.update { it.copy(snackbarMessage = null, snackbarError = null) }
    }

    companion object {
        internal fun createForTest(
            repository: LitHubRepository,
            scope: CoroutineScope,
            computeDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
        ): DiffReviewViewModel = DiffReviewViewModel(
            repository = repository,
            customScope = scope,
            computeDispatcher = computeDispatcher,
        )
    }
}
