package com.lithub.android.feature.pr

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.CommentModerationState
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
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

enum class DiffViewMode(
    @param:StringRes val labelRes: Int,
) {
    UNIFIED(R.string.pr_diff_mode_unified),
    SPLIT(R.string.pr_diff_mode_split),
}

enum class DiffReviewSubmitOption(
    @param:StringRes val labelRes: Int,
) {
    APPROVE(R.string.pr_action_approve),
    COMMENT(R.string.pr_comment_label),
    REQUEST_CHANGES(R.string.pr_action_request_changes),
}

internal const val MAX_TARGET_COMMENT_AUTO_PAGINATION_PAGES = 5
private const val SHA256_HEX_LENGTH = 64
private const val MD5_HEX_LENGTH = 32
private const val HEX_NIBBLE_SHIFT = 4
private const val HEX_NIBBLE_MASK = 0x0F
private const val HEX_BYTE_MASK = 0xFF
private val LOWERCASE_HEX_DIGITS = "0123456789abcdef".toCharArray()
private val DIFF_FILE_HASH_REGEX = Regex("^[0-9a-fA-F]{64}$|^[0-9a-fA-F]{32}$")

@Immutable
data class DiffTargetAnchor(
    val fileHash: String,
    val side: String? = null,
    val startLine: Int? = null,
    val endLine: Int? = null,
)

internal fun normalizeDiffTargetAnchor(anchor: DiffTargetAnchor?): DiffTargetAnchor? {
    val normalizedHash =
        anchor
            ?.fileHash
            ?.trim()
            ?.takeIf { DIFF_FILE_HASH_REGEX.matches(it) }
            ?.lowercase(Locale.ROOT)
            ?: return null
    val normalizedSide =
        when {
            anchor.side.equals("LEFT", ignoreCase = true) -> "LEFT"
            anchor.side.equals("RIGHT", ignoreCase = true) -> "RIGHT"
            else -> null
        }
    val normalizedStart = anchor.startLine?.takeIf { it > 0 && normalizedSide != null }
    val normalizedEnd = anchor.endLine?.takeIf { it > 0 && normalizedStart != null }
    return DiffTargetAnchor(
        fileHash = normalizedHash,
        side = if (normalizedStart != null) normalizedSide else null,
        startLine = normalizedStart,
        endLine = normalizedEnd,
    )
}

internal fun diffFilePathMatchesHash(
    path: String,
    normalizedHash: String,
): Boolean {
    val algorithm =
        when (normalizedHash.length) {
            SHA256_HEX_LENGTH -> "SHA-256"
            MD5_HEX_LENGTH -> "MD5"
            else -> return false
        }
    val digest = MessageDigest.getInstance(algorithm).digest(path.toByteArray(Charsets.UTF_8))
    val chars = CharArray(digest.size * 2)
    digest.forEachIndexed { index, rawByte ->
        val value = rawByte.toInt() and HEX_BYTE_MASK
        chars[index * 2] = LOWERCASE_HEX_DIGITS[value ushr HEX_NIBBLE_SHIFT]
        chars[index * 2 + 1] = LOWERCASE_HEX_DIGITS[value and HEX_NIBBLE_MASK]
    }
    return String(chars).equals(normalizedHash, ignoreCase = true)
}

internal fun PullRequestReviewThread.matchesReviewCommentId(targetCommentId: Long): Boolean =
    targetCommentId > 0L &&
        (
            targetCommentId in commentDatabaseIds ||
                comments.any { it.databaseId == targetCommentId }
        )

@Immutable
data class DiffMetadataErrors(
    val commitsError: GitHubError? = null,
    val reviewThreadsError: GitHubError? = null,
    val pendingReviewError: GitHubError? = null,
) {
    val hasAny: Boolean
        get() = commitsError != null || reviewThreadsError != null || pendingReviewError != null

    val primaryError: GitHubError?
        get() = reviewThreadsError ?: pendingReviewError ?: commitsError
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
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
    val isFileTreeSheetOpen: Boolean = false,
    val isReviewSheetOpen: Boolean = false,
    val selectedReviewOption: DiffReviewSubmitOption = DiffReviewSubmitOption.APPROVE,
    val pendingReview: PendingPullRequestReview? = null,
    val isSubmittingReview: Boolean = false,
    val isDiscardingReview: Boolean = false,
    val snackbar: DetailSnackbarState<DiffSnackbarAction>? = null,
    val errorMessage: String? = null,
    val snackbarError: GitHubError? = null,
    val isLoading: Boolean = true,
    val loadState: LoadState<ImmutableList<DiffFile>> = LoadState.Loading,
    val metadataErrors: DiffMetadataErrors = DiffMetadataErrors(),
    val hasMoreFiles: Boolean = false,
    val isLoadingMoreFiles: Boolean = false,
    val loadMoreFilesError: GitHubError? = null,
    val showDiscardDialog: Boolean = false,
    val targetReviewCommentId: Long? = null,
    val resolvedTargetThreadId: String? = null,
    val resolvedTargetFilePath: String? = null,
    val hasFocusedTargetReviewComment: Boolean = false,
    val targetReviewCommentNotFound: Boolean = false,
    val targetFileHash: String? = null,
    val targetDiffSide: String? = null,
    val targetStartLine: Int? = null,
    val targetEndLine: Int? = null,
    val resolvedTargetDiffFilePath: String? = null,
    val hasFocusedTargetDiffAnchor: Boolean = false,
    val targetDiffAnchorNotFound: Boolean = false,
) {
    val isSubmittingDraft: Boolean
        get() = isSubmittingInlineComment || isSubmittingReply || isSubmittingReview || isDiscardingReview

    val snackbarMessage: UiText?
        get() = snackbar?.message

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
    val minimizingCommentNodeId: String? = null,
    val isMinimizingComment: Boolean = false,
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
    val snackbar: DetailSnackbarState<DiffSnackbarAction>? = null,
    val errorMessage: String? = null,
    val loadError: GitHubError? = null,
    val metadataErrors: DiffMetadataErrors = DiffMetadataErrors(),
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
    val targetReviewCommentId: Long? = null,
    val resolvedTargetThreadId: String? = null,
    val resolvedTargetFilePath: String? = null,
    val hasFocusedTargetReviewComment: Boolean = false,
    val targetReviewCommentNotFound: Boolean = false,
    val targetDiffAnchor: DiffTargetAnchor? = null,
    val resolvedTargetDiffFilePath: String? = null,
    val hasFocusedTargetDiffAnchor: Boolean = false,
    val targetDiffAnchorNotFound: Boolean = false,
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
        private val snackbarController = DetailSnackbarController()
        private val mergeComputationCountBacking = AtomicInteger(0)

        private fun plainSnackbar(message: UiText): DetailSnackbarState<DiffSnackbarAction> =
            snackbarController.plain(message)

        private fun refreshSnackbar(message: UiText): DetailSnackbarState<DiffSnackbarAction> =
            snackbarController.withAction(
                message = message,
                action = DiffSnackbarAction.RefreshDiff,
            )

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
        private val commentModerationCoordinator =
            ThreadCommentLifecycleCoordinator(
                repository = repository,
                scope = scope,
                sharingStarted =
                    if (customScope != null) {
                        SharingStarted.Eagerly
                    } else {
                        SharingStarted.WhileSubscribed(5_000)
                    },
                onStateChanged = { commentState ->
                    localState.update {
                        it.copy(
                            minimizingCommentNodeId = commentState.minimizingCommentNodeId,
                            isMinimizingComment = commentState.isMinimizingComment,
                        )
                    }
                },
            )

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
        private var pendingReviewJob: Job? = null
        private var pendingReviewObserveJob: Job? = null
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
                    minimizingCommentNodeId = local.minimizingCommentNodeId,
                    isMinimizingComment = local.isMinimizingComment,
                    isFileTreeSheetOpen = local.isFileTreeSheetOpen,
                    isReviewSheetOpen = reviewState.isReviewSheetOpen,
                    selectedReviewOption = reviewState.selectedReviewOption,
                    pendingReview = local.pendingReview,
                    isSubmittingReview = reviewState.isSubmittingReview,
                    isDiscardingReview = reviewState.isDiscardingReview,
                    snackbar = local.snackbar,
                    errorMessage = resolvedErrorMessage,
                    snackbarError = local.snackbarError,
                    isLoading = isLoading,
                    loadState = loadState,
                    metadataErrors = local.metadataErrors,
                    hasMoreFiles = local.hasMoreFiles,
                    isLoadingMoreFiles = local.isLoadingMoreFiles,
                    loadMoreFilesError = local.loadMoreFilesError,
                    showDiscardDialog = local.pendingDiscardAction != null,
                    targetReviewCommentId = local.targetReviewCommentId,
                    resolvedTargetThreadId = local.resolvedTargetThreadId,
                    resolvedTargetFilePath = local.resolvedTargetFilePath,
                    hasFocusedTargetReviewComment = local.hasFocusedTargetReviewComment,
                    targetReviewCommentNotFound = local.targetReviewCommentNotFound,
                    targetFileHash = local.targetDiffAnchor?.fileHash,
                    targetDiffSide = local.targetDiffAnchor?.side,
                    targetStartLine = local.targetDiffAnchor?.startLine,
                    targetEndLine = local.targetDiffAnchor?.endLine,
                    resolvedTargetDiffFilePath = local.resolvedTargetDiffFilePath,
                    hasFocusedTargetDiffAnchor = local.hasFocusedTargetDiffAnchor,
                    targetDiffAnchorNotFound = local.targetDiffAnchorNotFound,
                )
            }.filterNotNull()
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = DiffReviewUiState(),
                )

        @Suppress("LongMethod", "LongParameterList")
        fun bind(
            repoFullName: String,
            prNumber: Int,
            baseSha: String? = null,
            headSha: String? = null,
            targetReviewCommentId: Long? = null,
            targetDiffAnchor: DiffTargetAnchor? = null,
        ) {
            val normalizedBase = baseSha?.takeIf { it.isNotBlank() }
            val normalizedHead = headSha?.takeIf { it.isNotBlank() }
            val normalizedTargetId = targetReviewCommentId?.takeIf { it > 0L }
            val normalizedDiffAnchor = normalizeDiffTargetAnchor(targetDiffAnchor)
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
                reviewCoordinator.reset()
                commentModerationCoordinator.reset()
                localState.update {
                    it.copy(
                        selectedFileIndex = 0,
                        wrapLinesOverride = null,
                        isLoading = !hasCachedFiles,
                        errorMessage = null,
                        loadError = null,
                        metadataErrors = DiffMetadataErrors(),
                        loadedFilesKey = if (hasCachedFiles) next else null,
                        loadedFiles = seededFiles,
                        addedInlineComments = emptyMap(),
                        snackbar = null,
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
                        targetReviewCommentId = normalizedTargetId,
                        resolvedTargetThreadId = null,
                        resolvedTargetFilePath = null,
                        hasFocusedTargetReviewComment = false,
                        targetReviewCommentNotFound = false,
                        targetDiffAnchor = normalizedDiffAnchor,
                        resolvedTargetDiffFilePath = null,
                        hasFocusedTargetDiffAnchor = false,
                        targetDiffAnchorNotFound = false,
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
            } else if (normalizedDiffAnchor != null && normalizedDiffAnchor != localState.value.targetDiffAnchor) {
                localState.update {
                    it.copy(
                        targetDiffAnchor = normalizedDiffAnchor,
                        resolvedTargetDiffFilePath = null,
                        hasFocusedTargetDiffAnchor = false,
                        targetDiffAnchorNotFound = false,
                        targetAutoPaginationPagesLoaded = 0,
                    )
                }
                resolveTargetDiffAnchor()
            }
        }

        fun retry() {
            val key = diffKey.value ?: return
            localState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    loadError = null,
                    metadataErrors = DiffMetadataErrors(),
                    filesPage = 1,
                    hasMoreFiles = false,
                    isLoadingMoreFiles = false,
                    loadMoreFilesError = null,
                    isRangeFallback = false,
                    resolvedTargetThreadId = null,
                    resolvedTargetFilePath = null,
                    targetReviewCommentNotFound = false,
                    resolvedTargetDiffFilePath = null,
                    targetDiffAnchorNotFound = false,
                    reviewThreadsLoaded = false,
                    initialFilesLoaded = false,
                    targetAutoPaginationPagesLoaded = 0,
                )
            }
            loadDiffMetadata(key.repoFullName, key.prNumber, key.baseSha, key.headSha, isRetry = true)
        }

        fun retryFailedMetadata() {
            val key = diffKey.value ?: return
            val errors = localState.value.metadataErrors
            if (!errors.hasAny) return

            if (errors.commitsError != null) {
                loadDiffCommits(key.repoFullName, key.prNumber, key, isRetry = true)
            }
            when {
                errors.reviewThreadsError != null && errors.pendingReviewError != null -> {
                    loadDiffThreadsAndPending(key.repoFullName, key.prNumber, key, isRetry = true)
                }
                errors.reviewThreadsError != null -> {
                    refreshReviewThreads(key, isRetry = true)
                }
                errors.pendingReviewError != null -> {
                    loadPendingReviewOnly(key.repoFullName, key.prNumber, key, isRetry = true)
                }
            }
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

        fun markTargetDiffAnchorFocused(targetFileHash: String) {
            localState.update { state ->
                if (state.targetDiffAnchor?.fileHash.equals(targetFileHash, ignoreCase = true)) {
                    state.copy(hasFocusedTargetDiffAnchor = true)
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
            loadDiffCommits(repoFullName, prNumber, expectedKey, isRetry)
            loadDiffThreadsAndPending(repoFullName, prNumber, expectedKey, isRetry)
        }

        private fun loadDiffCommits(
            repoFullName: String,
            prNumber: Int,
            expectedKey: DiffKey,
            isRetry: Boolean,
        ) {
            commitsMetadataJob?.cancel()
            localState.update { state ->
                state.copy(metadataErrors = state.metadataErrors.copy(commitsError = null))
            }
            commitsMetadataJob =
                scope.launch {
                    val commitsResult =
                        if (isRetry) {
                            repository.withForceRefresh {
                                repository.getPullRequestCommits(repoFullName, prNumber)
                            }
                        } else {
                            repository.getPullRequestCommits(repoFullName, prNumber)
                        }
                    commitsResult
                        .onSuccess { commits ->
                            if (diffKey.value != expectedKey) return@launch
                            val resolvedHeadSha = commits.lastOrNull()?.sha?.takeIf { it.isNotBlank() }
                            localState.update { state ->
                                state.copy(
                                    headCommitSha = resolvedHeadSha ?: state.headCommitSha,
                                    metadataErrors = state.metadataErrors.copy(commitsError = null),
                                )
                            }
                            if (resolvedHeadSha != null) {
                                rememberDiffSnapshot(expectedKey)
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (diffKey.value != expectedKey) return@launch
                            val classified = GitHubErrorFormatter.classify(error)
                            localState.update { state ->
                                state.copy(metadataErrors = state.metadataErrors.copy(commitsError = classified))
                            }
                        }
                }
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
                                resolveTargetDiffAnchor()
                            }.onFailure {
                                if (diffKey.value != expectedKey) return@launch
                                localState.update {
                                    it.copy(
                                        isRangeFallback = true,
                                        snackbar =
                                            plainSnackbar(
                                                UiText.StringResource(R.string.pr_diff_commit_range_fallback),
                                            ),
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
            pendingReviewJob?.cancel()
            localState.update { state ->
                state.copy(
                    metadataErrors =
                        state.metadataErrors.copy(
                            reviewThreadsError = null,
                            pendingReviewError = null,
                        ),
                )
            }
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                threadsMetadataJob =
                    scope.launch {
                        val outcome =
                            if (isRetry) {
                                repository.withForceRefresh {
                                    repository.getPullRequestDiffReviewMetadata(
                                        parts[0],
                                        parts[1],
                                        prNumber,
                                    )
                                }
                            } else {
                                repository.getPullRequestDiffReviewMetadata(parts[0], parts[1], prNumber)
                            }
                        applyDiffReviewMetadataOutcome(expectedKey, outcome)
                    }
            } else {
                localState.update { it.copy(reviewThreadsLoaded = true) }
                resolveTargetReviewComment()
            }
        }

        private fun applyDiffReviewMetadataOutcome(
            expectedKey: DiffKey,
            outcome: Result<PullRequestDiffReviewMetadata>,
        ) {
            val failure = outcome.exceptionOrNull()
            if (failure is CancellationException) throw failure
            if (diffKey.value != expectedKey) return

            val metadata = outcome.getOrNull()
            if (metadata != null) {
                reviewCoordinator.prefillSummaryDraftIfBlank(metadata.pendingReview?.body)
                localState.update { state ->
                    state.copy(
                        reviewThreads = metadata.reviewThreads,
                        reviewThreadsLoaded = true,
                        pendingReview = metadata.pendingReview,
                        metadataErrors =
                            state.metadataErrors.copy(
                                reviewThreadsError = null,
                                pendingReviewError = null,
                            ),
                    )
                }
                rememberDiffSnapshot(expectedKey)
                resolveTargetReviewComment()
            } else {
                val classifiedError = failure?.let(GitHubErrorFormatter::classify)
                localState.update { state ->
                    state.copy(
                        reviewThreadsLoaded = false,
                        metadataErrors =
                            state.metadataErrors.copy(
                                reviewThreadsError = classifiedError,
                                pendingReviewError = classifiedError,
                            ),
                    )
                }
            }
        }

        private fun loadPendingReviewOnly(
            repoFullName: String,
            prNumber: Int,
            expectedKey: DiffKey,
            isRetry: Boolean,
        ) {
            val parts = repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            pendingReviewJob?.cancel()
            localState.update { state ->
                state.copy(metadataErrors = state.metadataErrors.copy(pendingReviewError = null))
            }
            pendingReviewJob =
                scope.launch {
                    val result =
                        if (isRetry) {
                            repository.withForceRefresh {
                                repository.getPendingPullRequestReview(parts[0], parts[1], prNumber)
                            }
                        } else {
                            repository.getPendingPullRequestReview(parts[0], parts[1], prNumber)
                        }
                    result
                        .onSuccess { pending ->
                            if (diffKey.value != expectedKey) return@launch
                            reviewCoordinator.prefillSummaryDraftIfBlank(pending?.body)
                            localState.update { state ->
                                state.copy(
                                    pendingReview = pending,
                                    metadataErrors = state.metadataErrors.copy(pendingReviewError = null),
                                )
                            }
                            rememberDiffSnapshot(expectedKey)
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (diffKey.value != expectedKey) return@launch
                            val classified = GitHubErrorFormatter.classify(error)
                            localState.update { state ->
                                state.copy(
                                    metadataErrors = state.metadataErrors.copy(pendingReviewError = classified),
                                )
                            }
                        }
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
                    resolveTargetDiffAnchor()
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
                    resolveTargetDiffAnchor()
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
                    hasFocusedTargetDiffAnchor =
                        if (it.resolvedTargetDiffFilePath != null) true else it.hasFocusedTargetDiffAnchor,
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
                        resolveTargetDiffAnchor()
                    }.onFailure { error ->
                        if (diffKey.value != key) return@launch
                        val classified = GitHubErrorFormatter.classify(error)
                        localState.update {
                            it.copy(
                                isLoadingMoreFiles = false,
                                loadMoreFilesError = classified,
                                snackbarError = classified,
                                snackbar = null,
                            )
                        }
                        resolveTargetReviewComment(paginationFailed = true)
                        resolveTargetDiffAnchor(paginationFailed = true)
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
            } else {
                val hasCleanThreadsLoaded =
                    state.reviewThreadsLoaded && state.metadataErrors.reviewThreadsError == null
                if (hasCleanThreadsLoaded && state.initialFilesLoaded && !state.isLoadingMoreFiles) {
                    localState.update { it.copy(targetReviewCommentNotFound = true) }
                }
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

        private fun resolveTargetDiffAnchor(paginationFailed: Boolean = false) {
            val state = localState.value
            val anchor = state.targetDiffAnchor
            val shouldSkip =
                state.targetReviewCommentId != null ||
                    anchor == null ||
                    state.hasFocusedTargetDiffAnchor ||
                    state.targetDiffAnchorNotFound ||
                    state.resolvedTargetDiffFilePath != null
            if (shouldSkip) return

            val currentFiles = currentFilesForTargetResolution(state)
            val fileIndex = currentFiles.indexOfFirst { diffFilePathMatchesHash(it.path, anchor.fileHash) }
            if (fileIndex >= 0) {
                selectResolvedTargetDiffFile(
                    fileIndex = fileIndex,
                    filePath = currentFiles[fileIndex].path,
                    hasLineAnchor = anchor.startLine != null,
                )
            } else {
                handleUnloadedTargetDiffFile(state, paginationFailed)
            }
        }

        private fun selectResolvedTargetDiffFile(
            fileIndex: Int,
            filePath: String,
            hasLineAnchor: Boolean,
        ) {
            if (localState.value.selectedFileIndex != fileIndex) {
                _composerDraft.value = ""
                composerInitialDraft.value = ""
                _replyDraft.value = ""
            }
            localState.update {
                it.copy(
                    selectedFileIndex = fileIndex,
                    resolvedTargetDiffFilePath = filePath,
                    hasFocusedTargetDiffAnchor = !hasLineAnchor,
                    targetDiffAnchorNotFound = false,
                    activeComposerLine = null,
                    composerStartLine = null,
                    isSelectingRange = false,
                    rangeAnchorLine = null,
                    activeReplyThreadId = null,
                    isFileTreeSheetOpen = false,
                )
            }
        }

        private fun handleUnloadedTargetDiffFile(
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
                localState.update { it.copy(targetDiffAnchorNotFound = true) }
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
                                    snackbar = null,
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
                    it.copy(
                        snackbar =
                            refreshSnackbar(
                                UiText.StringResource(R.string.pr_diff_thread_cannot_reply_yet),
                            ),
                        snackbarError = null,
                    )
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

        fun requestMinimizeReviewComment(comment: PrReviewThreadComment) {
            commentModerationCoordinator.requestMinimizeComment(
                nodeId = comment.nodeId,
                canMinimize = comment.viewerCanMinimize,
                isMinimized = comment.isMinimized,
            )
        }

        fun dismissMinimizeReviewComment() = commentModerationCoordinator.dismissMinimizeComment()

        fun confirmMinimizeReviewComment(classifier: String) {
            val expectedKey = diffKey.value ?: return
            commentModerationCoordinator.confirmMinimizeComment(
                classifier = classifier,
                isActiveThread = { diffKey.value == expectedKey },
                callbacks =
                    ThreadCommentModerationCallbacks(
                        onUpdated = { moderation, message ->
                            applyReviewCommentModerationUpdate(moderation, message)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        fun unminimizeReviewComment(comment: PrReviewThreadComment) {
            val expectedKey = diffKey.value ?: return
            commentModerationCoordinator.unminimizeComment(
                nodeId = comment.nodeId,
                canUnminimize = comment.viewerCanUnminimize,
                isMinimized = comment.isMinimized,
                isActiveThread = { diffKey.value == expectedKey },
                callbacks =
                    ThreadCommentModerationCallbacks(
                        onUpdated = { moderation, message ->
                            applyReviewCommentModerationUpdate(moderation, message)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        private fun applyReviewCommentModerationUpdate(
            moderation: CommentModerationState,
            message: UiText,
        ) {
            localState.update { state ->
                val updatedThreads =
                    state.reviewThreads.map { thread ->
                        var changed = false
                        val updatedComments =
                            thread.comments.map { item ->
                                if (item.nodeId == moderation.nodeId || item.id == moderation.nodeId) {
                                    changed = true
                                    item.copy(
                                        isMinimized = moderation.isMinimized,
                                        minimizedReason = moderation.minimizedReason,
                                        viewerCanMinimize = moderation.viewerCanMinimize,
                                        viewerCanUnminimize = moderation.viewerCanUnminimize,
                                    )
                                } else {
                                    item
                                }
                            }
                        if (changed) thread.copy(comments = updatedComments) else thread
                    }
                state.copy(
                    reviewThreads = updatedThreads,
                    snackbar = plainSnackbar(message),
                    snackbarError = null,
                )
            }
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
                                snackbar = plainSnackbar(UiText.StringResource(R.string.pr_diff_reply_posted)),
                            )
                        }
                    }.onFailure { error ->
                        localState.update {
                            it.copy(
                                isSubmittingReply = false,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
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
            val parts = key.repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                localState.update {
                    it.copy(
                        snackbar =
                            plainSnackbar(
                                UiText.StringResource(R.string.pr_diff_invalid_repo_name, key.repoFullName),
                            ),
                    )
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
                                snackbar = null,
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
                                snackbar =
                                    plainSnackbar(
                                        when {
                                            addToReview && effectiveStartLine != null ->
                                                UiText.StringResource(
                                                    R.string.pr_diff_added_to_pending_review_lines,
                                                    effectiveStartLine,
                                                    effectiveEndLine,
                                                )
                                            addToReview ->
                                                UiText.StringResource(
                                                    R.string.pr_diff_added_to_pending_review_line,
                                                    effectiveEndLine,
                                                )
                                            effectiveStartLine != null ->
                                                UiText.StringResource(
                                                    R.string.pr_diff_comment_posted_lines,
                                                    effectiveStartLine,
                                                    effectiveEndLine,
                                                )
                                            else ->
                                                UiText.StringResource(
                                                    R.string.pr_diff_comment_posted_line,
                                                    effectiveEndLine,
                                                )
                                        },
                                    ),
                            )
                        }
                        rememberDiffSnapshot(key)
                    }.onFailure { error ->
                        if (addToReview && activePending != null) {
                            val refreshed =
                                repository.withForceRefresh {
                                    repository.getPendingPullRequestReview(owner, repo, key.prNumber)
                                }
                            if (refreshed.isSuccess && refreshed.getOrNull() == null) {
                                localState.update {
                                    it.copy(
                                        isSubmittingInlineComment = false,
                                        pendingReview = null,
                                        snackbar =
                                            plainSnackbar(
                                                UiText.StringResource(R.string.pr_diff_pending_review_stale_inline),
                                            ),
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
                                snackbar = null,
                            )
                        }
                    }
            }
        }

        fun toggleResolveThread(threadId: String) {
            if (threadId.isBlank() || threadId.startsWith("legacy-")) {
                localState.update {
                    it.copy(
                        snackbar =
                            refreshSnackbar(
                                UiText.StringResource(R.string.pr_diff_thread_cannot_resolve_yet),
                            ),
                        snackbarError = null,
                    )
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
                                snackbar =
                                    plainSnackbar(
                                        UiText.StringResource(
                                            if (nextResolved) {
                                                R.string.pr_diff_conversation_resolved
                                            } else {
                                                R.string.pr_diff_conversation_unresolved
                                            },
                                        ),
                                    ),
                            )
                        }
                    }.onFailure { error ->
                        localState.update { state ->
                            state.copy(
                                threadResolvedOverrides =
                                    state.threadResolvedOverrides + (threadId to previousResolved),
                                resolvingThreadIds = state.resolvingThreadIds - threadId,
                                snackbarError = GitHubErrorFormatter.classify(error),
                                snackbar = null,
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
                            localState.update { it.copy(snackbar = plainSnackbar(message)) }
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
                                    snackbar = plainSnackbar(message),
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
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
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
                                    snackbar = plainSnackbar(message),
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
                                    snackbar = plainSnackbar(message),
                                )
                            }
                            rememberDiffSnapshot(key)
                            refreshReviewThreads(key)
                        },
                        onError = { error ->
                            localState.update { it.copy(snackbarError = error, snackbar = null) }
                        },
                    ),
            )
        }

        private fun refreshReviewThreads(
            expectedKey: DiffKey,
            isRetry: Boolean = false,
        ) {
            val parts = expectedKey.repoFullName.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return
            threadsMetadataJob?.cancel()
            localState.update { state ->
                state.copy(metadataErrors = state.metadataErrors.copy(reviewThreadsError = null))
            }
            threadsMetadataJob =
                scope.launch {
                    val result =
                        if (isRetry) {
                            repository.withForceRefresh {
                                repository.getPullRequestReviewThreads(parts[0], parts[1], expectedKey.prNumber)
                            }
                        } else {
                            repository.getPullRequestReviewThreads(parts[0], parts[1], expectedKey.prNumber)
                        }
                    result
                        .onSuccess { threads ->
                            if (diffKey.value != expectedKey) return@launch
                            localState.update { state ->
                                state.copy(
                                    reviewThreads = threads,
                                    reviewThreadsLoaded = true,
                                    metadataErrors = state.metadataErrors.copy(reviewThreadsError = null),
                                )
                            }
                            rememberDiffSnapshot(expectedKey)
                            resolveTargetReviewComment()
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            if (diffKey.value != expectedKey) return@launch
                            val classified = GitHubErrorFormatter.classify(error)
                            localState.update { state ->
                                state.copy(
                                    metadataErrors = state.metadataErrors.copy(reviewThreadsError = classified),
                                )
                            }
                        }
                }
        }

        fun clearSnackbar(expectedId: Long? = null) {
            localState.update {
                it.copy(
                    snackbar = it.snackbar.clearIfMatching(expectedId),
                    snackbarError = null,
                )
            }
        }

        fun performSnackbarAction(action: DiffSnackbarAction) {
            when (action) {
                DiffSnackbarAction.RefreshDiff -> retry()
            }
        }

        companion object {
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
