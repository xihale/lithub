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
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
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
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

enum class DiffViewMode(
    val label: String,
) {
    UNIFIED("Unified"),
    SPLIT("Split"),
}

enum class DiffReviewSubmitOption(
    val label: String,
) {
    APPROVE("Approve"),
    COMMENT("Comment"),
    REQUEST_CHANGES("Request Changes"),
}

enum class SuggestionCommitIneligibleReason {
    OUTDATED,
    PENDING,
    LEFT_SIDE,
    HISTORICAL_DIFF,
    PR_CLOSED,
    PR_MERGED,
    PR_LOCKED,
    READ_ONLY,
}

sealed interface SuggestionCommitEligibility {
    data object Eligible : SuggestionCommitEligibility

    data class Ineligible(
        val reason: SuggestionCommitIneligibleReason,
    ) : SuggestionCommitEligibility
}

@Immutable
data class SuggestionCommitRequest(
    val suggestionKey: String,
    val threadId: String,
    val filePath: String,
    val startLine: Int?,
    val endLine: Int,
    val suggestedLines: ImmutableList<String>,
    val suggestionAuthorLogin: String,
)

@Immutable
data class SuggestionCommitSheetState(
    val request: SuggestionCommitRequest,
    val targetRepoFullName: String,
    val targetBranch: String,
    val coAuthorTrailer: String?,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isConflictError: Boolean = false,
)

internal const val MAX_TARGET_COMMENT_AUTO_PAGINATION_PAGES = 5

internal fun PullRequestReviewThread.matchesReviewCommentId(targetCommentId: Long): Boolean =
    targetCommentId > 0L &&
        (
            targetCommentId in commentDatabaseIds ||
                comments.any { it.databaseId == targetCommentId }
        )

internal fun suggestionCardKey(
    threadId: String,
    commentId: String,
    suggestionIndex: Int,
): String = "$threadId:$commentId:$suggestionIndex"

internal fun evaluateSuggestionCommitEligibility(
    prDetail: PullRequestDetail?,
    thread: PullRequestReviewThread,
    comment: PrReviewThreadComment,
    isHistoricalOrFallbackDiff: Boolean,
): SuggestionCommitEligibility {
    val line = thread.line
    val startLine = thread.startLine
    return when {
        thread.isOutdated -> SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.OUTDATED)
        thread.isPending || comment.isPending ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PENDING)
        !thread.diffSide.equals("RIGHT", ignoreCase = true) ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.LEFT_SIDE)
        thread.path.isBlank() || line == null || line <= 0 ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.READ_ONLY)
        startLine != null && (startLine <= 0 || startLine > line) ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.READ_ONLY)
        isHistoricalOrFallbackDiff ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.HISTORICAL_DIFF)
        prDetail == null -> SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.READ_ONLY)
        prDetail.state == PrState.MERGED ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_MERGED)
        prDetail.state == PrState.CLOSED ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_CLOSED)
        prDetail.locked -> SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.PR_LOCKED)
        !prDetail.viewerCanWrite || prDetail.sourceBranch.isBlank() ->
            SuggestionCommitEligibility.Ineligible(SuggestionCommitIneligibleReason.READ_ONLY)
        else -> SuggestionCommitEligibility.Eligible
    }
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
    val loadMoreFilesError: GitHubError? = null,
    val showDiscardDialog: Boolean = false,
    val prDetail: PullRequestDetail? = null,
    val committedSuggestionKeys: ImmutableSet<String> = persistentSetOf(),
    val suggestionCommitSheet: SuggestionCommitSheetState? = null,
    val targetReviewCommentId: Long? = null,
    val resolvedTargetThreadId: String? = null,
    val resolvedTargetFilePath: String? = null,
    val hasFocusedTargetReviewComment: Boolean = false,
    val targetReviewCommentNotFound: Boolean = false,
) {
    val isHistoricalDiffView: Boolean
        get() = isRangeFallback || (!baseSha.isNullOrBlank() && !headSha.isNullOrBlank())

    val isSubmittingDraft: Boolean
        get() = isSubmittingInlineComment || isSubmittingReply || isSubmittingReview || isDiscardingReview

    val currentFile: DiffFile?
        get() = files.getOrNull(selectedFileIndex)

    val hasPendingReview: Boolean
        get() = pendingReview != null

    val pendingCommentCount: Int
        get() {
            val active = pendingReview ?: return 0
            val localPendingComments =
                threadsByFile.values.sumOf { threads ->
                    threads.sumOf { thread -> thread.comments.count { it.isPending } }
                }
            return maxOf(active.commentCount, localPendingComments)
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
    data class SelectFile(
        val index: Int,
    ) : PendingDiffDiscardAction

    data object PreviousFile : PendingDiffDiscardAction

    data object NextFile : PendingDiffDiscardAction

    data class ClickDiffLine(
        val lineNumber: Int,
        val side: String,
    ) : PendingDiffDiscardAction

    data class OpenThreadReply(
        val threadId: String,
    ) : PendingDiffDiscardAction

    data object DismissLineComposer : PendingDiffDiscardAction

    data object DismissThreadReply : PendingDiffDiscardAction

    data object DismissReviewSheet : PendingDiffDiscardAction

    data object NavigateBack : PendingDiffDiscardAction
}

private fun isComposerDraftDirty(
    draft: String,
    initialDraft: String,
): Boolean =
    draft.isNotBlank() &&
        (initialDraft.isBlank() || draft.trim() != initialDraft.trim())

private data class DiffSnapshot(
    val files: List<DiffFile> = emptyList(),
    val threads: List<PullRequestReviewThread> = emptyList(),
    val headCommitSha: String? = null,
    val pendingReview: PendingPullRequestReview? = null,
    val prDetail: PullRequestDetail? = null,
)

private data class DiffMergeInputs(
    val loadedFilesKey: DiffKey?,
    val loadedFiles: List<DiffFile>,
    val isRangeFallback: Boolean,
    val reviewThreads: List<PullRequestReviewThread>,
    val threadResolvedOverrides: Map<String, Boolean>,
    val viewedOverrides: Map<String, Boolean>,
    val addedInlineComments: Map<String, List<InlineReviewComment>>,
)

private data class MergedDiffDomainState(
    val key: DiffKey?,
    val mergedFiles: ImmutableList<DiffFile>,
    val threadsByFile: ImmutableMap<String, ImmutableList<PullRequestReviewThread>>,
    val mergeInputs: DiffMergeInputs,
)

private data class DiffLocalState(
    val selectedFileIndex: Int = 0,
    val diffMode: DiffViewMode = DiffViewMode.UNIFIED,
    val defaultWrapLines: Boolean = false,
    val wrapLinesOverride: Boolean? = null,
    val activeComposerLine: Int? = null,
    val composerStartLine: Int? = null,
    val composerSide: String = "RIGHT",
    val isSelectingRange: Boolean = false,
    val rangeAnchorLine: Int? = null,
    val rangeAnchorSide: String = "RIGHT",
    val activeReplyThreadId: String? = null,
    val isSubmittingReply: Boolean = false,
    val isFileTreeSheetOpen: Boolean = false,
    val pendingReview: PendingPullRequestReview? = null,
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
    val loadMoreFilesError: GitHubError? = null,
    val isRangeFallback: Boolean = false,
    val pendingDiscardAction: PendingDiffDiscardAction? = null,
    val prDetail: PullRequestDetail? = null,
    val committedSuggestionKeys: Set<String> = emptySet(),
    val suggestionCommitSheet: SuggestionCommitSheetState? = null,
    val targetReviewCommentId: Long? = null,
    val resolvedTargetThreadId: String? = null,
    val resolvedTargetFilePath: String? = null,
    val hasFocusedTargetReviewComment: Boolean = false,
    val targetReviewCommentNotFound: Boolean = false,
    val reviewThreadsLoaded: Boolean = false,
    val initialFilesLoaded: Boolean = false,
    val targetAutoPaginationPagesLoaded: Int = 0,
) {
    val effectiveWrapLines: Boolean
        get() = wrapLinesOverride ?: defaultWrapLines

    fun toMergeInputs(): DiffMergeInputs =
        DiffMergeInputs(
            loadedFilesKey = loadedFilesKey,
            loadedFiles = loadedFiles,
            isRangeFallback = isRangeFallback,
            reviewThreads = reviewThreads,
            threadResolvedOverrides = threadResolvedOverrides,
            viewedOverrides = viewedOverrides,
            addedInlineComments = addedInlineComments,
        )
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiffReviewViewModel
    @VisibleForTesting
    internal constructor(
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
        private val mergeComputationCountBacking = AtomicInteger(0)

        @VisibleForTesting
        internal val mergeComputationCount: Int
            get() = mergeComputationCountBacking.get()
        private val _composerDraft = MutableStateFlow("")
        val composerDraft: StateFlow<String> = _composerDraft.asStateFlow()
        private val composerInitialDraft = MutableStateFlow("")
        private val _replyDraft = MutableStateFlow("")
        val replyDraft: StateFlow<String> = _replyDraft.asStateFlow()
        private val reviewCoordinator =
            PrReviewSubmissionCoordinator(
                repository = repository,
                scope = scope,
            )
        val reviewSummaryDraft: StateFlow<String> = reviewCoordinator.reviewSummaryDraft
        private val _suggestionCommitTitle = MutableStateFlow("")
        val suggestionCommitTitle: StateFlow<String> = _suggestionCommitTitle.asStateFlow()
        private val _suggestionCommitDescription = MutableStateFlow("")
        val suggestionCommitDescription: StateFlow<String> = _suggestionCommitDescription.asStateFlow()

        private fun hasDirtyComposerDraft(): Boolean =
            isComposerDraftDirty(_composerDraft.value, composerInitialDraft.value)

        private fun hasDirtyReplyDraft(): Boolean = _replyDraft.value.isNotBlank()

        private fun hasDirtyInlineDraft(): Boolean = hasDirtyComposerDraft() || hasDirtyReplyDraft()

        private fun hasDirtyReviewSummaryDraft(): Boolean = reviewCoordinator.hasDirtySummaryDraft

        private fun hasUnsavedDraft(): Boolean = hasDirtyInlineDraft() || hasDirtyReviewSummaryDraft()

        val hasUnsavedDraft: StateFlow<Boolean> =
            combine(
                _composerDraft,
                composerInitialDraft,
                _replyDraft,
                reviewCoordinator.reviewSummaryDraft,
            ) { composer, initial, reply, reviewSummary ->
                isComposerDraftDirty(composer, initial) || reply.isNotBlank() || reviewSummary.isNotBlank()
            }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = false,
                )
        private var filesMetadataJob: Job? = null
        private var commitsMetadataJob: Job? = null
        private var threadsMetadataJob: Job? = null
        private var pendingReviewObserveJob: Job? = null
        private var prDetailJob: Job? = null
        private val diffSnapshots = mutableMapOf<DiffKey, DiffSnapshot>()

        private val observedFiles =
            diffKey
                .filterNotNull()
                .flatMapLatest { key ->
                    repository
                        .observeDiffFiles(key.repoFullName, key.prNumber)
                        .onStart { emit(emptyList()) }
                }

        private val mergeInputs =
            localState
                .map { it.toMergeInputs() }
                .distinctUntilChanged()

        private val mergedDomainState =
            combine(
                diffKey,
                observedFiles,
                mergeInputs,
            ) { key, observed, inputs ->
                mergeComputationCountBacking.incrementAndGet()
                val files =
                    if (key != null && key.isCommitRange && !inputs.isRangeFallback) {
                        if (inputs.loadedFilesKey == key) inputs.loadedFiles else emptyList()
                    } else {
                        observed.ifEmpty {
                            if (key != null && inputs.loadedFilesKey == key) inputs.loadedFiles else emptyList()
                        }
                    }
                val threadsByPathFromGraphQl =
                    inputs.reviewThreads
                        .map { thread ->
                            val resolvedOverride = inputs.threadResolvedOverrides[thread.threadId]
                            if (resolvedOverride != null && resolvedOverride != thread.isResolved) {
                                thread.copy(isResolved = resolvedOverride)
                            } else {
                                thread
                            }
                        }.groupBy { it.path }

                val threadsByFile = LinkedHashMap<String, ImmutableList<PullRequestReviewThread>>()
                val mergedFiles =
                    files
                        .map { file ->
                            val effectiveViewed = inputs.viewedOverrides[file.path] ?: file.isViewed
                            val graphqlThreads = threadsByPathFromGraphQl[file.path].orEmpty()

                            val coveredDbIds =
                                buildSet {
                                    graphqlThreads.forEach { thread ->
                                        thread.commentDatabaseIds.forEach { if (it > 0L) add(it) }
                                        thread.comments.forEach { if (it.databaseId > 0L) add(it.databaseId) }
                                    }
                                }
                            val coveredThreadIds = graphqlThreads.mapTo(mutableSetOf()) { it.threadId }

                            val allInlineComments =
                                file.hunks.flatMap { it.inlineComments } +
                                    inputs.addedInlineComments[file.path].orEmpty()
                            val legacyComments =
                                allInlineComments
                                    .filter { comment ->
                                        val coveredByDb = comment.databaseId > 0L && comment.databaseId in coveredDbIds
                                        val coveredByThread =
                                            !comment.threadId.isNullOrBlank() && comment.threadId in coveredThreadIds
                                        !coveredByDb && !coveredByThread
                                    }

                            val fallbackThreads =
                                legacyComments
                                    .groupBy { it.threadId?.takeIf { id -> id.isNotBlank() } ?: "legacy-${it.id}" }
                                    .map { (groupKey, groupComments) ->
                                        val first = groupComments.first()
                                        val resolvedThreadId = first.threadId?.takeIf { it.isNotBlank() } ?: ""
                                        val effectiveResolved =
                                            if (
                                                resolvedThreadId.isNotBlank() &&
                                                resolvedThreadId in inputs.threadResolvedOverrides
                                            ) {
                                                inputs.threadResolvedOverrides.getValue(resolvedThreadId)
                                            } else {
                                                first.isResolved
                                            }
                                        PullRequestReviewThread(
                                            threadId = resolvedThreadId.ifBlank { groupKey },
                                            isResolved = effectiveResolved,
                                            commentDatabaseIds =
                                                groupComments.mapNotNull {
                                                    it.databaseId.takeIf { id ->
                                                        id >
                                                            0L
                                                    }
                                                },
                                            path = file.path,
                                            line = first.lineNumber,
                                            startLine = null,
                                            diffSide = "RIGHT",
                                            isOutdated = false,
                                            comments =
                                                groupComments.map { c ->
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
                    mergeInputs = inputs,
                )
            }.flowOn(computeDispatcher)
                .distinctUntilChanged()

        val uiState: StateFlow<DiffReviewUiState> =
            combine(
                mergedDomainState,
                localState,
                reviewCoordinator.state,
            ) { domain, local, reviewState ->
                if (domain.mergeInputs != local.toMergeInputs()) {
                    return@combine null
                }
                val mergedFiles = domain.mergedFiles
                val clampedIndex =
                    if (mergedFiles.isEmpty()) {
                        0
                    } else {
                        local.selectedFileIndex.coerceIn(
                            0,
                            mergedFiles.lastIndex,
                        )
                    }
                val isLoading = local.isLoading && mergedFiles.isEmpty()
                val resolvedErrorMessage =
                    local.errorMessage
                        ?: local.loadError?.let { GitHubErrorFormatter.run { it.defaultEnglish() } }
                val loadState: LoadState<ImmutableList<DiffFile>> =
                    when {
                        isLoading -> LoadState.Loading
                        mergedFiles.isEmpty() && (local.loadError != null || resolvedErrorMessage != null) ->
                            LoadState.Error(
                                resolvedErrorMessage.orEmpty(),
                                local.loadError,
                            )
                        mergedFiles.isEmpty() -> LoadState.Empty
                        local.loadError != null || resolvedErrorMessage != null ->
                            LoadState.StaleContent(
                                data = mergedFiles,
                                errorMessage = resolvedErrorMessage.orEmpty(),
                                isRefreshing = local.isLoading,
                                error = local.loadError,
                            )
                        else ->
                            LoadState.Content(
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
                    wrapLines = local.effectiveWrapLines,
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
                    isReviewSheetOpen = reviewState.isReviewSheetOpen,
                    selectedReviewOption = reviewState.selectedReviewOption,
                    pendingReview = local.pendingReview,
                    isSubmittingReview = reviewState.isSubmittingReview,
                    isDiscardingReview = reviewState.isDiscardingReview,
                    snackbarMessage = local.snackbarMessage,
                    errorMessage = resolvedErrorMessage,
                    snackbarError = local.snackbarError,
                    isLoading = isLoading,
                    loadState = loadState,
                    hasMoreFiles = local.hasMoreFiles,
                    isLoadingMoreFiles = local.isLoadingMoreFiles,
                    loadMoreFilesError = local.loadMoreFilesError,
                    showDiscardDialog = local.pendingDiscardAction != null,
                    prDetail = local.prDetail,
                    committedSuggestionKeys = local.committedSuggestionKeys.toImmutableSet(),
                    suggestionCommitSheet = local.suggestionCommitSheet,
                    targetReviewCommentId = local.targetReviewCommentId,
                    resolvedTargetThreadId = local.resolvedTargetThreadId,
                    resolvedTargetFilePath = local.resolvedTargetFilePath,
                    hasFocusedTargetReviewComment = local.hasFocusedTargetReviewComment,
                    targetReviewCommentNotFound = local.targetReviewCommentNotFound,
                )
            }.filterNotNull()
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = DiffReviewUiState(),
                )

        fun bind(
            repoFullName: String,
            prNumber: Int,
            baseSha: String? = null,
            headSha: String? = null,
            targetReviewCommentId: Long? = null,
        ) {
            val normalizedBase = baseSha?.takeIf { it.isNotBlank() }
            val normalizedHead = headSha?.takeIf { it.isNotBlank() }
            val normalizedTargetId = targetReviewCommentId?.takeIf { it > 0L }
            val next = DiffKey(repoFullName, prNumber, normalizedBase, normalizedHead)
            if (diffKey.value != next) {
                filesMetadataJob?.cancel()
                commitsMetadataJob?.cancel()
                threadsMetadataJob?.cancel()
                pendingReviewObserveJob?.cancel()
                prDetailJob?.cancel()
                val snapshot = diffSnapshots[next]
                val seededFiles = snapshot?.files.orEmpty()
                val seededThreads = snapshot?.threads.orEmpty()
                val hasCachedFiles = seededFiles.isNotEmpty()
                diffKey.value = next
                _composerDraft.value = ""
                composerInitialDraft.value = ""
                _replyDraft.value = ""
                reviewCoordinator.reset()
                _suggestionCommitTitle.value = ""
                _suggestionCommitDescription.value = ""
                localState.update {
                    it.copy(
                        selectedFileIndex = 0,
                        wrapLinesOverride = null,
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
                        loadMoreFilesError = null,
                        isRangeFallback = false,
                        headCommitSha = snapshot?.headCommitSha,
                        reviewThreads = seededThreads,
                        pendingReview = snapshot?.pendingReview,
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
                        prDetail = snapshot?.prDetail,
                        committedSuggestionKeys = emptySet(),
                        suggestionCommitSheet = null,
                        targetReviewCommentId = normalizedTargetId,
                        resolvedTargetThreadId = null,
                        resolvedTargetFilePath = null,
                        hasFocusedTargetReviewComment = false,
                        targetReviewCommentNotFound = false,
                        reviewThreadsLoaded = false,
                        initialFilesLoaded = false,
                        targetAutoPaginationPagesLoaded = 0,
                    )
                }
                pendingReviewObserveJob =
                    scope.launch {
                        repository
                            .observePendingPullRequestReview(repoFullName, prNumber)
                            .drop(1)
                            .collect { observedPending ->
                                if (diffKey.value != next) return@collect
                                localState.update { it.copy(pendingReview = observedPending) }
                                rememberDiffSnapshot(next)
                            }
                    }
                loadDiffMetadata(repoFullName, prNumber, normalizedBase, normalizedHead)
            } else if (normalizedTargetId != null && normalizedTargetId != localState.value.targetReviewCommentId) {
                localState.update {
                    it.copy(
                        targetReviewCommentId = normalizedTargetId,
                        resolvedTargetThreadId = null,
                        resolvedTargetFilePath = null,
                        hasFocusedTargetReviewComment = false,
                        targetReviewCommentNotFound = false,
                        targetAutoPaginationPagesLoaded = 0,
                    )
                }
                resolveTargetReviewComment()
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
                    loadMoreFilesError = null,
                    isRangeFallback = false,
                    resolvedTargetThreadId = null,
                    resolvedTargetFilePath = null,
                    targetReviewCommentNotFound = false,
                    reviewThreadsLoaded = false,
                    initialFilesLoaded = false,
                    targetAutoPaginationPagesLoaded = 0,
                )
            }
            loadDiffMetadata(key.repoFullName, key.prNumber, key.baseSha, key.headSha, isRetry = true)
        }

        fun markTargetReviewCommentFocused(targetCommentId: Long) {
            localState.update { state ->
                if (state.targetReviewCommentId == targetCommentId) {
                    state.copy(hasFocusedTargetReviewComment = true)
                } else {
                    state
                }
            }
        }

        fun clearTargetReviewCommentNotFound() {
            localState.update { state ->
                state.copy(
                    targetReviewCommentNotFound = false,
                    hasFocusedTargetReviewComment = true,
                )
            }
        }

        private fun rememberDiffSnapshot(key: DiffKey) {
            if (diffKey.value != key) return
            val state = localState.value
            diffSnapshots[key] =
                DiffSnapshot(
                    files = if (state.loadedFilesKey == key) state.loadedFiles else emptyList(),
                    threads = state.reviewThreads,
                    headCommitSha = state.headCommitSha,
                    pendingReview = state.pendingReview,
                    prDetail = state.prDetail,
                )
        }

        private fun loadDiffMetadata(
            repoFullName: String,
            prNumber: Int,
            baseSha: String? = null,
            headSha: String? = null,
            isRetry: Boolean = false,
        ) {
            val expectedKey = DiffKey(repoFullName, prNumber, baseSha, headSha)
            loadDiffFiles(repoFullName, prNumber, baseSha, headSha, expectedKey)
            commitsMetadataJob?.cancel()
            commitsMetadataJob =
                scope.launch {
                    repository
                        .getPullRequestCommits(repoFullName, prNumber)
                        .onSuccess { commits ->
                            if (diffKey.value != expectedKey) return@launch
                            val resolvedHeadSha = commits.lastOrNull()?.sha?.takeIf { it.isNotBlank() }
                            if (resolvedHeadSha != null) {
                                localState.update { it.copy(headCommitSha = resolvedHeadSha) }
                                rememberDiffSnapshot(expectedKey)
                            }
                        }
                }
            prDetailJob?.cancel()
            prDetailJob =
                scope.launch {
                    val detail =
                        try {
                            repository.getPullRequestDetail(repoFullName, prNumber)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            null
                        }
                    if (detail != null && diffKey.value == expectedKey) {
                        localState.update { it.copy(prDetail = detail) }
                        rememberDiffSnapshot(expectedKey)
                    }
                }
            loadDiffThreadsAndPending(repoFullName, prNumber, expectedKey, isRetry)
        }

        private fun loadDiffFiles(
            repoFullName: String,
            prNumber: Int,
            baseSha: String?,
            headSha: String?,
            expectedKey: DiffKey,
        ) {
            filesMetadataJob?.cancel()
            filesMetadataJob =
                scope.launch {
                    if (expectedKey.isCommitRange) {
                        repository
                            .getCommitRangeDiffFiles(repoFullName, baseSha!!, headSha!!)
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
                                        loadMoreFilesError = null,
                                        isRangeFallback = false,
                                        initialFilesLoaded = true,
                                    )
                                }
                                rememberDiffSnapshot(expectedKey)
                                resolveTargetReviewComment()
                            }.onFailure {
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
        }

        private fun loadDiffThreadsAndPending(
            repoFullName: String,
            prNumber: Int,
            expectedKey: DiffKey,
            isRetry: Boolean,
        ) {
            val parts = repoFullName.split("/")
            threadsMetadataJob?.cancel()
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                threadsMetadataJob =
                    scope.launch {
                        val metadataResult =
                            if (isRetry) {
                                repository.withForceRefreshCompat {
                                    repository.getPullRequestDiffReviewMetadataCompat(parts[0], parts[1], prNumber)
                                }
                            } else {
                                repository.getPullRequestDiffReviewMetadataCompat(parts[0], parts[1], prNumber)
                            }
                        metadataResult
                            .onSuccess { metadata ->
                                if (diffKey.value != expectedKey) return@launch
                                reviewCoordinator.prefillSummaryDraftIfBlank(metadata.pendingReview?.body)
                                localState.update { state ->
                                    state.copy(
                                        reviewThreads = metadata.reviewThreads,
                                        reviewThreadsLoaded = true,
                                        pendingReview = metadata.pendingReview,
                                    )
                                }
                                rememberDiffSnapshot(expectedKey)
                                resolveTargetReviewComment()
                            }.onFailure {
                                if (diffKey.value != expectedKey) return@launch
                                localState.update { state ->
                                    state.copy(reviewThreadsLoaded = true)
                                }
                                resolveTargetReviewComment()
                            }
                    }
            } else {
                localState.update { it.copy(reviewThreadsLoaded = true) }
                resolveTargetReviewComment()
            }
        }

        private suspend fun loadFullPrFiles(
            expectedKey: DiffKey,
            repoFullName: String,
            prNumber: Int,
        ) = kotlinx.coroutines.coroutineScope {
            val cachedFilesDeferred =
                async {
                    repository.observeDiffFiles(repoFullName, prNumber).first()
                }
            val pagedDeferred =
                async {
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
            pagedDeferred
                .await()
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
                            loadMoreFilesError = null,
                            initialFilesLoaded = true,
                        )
                    }
                    rememberDiffSnapshot(expectedKey)
                    resolveTargetReviewComment()
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    if (diffKey.value != expectedKey) return@coroutineScope
                    val classifiedError = GitHubErrorFormatter.classify(error)
                    val fallbackFiles = repository.getDiffFiles(repoFullName, prNumber)
                    if (diffKey.value != expectedKey) return@coroutineScope
                    localState.update { state ->
                        val cachedFiles = if (state.loadedFilesKey == expectedKey) state.loadedFiles else emptyList()
                        val resolvedFiles = fallbackFiles.ifEmpty { cachedFiles }
                        state.copy(
                            loadedFilesKey = expectedKey,
                            loadedFiles = resolvedFiles,
                            isLoading = false,
                            errorMessage = null,
                            loadError = classifiedError,
                            filesPage = 1,
                            hasMoreFiles = false,
                            isLoadingMoreFiles = false,
                            loadMoreFilesError = null,
                            initialFilesLoaded = true,
                        )
                    }
                    rememberDiffSnapshot(expectedKey)
                    resolveTargetReviewComment()
                }
        }

        private fun isSubmittingDraft(): Boolean =
            localState.value.isSubmittingInlineComment ||
                localState.value.isSubmittingReply ||
                reviewCoordinator.isBusy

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
            if (hasDirtyInlineDraft()) {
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
            if (hasDirtyInlineDraft()) {
                localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.PreviousFile) }
                return
            }
            performSelectFile(current.selectedFileIndex - 1)
        }

        fun nextFile() {
            val current = uiState.value
            if (!current.canGoNext || isSubmittingDraft()) return
            if (hasDirtyInlineDraft()) {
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
                is PendingDiffDiscardAction.OpenThreadReply -> performOpenThreadReply(action.threadId)
                PendingDiffDiscardAction.DismissLineComposer -> performDismissLineComposer()
                PendingDiffDiscardAction.DismissThreadReply -> performDismissThreadReply()
                PendingDiffDiscardAction.DismissReviewSheet -> performDismissReviewSheet()
                PendingDiffDiscardAction.NavigateBack -> {
                    performDismissLineComposer()
                    performDismissThreadReply()
                    performDismissReviewSheet()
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
            localState.update { it.copy(isLoadingMoreFiles = true, loadMoreFilesError = null) }
            scope.launch {
                repository
                    .getPullRequestFilesPaged(
                        repoFullName = key.repoFullName,
                        prNumber = key.prNumber,
                        page = nextPage,
                    ).onSuccess { paged ->
                        if (diffKey.value != key) return@launch
                        localState.update { current ->
                            val nextSelectedIndex =
                                if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                                    previousLastIndex + 1
                                } else {
                                    current.selectedFileIndex
                                }
                            if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                                _composerDraft.value = ""
                                composerInitialDraft.value = ""
                                _replyDraft.value = ""
                            }
                            val updatedLoadedFiles =
                                if (current.loadedFilesKey == key) {
                                    (current.loadedFiles + paged.items).distinctBy { it.path }
                                } else {
                                    current.loadedFiles
                                }
                            current.copy(
                                selectedFileIndex = nextSelectedIndex,
                                loadedFiles = updatedLoadedFiles,
                                filesPage = paged.page,
                                hasMoreFiles = paged.hasNextPage,
                                isLoadingMoreFiles = false,
                                loadMoreFilesError = null,
                                activeComposerLine =
                                    if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                                        null
                                    } else {
                                        current.activeComposerLine
                                    },
                                composerStartLine =
                                    if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                                        null
                                    } else {
                                        current.composerStartLine
                                    },
                                activeReplyThreadId =
                                    if (advanceToNextAfterLoad && paged.items.isNotEmpty()) {
                                        null
                                    } else {
                                        current.activeReplyThreadId
                                    },
                            )
                        }
                        resolveTargetReviewComment()
                    }.onFailure { error ->
                        if (diffKey.value != key) return@launch
                        val classified = GitHubErrorFormatter.classify(error)
                        localState.update {
                            it.copy(
                                isLoadingMoreFiles = false,
                                loadMoreFilesError = classified,
                                snackbarError = classified,
                                snackbarMessage = null,
                            )
                        }
                        resolveTargetReviewComment(paginationFailed = true)
                    }
            }
        }

        private fun resolveTargetReviewComment(paginationFailed: Boolean = false) {
            val state = localState.value
            val targetId = state.targetReviewCommentId
            if (targetId == null || state.hasFocusedTargetReviewComment || state.targetReviewCommentNotFound) return

            val currentFiles = currentFilesForTargetResolution(state)
            val matchingThread = findMatchingTargetThread(state, currentFiles, targetId)
            if (matchingThread != null) {
                val fileIndex = currentFiles.indexOfFirst { it.path == matchingThread.path }
                if (fileIndex >= 0) {
                    selectResolvedTargetFile(fileIndex, matchingThread)
                } else {
                    handleUnloadedTargetFile(state, paginationFailed)
                }
            } else if (state.reviewThreadsLoaded && state.initialFilesLoaded && !state.isLoadingMoreFiles) {
                localState.update { it.copy(targetReviewCommentNotFound = true) }
            }
        }

        private fun currentFilesForTargetResolution(state: DiffLocalState): List<DiffFile> {
            val loaded = if (state.loadedFilesKey == diffKey.value) state.loadedFiles else emptyList()
            val observed = uiState.value.files
            return if (loaded.size >= observed.size) loaded else observed
        }

        private fun findMatchingTargetThread(
            state: DiffLocalState,
            files: List<DiffFile>,
            targetId: Long,
        ): PullRequestReviewThread? {
            val graphQlMatch = state.reviewThreads.firstOrNull { it.matchesReviewCommentId(targetId) }
            if (graphQlMatch != null) return graphQlMatch
            val legacyFile =
                files.firstOrNull { file ->
                    file.hunks.any { hunk -> hunk.inlineComments.any { it.databaseId == targetId } }
                }
            return legacyFile?.let { file ->
                val comment =
                    file.hunks
                        .asSequence()
                        .flatMap { it.inlineComments.asSequence() }
                        .first { it.databaseId == targetId }
                PullRequestReviewThread(
                    threadId = comment.threadId?.takeIf { it.isNotBlank() } ?: "legacy-${comment.id}",
                    isResolved = comment.isResolved,
                    commentDatabaseIds = listOf(targetId),
                    path = file.path,
                    line = comment.lineNumber,
                )
            }
        }

        private fun selectResolvedTargetFile(
            fileIndex: Int,
            thread: PullRequestReviewThread,
        ) {
            if (localState.value.selectedFileIndex != fileIndex) {
                _composerDraft.value = ""
                composerInitialDraft.value = ""
                _replyDraft.value = ""
            }
            localState.update {
                it.copy(
                    selectedFileIndex = fileIndex,
                    resolvedTargetThreadId = thread.threadId,
                    resolvedTargetFilePath = thread.path,
                    targetReviewCommentNotFound = false,
                    activeComposerLine = null,
                    composerStartLine = null,
                    isSelectingRange = false,
                    rangeAnchorLine = null,
                    activeReplyThreadId = null,
                    isFileTreeSheetOpen = false,
                )
            }
        }

        private fun handleUnloadedTargetFile(
            state: DiffLocalState,
            paginationFailed: Boolean,
        ) {
            if (!state.initialFilesLoaded || state.isLoadingMoreFiles) return
            val canAutoPaginate =
                !paginationFailed &&
                    state.hasMoreFiles &&
                    state.targetAutoPaginationPagesLoaded < MAX_TARGET_COMMENT_AUTO_PAGINATION_PAGES
            if (canAutoPaginate) {
                localState.update {
                    it.copy(targetAutoPaginationPagesLoaded = it.targetAutoPaginationPagesLoaded + 1)
                }
                loadMoreFiles(advanceToNextAfterLoad = false)
            } else {
                localState.update { it.copy(targetReviewCommentNotFound = true) }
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
                    repository
                        .setPullRequestFileViewed(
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

        fun syncDefaultWrapLines(defaultWrap: Boolean) {
            localState.update { state ->
                if (state.defaultWrapLines == defaultWrap) state else state.copy(defaultWrapLines = defaultWrap)
            }
        }

        fun toggleWrapLines() {
            localState.update { state ->
                state.copy(wrapLinesOverride = !state.effectiveWrapLines)
            }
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

        private fun performDiffLineClick(
            lineNumber: Int,
            side: String,
        ) {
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

        fun onDiffLineClicked(
            lineNumber: Int,
            side: String = "RIGHT",
        ) {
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
                repository
                    .replyToReviewThread(
                        threadId = threadId,
                        body = body,
                    ).onSuccess { createdComment ->
                        localState.update { state ->
                            val updatedThreads =
                                state.reviewThreads.map { thread ->
                                    if (thread.threadId == threadId) {
                                        val alreadyPresent = thread.comments.any { it.id == createdComment.id }
                                        val nextComments =
                                            if (alreadyPresent) {
                                                thread.comments
                                            } else {
                                                thread.comments +
                                                    createdComment
                                            }
                                        val nextDbIds =
                                            if (
                                                createdComment.databaseId > 0L &&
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

            val effectiveStartLine =
                if (startLineRaw != null && startLineRaw != endLineRaw) {
                    minOf(startLineRaw, endLineRaw)
                } else {
                    null
                }
            val effectiveEndLine =
                if (startLineRaw != null) {
                    maxOf(startLineRaw, endLineRaw)
                } else {
                    endLineRaw
                }
            val lineLabel =
                if (effectiveStartLine != null) {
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
                    val started =
                        repository.startPendingPullRequestReview(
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
                repository
                    .createPullRequestReviewThread(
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
                            val normalizedThread =
                                createdThread.copy(
                                    path = createdThread.path.ifBlank { currentFile.path },
                                    line = createdThread.line ?: effectiveEndLine,
                                    startLine = createdThread.startLine ?: effectiveStartLine,
                                    diffSide = createdThread.diffSide.ifBlank { side },
                                    isPending = createdThread.isPending || addToReview,
                                    comments =
                                        if (addToReview) {
                                            createdThread.comments.map { it.copy(isPending = true) }
                                        } else {
                                            createdThread.comments
                                        },
                                )
                            val filtered = state.reviewThreads.filterNot { it.threadId == normalizedThread.threadId }
                            val updatedPending =
                                if (addToReview && activePending != null) {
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
                                snackbarMessage =
                                    if (addToReview) {
                                        "Added to pending review on $lineLabel"
                                    } else {
                                        "Comment posted on $lineLabel"
                                    },
                            )
                        }
                        rememberDiffSnapshot(key)
                    }.onFailure { error ->
                        if (addToReview && activePending != null) {
                            val refreshed =
                                repository.withForceRefreshCompat {
                                    repository.getPendingPullRequestReview(owner, repo, key.prNumber)
                                }
                            if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                                localState.update {
                                    it.copy(
                                        isSubmittingInlineComment = false,
                                        pendingReview = null,
                                        snackbarMessage =
                                            "Your pending review was already submitted or discarded " +
                                                "on GitHub. Your comment draft was kept.",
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
            val targetThread =
                uiState.value.threadsByFile.values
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
                val result =
                    if (nextResolved) {
                        repository.resolveReviewThread(threadId)
                    } else {
                        repository.unresolveReviewThread(threadId)
                    }
                result
                    .onSuccess {
                        localState.update { state ->
                            val updatedThreads =
                                state.reviewThreads.map { thread ->
                                    if (thread.threadId == threadId) thread.copy(isResolved = nextResolved) else thread
                                }
                            state.copy(
                                reviewThreads = updatedThreads,
                                resolvingThreadIds = state.resolvingThreadIds - threadId,
                                snackbarMessage =
                                    if (nextResolved) {
                                        "Conversation resolved"
                                    } else {
                                        "Conversation unresolved"
                                    },
                            )
                        }
                    }.onFailure { error ->
                        localState.update { state ->
                            state.copy(
                                threadResolvedOverrides =
                                    state.threadResolvedOverrides + (threadId to previousResolved),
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
            reviewCoordinator.openReviewSheet()
        }

        fun dismissReviewSheet() {
            reviewCoordinator.dismissReviewSheet(
                onDirtyDraft = {
                    localState.update { it.copy(pendingDiscardAction = PendingDiffDiscardAction.DismissReviewSheet) }
                },
                clearDraft = true,
                onDismissed = {
                    localState.update { it.copy(pendingDiscardAction = null) }
                },
            )
        }

        private fun performDismissReviewSheet() {
            reviewCoordinator.dismissReviewSheet(
                clearDraft = true,
                onDismissed = {
                    localState.update { it.copy(pendingDiscardAction = null) }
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
            val key = diffKey.value ?: return
            val currentLocal = localState.value
            val activePending = currentLocal.pendingReview
            val effectivePendingCount =
                if (activePending != null) {
                    maxOf(
                        activePending.commentCount,
                        currentLocal.reviewThreads.sumOf { thread -> thread.comments.count { it.isPending } },
                    )
                } else {
                    0
                }

            reviewCoordinator.submitReview(
                request =
                    PrReviewSubmitRequest(
                        repoFullName = key.repoFullName,
                        prNumber = key.prNumber,
                        pendingReview = activePending,
                        pendingCommentCount = effectivePendingCount,
                        isActivePullRequest = { diffKey.value == key },
                    ),
                callbacks =
                    PrReviewSubmitCallbacks(
                        onValidationError = { message ->
                            localState.update { it.copy(snackbarMessage = message) }
                        },
                        onSubmitted = { _, message ->
                            localState.update { state ->
                                val settledThreads =
                                    state.reviewThreads.map { thread ->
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
                                    pendingReview = null,
                                    reviewThreads = settledThreads,
                                    snackbarMessage = message,
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onStalePendingReview = { message ->
                            localState.update { state ->
                                state.copy(
                                    pendingReview = null,
                                    reviewThreads = state.reviewThreads.filterNot { it.isPending },
                                    snackbarMessage = message,
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbarMessage = null) }
                        },
                    ),
            )
        }

        fun discardPendingReview() {
            val key = diffKey.value ?: return
            val activePending = localState.value.pendingReview ?: return

            reviewCoordinator.discardPendingReview(
                request =
                    PrPendingReviewDiscardRequest(
                        repoFullName = key.repoFullName,
                        prNumber = key.prNumber,
                        pendingReview = activePending,
                        isActivePullRequest = { diffKey.value == key },
                    ),
                callbacks =
                    PrPendingReviewDiscardCallbacks(
                        onDiscarded = { message ->
                            localState.update { state ->
                                state.copy(
                                    pendingReview = null,
                                    reviewThreads = state.reviewThreads.filterNot { it.isPending },
                                    snackbarMessage = message,
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onStalePendingReview = { message ->
                            localState.update { state ->
                                state.copy(
                                    pendingReview = null,
                                    reviewThreads = state.reviewThreads.filterNot { it.isPending },
                                    snackbarMessage = message,
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbarMessage = null) }
                        },
                    ),
            )
        }

        private fun refreshReviewThreads(expectedKey: DiffKey) {
            val parts = expectedKey.repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            threadsMetadataJob?.cancel()
            threadsMetadataJob =
                scope.launch {
                    repository
                        .getPullRequestReviewThreads(parts[0], parts[1], expectedKey.prNumber)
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

        fun openCommitSuggestion(
            thread: PullRequestReviewThread,
            comment: PrReviewThreadComment,
            suggestionIndex: Int,
            suggestedLines: List<String>,
        ) {
            val key = diffKey.value
            val local = localState.value
            val prDetail = local.prDetail
            val endLine = thread.line
            val targetBranch = prDetail?.sourceBranch?.trim().orEmpty()
            val suggestionKey = suggestionCardKey(thread.threadId, comment.id, suggestionIndex)
            val isEligible =
                key != null &&
                    prDetail != null &&
                    endLine != null &&
                    targetBranch.isNotBlank() &&
                    suggestionKey !in local.committedSuggestionKeys &&
                    evaluateSuggestionCommitEligibility(
                        prDetail = prDetail,
                        thread = thread,
                        comment = comment,
                        isHistoricalOrFallbackDiff = local.isRangeFallback || key.isCommitRange,
                    ) is SuggestionCommitEligibility.Eligible
            if (!isEligible) return

            val resolvedKey = checkNotNull(key)
            val resolvedDetail = checkNotNull(prDetail)
            val resolvedEndLine = checkNotNull(endLine)
            val targetRepoFullName =
                resolvedDetail.headRepoFullName?.takeIf { it.contains("/") }
                    ?: resolvedKey.repoFullName

            _suggestionCommitTitle.value = SuggestionApplier.defaultCommitTitle(thread.path)
            _suggestionCommitDescription.value = ""
            localState.update {
                it.copy(
                    suggestionCommitSheet =
                        SuggestionCommitSheetState(
                            request =
                                SuggestionCommitRequest(
                                    suggestionKey = suggestionKey,
                                    threadId = thread.threadId,
                                    filePath = thread.path,
                                    startLine = thread.startLine,
                                    endLine = resolvedEndLine,
                                    suggestedLines = suggestedLines.toImmutableList(),
                                    suggestionAuthorLogin = comment.authorLogin,
                                ),
                            targetRepoFullName = targetRepoFullName,
                            targetBranch = targetBranch,
                            coAuthorTrailer = SuggestionApplier.buildCoAuthorTrailer(comment.authorLogin),
                        ),
                )
            }
        }

        fun dismissCommitSuggestionSheet() {
            val sheet = localState.value.suggestionCommitSheet ?: return
            if (sheet.isSubmitting) return
            _suggestionCommitTitle.value = ""
            _suggestionCommitDescription.value = ""
            localState.update { it.copy(suggestionCommitSheet = null) }
        }

        fun updateSuggestionCommitTitle(title: String) {
            if (localState.value.suggestionCommitSheet?.isSubmitting == true) return
            _suggestionCommitTitle.value = title
        }

        fun updateSuggestionCommitDescription(description: String) {
            if (localState.value.suggestionCommitSheet?.isSubmitting == true) return
            _suggestionCommitDescription.value = description
        }

        fun refreshDiffFromSuggestionConflict() {
            val key = diffKey.value ?: return
            if (localState.value.suggestionCommitSheet?.isSubmitting == true) return
            _suggestionCommitTitle.value = ""
            _suggestionCommitDescription.value = ""
            localState.update { it.copy(suggestionCommitSheet = null) }
            loadDiffMetadata(key.repoFullName, key.prNumber, key.baseSha, key.headSha)
        }

        fun submitCommitSuggestion() {
            val key = diffKey.value
            val sheet = localState.value.suggestionCommitSheet
            if (key == null || sheet == null || sheet.isSubmitting) return

            val title = _suggestionCommitTitle.value.trim()
            val repoParts = sheet.targetRepoFullName.split("/")
            val validationError =
                when {
                    title.isEmpty() -> "Commit title cannot be empty."
                    repoParts.size != 2 || repoParts[0].isBlank() || repoParts[1].isBlank() ->
                        "Invalid target repository: ${sheet.targetRepoFullName}"
                    else -> null
                }
            if (validationError != null) {
                updateSuggestionSheetError(message = validationError, isConflict = false)
                return
            }

            val targetOwner = repoParts[0].trim()
            val targetRepo = repoParts[1].trim()
            val description = _suggestionCommitDescription.value

            localState.update { state ->
                state.copy(
                    suggestionCommitSheet =
                        state.suggestionCommitSheet?.copy(
                            isSubmitting = true,
                            errorMessage = null,
                            isConflictError = false,
                        ),
                )
            }

            scope.launch {
                executeSuggestionCommit(
                    key = key,
                    sheet = sheet,
                    targetOwner = targetOwner,
                    targetRepo = targetRepo,
                    title = title,
                    description = description,
                )
            }
        }

        private suspend fun executeSuggestionCommit(
            key: DiffKey,
            sheet: SuggestionCommitSheetState,
            targetOwner: String,
            targetRepo: String,
            title: String,
            description: String,
        ) {
            val request = sheet.request
            val rawFileResult =
                repository.getRawRepoFileContent(
                    owner = targetOwner,
                    repo = targetRepo,
                    path = request.filePath,
                    ref = sheet.targetBranch,
                )
            if (diffKey.value != key) return

            val rawFile = rawFileResult.getOrNull()
            if (rawFile == null) {
                val (message, isConflict) =
                    formatSuggestionCommitError(
                        error = rawFileResult.exceptionOrNull(),
                        targetRepoFullName = sheet.targetRepoFullName,
                        targetBranch = sheet.targetBranch,
                    )
                updateSuggestionSheetError(message = message, isConflict = isConflict)
                return
            }

            when (
                val applyResult =
                    SuggestionApplier.apply(
                        originalContent = rawFile.contentUtf8,
                        startLine = request.startLine,
                        endLine = request.endLine,
                        suggestedLines = request.suggestedLines,
                    )
            ) {
                is SuggestionApplyResult.OutOfBounds -> {
                    val rangeLabel =
                        if (applyResult.startLine != applyResult.endLine) {
                            "L${applyResult.startLine}–L${applyResult.endLine}"
                        } else {
                            "L${applyResult.endLine}"
                        }
                    val message =
                        "Target lines ($rangeLabel) no longer match ${request.filePath} on " +
                            "${sheet.targetBranch} (${applyResult.totalLines} lines). Refresh the diff and try again."
                    updateSuggestionSheetError(message = message, isConflict = true)
                }

                is SuggestionApplyResult.Applied -> {
                    val commitMessage =
                        SuggestionApplier.formatCommitMessage(
                            title = title,
                            description = description,
                            suggestionAuthorLogin = request.suggestionAuthorLogin,
                        )
                    val upsertResult =
                        repository.upsertRepoFile(
                            owner = targetOwner,
                            repo = targetRepo,
                            path = request.filePath,
                            contentUtf8 = applyResult.updatedContent,
                            commitMessage = commitMessage,
                            branch = sheet.targetBranch,
                            sha = rawFile.sha,
                        )
                    if (diffKey.value != key) return

                    upsertResult
                        .onSuccess {
                            _suggestionCommitTitle.value = ""
                            _suggestionCommitDescription.value = ""
                            localState.update { state ->
                                state.copy(
                                    committedSuggestionKeys = state.committedSuggestionKeys + request.suggestionKey,
                                    suggestionCommitSheet = null,
                                    snackbarMessage = "Suggestion committed to ${sheet.targetBranch}",
                                    snackbarError = null,
                                )
                            }
                            rememberDiffSnapshot(key)
                            loadDiffMetadata(key.repoFullName, key.prNumber, key.baseSha, key.headSha)
                        }.onFailure { error ->
                            val (message, isConflict) =
                                formatSuggestionCommitError(
                                    error = error,
                                    targetRepoFullName = sheet.targetRepoFullName,
                                    targetBranch = sheet.targetBranch,
                                )
                            updateSuggestionSheetError(message = message, isConflict = isConflict)
                        }
                }
            }
        }

        private fun updateSuggestionSheetError(
            message: String,
            isConflict: Boolean,
        ) {
            localState.update { state ->
                state.copy(
                    suggestionCommitSheet =
                        state.suggestionCommitSheet?.copy(
                            isSubmitting = false,
                            errorMessage = message,
                            isConflictError = isConflict,
                        ),
                )
            }
        }

        private fun formatSuggestionCommitError(
            error: Throwable?,
            targetRepoFullName: String,
            targetBranch: String,
        ): Pair<String, Boolean> {
            val statusCode = error?.let { extractHttpStatusCode(it) }
            val classified = GitHubErrorFormatter.classify(error)
            return when {
                statusCode == HTTP_CONFLICT ->
                    "This file changed on $targetBranch since the diff was loaded. Refresh the diff and try again." to
                        true
                statusCode == HTTP_FORBIDDEN && classified != GitHubError.RateLimited ->
                    "You don't have permission to push commits to $targetRepoFullName ($targetBranch)." to false
                classified == GitHubError.Forbidden ->
                    "You don't have permission to push commits to $targetRepoFullName ($targetBranch)." to false
                statusCode == HTTP_NOT_FOUND || classified == GitHubError.NotFound ->
                    "Could not find this file on $targetRepoFullName ($targetBranch). " +
                        "Refresh the diff and try again." to true
                else -> GitHubErrorFormatter.format(error) to false
            }
        }

        private fun extractHttpStatusCode(error: Throwable): Int? {
            GitHubErrorFormatter.httpStatusCode(error)?.let { return it }
            val message = error.message.orEmpty()
            return HttpStatusRegex
                .find(message)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
        }

        companion object {
            private const val HTTP_FORBIDDEN = 403
            private const val HTTP_NOT_FOUND = 404
            private const val HTTP_CONFLICT = 409
            private val HttpStatusRegex = Regex("""(?i)\bHTTP\s+(\d{3})\b""")

            internal fun createForTest(
                repository: LitHubRepository,
                scope: CoroutineScope,
                computeDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
            ): DiffReviewViewModel =
                DiffReviewViewModel(
                    repository = repository,
                    customScope = scope,
                    computeDispatcher = computeDispatcher,
                )
        }
    }
