package com.lithub.android.feature.pr

import android.content.Context
import android.content.res.Resources
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentTextArea
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubDiffSkeleton
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLineWrapLabeledToggleButton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LitHubUnsavedChangesDialog
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberCodeGutterWidthDp
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PullRequestReviewThread
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import com.lithub.android.core.designsystem.R as DesignSystemR

private const val REVIEW_COMMENT_HIGHLIGHT_DURATION_MS = 2400L
private const val DIFF_LINE_NUMBER_FONT_DELTA_SP = 1.5f
private const val DIFF_LINE_NUMBER_MIN_FONT_SP = 10f
private const val DIFF_SPLIT_CODE_FONT_DELTA_SP = 0.5f
private const val DIFF_SPLIT_CODE_MIN_FONT_SP = 10.5f
private const val DIFF_MARKER_WIDTH_FONT_RATIO = 0.9f
private const val DIFF_SELECTED_ROW_ALPHA = 0.65f

internal fun PullRequestReviewThread.matchesTargetReviewComment(
    targetReviewCommentId: Long,
    resolvedTargetThreadId: String?,
): Boolean =
    matchesReviewCommentId(targetReviewCommentId) ||
        (!resolvedTargetThreadId.isNullOrBlank() && threadId == resolvedTargetThreadId)

internal fun findTargetReviewCommentListIndex(
    hunkCount: Int,
    hunkThreadsMap: Map<Int, ImmutableList<PullRequestReviewThread>>,
    unmatchedThreads: List<PullRequestReviewThread>,
    targetReviewCommentId: Long?,
    resolvedTargetThreadId: String?,
): Int? {
    val targetId = targetReviewCommentId?.takeIf { it > 0L } ?: return null
    val matchingHunkIndex =
        hunkThreadsMap.entries
            .firstOrNull { (_, threads) ->
                threads.any { thread ->
                    thread.matchesTargetReviewComment(targetId, resolvedTargetThreadId)
                }
            }?.key
    val matchingUnmatchedIndex =
        if (matchingHunkIndex == null) {
            unmatchedThreads.indexOfFirst { thread ->
                thread.matchesTargetReviewComment(targetId, resolvedTargetThreadId)
            }
        } else {
            -1
        }
    return when {
        matchingHunkIndex != null -> matchingHunkIndex
        matchingUnmatchedIndex >= 0 -> {
            val hunksSectionCount = if (hunkCount == 0) 1 else hunkCount
            hunksSectionCount + 1 + matchingUnmatchedIndex
        }
        else -> null
    }
}

@Immutable
internal data class DiffLineAnchorHighlight(
    val side: String,
    val startLine: Int,
    val endLine: Int? = null,
) {
    val lineRange: IntRange
        get() =
            if (endLine != null) {
                minOf(startLine, endLine)..maxOf(startLine, endLine)
            } else {
                startLine..startLine
            }
}

private fun diffLineAnchorNumber(
    line: DiffLine,
    side: String,
): Int? =
    if (side.equals("LEFT", ignoreCase = true)) {
        line.oldLineNumber
    } else {
        line.newLineNumber
    }

internal fun findTargetDiffAnchorHunkIndex(
    hunks: List<DiffHunk>,
    targetSide: String?,
    targetStartLine: Int?,
    targetEndLine: Int? = null,
): Int? {
    val side = targetSide?.takeIf { it.equals("LEFT", ignoreCase = true) || it.equals("RIGHT", ignoreCase = true) }
    val start = targetStartLine?.takeIf { it > 0 }
    if (side == null || start == null || hunks.isEmpty()) return null
    val exactHunk =
        hunks.indexOfFirst { hunk ->
            hunk.lines.any { line -> diffLineAnchorNumber(line, side) == start }
        }
    val range =
        targetEndLine?.takeIf { it > 0 }?.let { end ->
            minOf(start, end)..maxOf(start, end)
        }
    val fallbackHunk =
        if (exactHunk < 0 && range != null) {
            hunks.indexOfFirst { hunk ->
                hunk.lines.any { line -> diffLineAnchorNumber(line, side)?.let { it in range } == true }
            }
        } else {
            -1
        }
    return when {
        exactHunk >= 0 -> exactHunk
        fallbackHunk >= 0 -> fallbackHunk
        else -> null
    }
}

internal fun isDiffLineMatchingAnchor(
    line: DiffLine,
    targetAnchor: DiffLineAnchorHighlight?,
    sideOverride: String? = null,
): Boolean {
    if (targetAnchor == null) return false
    val sideMatches = sideOverride == null || sideOverride.equals(targetAnchor.side, ignoreCase = true)
    val lineNumber = if (sideMatches) diffLineAnchorNumber(line, targetAnchor.side) else null
    return lineNumber != null && lineNumber in targetAnchor.lineRange
}

internal fun hasDiffHunkTargetAnchorBeyondCap(
    lines: List<DiffLine>,
    targetAnchor: DiffLineAnchorHighlight?,
    maxInitialLines: Int = DIFF_HUNK_MAX_INITIAL_LINES,
): Boolean {
    if (targetAnchor == null || lines.size <= maxInitialLines) {
        return false
    }
    return (maxInitialLines until lines.size).any { idx ->
        isDiffLineMatchingAnchor(lines[idx], targetAnchor)
    }
}

@Composable
fun DiffReviewScreen(
    repoFullName: String,
    prNumber: Int,
    baseSha: String? = null,
    headSha: String? = null,
    targetReviewCommentId: Long? = null,
    targetFileHash: String? = null,
    targetDiffSide: String? = null,
    targetStartLine: Int? = null,
    targetEndLine: Int? = null,
    onBack: () -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DiffReviewViewModel = hiltViewModel(),
) {
    LaunchedEffect(
        repoFullName,
        prNumber,
        baseSha,
        headSha,
        targetReviewCommentId,
        targetFileHash,
        targetDiffSide,
        targetStartLine,
        targetEndLine,
    ) {
        val diffAnchor =
            targetFileHash?.let { hash ->
                DiffTargetAnchor(
                    fileHash = hash,
                    side = targetDiffSide,
                    startLine = targetStartLine,
                    endLine = targetEndLine,
                )
            }
        viewModel.bind(
            repoFullName = repoFullName,
            prNumber = prNumber,
            baseSha = baseSha,
            headSha = headSha,
            targetReviewCommentId = targetReviewCommentId,
            targetDiffAnchor = diffAnchor,
        )
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hasUnsavedDraft by viewModel.hasUnsavedDraft.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val zenMode = LitHubTheme.zenMode
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }
    var highlightedReviewCommentId by remember(repoFullName, prNumber, baseSha, headSha, targetReviewCommentId) {
        mutableStateOf<Long?>(null)
    }
    var isExplicitImmersive by rememberSaveable(repoFullName, prNumber, baseSha, headSha) { mutableStateOf(false) }
    val interactionActive =
        uiState.isSelectingRange ||
            uiState.activeComposerLine != null ||
            uiState.activeReplyThreadId != null
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive && !interactionActive,
        )
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && !interactionActive && isExplicitImmersive
    val scrollHidden = zenMode.isImmersiveReadingActive && !interactionActive && !scrollChromeState.isChromeVisible
    val hideTopChrome = explicitImmersiveActive || scrollHidden
    val hideBottomChrome = hideTopChrome
    val compactHeader = false

    LaunchedEffect(zenMode.isImmersiveReadingActive) {
        if (!zenMode.isImmersiveReadingActive) {
            isExplicitImmersive = false
            scrollChromeState.show()
        }
    }

    LaunchedEffect(highlightedReviewCommentId) {
        val activeId = highlightedReviewCommentId ?: return@LaunchedEffect
        delay(REVIEW_COMMENT_HIGHLIGHT_DURATION_MS)
        if (highlightedReviewCommentId == activeId) {
            highlightedReviewCommentId = null
        }
    }

    val targetReviewCommentNotFoundMessage = stringResource(R.string.pr_diff_review_comment_not_found)
    LaunchedEffect(uiState.targetReviewCommentNotFound) {
        if (!uiState.targetReviewCommentNotFound) return@LaunchedEffect
        snackbarHostState.showSnackbar(targetReviewCommentNotFoundMessage)
        viewModel.clearTargetReviewCommentNotFound()
    }

    val refreshActionLabel = stringResource(R.string.pr_action_refresh)
    LaunchedEffect(uiState.snackbar, uiState.snackbarError) {
        val snackbar = uiState.snackbar
        val message =
            uiState.snackbarError?.resolve(context) ?: snackbar?.message?.resolve(context) ?: return@LaunchedEffect
        val action = if (uiState.snackbarError == null) snackbar?.undoAction else null
        val actionLabel =
            if (uiState.snackbarError == null) {
                when (action) {
                    DiffSnackbarAction.RefreshDiff -> refreshActionLabel
                    null -> snackbar?.actionLabel?.resolve(context)
                }
            } else {
                null
            }
        val result =
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        viewModel.clearSnackbar(snackbar?.id)
        if (result == SnackbarResult.ActionPerformed && action != null) {
            viewModel.performSnackbarAction(action)
        }
    }

    LitHubBackHandler(
        enabled = explicitImmersiveActive && !uiState.isSelectingRange,
        onBack = { isExplicitImmersive = false },
    )

    LitHubBackHandler(
        enabled = uiState.isSelectingRange,
        onBack = viewModel::cancelRangeSelection,
    )

    LitHubBackHandler(
        enabled =
            hasUnsavedDraft &&
                !uiState.isSubmittingDraft &&
                !uiState.isSelectingRange &&
                !explicitImmersiveActive,
        onBack = {
            if (viewModel.requestNavigateBack()) {
                onBack()
            }
        },
    )

    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val openInBrowser: (String) -> Unit = { url ->
        externalUrlOpener?.invoke(url) ?: onOpenUrl(url)
    }
    val useFullDiffFallback = uiState.isRangeFallback && uiState.currentFile != null
    val effectiveBaseSha = if (useFullDiffFallback) null else uiState.baseSha ?: baseSha
    val effectiveHeadSha = if (useFullDiffFallback) null else uiState.headSha ?: headSha
    val diffWebUrl =
        remember(repoFullName, prNumber, effectiveBaseSha, effectiveHeadSha, webBaseUrl) {
            GitHubUrlBuilder
                .pullDiffUrl(
                    repoFullName = repoFullName,
                    prNumber = prNumber,
                    baseSha = effectiveBaseSha,
                    headSha = effectiveHeadSha,
                    webBaseUrl = webBaseUrl,
                ).orEmpty()
        }
    val diffShareSubject = "$repoFullName#$prNumber"
    val baseRawImageUrl =
        remember(repoFullName, webBaseUrl) {
            repoFullName.takeIf { it.contains("/") }?.let { full ->
                val parts = full.split("/", limit = 2)
                GitHubUrlBuilder.rawBaseUrl(parts[0], parts[1], "HEAD", webBaseUrl = webBaseUrl)
            }
        }
    val baseWebUrl =
        remember(repoFullName, webBaseUrl) {
            repoFullName.takeIf { it.contains("/") }?.let { full ->
                val parts = full.split("/", limit = 2)
                GitHubUrlBuilder.blobBaseUrl(parts[0], parts[1], "HEAD", webBaseUrl = webBaseUrl)
            }
        }
    val pageWebUrl =
        remember(repoFullName, prNumber, webBaseUrl) {
            repoFullName.takeIf { it.contains("/") }?.let {
                "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$it/pull/$prNumber"
            }
        }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                    .imePadding()
                    .nestedScroll(scrollChromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(
                state = scrollChromeState,
                forceVisible = interactionActive,
                forceHidden = explicitImmersiveActive,
            ) {
                DiffStickyHeader(
                    file = uiState.currentFile,
                    fileIndex = uiState.selectedFileIndex,
                    totalFiles = uiState.totalFiles,
                    viewedCount = uiState.viewedCount,
                    diffMode = uiState.diffMode,
                    wrapLines = uiState.wrapLines,
                    rangeLabel =
                        if (!uiState.isRangeFallback && uiState.baseSha != null && uiState.headSha != null) {
                            "${uiState.baseSha!!.take(7)}..${uiState.headSha!!.take(7)}"
                        } else {
                            null
                        },
                    isSelectingRange = uiState.isSelectingRange,
                    rangeAnchorLine = uiState.rangeAnchorLine,
                    compactMode = compactHeader,
                    showImmersiveToggle = zenMode.isImmersiveReadingActive,
                    onEnterImmersive = { isExplicitImmersive = true },
                    onBack = {
                        if (viewModel.requestNavigateBack()) {
                            onBack()
                        }
                    },
                    onToggleViewed = viewModel::toggleCurrentFileViewed,
                    onSelectDiffMode = viewModel::setDiffMode,
                    onToggleWrap = viewModel::toggleWrapLines,
                    onToggleRangeSelect = viewModel::toggleRangeSelectionMode,
                    onCancelRangeSelect = viewModel::cancelRangeSelection,
                    externalUrl = diffWebUrl,
                    shareSubject = diffShareSubject,
                    clipboardFeedbackHost = clipboardFeedbackHost,
                    onOpenInBrowser = openInBrowser,
                )
            }

            val currentFile = uiState.currentFile
            DiffTopStatusPill(
                loadState = uiState.loadState,
                hasVisibleDiffContent = currentFile != null,
                metadataErrors = uiState.metadataErrors,
                onRetryDiff = viewModel::retry,
                onRetryMetadata = viewModel::retryFailedMetadata,
            )

            val contentTargetKey =
                when {
                    currentFile != null -> "file:${currentFile.path}"
                    uiState.loadState is LoadState.Loading -> "loading"
                    uiState.loadState is LoadState.Error -> "error"
                    else -> "empty"
                }

            LitHubAnimatedContent(
                targetState = contentTargetKey,
                modifier = Modifier.weight(1f),
                transitionSpec = { reducedMotion ->
                    if (initialState == "loading" || targetState == "loading") {
                        LitHubMotion.skeletonToContentTransform(reducedMotion = reducedMotion)
                    } else {
                        LitHubMotion.tabSwitchTransform(0, reducedMotion = reducedMotion)
                    }
                },
                label = "diffFileSwitch",
            ) { targetKey ->
                when {
                    targetKey == "loading" -> {
                        LitHubDiffSkeleton(
                            hunkCount = 3,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(top = 4.dp),
                        )
                    }

                    targetKey == "error" -> {
                        val loadError = uiState.loadState as? LoadState.Error
                        val errorMessage =
                            loadError?.let { it.githubErrorOrNull?.asString() ?: it.message }
                                ?: uiState.errorMessage.orEmpty()
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            LitHubErrorState(
                                title = stringResource(R.string.pr_diff_load_error_title),
                                message = errorMessage,
                                retryLabel = stringResource(R.string.pr_action_retry),
                                onRetry = viewModel::retry,
                                secondaryActionLabel =
                                    if (diffWebUrl.isNotBlank()) {
                                        stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                    } else {
                                        null
                                    },
                                onSecondaryAction =
                                    diffWebUrl.takeIf { it.isNotBlank() }?.let { url ->
                                        { openInBrowser(url) }
                                    },
                            )
                        }
                    }

                    targetKey == "empty" || currentFile == null -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.pr_diff_no_files),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = viewModel::retry) {
                                    Text(stringResource(R.string.pr_action_retry))
                                }
                            }
                        }
                    }

                    else -> {
                        val targetFile =
                            remember(targetKey, uiState.files) {
                                uiState.files.firstOrNull { "file:${it.path}" == targetKey }
                            } ?: currentFile
                        val fileThreads =
                            remember(targetFile.path, uiState.threadsByFile) {
                                uiState.threadsByFile[targetFile.path].orEmpty()
                            }
                        val hunkLineIndex =
                            remember(targetFile.hunks) {
                                buildDiffHunkLineIndex(targetFile.hunks)
                            }
                        val (hunkThreadsMap, unmatchedThreads) =
                            remember(hunkLineIndex, fileThreads) {
                                partitionThreadsForFile(hunkLineIndex, fileThreads)
                            }
                        val listState = rememberLazyListState()
                        val sharedHorizontalScroll = rememberScrollState()
                        val flingScope = rememberCoroutineScope()
                        val flingDecay = rememberSplineBasedDecay<Float>()
                        var flingJob by remember { mutableStateOf<Job?>(null) }
                        val pendingTargetScrollIndex =
                            remember(
                                uiState.targetReviewCommentId,
                                uiState.resolvedTargetThreadId,
                                uiState.resolvedTargetFilePath,
                                uiState.hasFocusedTargetReviewComment,
                                targetFile.path,
                                targetFile.hunks.size,
                                hunkThreadsMap,
                                unmatchedThreads,
                            ) {
                                if (
                                    uiState.targetReviewCommentId != null &&
                                    !uiState.hasFocusedTargetReviewComment &&
                                    uiState.resolvedTargetFilePath == targetFile.path
                                ) {
                                    findTargetReviewCommentListIndex(
                                        hunkCount = targetFile.hunks.size,
                                        hunkThreadsMap = hunkThreadsMap,
                                        unmatchedThreads = unmatchedThreads,
                                        targetReviewCommentId = uiState.targetReviewCommentId,
                                        resolvedTargetThreadId = uiState.resolvedTargetThreadId,
                                    )
                                } else {
                                    null
                                }
                            }
                        val pendingTargetDiffHunkIndex =
                            remember(
                                uiState.targetFileHash,
                                uiState.targetDiffSide,
                                uiState.targetStartLine,
                                uiState.targetEndLine,
                                uiState.resolvedTargetDiffFilePath,
                                uiState.hasFocusedTargetDiffAnchor,
                                targetFile.path,
                                targetFile.hunks,
                            ) {
                                if (
                                    uiState.targetFileHash != null &&
                                    !uiState.hasFocusedTargetDiffAnchor &&
                                    uiState.resolvedTargetDiffFilePath == targetFile.path
                                ) {
                                    findTargetDiffAnchorHunkIndex(
                                        hunks = targetFile.hunks,
                                        targetSide = uiState.targetDiffSide,
                                        targetStartLine = uiState.targetStartLine,
                                        targetEndLine = uiState.targetEndLine,
                                    )
                                } else {
                                    null
                                }
                            }
                        val targetAnchorHighlight =
                            remember(
                                uiState.resolvedTargetDiffFilePath,
                                uiState.targetDiffSide,
                                uiState.targetStartLine,
                                uiState.targetEndLine,
                                targetFile.path,
                            ) {
                                val side = uiState.targetDiffSide
                                val startLine = uiState.targetStartLine
                                if (
                                    uiState.resolvedTargetDiffFilePath == targetFile.path &&
                                    side != null &&
                                    startLine != null
                                ) {
                                    DiffLineAnchorHighlight(
                                        side = side,
                                        startLine = startLine,
                                        endLine = uiState.targetEndLine,
                                    )
                                } else {
                                    null
                                }
                            }
                        SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
                        LaunchedEffect(targetKey) {
                            flingJob?.cancel()
                            if (pendingTargetScrollIndex == null && pendingTargetDiffHunkIndex == null) {
                                listState.scrollToItem(0)
                            }
                            sharedHorizontalScroll.scrollTo(0)
                            scrollChromeState.show()
                        }
                        val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
                        LaunchedEffect(targetKey, pendingTargetScrollIndex) {
                            val targetId = uiState.targetReviewCommentId ?: return@LaunchedEffect
                            val targetIndex = pendingTargetScrollIndex ?: return@LaunchedEffect
                            if (uiState.hasFocusedTargetReviewComment) return@LaunchedEffect
                            flingJob?.cancel()
                            sharedHorizontalScroll.scrollTo(0)
                            scrollChromeState.show()
                            val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
                            val clampedIndex = targetIndex.coerceIn(0, totalItems - 1)
                            listState.scrollToItemRespectingMotion(clampedIndex, currentReducedMotion)
                            highlightedReviewCommentId = targetId
                            viewModel.markTargetReviewCommentFocused(targetId)
                        }
                        LaunchedEffect(
                            targetKey,
                            uiState.resolvedTargetDiffFilePath,
                            uiState.hasFocusedTargetDiffAnchor,
                            pendingTargetDiffHunkIndex,
                        ) {
                            val targetHash = uiState.targetFileHash ?: return@LaunchedEffect
                            if (uiState.hasFocusedTargetDiffAnchor) return@LaunchedEffect
                            if (uiState.resolvedTargetDiffFilePath != targetFile.path) return@LaunchedEffect
                            val targetIndex = pendingTargetDiffHunkIndex
                            if (targetIndex != null) {
                                flingJob?.cancel()
                                sharedHorizontalScroll.scrollTo(0)
                                scrollChromeState.show()
                                val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
                                val clampedIndex = targetIndex.coerceIn(0, totalItems - 1)
                                listState.scrollToItemRespectingMotion(clampedIndex, currentReducedMotion)
                            }
                            viewModel.markTargetDiffAnchorFocused(targetHash)
                        }
                        val loadingMoreFilesLabel = stringResource(R.string.pr_loading_more_files)
                        val filesPaginationState =
                            LitHubPaginationState(
                                hasMore = uiState.hasMoreFiles,
                                isLoading = uiState.isLoading,
                                isLoadingMore = uiState.isLoadingMoreFiles,
                                loadMoreError = uiState.loadMoreFilesError,
                            )
                        LitHubPaginationEffect(
                            listState = listState,
                            itemCount = uiState.files.size,
                            state = filesPaginationState,
                            onLoadMore = { viewModel.loadMoreFiles() },
                            prefetchDistance = 3,
                            enabled = uiState.selectedFileIndex == uiState.files.lastIndex,
                        )
                        val currentIsSelectingRange by rememberUpdatedState(uiState.isSelectingRange)
                        val nestedScrollDispatcher = remember { NestedScrollDispatcher() }
                        val rangeSelectionPullGuardConnection =
                            remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource,
                                    ): Offset =
                                        if (
                                            currentIsSelectingRange &&
                                            source == NestedScrollSource.UserInput &&
                                            available.y > 0f
                                        ) {
                                            Offset(0f, available.y)
                                        } else {
                                            Offset.Zero
                                        }
                                }
                            }
                        val pan2dCallbacks =
                            remember(listState, sharedHorizontalScroll, nestedScrollDispatcher) {
                                object : Pan2dPullToRefreshCallbacks {
                                    override fun scrollHorizontal(delta: Float): Float =
                                        sharedHorizontalScroll.dispatchRawDelta(delta)

                                    override fun scrollVertical(delta: Float): Float = listState.dispatchRawDelta(delta)

                                    override fun dispatchPreScroll(
                                        available: Offset,
                                        source: NestedScrollSource,
                                    ): Offset = nestedScrollDispatcher.dispatchPreScroll(available, source)

                                    override fun dispatchPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource,
                                    ): Offset = nestedScrollDispatcher.dispatchPostScroll(consumed, available, source)

                                    override suspend fun dispatchPreFling(available: Velocity): Velocity =
                                        nestedScrollDispatcher.dispatchPreFling(available)
                                }
                            }
                        val pan2dModifier =
                            if (uiState.wrapLines) {
                                Modifier
                            } else {
                                Modifier.pointerInput(listState, sharedHorizontalScroll, flingDecay, pan2dCallbacks) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        flingJob?.cancel()
                                        val velocityTracker = VelocityTracker()
                                        velocityTracker.addPointerInputChange(down)
                                        val touchSlop = viewConfiguration.touchSlop
                                        var totalDrag = Offset.Zero
                                        var dragging = false
                                        var pointerId = down.id
                                        val pullBridge = Pan2dPullToRefreshBridge(pan2dCallbacks)

                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change =
                                                    event.changes.firstOrNull { it.id == pointerId }
                                                        ?: event.changes.firstOrNull { it.pressed }?.also {
                                                            pointerId = it.id
                                                        }
                                                        ?: break
                                                if (!change.pressed) {
                                                    velocityTracker.addPointerInputChange(change)
                                                    if (dragging) {
                                                        change.consume()
                                                        val velocity = velocityTracker.calculateVelocity()
                                                        val wasPullActive = pullBridge.isPullToRefreshActive
                                                        if (
                                                            wasPullActive ||
                                                            abs(velocity.x) > 50f ||
                                                            abs(velocity.y) > 50f
                                                        ) {
                                                            flingJob?.cancel()
                                                            flingJob =
                                                                flingScope.launch {
                                                                    val preFlingConsumed =
                                                                        if (wasPullActive) {
                                                                            pullBridge.onRelease(velocity)
                                                                        } else {
                                                                            Velocity.Zero
                                                                        }
                                                                    val remainingVelocityY =
                                                                        velocity.y - preFlingConsumed.y
                                                                    coroutineScope {
                                                                        if (!wasPullActive && abs(velocity.x) > 50f) {
                                                                            launch {
                                                                                var lastX = 0f
                                                                                AnimationState(
                                                                                    initialValue = 0f,
                                                                                    initialVelocity = velocity.x,
                                                                                ).animateDecay(flingDecay) {
                                                                                    val delta = value - lastX
                                                                                    lastX = value
                                                                                    val consumed =
                                                                                        sharedHorizontalScroll
                                                                                            .dispatchRawDelta(
                                                                                                -delta,
                                                                                            )
                                                                                    if (
                                                                                        abs(delta) > 0.5f &&
                                                                                        abs(consumed) < 0.1f
                                                                                    ) {
                                                                                        cancelAnimation()
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                        if (abs(remainingVelocityY) > 50f) {
                                                                            launch {
                                                                                var lastY = 0f
                                                                                AnimationState(
                                                                                    initialValue = 0f,
                                                                                    initialVelocity =
                                                                                    remainingVelocityY,
                                                                                ).animateDecay(flingDecay) {
                                                                                    val delta = value - lastY
                                                                                    lastY = value
                                                                                    val consumed =
                                                                                        listState.dispatchRawDelta(
                                                                                            -delta,
                                                                                        )
                                                                                    if (
                                                                                        abs(delta) > 0.5f &&
                                                                                        abs(consumed) < 0.1f
                                                                                    ) {
                                                                                        cancelAnimation()
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                        }
                                                    }
                                                    break
                                                }
                                                val drag = change.positionChange()
                                                velocityTracker.addPointerInputChange(change)
                                                totalDrag += drag
                                                if (!dragging) {
                                                    if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                                        dragging = true
                                                        change.consume()
                                                        pullBridge.onDrag(
                                                            drag = drag,
                                                            totalDrag = totalDrag,
                                                            isSelectingRange = currentIsSelectingRange,
                                                        )
                                                    }
                                                } else {
                                                    change.consume()
                                                    pullBridge.onDrag(
                                                        drag = drag,
                                                        totalDrag = totalDrag,
                                                        isSelectingRange = currentIsSelectingRange,
                                                    )
                                                }
                                            }
                                        } finally {
                                            if (pullBridge.isPullToRefreshActive) {
                                                flingScope.launch {
                                                    pullBridge.onRelease(Velocity.Zero)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        LitHubPullToRefreshBox(
                            isRefreshing = uiState.loadState.isRefreshing,
                            onRefresh = {
                                if (!currentIsSelectingRange) {
                                    viewModel.retry()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = uiState.wrapLines,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .nestedScroll(rangeSelectionPullGuardConnection, nestedScrollDispatcher)
                                        .then(pan2dModifier),
                                contentPadding =
                                    PaddingValues(
                                        top = 0.dp,
                                        bottom = 96.dp + navBarBottomPadding,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                if (targetFile.hunks.isEmpty()) {
                                    item(
                                        key = "${targetFile.path}-empty-hunks",
                                        contentType = "diff-empty-hunks",
                                    ) {
                                        EmptyDiffHunkCard(file = targetFile)
                                    }
                                } else {
                                    itemsIndexed(
                                        items = targetFile.hunks,
                                        key = { idx, hunk -> "${targetFile.path}-hunk-$idx-${hunk.header}" },
                                        contentType = { _, _ -> "diff-hunk" },
                                    ) { idx, hunk ->
                                        DiffHunkCard(
                                            fileName = targetFile.path,
                                            hunk = hunk,
                                            hunkThreads = hunkThreadsMap[idx] ?: persistentListOf(),
                                            diffMode = uiState.diffMode,
                                            wrapLines = uiState.wrapLines,
                                            sharedHorizontalScroll = sharedHorizontalScroll,
                                            activeComposerLine = uiState.activeComposerLine,
                                            composerStartLine = uiState.composerStartLine,
                                            composerSide = uiState.composerSide,
                                            composerDraftFlow = viewModel.composerDraft,
                                            hasPendingReview = uiState.hasPendingReview,
                                            isSubmittingInlineComment = uiState.isSubmittingInlineComment,
                                            rangeAnchorLine = uiState.rangeAnchorLine,
                                            rangeAnchorSide = uiState.rangeAnchorSide,
                                            activeReplyThreadId = uiState.activeReplyThreadId,
                                            replyDraftFlow = viewModel.replyDraft,
                                            isSubmittingReply = uiState.isSubmittingReply,
                                            resolvingThreadIds = uiState.resolvingThreadIds,
                                            highlightedCommentId = highlightedReviewCommentId,
                                            targetAnchorHighlight = targetAnchorHighlight,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            pageWebUrl = pageWebUrl,
                                            onLineClick = viewModel::onDiffLineClicked,
                                            clipboardFeedbackHost = clipboardFeedbackHost,
                                            onOpenThreadReply = viewModel::openThreadReply,
                                            onDismissThreadReply = viewModel::dismissThreadReply,
                                            onReplyDraftChange = viewModel::updateReplyDraft,
                                            onSubmitThreadReply = viewModel::submitThreadReply,
                                            onToggleResolveThread = viewModel::toggleResolveThread,
                                            onMinimizeComment = viewModel::requestMinimizeReviewComment,
                                            onUnminimizeComment = viewModel::unminimizeReviewComment,
                                            onComposerDraftChange = viewModel::updateComposerDraft,
                                            onInsertSuggestion = viewModel::insertSuggestion,
                                            onStartRangeSelection = viewModel::startRangeSelectionFromComposer,
                                            onDismissComposer = viewModel::dismissLineComposer,
                                            onSubmitToReview = { viewModel.submitInlineComment(addToReview = true) },
                                            onSubmitSingleComment = {
                                                viewModel.submitInlineComment(addToReview = false)
                                            },
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
                                        )
                                    }
                                }

                                if (unmatchedThreads.isNotEmpty()) {
                                    item(key = "${targetFile.path}-unmatched-threads-header") {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .background(LitHubTheme.extendedColors.surfaceInset)
                                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.pr_diff_outdated_conversations,
                                                        unmatchedThreads.size,
                                                    ),
                                                style =
                                                    MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    itemsIndexed(
                                        items = unmatchedThreads,
                                        key = { _, thread -> "${targetFile.path}-unmatched-${thread.threadId}" },
                                        contentType = { _, _ -> "review-thread" },
                                    ) { _, thread ->
                                        ReviewThreadCard(
                                            thread = thread,
                                            isReplyOpen = uiState.activeReplyThreadId == thread.threadId,
                                            replyDraftFlow = viewModel.replyDraft,
                                            isSubmittingReply = uiState.isSubmittingReply,
                                            isResolving = thread.threadId in uiState.resolvingThreadIds,
                                            highlightedCommentId = highlightedReviewCommentId,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            pageWebUrl = pageWebUrl,
                                            onOpenReply = { viewModel.openThreadReply(thread.threadId) },
                                            onDismissReply = viewModel::dismissThreadReply,
                                            onReplyDraftChange = viewModel::updateReplyDraft,
                                            onSubmitReply = { viewModel.submitThreadReply(thread.threadId) },
                                            onToggleResolve = { viewModel.toggleResolveThread(thread.threadId) },
                                            onMinimizeComment = viewModel::requestMinimizeReviewComment,
                                            onUnminimizeComment = viewModel::unminimizeReviewComment,
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
                                        )
                                    }
                                }

                                if (uiState.selectedFileIndex == uiState.files.lastIndex) {
                                    litHubPaginationFooter(
                                        state = filesPaginationState,
                                        onRetry = { viewModel.loadMoreFiles() },
                                        key = "diff-load-more-files-footer",
                                        loadingLabel = loadingMoreFilesLabel,
                                        verticalPadding = 12.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            bottomClearance = if (hideBottomChrome) 0.dp else 72.dp,
            windowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        AnimatedVisibility(
            visible = !hideBottomChrome,
            enter = LitHubMotion.bottomBarEnter(),
            exit = LitHubMotion.bottomBarExit(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            DiffReviewFloatingDock(
                canGoPrev = uiState.canGoPrev,
                canGoNext = uiState.canGoNext,
                hasPendingReview = uiState.hasPendingReview,
                pendingCommentCount = uiState.pendingCommentCount,
                onPrevClick = viewModel::previousFile,
                onFilesClick = viewModel::openFileTreeSheet,
                onNextClick = viewModel::nextFile,
                onReviewClick = viewModel::openReviewSheet,
            )
        }

        ZenImmersiveRevealPill(
            visible = explicitImmersiveActive,
            onReveal = { isExplicitImmersive = false },
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }

    if (uiState.isFileTreeSheetOpen) {
        FileTreeBottomSheet(
            files = uiState.files,
            selectedIndex = uiState.selectedFileIndex,
            viewedCount = uiState.viewedCount,
            hasMoreFiles = uiState.hasMoreFiles,
            isLoadingMoreFiles = uiState.isLoadingMoreFiles,
            loadMoreFilesError = uiState.loadMoreFilesError,
            onSelectFile = viewModel::selectFile,
            onToggleFileViewed = viewModel::toggleFileViewed,
            onLoadMoreFiles = { viewModel.loadMoreFiles() },
            onDismiss = viewModel::dismissFileTreeSheet,
        )
    }

    if (uiState.isReviewSheetOpen) {
        DiffReviewSubmitSheet(
            viewModel = viewModel,
            selectedOption = uiState.selectedReviewOption,
            pendingReview = uiState.pendingReview,
            pendingCommentCount = uiState.pendingCommentCount,
            isSubmitting = uiState.isSubmittingReview,
            isDiscarding = uiState.isDiscardingReview,
            viewedCount = uiState.viewedCount,
            totalFiles = uiState.totalFiles,
        )
    }

    if (uiState.showDiscardDialog) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = viewModel::cancelDiscardDialog,
            onDiscard = { viewModel.confirmDiscardAction(onNavigateBack = onBack) },
        )
    }

    if (uiState.minimizingCommentNodeId != null) {
        MinimizeCommentDialog(
            isSubmitting = uiState.isMinimizingComment,
            onDismiss = viewModel::dismissMinimizeReviewComment,
            onConfirm = viewModel::confirmMinimizeReviewComment,
        )
    }
}

@Composable
internal fun DiffStickyHeader(
    file: DiffFile?,
    fileIndex: Int,
    totalFiles: Int,
    viewedCount: Int,
    diffMode: DiffViewMode,
    wrapLines: Boolean,
    rangeLabel: String? = null,
    isSelectingRange: Boolean,
    rangeAnchorLine: Int?,
    compactMode: Boolean = false,
    showImmersiveToggle: Boolean = false,
    onEnterImmersive: () -> Unit = {},
    onBack: () -> Unit,
    onToggleViewed: () -> Unit,
    onSelectDiffMode: (DiffViewMode) -> Unit,
    onToggleWrap: () -> Unit,
    onToggleRangeSelect: () -> Unit,
    onCancelRangeSelect: () -> Unit,
    externalUrl: String = "",
    shareSubject: String? = null,
    clipboardFeedbackHost: ClipboardFeedbackHost? = null,
    onOpenInBrowser: ((String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val isViewed = file?.isViewed == true
    val colorSpec = LitHubMotion.colorSpec()
    val viewedIconTint by animateColorAsState(
        targetValue =
            if (isViewed) {
                MaterialTheme.colorScheme.primary
            } else {
                extended.textTertiary
            },
        animationSpec = colorSpec,
        label = "viewedPillIcon",
    )
    val viewedTextColor by animateColorAsState(
        targetValue =
            if (isViewed) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        animationSpec = colorSpec,
        label = "viewedPillText",
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
                        contentDescription = stringResource(R.string.pr_back_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (file != null) {
                            DiffStatusBadge(status = file.status)
                        }
                        Text(
                            text =
                                file?.let { smartTruncatePath(it.path) }
                                    ?: stringResource(R.string.pr_diff_review_title),
                            style =
                                LitHubMonoMetaTextStyle.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    }
                    if (file != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${fileIndex + 1}/$totalFiles ·",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.textTertiary,
                            )
                            Text(
                                text = "+${file.additions}",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${file.deletions}",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.coral,
                            )
                            Text(
                                text = stringResource(R.string.pr_viewed_count_progress, viewedCount, totalFiles),
                                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.5.sp).tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (rangeLabel != null) {
                                Text(
                                    text = "· $rangeLabel",
                                    style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (showImmersiveToggle) {
                    IconButton(onClick = onEnterImmersive) {
                        Icon(
                            imageVector = LitHubIcons.Zen,
                            contentDescription = stringResource(R.string.pr_immersive_reading_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(LitHubTouchTargetClusterSpacing))
                }

                // Quiet borderless Viewed toggle matching Issue top bar chrome
                LitHubTouchTarget(
                    onClick = onToggleViewed,
                    modifier =
                        Modifier.semantics {
                            toggleableState =
                                androidx.compose.ui.state
                                    .ToggleableState(isViewed)
                        },
                    role = Role.Checkbox,
                    onClickLabel =
                        stringResource(
                            if (isViewed) {
                                R.string.pr_diff_mark_file_unviewed
                            } else {
                                R.string.pr_diff_mark_file_viewed
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector =
                                if (isViewed) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                            contentDescription = null,
                            tint = viewedIconTint,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.pr_viewed),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isViewed) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            color = viewedTextColor,
                        )
                    }
                }

                if (externalUrl.isNotBlank() && clipboardFeedbackHost != null && onOpenInBrowser != null) {
                    LitHubDetailExternalActions(
                        url = externalUrl,
                        copyLabel = "Diff URL",
                        shareSubject = shareSubject,
                        feedbackHost = clipboardFeedbackHost,
                        onOpenInBrowser = onOpenInBrowser,
                        showShareButton = false,
                    )
                }
            }

            // Quiet hairline-separated tab strip matching Write / Preview editor chrome
            val reducedMotion = LocalReducedMotion.current
            AnimatedVisibility(
                visible = !compactMode,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DiffViewMode.entries.forEach { mode ->
                                val selected = diffMode == mode
                                val segmentTextColor by animateColorAsState(
                                    targetValue =
                                        if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            extended.textTertiary
                                        },
                                    animationSpec = colorSpec,
                                    label = "diffModeText_${mode.name}",
                                )
                                LitHubTouchTarget(
                                    onClick = { onSelectDiffMode(mode) },
                                    modifier = Modifier.semantics { this.selected = selected },
                                    role = Role.Tab,
                                ) {
                                    Text(
                                        text = stringResource(mode.labelRes),
                                        style =
                                            MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                        color = segmentTextColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val rangeContentColor by animateColorAsState(
                                targetValue =
                                    if (isSelectingRange) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.textTertiary
                                    },
                                animationSpec = colorSpec,
                                label = "rangePillContent",
                            )
                            LitHubTouchTarget(
                                onClick = onToggleRangeSelect,
                                modifier =
                                    Modifier.semantics {
                                        toggleableState =
                                            androidx.compose.ui.state
                                                .ToggleableState(isSelectingRange)
                                    },
                                role = Role.Button,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.AddComment,
                                        contentDescription = null,
                                        tint = rangeContentColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.pr_range_label),
                                        style =
                                            MaterialTheme.typography.labelMedium.copy(
                                                fontWeight =
                                                    if (isSelectingRange) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                            ),
                                        color = rangeContentColor,
                                    )
                                }
                            }

                            LitHubLineWrapLabeledToggleButton(
                                wrapped = wrapLines,
                                onToggle = onToggleWrap,
                            )
                        }
                    }
                }
            }

            if (isSelectingRange) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text =
                            if (rangeAnchorLine == null) {
                                stringResource(R.string.pr_diff_range_hint_start)
                            } else {
                                stringResource(R.string.pr_diff_range_hint_end, rangeAnchorLine)
                            },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.pr_action_cancel),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .clickable(role = Role.Button, onClick = onCancelRangeSelect)
                                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                    )
                }
            }
        }
    }
}

internal enum class EmptyDiffHunkReason {
    RENAMED,
    COPIED,
    BINARY_OR_NO_CHANGES,
    DELETED,
    ADDED,
    UNAVAILABLE,
}

internal fun resolveEmptyDiffHunkReason(file: DiffFile): EmptyDiffHunkReason {
    val normalizedStatus = file.status.trim().lowercase()
    return when {
        normalizedStatus == "renamed" && file.additions == 0 && file.deletions == 0 -> EmptyDiffHunkReason.RENAMED
        normalizedStatus == "copied" && file.additions == 0 && file.deletions == 0 -> EmptyDiffHunkReason.COPIED
        normalizedStatus == "removed" || normalizedStatus == "deleted" -> EmptyDiffHunkReason.DELETED
        normalizedStatus == "added" && file.additions == 0 && file.deletions == 0 -> EmptyDiffHunkReason.ADDED
        file.additions == 0 && file.deletions == 0 -> EmptyDiffHunkReason.BINARY_OR_NO_CHANGES
        else -> EmptyDiffHunkReason.UNAVAILABLE
    }
}

@Composable
private fun EmptyDiffHunkCard(
    file: DiffFile,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val reason =
        remember(file.status, file.additions, file.deletions) {
            resolveEmptyDiffHunkReason(file)
        }
    val (titleRes, bodyRes) =
        when (reason) {
            EmptyDiffHunkReason.RENAMED -> R.string.pr_diff_empty_renamed_title to R.string.pr_diff_empty_renamed_body
            EmptyDiffHunkReason.COPIED -> R.string.pr_diff_empty_copied_title to R.string.pr_diff_empty_copied_body
            EmptyDiffHunkReason.BINARY_OR_NO_CHANGES ->
                R.string.pr_diff_empty_binary_title to R.string.pr_diff_empty_binary_body
            EmptyDiffHunkReason.DELETED -> R.string.pr_diff_empty_deleted_title to R.string.pr_diff_empty_deleted_body
            EmptyDiffHunkReason.ADDED -> R.string.pr_diff_empty_added_title to R.string.pr_diff_empty_added_body
            EmptyDiffHunkReason.UNAVAILABLE ->
                R.string.pr_diff_empty_unavailable_title to R.string.pr_diff_empty_unavailable_body
        }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = LitHubControlShape,
            color = extended.surfaceInset,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(bodyRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (file.additions > 0 || file.deletions > 0 || file.status.isNotBlank()) {
                    Text(
                        text =
                            buildString {
                                if (file.status.isNotBlank()) {
                                    append(file.status.replaceFirstChar { it.uppercase() })
                                }
                                if (file.additions > 0 || file.deletions > 0) {
                                    if (isNotEmpty()) append(" · ")
                                    append("+${file.additions} / -${file.deletions}")
                                }
                            },
                        style = LitHubMonoMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }
            }
        }
    }
}

internal fun diffLineNumberForSide(
    line: DiffLine,
    side: String,
): Int? =
    when (line.type) {
        DiffLineType.DELETE -> if (side.equals("LEFT", ignoreCase = true)) line.oldLineNumber else null
        DiffLineType.ADD ->
            if (side.equals(
                    "RIGHT",
                    ignoreCase = true,
                )
            ) {
                line.newLineNumber ?: line.oldLineNumber
            } else {
                null
            }
        DiffLineType.CONTEXT ->
            if (side.equals("LEFT", ignoreCase = true)) {
                line.oldLineNumber
            } else {
                line.newLineNumber ?: line.oldLineNumber
            }
    }

internal fun diffLineSideAndNumber(
    line: DiffLine,
    sideOverride: String? = null,
): Pair<String, Int?> =
    when (line.type) {
        DiffLineType.DELETE -> "LEFT" to line.oldLineNumber
        DiffLineType.ADD -> "RIGHT" to (line.newLineNumber ?: line.oldLineNumber)
        DiffLineType.CONTEXT ->
            if (sideOverride.equals("LEFT", ignoreCase = true)) {
                "LEFT" to line.oldLineNumber
            } else {
                "RIGHT" to (line.newLineNumber ?: line.oldLineNumber)
            }
    }

internal fun diffLineMatchesComposer(
    line: DiffLine,
    activeComposerLine: Int?,
    composerSide: String,
): Boolean = activeComposerLine != null && diffLineNumberForSide(line, composerSide) == activeComposerLine

internal fun selectDiffLinesForRange(
    lines: List<DiffLine>,
    composerRange: IntRange?,
    composerSide: String,
): ImmutableList<String> {
    if (composerRange == null) {
        return persistentListOf()
    }
    return lines
        .filter { line ->
            val number = diffLineNumberForSide(line, composerSide)
            number != null && number in composerRange
        }.map { it.content }
        .toImmutableList()
}

@Immutable
internal class DiffHunkLineIndex(
    private val leftLineToHunkIndex: Map<Int, Int>,
    private val rightLineToHunkIndex: Map<Int, Int>,
) {
    val isEmpty: Boolean
        get() = leftLineToHunkIndex.isEmpty() && rightLineToHunkIndex.isEmpty()

    fun findHunkIndex(thread: PullRequestReviewThread): Int? {
        val targetLine = thread.line ?: return null
        return if (thread.diffSide.equals("LEFT", ignoreCase = true)) {
            leftLineToHunkIndex[targetLine]
        } else {
            rightLineToHunkIndex[targetLine]
        }
    }

    companion object {
        val EMPTY =
            DiffHunkLineIndex(
                leftLineToHunkIndex = emptyMap(),
                rightLineToHunkIndex = emptyMap(),
            )
    }
}

private const val HASH_MAP_DEFAULT_LOAD_FACTOR = 0.75f
private const val HASH_MAP_MIN_INITIAL_CAPACITY = 16

internal fun buildDiffHunkLineIndex(hunks: List<DiffHunk>): DiffHunkLineIndex {
    val estimatedLineCount = hunks.sumOf { it.lines.size }
    if (estimatedLineCount == 0) return DiffHunkLineIndex.EMPTY
    val initialCapacity =
        ((estimatedLineCount / HASH_MAP_DEFAULT_LOAD_FACTOR).toInt() + 1)
            .coerceAtLeast(HASH_MAP_MIN_INITIAL_CAPACITY)
    val leftLineToHunkIndex = HashMap<Int, Int>(initialCapacity)
    val rightLineToHunkIndex = HashMap<Int, Int>(initialCapacity)
    hunks.forEachIndexed { hunkIndex, hunk ->
        hunk.lines.forEach { line ->
            line.oldLineNumber?.let { oldLine ->
                leftLineToHunkIndex.putIfAbsent(oldLine, hunkIndex)
            }
            val rightLine = line.newLineNumber ?: line.oldLineNumber
            if (rightLine != null) {
                rightLineToHunkIndex.putIfAbsent(rightLine, hunkIndex)
            }
        }
    }
    return if (leftLineToHunkIndex.isEmpty() && rightLineToHunkIndex.isEmpty()) {
        DiffHunkLineIndex.EMPTY
    } else {
        DiffHunkLineIndex(
            leftLineToHunkIndex = leftLineToHunkIndex,
            rightLineToHunkIndex = rightLineToHunkIndex,
        )
    }
}

internal fun partitionThreadsForFile(
    hunks: List<DiffHunk>,
    threads: List<PullRequestReviewThread>,
): Pair<Map<Int, ImmutableList<PullRequestReviewThread>>, ImmutableList<PullRequestReviewThread>> =
    when {
        threads.isEmpty() -> emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to persistentListOf()
        hunks.isEmpty() -> emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to threads.toImmutableList()
        else -> partitionThreadsForFile(buildDiffHunkLineIndex(hunks), threads)
    }

internal fun partitionThreadsForFile(
    hunkLineIndex: DiffHunkLineIndex,
    threads: List<PullRequestReviewThread>,
): Pair<Map<Int, ImmutableList<PullRequestReviewThread>>, ImmutableList<PullRequestReviewThread>> =
    when {
        threads.isEmpty() -> emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to persistentListOf()
        hunkLineIndex.isEmpty -> emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to threads.toImmutableList()
        else -> {
            val byHunk = LinkedHashMap<Int, MutableList<PullRequestReviewThread>>()
            val unmatched = mutableListOf<PullRequestReviewThread>()
            threads.forEach { thread ->
                val matchedIdx = hunkLineIndex.findHunkIndex(thread)
                if (matchedIdx != null) {
                    byHunk.getOrPut(matchedIdx) { mutableListOf() }.add(thread)
                } else {
                    unmatched.add(thread)
                }
            }
            byHunk.mapValues { (_, list) -> list.toImmutableList() } to unmatched.toImmutableList()
        }
    }

internal fun isDiffLineHighlighted(
    line: DiffLine,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    sideOverride: String? = null,
): Boolean {
    if (sideOverride != null) {
        val number = diffLineNumberForSide(line, sideOverride) ?: return false
        if (
            rangeAnchorLine != null &&
            number == rangeAnchorLine &&
            sideOverride.equals(rangeAnchorSide, ignoreCase = true)
        ) {
            return true
        }
        if (composerRange != null && number in composerRange && sideOverride.equals(composerSide, ignoreCase = true)) {
            return true
        }
        return false
    }
    if (rangeAnchorLine != null && diffLineNumberForSide(line, rangeAnchorSide) == rangeAnchorLine) {
        return true
    }
    if (composerRange != null && diffLineNumberForSide(line, composerSide)?.let { it in composerRange } == true) {
        return true
    }
    return false
}

internal const val DIFF_HUNK_MAX_INITIAL_LINES = 200

internal fun buildThreadsBySideLine(
    hunkThreads: List<PullRequestReviewThread>,
): Map<Pair<String, Int>, List<PullRequestReviewThread>> =
    buildMap<Pair<String, Int>, MutableList<PullRequestReviewThread>> {
        hunkThreads.forEach { thread ->
            val targetLine = thread.line ?: return@forEach
            val sideKey = if (thread.diffSide.equals("LEFT", ignoreCase = true)) "LEFT" else "RIGHT"
            getOrPut(sideKey to targetLine) { mutableListOf() }.add(thread)
        }
    }

internal fun hasDiffHunkActivityBeyondCap(
    lines: List<DiffLine>,
    threadsBySideLine: Map<Pair<String, Int>, List<PullRequestReviewThread>>,
    activeComposerLine: Int?,
    composerSide: String,
    maxInitialLines: Int = DIFF_HUNK_MAX_INITIAL_LINES,
): Boolean {
    if (lines.size <= maxInitialLines) {
        return false
    }
    return (maxInitialLines until lines.size).any { idx ->
        val line = lines[idx]
        val leftHasThread = line.oldLineNumber != null && threadsBySideLine.containsKey("LEFT" to line.oldLineNumber)
        val rightLineNum = line.newLineNumber ?: line.oldLineNumber
        val rightHasThread = rightLineNum != null && threadsBySideLine.containsKey("RIGHT" to rightLineNum)
        val hasComposerHere = diffLineMatchesComposer(line, activeComposerLine, composerSide)
        leftHasThread || rightHasThread || hasComposerHere
    }
}

internal fun sliceVisibleDiffLines(
    lines: List<DiffLine>,
    isCapped: Boolean,
    maxInitialLines: Int = DIFF_HUNK_MAX_INITIAL_LINES,
): List<DiffLine> = if (isCapped) lines.subList(0, maxInitialLines) else lines

internal fun normalizeDiffLinesForHighlighting(lines: List<DiffLine>): List<String> =
    lines.map {
        it.content
            .replace("\t", "    ")
            .replace("\r\n", " ")
            .replace('\r', ' ')
            .replace('\n', ' ')
    }

@Immutable
private sealed interface HunkSegment {
    @Immutable
    data class CodeRun(
        val lines: ImmutableList<DiffLine>,
        val startIndex: Int,
    ) : HunkSegment

    @Immutable
    data class ReviewThreads(
        val threads: ImmutableList<PullRequestReviewThread>,
    ) : HunkSegment

    @Immutable
    data class Composer(
        val startLine: Int?,
        val endLine: Int,
        val side: String,
    ) : HunkSegment
}

@Composable
private fun DiffHunkCard(
    fileName: String,
    hunk: DiffHunk,
    hunkThreads: ImmutableList<PullRequestReviewThread>,
    diffMode: DiffViewMode,
    wrapLines: Boolean,
    sharedHorizontalScroll: ScrollState,
    activeComposerLine: Int?,
    composerStartLine: Int?,
    composerSide: String,
    composerDraftFlow: StateFlow<String>,
    hasPendingReview: Boolean,
    isSubmittingInlineComment: Boolean,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    activeReplyThreadId: String?,
    replyDraftFlow: StateFlow<String>,
    isSubmittingReply: Boolean,
    resolvingThreadIds: ImmutableSet<String>,
    highlightedCommentId: Long? = null,
    targetAnchorHighlight: DiffLineAnchorHighlight? = null,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    onLineClick: (Int, String) -> Unit,
    clipboardFeedbackHost: ClipboardFeedbackHost,
    onOpenThreadReply: (String) -> Unit,
    onDismissThreadReply: () -> Unit,
    onReplyDraftChange: (String) -> Unit,
    onSubmitThreadReply: (String) -> Unit,
    onToggleResolveThread: (String) -> Unit,
    onMinimizeComment: (PrReviewThreadComment) -> Unit,
    onUnminimizeComment: (PrReviewThreadComment) -> Unit,
    onComposerDraftChange: (String) -> Unit,
    onInsertSuggestion: (List<String>) -> Unit,
    onStartRangeSelection: () -> Unit,
    onDismissComposer: () -> Unit,
    onSubmitToReview: () -> Unit,
    onSubmitSingleComment: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark

    val threadsBySideLine =
        remember(hunkThreads) {
            buildThreadsBySideLine(hunkThreads)
        }

    val maxInitialLines = DIFF_HUNK_MAX_INITIAL_LINES
    var showAllLines by rememberSaveable(fileName, hunk.header) { mutableStateOf(false) }
    val hasActivityBeyondCap =
        remember(hunk.lines, threadsBySideLine, activeComposerLine, composerSide, targetAnchorHighlight) {
            hasDiffHunkActivityBeyondCap(
                lines = hunk.lines,
                threadsBySideLine = threadsBySideLine,
                activeComposerLine = activeComposerLine,
                composerSide = composerSide,
                maxInitialLines = maxInitialLines,
            ) ||
                hasDiffHunkTargetAnchorBeyondCap(
                    lines = hunk.lines,
                    targetAnchor = targetAnchorHighlight,
                    maxInitialLines = maxInitialLines,
                )
        }
    val isCapped = hunk.lines.size > maxInitialLines && !showAllLines && !hasActivityBeyondCap
    val visibleLines =
        remember(hunk.lines, isCapped) {
            sliceVisibleDiffLines(
                lines = hunk.lines,
                isCapped = isCapped,
                maxInitialLines = maxInitialLines,
            )
        }

    val normalizedLines =
        remember(visibleLines) {
            normalizeDiffLinesForHighlighting(visibleLines)
        }
    val highlightedHunkLines =
        rememberHighlightedCodeLines(
            lines = normalizedLines,
            languageOrFileName = fileName,
            isDark = isDark,
        )

    val composerRange =
        remember(activeComposerLine, composerStartLine) {
            activeComposerLine?.let { end ->
                val start = composerStartLine ?: end
                minOf(start, end)..maxOf(start, end)
            }
        }

    val selectedDiffLines =
        remember(hunk.lines, composerRange, composerSide) {
            selectDiffLinesForRange(
                lines = hunk.lines,
                composerRange = composerRange,
                composerSide = composerSide,
            )
        }

    val segments =
        remember(visibleLines, threadsBySideLine, activeComposerLine, composerStartLine, composerSide) {
            buildList {
                val currentRun = mutableListOf<DiffLine>()
                var currentRunStart = 0
                val placedThreadIds = mutableSetOf<String>()
                var composerPlaced = false

                fun flushRun() {
                    if (currentRun.isNotEmpty()) {
                        add(HunkSegment.CodeRun(currentRun.toImmutableList(), currentRunStart))
                        currentRun.clear()
                    }
                }
                visibleLines.forEachIndexed { index, line ->
                    if (currentRun.isEmpty()) {
                        currentRunStart = index
                    }
                    currentRun.add(line)

                    val leftThreads = line.oldLineNumber?.let { threadsBySideLine["LEFT" to it] }
                    val rightLineNum = line.newLineNumber ?: line.oldLineNumber
                    val rightThreads = rightLineNum?.let { threadsBySideLine["RIGHT" to it] }
                    val threadsHere =
                        if (leftThreads == null && rightThreads == null) {
                            emptyList()
                        } else {
                            buildList {
                                leftThreads?.forEach { thread ->
                                    if (thread.threadId !in placedThreadIds) add(thread)
                                }
                                rightThreads?.forEach { thread ->
                                    if (thread.threadId !in placedThreadIds) add(thread)
                                }
                            }
                        }
                    val hasComposerHere =
                        !composerPlaced &&
                            diffLineMatchesComposer(line, activeComposerLine, composerSide)

                    if (threadsHere.isNotEmpty() || hasComposerHere) {
                        flushRun()
                        if (threadsHere.isNotEmpty()) {
                            threadsHere.forEach { placedThreadIds.add(it.threadId) }
                            add(HunkSegment.ReviewThreads(threadsHere.toImmutableList()))
                        }
                        if (hasComposerHere && activeComposerLine != null) {
                            composerPlaced = true
                            add(
                                HunkSegment.Composer(
                                    startLine = composerStartLine,
                                    endLine = activeComposerLine,
                                    side = composerSide,
                                ),
                            )
                        }
                    }
                }
                flushRun()
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.codeWell),
    ) {
        // Quiet hunk header using subtle tonal lift instead of divider lines
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(extended.surfaceInset.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
        ) {
            Text(
                text = hunk.header,
                style = LitHubMonoMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        segments.forEach { segment ->
            when (segment) {
                is HunkSegment.CodeRun -> {
                    val runHighlighted =
                        remember(highlightedHunkLines, normalizedLines, segment) {
                            List(segment.lines.size) { offset ->
                                val idx = segment.startIndex + offset
                                highlightedHunkLines.getOrElse(idx) {
                                    AnnotatedString(normalizedLines.getOrElse(idx) { segment.lines[offset].content })
                                }
                            }.toImmutableList()
                        }
                    if (diffMode == DiffViewMode.UNIFIED) {
                        UnifiedCodeRun(
                            lines = segment.lines,
                            highlightedLines = runHighlighted,
                            wrapLines = wrapLines,
                            horizontalScrollState = sharedHorizontalScroll,
                            composerRange = composerRange,
                            composerSide = composerSide,
                            rangeAnchorLine = rangeAnchorLine,
                            rangeAnchorSide = rangeAnchorSide,
                            targetAnchorHighlight = targetAnchorHighlight,
                            onLineClick = onLineClick,
                            clipboardFeedbackHost = clipboardFeedbackHost,
                        )
                    } else {
                        SplitCodeRun(
                            lines = segment.lines,
                            highlightedLines = runHighlighted,
                            wrapLines = wrapLines,
                            horizontalScrollState = sharedHorizontalScroll,
                            composerRange = composerRange,
                            composerSide = composerSide,
                            rangeAnchorLine = rangeAnchorLine,
                            rangeAnchorSide = rangeAnchorSide,
                            targetAnchorHighlight = targetAnchorHighlight,
                            onLineClick = onLineClick,
                            clipboardFeedbackHost = clipboardFeedbackHost,
                        )
                    }
                }

                is HunkSegment.ReviewThreads -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        segment.threads.forEach { thread ->
                            ReviewThreadCard(
                                thread = thread,
                                isReplyOpen = activeReplyThreadId == thread.threadId,
                                replyDraftFlow = replyDraftFlow,
                                isSubmittingReply = isSubmittingReply,
                                isResolving = thread.threadId in resolvingThreadIds,
                                highlightedCommentId = highlightedCommentId,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                pageWebUrl = pageWebUrl,
                                onOpenReply = { onOpenThreadReply(thread.threadId) },
                                onDismissReply = onDismissThreadReply,
                                onReplyDraftChange = onReplyDraftChange,
                                onSubmitReply = { onSubmitThreadReply(thread.threadId) },
                                onToggleResolve = { onToggleResolveThread(thread.threadId) },
                                onMinimizeComment = onMinimizeComment,
                                onUnminimizeComment = onUnminimizeComment,
                                onUserClick = onUserClick,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }

                is HunkSegment.Composer -> {
                    InlineCommentComposerCard(
                        startLine = segment.startLine,
                        endLine = segment.endLine,
                        draftFlow = composerDraftFlow,
                        selectedDiffLines = selectedDiffLines,
                        hasPendingReview = hasPendingReview,
                        isSubmitting = isSubmittingInlineComment,
                        onDraftChange = onComposerDraftChange,
                        onInsertSuggestion = { onInsertSuggestion(selectedDiffLines) },
                        onStartRangeSelection = onStartRangeSelection,
                        onCancel = onDismissComposer,
                        onSubmitToReview = onSubmitToReview,
                        onSubmitSingleComment = onSubmitSingleComment,
                    )
                }
            }
        }

        if (isCapped) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { showAllLines = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.pr_show_all_lines, hunk.lines.size),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Immutable
private data class UnifiedDiffMetrics(
    val codeTextStyle: TextStyle,
    val lineNumberTextStyle: TextStyle,
    val markerTextStyle: TextStyle,
    val oldGutterWidthDp: Dp,
    val newGutterWidthDp: Dp,
    val markerWidthDp: Dp,
)

@Composable
private fun rememberUnifiedDiffMetrics(lines: ImmutableList<DiffLine>): UnifiedDiffMetrics {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val density = LocalDensity.current
    val lineNumberTextStyle =
        remember(codeTextStyle) {
            codeTextStyle
                .copy(
                    fontSize =
                        (codeTextStyle.fontSize.value - DIFF_LINE_NUMBER_FONT_DELTA_SP)
                            .coerceAtLeast(DIFF_LINE_NUMBER_MIN_FONT_SP)
                            .sp,
                    lineHeight = codeTextStyle.lineHeight,
                ).tabularNumbers()
        }
    val markerTextStyle =
        remember(codeTextStyle) {
            codeTextStyle.copy(fontWeight = FontWeight.Bold)
        }
    val oldLineNumbers = remember(lines) { lines.mapNotNull { it.oldLineNumber } }
    val newLineNumbers = remember(lines) { lines.mapNotNull { it.newLineNumber } }
    val oldGutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = 0,
            lineNumbers = oldLineNumbers,
            horizontalPadding = 8.dp,
            textStyle = lineNumberTextStyle,
        )
    val newGutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = 0,
            lineNumbers = newLineNumbers,
            horizontalPadding = 8.dp,
            textStyle = lineNumberTextStyle,
        )
    val markerWidthDp =
        remember(codeTextStyle, density) {
            maxOf(
                14.dp,
                with(density) { (codeTextStyle.fontSize.toPx() * DIFF_MARKER_WIDTH_FONT_RATIO).toDp() },
            )
        }
    return UnifiedDiffMetrics(
        codeTextStyle = codeTextStyle,
        lineNumberTextStyle = lineNumberTextStyle,
        markerTextStyle = markerTextStyle,
        oldGutterWidthDp = oldGutterWidthDp,
        newGutterWidthDp = newGutterWidthDp,
        markerWidthDp = markerWidthDp,
    )
}

private fun copyDiffLineWithFeedback(
    context: Context,
    resources: Resources,
    lineContent: String,
    lineNumber: Int?,
    clipboardFeedbackHost: ClipboardFeedbackHost,
) {
    val baseLabel =
        lineNumber?.let {
            resources.getString(R.string.pr_diff_copied_line_number, it)
        } ?: resources.getString(R.string.pr_diff_copied_line)
    copyTextWithFeedback(
        context = context,
        request =
            ClipboardCopyRequest(
                label = "code",
                text = lineContent,
                sensitive = true,
            ),
        messages =
            ClipboardFeedbackMessages(
                copied = baseLabel,
                failed = resources.getString(R.string.pr_diff_copy_line_failed),
                truncated = resources.getString(R.string.pr_diff_copied_truncated, baseLabel),
            ),
        feedbackHost = clipboardFeedbackHost,
    )
}

@Composable
internal fun UnifiedCodeRun(
    lines: ImmutableList<DiffLine>,
    highlightedLines: ImmutableList<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    targetAnchorHighlight: DiffLineAnchorHighlight? = null,
    onLineClick: (Int, String) -> Unit,
    clipboardFeedbackHost: ClipboardFeedbackHost,
) {
    val metrics = rememberUnifiedDiffMetrics(lines)
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState, enabled = false)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(scrollMod),
    ) {
        lines.forEachIndexed { index, line ->
            val isSelected =
                isDiffLineHighlighted(
                    line = line,
                    composerRange = composerRange,
                    composerSide = composerSide,
                    rangeAnchorLine = rangeAnchorLine,
                    rangeAnchorSide = rangeAnchorSide,
                ) ||
                    isDiffLineMatchingAnchor(
                        line = line,
                        targetAnchor = targetAnchorHighlight,
                    )
            val highlightedCode =
                highlightedLines.getOrElse(index) {
                    AnnotatedString(line.content.replace("\t", "    "))
                }
            UnifiedDiffLineRow(
                line = line,
                highlightedCode = highlightedCode,
                wrapLines = wrapLines,
                isSelected = isSelected,
                metrics = metrics,
                onLineClick = onLineClick,
                clipboardFeedbackHost = clipboardFeedbackHost,
            )
        }
    }
}

@Composable
private fun diffLineRowBackground(
    isSelected: Boolean,
    lineType: DiffLineType?,
): Color {
    val extended = LitHubTheme.extendedColors
    return when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = DIFF_SELECTED_ROW_ALPHA)
        lineType == DiffLineType.ADD -> extended.diffAddBackground
        lineType == DiffLineType.DELETE -> extended.diffDeleteBackground
        else -> Color.Transparent
    }
}

private fun Modifier.unifiedDiffHairline(
    oldGutterWidthDp: Dp,
    newGutterWidthDp: Dp,
    hairlineColor: Color,
): Modifier =
    drawBehind {
        val strokePx = 0.5.dp.toPx()
        val hairlineX = (8.dp + oldGutterWidthDp + newGutterWidthDp + 4.dp).toPx() + strokePx / 2f
        drawLine(
            color = hairlineColor,
            start = Offset(hairlineX, 0f),
            end = Offset(hairlineX, size.height),
            strokeWidth = strokePx,
        )
    }

@Composable
private fun UnifiedDiffGutterNumber(
    lineNumber: Int?,
    style: TextStyle,
    width: Dp,
) {
    Text(
        text = lineNumber?.toString().orEmpty(),
        style = style,
        color = LitHubTheme.extendedColors.textTertiary,
        textAlign = TextAlign.End,
        softWrap = false,
        modifier = Modifier.width(width).padding(end = 4.dp),
        maxLines = 1,
    )
}

@Composable
private fun UnifiedDiffLineRow(
    line: DiffLine,
    highlightedCode: AnnotatedString,
    wrapLines: Boolean,
    isSelected: Boolean,
    metrics: UnifiedDiffMetrics,
    onLineClick: (Int, String) -> Unit,
    clipboardFeedbackHost: ClipboardFeedbackHost,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val resources = LocalResources.current
    val (lineSide, effectiveLineNum) = diffLineSideAndNumber(line)
    val rowBackground = diffLineRowBackground(isSelected = isSelected, lineType = line.type)
    val (marker, markerColor) =
        when (line.type) {
            DiffLineType.ADD -> "+" to extended.emerald
            DiffLineType.DELETE -> "-" to extended.coral
            DiffLineType.CONTEXT -> " " to Color.Transparent
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(rowBackground)
                .unifiedDiffHairline(metrics.oldGutterWidthDp, metrics.newGutterWidthDp, extended.hairline)
                .combinedClickable(
                    onClick = { if (effectiveLineNum != null) onLineClick(effectiveLineNum, lineSide) },
                    onLongClick = {
                        copyDiffLineWithFeedback(
                            context,
                            resources,
                            line.content,
                            effectiveLineNum,
                            clipboardFeedbackHost,
                        )
                    },
                ).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        UnifiedDiffGutterNumber(line.oldLineNumber, metrics.lineNumberTextStyle, metrics.oldGutterWidthDp)
        UnifiedDiffGutterNumber(line.newLineNumber, metrics.lineNumberTextStyle, metrics.newGutterWidthDp)
        Spacer(modifier = Modifier.width(10.5.dp))
        Text(
            text = marker,
            style = metrics.markerTextStyle,
            color = markerColor,
            modifier = Modifier.width(metrics.markerWidthDp),
            maxLines = 1,
        )
        Text(
            text = highlightedCode,
            style = metrics.codeTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = wrapLines,
            maxLines = if (wrapLines) Int.MAX_VALUE else 1,
        )
    }
}

private data class SplitRow(
    val left: DiffLine?,
    val leftHighlighted: AnnotatedString,
    val right: DiffLine?,
    val rightHighlighted: AnnotatedString,
)

@Immutable
private data class SplitDiffMetrics(
    val codeTextStyle: TextStyle,
    val lineNumberTextStyle: TextStyle,
    val leftGutterWidthDp: Dp,
    val rightGutterWidthDp: Dp,
)

@Composable
private fun rememberSplitDiffMetrics(splitRows: List<SplitRow>): SplitDiffMetrics {
    val codeTextStyle = LitHubTheme.codeTextStyle
    val splitCodeTextStyle =
        remember(codeTextStyle) {
            codeTextStyle.copy(
                fontSize =
                    (codeTextStyle.fontSize.value - DIFF_SPLIT_CODE_FONT_DELTA_SP)
                        .coerceAtLeast(DIFF_SPLIT_CODE_MIN_FONT_SP)
                        .sp,
                lineHeight = codeTextStyle.lineHeight,
            )
        }
    val splitLineNumberTextStyle =
        remember(codeTextStyle) {
            codeTextStyle
                .copy(
                    fontSize =
                        (codeTextStyle.fontSize.value - DIFF_LINE_NUMBER_FONT_DELTA_SP)
                            .coerceAtLeast(DIFF_LINE_NUMBER_MIN_FONT_SP)
                            .sp,
                    lineHeight = codeTextStyle.lineHeight,
                ).tabularNumbers()
        }
    val leftLineNumbers = remember(splitRows) { splitRows.mapNotNull { it.left?.oldLineNumber } }
    val rightLineNumbers =
        remember(splitRows) {
            splitRows.mapNotNull { it.right?.newLineNumber ?: it.right?.oldLineNumber }
        }
    val leftGutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = 0,
            lineNumbers = leftLineNumbers,
            horizontalPadding = 8.dp,
            textStyle = splitLineNumberTextStyle,
        )
    val rightGutterWidthDp =
        rememberCodeGutterWidthDp(
            lineCount = 0,
            lineNumbers = rightLineNumbers,
            horizontalPadding = 8.dp,
            textStyle = splitLineNumberTextStyle,
        )
    return SplitDiffMetrics(
        codeTextStyle = splitCodeTextStyle,
        lineNumberTextStyle = splitLineNumberTextStyle,
        leftGutterWidthDp = leftGutterWidthDp,
        rightGutterWidthDp = rightGutterWidthDp,
    )
}

@Composable
internal fun SplitCodeRun(
    lines: ImmutableList<DiffLine>,
    highlightedLines: ImmutableList<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    targetAnchorHighlight: DiffLineAnchorHighlight? = null,
    onLineClick: (Int, String) -> Unit,
    clipboardFeedbackHost: ClipboardFeedbackHost,
) {
    val splitRows = remember(lines, highlightedLines) { pairLinesForSplitView(lines, highlightedLines) }
    val metrics = rememberSplitDiffMetrics(splitRows)
    val hairlineColor = LitHubTheme.extendedColors.hairline

    fun isSelected(
        line: DiffLine?,
        side: String,
    ): Boolean =
        line != null &&
            (
                isDiffLineHighlighted(line, composerRange, composerSide, rangeAnchorLine, rangeAnchorSide, side) ||
                    isDiffLineMatchingAnchor(line, targetAnchorHighlight, sideOverride = side)
            )

    Column(modifier = Modifier.fillMaxWidth()) {
        splitRows.forEach { row ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val x = size.width / 2f
                            drawLine(hairlineColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                        },
            ) {
                SplitHalfCell(
                    line = row.left,
                    sideOverride = "LEFT",
                    highlightedCode = row.leftHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    isSelected = isSelected(row.left, "LEFT"),
                    onLineClick = onLineClick,
                    clipboardFeedbackHost = clipboardFeedbackHost,
                    gutterWidthDp = metrics.leftGutterWidthDp,
                    lineNumberTextStyle = metrics.lineNumberTextStyle,
                    codeTextStyle = metrics.codeTextStyle,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(1.dp))
                SplitHalfCell(
                    line = row.right,
                    sideOverride = "RIGHT",
                    highlightedCode = row.rightHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    isSelected = isSelected(row.right, "RIGHT"),
                    onLineClick = onLineClick,
                    clipboardFeedbackHost = clipboardFeedbackHost,
                    gutterWidthDp = metrics.rightGutterWidthDp,
                    lineNumberTextStyle = metrics.lineNumberTextStyle,
                    codeTextStyle = metrics.codeTextStyle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SplitHalfCell(
    line: DiffLine?,
    sideOverride: String,
    highlightedCode: AnnotatedString,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    isSelected: Boolean,
    onLineClick: (Int, String) -> Unit,
    clipboardFeedbackHost: ClipboardFeedbackHost,
    gutterWidthDp: Dp,
    lineNumberTextStyle: TextStyle,
    codeTextStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val bg = diffLineRowBackground(isSelected = isSelected, lineType = line?.type)
    val lineNumber = if (sideOverride == "LEFT") line?.oldLineNumber else line?.newLineNumber ?: line?.oldLineNumber
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState, enabled = false)

    @Suppress("Sub48dpClickableControl")
    Row(
        modifier =
            modifier
                .background(bg)
                .combinedClickable(
                    enabled = line != null,
                    onClick = { if (lineNumber != null) onLineClick(lineNumber, sideOverride) },
                    onLongClick = {
                        if (line != null) {
                            copyDiffLineWithFeedback(
                                context,
                                resources,
                                line.content,
                                lineNumber,
                                clipboardFeedbackHost,
                            )
                        }
                    },
                ).padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = lineNumber?.toString().orEmpty(),
            style = lineNumberTextStyle,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.End,
            softWrap = false,
            modifier = Modifier.width(gutterWidthDp).padding(end = 4.dp),
            maxLines = 1,
        )
        Box(modifier = Modifier.weight(1f).then(scrollMod)) {
            Text(
                text = highlightedCode,
                style = codeTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = wrapLines,
                maxLines = if (wrapLines) Int.MAX_VALUE else 1,
            )
        }
    }
}

private fun pairLinesForSplitView(
    lines: List<DiffLine>,
    highlightedLines: List<AnnotatedString>,
): List<SplitRow> {
    val emptyText = AnnotatedString("")

    fun highlightedAt(index: Int): AnnotatedString =
        highlightedLines.getOrElse(index) { AnnotatedString(lines[index].content.replace("\t", "    ")) }

    val result = mutableListOf<SplitRow>()
    var i = 0
    while (i < lines.size) {
        val current = lines[i]
        if (current.type == DiffLineType.CONTEXT) {
            val highlighted = highlightedAt(i)
            result.add(
                SplitRow(
                    left = current,
                    leftHighlighted = highlighted,
                    right = current,
                    rightHighlighted = highlighted,
                ),
            )
            i++
        } else {
            val deletes = mutableListOf<Pair<DiffLine, AnnotatedString>>()
            val adds = mutableListOf<Pair<DiffLine, AnnotatedString>>()
            while (i < lines.size && lines[i].type != DiffLineType.CONTEXT) {
                if (lines[i].type == DiffLineType.DELETE) {
                    deletes.add(lines[i] to highlightedAt(i))
                } else {
                    adds.add(lines[i] to highlightedAt(i))
                }
                i++
            }
            val maxLen = maxOf(deletes.size, adds.size)
            for (k in 0 until maxLen) {
                val leftPair = deletes.getOrNull(k)
                val rightPair = adds.getOrNull(k)
                result.add(
                    SplitRow(
                        left = leftPair?.first,
                        leftHighlighted = leftPair?.second ?: emptyText,
                        right = rightPair?.first,
                        rightHighlighted = rightPair?.second ?: emptyText,
                    ),
                )
            }
        }
    }
    return result
}

@Composable
private fun ReviewThreadCard(
    thread: PullRequestReviewThread,
    isReplyOpen: Boolean,
    replyDraftFlow: StateFlow<String>,
    isSubmittingReply: Boolean,
    isResolving: Boolean,
    highlightedCommentId: Long? = null,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    onOpenReply: () -> Unit,
    onDismissReply: () -> Unit,
    onReplyDraftChange: (String) -> Unit,
    onSubmitReply: () -> Unit,
    onToggleResolve: () -> Unit,
    onMinimizeComment: (PrReviewThreadComment) -> Unit = {},
    onUnminimizeComment: (PrReviewThreadComment) -> Unit = {},
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val canMutateThread = thread.threadId.isNotBlank() && !thread.threadId.startsWith("legacy-")
    val hasLineRange = thread.startLine != null && thread.line != null && thread.startLine != thread.line

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.codeWell),
    ) {
        // Thread status bar (line range / Outdated / Resolved)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasLineRange) {
                    FlatInlineTag(
                        text = "L${thread.startLine}–L${thread.line}",
                        textStyle = LitHubMonoMetaTextStyle,
                    )
                } else if (thread.line != null) {
                    FlatInlineTag(
                        text = "L${thread.line}",
                        textStyle = LitHubMonoMetaTextStyle,
                    )
                }
                if (thread.isPending) {
                    FlatStatusTag(
                        label = stringResource(R.string.pr_status_pending),
                        tone = LitHubStatusTone.WARNING,
                    )
                }
                if (thread.isOutdated) {
                    FlatStatusTag(
                        label = stringResource(R.string.pr_badge_outdated),
                        tone = LitHubStatusTone.WARNING,
                    )
                }
            }

            if (thread.isResolved) {
                FlatStatusTag(
                    label = stringResource(R.string.pr_badge_resolved),
                    tone = LitHubStatusTone.OPEN,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(extended.amber),
                )
            }
        }

        // All comments in thread
        val matchesThreadHighlight =
            highlightedCommentId != null &&
                thread.matchesReviewCommentId(highlightedCommentId)
        val hasExplicitCommentMatch =
            matchesThreadHighlight &&
                thread.comments.any { it.databaseId == highlightedCommentId }
        thread.comments.forEachIndexed { index, comment ->
            val isCommentHighlighted =
                if (hasExplicitCommentMatch) {
                    comment.databaseId == highlightedCommentId
                } else {
                    matchesThreadHighlight && index == 0
                }
            ReviewThreadCommentRow(
                comment = comment,
                isHighlighted = isCommentHighlighted,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                onMinimizeComment = onMinimizeComment,
                onUnminimizeComment = onUnminimizeComment,
                onUserClick = onUserClick,
                onOpenUrl = onOpenUrl,
            )
        }

        // Inline reply composer inside thread
        if (isReplyOpen) {
            ReviewThreadReplyComposer(
                replyDraftFlow = replyDraftFlow,
                isSubmittingReply = isSubmittingReply,
                onReplyDraftChange = onReplyDraftChange,
                onDismissReply = onDismissReply,
                onSubmitReply = onSubmitReply,
            )
        }

        // Thread action footer (Reply / Resolve)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(
                            enabled = !isReplyOpen,
                            role = Role.Button,
                            onClick = onOpenReply,
                        ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.pr_action_reply),
                    style = MaterialTheme.typography.labelLarge,
                    color =
                        if (canMutateThread && !isReplyOpen) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            extended.textTertiary
                        },
                )
            }
            if (!thread.isPending) {
                Box(
                    modifier =
                        Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(
                                enabled = !isResolving,
                                role = Role.Button,
                                onClick = onToggleResolve,
                            ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text =
                            stringResource(
                                when {
                                    isResolving -> R.string.pr_diff_updating
                                    thread.isResolved -> R.string.pr_diff_unresolve
                                    else -> R.string.pr_diff_resolve
                                },
                            ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color =
                            if (canMutateThread && !isResolving) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewThreadReplyComposer(
    replyDraftFlow: StateFlow<String>,
    isSubmittingReply: Boolean,
    onReplyDraftChange: (String) -> Unit,
    onDismissReply: () -> Unit,
    onSubmitReply: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val replyDraft by replyDraftFlow.collectAsStateWithLifecycle()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LitHubCommentTextArea(
            value = replyDraft,
            onValueChange = onReplyDraftChange,
            placeholder = stringResource(R.string.pr_reply_placeholder),
            minLines = 2,
            maxLines = 5,
            enabled = !isSubmittingReply,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onDismissReply,
                enabled = !isSubmittingReply,
            ) {
                Text(stringResource(R.string.pr_action_cancel))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onSubmitReply,
                enabled = replyDraft.isNotBlank() && !isSubmittingReply,
                shape = LitHubControlShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        disabledContentColor = extended.textTertiary,
                    ),
            ) {
                if (isSubmittingReply) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(stringResource(R.string.pr_action_reply))
            }
        }
    }
}

@Composable
private fun rememberReviewCommentHighlightBackground(isHighlighted: Boolean): Color {
    val background by animateColorAsState(
        targetValue =
            if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                Color.Transparent
            },
        animationSpec = LitHubMotion.specOrSnap(tween(durationMillis = 360)),
        label = "reviewCommentHighlight",
    )
    return background
}

@Composable
private fun ReviewThreadCommentRow(
    comment: PrReviewThreadComment,
    isHighlighted: Boolean = false,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    onMinimizeComment: (PrReviewThreadComment) -> Unit = {},
    onUnminimizeComment: (PrReviewThreadComment) -> Unit = {},
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val rowBackground = rememberReviewCommentHighlightBackground(isHighlighted)
    val canMinimize = comment.nodeId.isNotBlank() && comment.viewerCanMinimize && !comment.isMinimized
    val canUnminimize = comment.nodeId.isNotBlank() && comment.viewerCanUnminimize && comment.isMinimized

    if (comment.isMinimized) {
        MinimizedCommentCard(
            commentKey = "review-comment-${comment.nodeId.ifBlank { comment.id }}",
            minimizedReason = comment.minimizedReason,
            canUnminimize = canUnminimize,
            onUnminimize = { onUnminimizeComment(comment) },
            surfaceColor = rowBackground,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            revealedContent = {
                ReviewThreadCommentContent(
                    comment = comment,
                    canMinimize = false,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    pageWebUrl = pageWebUrl,
                    onMinimizeComment = onMinimizeComment,
                    onUserClick = onUserClick,
                    onOpenUrl = onOpenUrl,
                )
            },
        )
    } else {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(rowBackground)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReviewThreadCommentContent(
                comment = comment,
                canMinimize = canMinimize,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                onMinimizeComment = onMinimizeComment,
                onUserClick = onUserClick,
                onOpenUrl = onOpenUrl,
            )
        }
    }
}

@Composable
private fun ReviewThreadCommentContent(
    comment: PrReviewThreadComment,
    canMinimize: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    pageWebUrl: String?,
    onMinimizeComment: (PrReviewThreadComment) -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReviewThreadCommentHeader(
            comment = comment,
            canMinimize = canMinimize,
            onMinimizeComment = onMinimizeComment,
            onUserClick = onUserClick,
        )
        PrMarkdownWithSuggestions(
            markdown = comment.body,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            pageWebUrl = pageWebUrl,
            onLinkClick = onOpenUrl,
            onUserClick = onUserClick,
        )
    }
}

@Composable
private fun ReviewThreadCommentHeader(
    comment: PrReviewThreadComment,
    canMinimize: Boolean,
    onMinimizeComment: (PrReviewThreadComment) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val authorLogin = comment.authorLogin.ifBlank { "ghost" }
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val avatarUrl =
        remember(comment.authorAvatarUrl, authorLogin, webBaseUrl) {
            comment.authorAvatarUrl.ifBlank { githubAvatarUrl(authorLogin, webBaseUrl) }
        }
    val relativeTime = rememberFormattedRelativeTime(comment.createdAt)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LitHubAvatar(
            avatarUrl = avatarUrl,
            fallbackName = authorLogin,
            size = 24.dp,
            onClick = { onUserClick(authorLogin) },
        )
        Text(
            text = authorLogin,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).clickable { onUserClick(authorLogin) },
        )
        if (relativeTime.isNotBlank()) {
            Text(
                text = "· $relativeTime",
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
        if (canMinimize) {
            Spacer(modifier = Modifier.weight(1f))
            CommentOverflowMenu(
                canEditOrDelete = false,
                showQuoteReply = false,
                canMinimize = true,
                canUnminimize = false,
                onQuoteReply = {},
                onEdit = {},
                onDelete = {},
                onMinimize = { onMinimizeComment(comment) },
            )
        }
    }
}

@Composable
private fun InlineCommentComposerCard(
    startLine: Int?,
    endLine: Int,
    draftFlow: StateFlow<String>,
    selectedDiffLines: ImmutableList<String>,
    hasPendingReview: Boolean,
    isSubmitting: Boolean,
    onDraftChange: (String) -> Unit,
    onInsertSuggestion: () -> Unit,
    onStartRangeSelection: () -> Unit,
    onCancel: () -> Unit,
    onSubmitToReview: () -> Unit,
    onSubmitSingleComment: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val draft by draftFlow.collectAsStateWithLifecycle()
    val isMultiLine = startLine != null && startLine != endLine
    val headerTitle =
        if (startLine != null && startLine != endLine) {
            stringResource(
                R.string.pr_diff_comment_lines_range,
                minOf(startLine, endLine),
                maxOf(startLine, endLine),
            )
        } else {
            stringResource(R.string.pr_diff_comment_line, endLine)
        }
    val previewSuggestions =
        remember(draft) {
            parsePrMarkdownSegments(draft).filterIsInstance<PrMarkdownSegment.Suggestion>()
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.codeWell),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.AddComment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Quick composer chips: Insert suggestion & Select range
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onInsertSuggestion,
                    enabled = !isSubmitting,
                    shape = LitHubControlShape,
                    color = extended.emeraldContainer.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Code,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text =
                                if (selectedDiffLines.size > 1) {
                                    pluralStringResource(
                                        R.plurals.pr_diff_insert_suggestion_lines,
                                        selectedDiffLines.size,
                                        selectedDiffLines.size,
                                    )
                                } else {
                                    stringResource(R.string.pr_diff_insert_suggestion)
                                },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = extended.emerald,
                        )
                    }
                }

                if (!isMultiLine) {
                    Surface(
                        onClick = onStartRangeSelection,
                        enabled = !isSubmitting,
                        shape = LitHubControlShape,
                        color = extended.subtlePill,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pr_select_range),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            LitHubCommentTextArea(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = stringResource(R.string.pr_inline_comment_placeholder),
                minLines = 2,
                maxLines = 8,
                enabled = !isSubmitting,
            )

            if (previewSuggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    previewSuggestions.forEach { suggestion ->
                        SuggestedChangeCard(lines = suggestion.lines)
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = onCancel,
                    enabled = !isSubmitting,
                ) {
                    Text(stringResource(R.string.pr_action_cancel))
                }
                if (!hasPendingReview) {
                    TextButton(
                        onClick = onSubmitSingleComment,
                        enabled = draft.isNotBlank() && !isSubmitting,
                    ) {
                        Text(stringResource(R.string.pr_diff_add_single_comment))
                    }
                }
                Button(
                    onClick = onSubmitToReview,
                    enabled = draft.isNotBlank() && !isSubmitting,
                    shape = LitHubControlShape,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            disabledContentColor = extended.textTertiary,
                        ),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        stringResource(
                            if (hasPendingReview) {
                                R.string.pr_diff_add_to_review
                            } else {
                                R.string.pr_diff_start_review
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal fun DiffReviewFloatingDock(
    canGoPrev: Boolean,
    canGoNext: Boolean,
    hasPendingReview: Boolean,
    pendingCommentCount: Int,
    onPrevClick: () -> Unit,
    onFilesClick: () -> Unit,
    onNextClick: () -> Unit,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.codeWell,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                ) {
                    LitHubIconButton(
                        onClick = onPrevClick,
                        enabled = canGoPrev,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = stringResource(R.string.pr_previous_file_cd),
                            tint =
                                if (canGoPrev) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    extended.textTertiary.copy(alpha = 0.4f)
                                },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    LitHubTouchTarget(
                        onClick = onFilesClick,
                        role = Role.Button,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .height(36.dp)
                                    .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.pr_files_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    LitHubIconButton(
                        onClick = onNextClick,
                        enabled = canGoNext,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ArrowForward,
                            contentDescription = stringResource(R.string.pr_next_file_cd),
                            tint =
                                if (canGoNext) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    extended.textTertiary.copy(alpha = 0.4f)
                                },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                LitHubTouchTarget(
                    onClick = onReviewClick,
                    role = Role.Button,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .height(34.dp)
                                .clip(LitHubControlShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.pr_review_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        if (hasPendingReview) {
                            PendingReviewCountBadge(count = pendingCommentCount)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileTreeBottomSheet(
    files: List<DiffFile>,
    selectedIndex: Int,
    viewedCount: Int,
    hasMoreFiles: Boolean,
    isLoadingMoreFiles: Boolean,
    loadMoreFilesError: GitHubError?,
    onSelectFile: (Int) -> Unit,
    onToggleFileViewed: (String) -> Unit,
    onLoadMoreFiles: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.pr_changed_files_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlatStatusTag(
                    label =
                        if (hasMoreFiles) {
                            stringResource(R.string.pr_diff_viewed_count_more, viewedCount, files.size)
                        } else {
                            pluralStringResource(R.plurals.pr_diff_viewed_count, files.size, viewedCount, files.size)
                        },
                    tone =
                        if (viewedCount == files.size && files.isNotEmpty() && !hasMoreFiles) {
                            LitHubStatusTone.OPEN
                        } else {
                            LitHubStatusTone.INFO
                        },
                )
            }

            val fileTreeListState = rememberLazyListState()
            val loadingMoreFilesLabel = stringResource(R.string.pr_loading_more_files)
            val fileTreePaginationState =
                LitHubPaginationState(
                    hasMore = hasMoreFiles,
                    isLoadingMore = isLoadingMoreFiles,
                    loadMoreError = loadMoreFilesError,
                )
            LitHubPaginationEffect(
                listState = fileTreeListState,
                itemCount = files.size,
                state = fileTreePaginationState,
                onLoadMore = onLoadMoreFiles,
            )

            LazyColumn(
                state = fileTreeListState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                itemsIndexed(
                    items = files,
                    key = { _, f -> f.path },
                    contentType = { _, _ -> "diff-file-row" },
                ) { idx, file ->
                    val isSelected = idx == selectedIndex
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        Color.Transparent
                                    },
                                ).clickable { onSelectFile(idx) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { onToggleFileViewed(file.path) }) {
                            Icon(
                                imageVector =
                                    if (file.isViewed) {
                                        LitHubIcons.CheckCircle
                                    } else {
                                        LitHubIcons.RadioButtonUnchecked
                                    },
                                contentDescription =
                                    stringResource(
                                        if (file.isViewed) R.string.pr_viewed else R.string.pr_not_viewed,
                                    ),
                                tint =
                                    if (file.isViewed) {
                                        extended.emerald
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = file.path,
                                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "+${file.additions}",
                                style = LitHubMonoMetaTextStyle,
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${file.deletions}",
                                style = LitHubMonoMetaTextStyle,
                                color = extended.coral,
                            )
                        }
                    }

                    if (idx < files.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }

                litHubPaginationFooter(
                    state = fileTreePaginationState,
                    onRetry = onLoadMoreFiles,
                    key = "file-tree-load-more",
                    loadingLabel = loadingMoreFilesLabel,
                    verticalPadding = 12.dp,
                )
            }
        }
    }
}

@Composable
private fun DiffReviewSubmitSheet(
    viewModel: DiffReviewViewModel,
    selectedOption: DiffReviewSubmitOption,
    pendingReview: PendingPullRequestReview?,
    pendingCommentCount: Int,
    isSubmitting: Boolean,
    isDiscarding: Boolean,
    viewedCount: Int,
    totalFiles: Int,
) {
    val summaryDraft by viewModel.reviewSummaryDraft.collectAsStateWithLifecycle()
    UnifiedReviewComposerBottomSheet(
        selectedOption = selectedOption,
        summaryDraft = summaryDraft,
        pendingReview = pendingReview,
        pendingCommentCount = pendingCommentCount,
        isSubmitting = isSubmitting,
        isDiscarding = isDiscarding,
        viewedProgressText = stringResource(R.string.pr_viewed_summary, viewedCount, totalFiles),
        onSelectOption = viewModel::setReviewOption,
        onSummaryChange = viewModel::updateReviewSummaryDraft,
        onDismiss = viewModel::dismissReviewSheet,
        onSubmit = viewModel::submitReview,
        onDiscardPendingReview = viewModel::discardPendingReview,
    )
}

@Composable
private fun DiffStatusBadge(status: String) {
    val extended = LitHubTheme.extendedColors
    val (letter, bgColor, fgColor) =
        when (status.lowercase()) {
            "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
            "deleted", "removed" -> Triple("D", extended.coralContainer, extended.coral)
            "renamed" -> Triple("R", extended.purpleContainer, extended.purple)
            else -> Triple("M", extended.amberContainer, extended.amber)
        }
    Box(
        modifier =
            Modifier
                .size(16.dp)
                .clip(LitHubControlShape)
                .background(bgColor.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style =
                LitHubMonoMetaTextStyle.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            color = fgColor,
            maxLines = 1,
        )
    }
}

private fun smartTruncatePath(path: String): String {
    val trimmed = path.trim()
    if (trimmed.length <= 34) return trimmed
    val parts = trimmed.split('/')
    if (parts.size <= 2) return trimmed
    return "…/${parts[parts.lastIndex - 1]}/${parts.last()}"
}

@Composable
internal fun DiffTopStatusPill(
    loadState: LoadState<ImmutableList<DiffFile>>,
    hasVisibleDiffContent: Boolean,
    metadataErrors: DiffMetadataErrors,
    onRetryDiff: () -> Unit,
    onRetryMetadata: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryLabel = stringResource(R.string.pr_action_retry)
    val staleDiffState = loadState as? LoadState.StaleContent
    if (staleDiffState != null) {
        val staleReason = staleDiffState.githubErrorOrNull?.asString() ?: staleDiffState.errorMessage
        LitHubInlineStatusPill(
            message = stringResource(R.string.pr_diff_cached_pill, staleReason),
            retryLabel = retryLabel,
            onRetry = onRetryDiff,
            modifier = modifier,
        )
    } else if (hasVisibleDiffContent && metadataErrors.hasAny) {
        val primaryError = metadataErrors.primaryError ?: return
        val failedCategories =
            buildList {
                if (metadataErrors.reviewThreadsError != null) {
                    add(stringResource(R.string.pr_diff_metadata_review_comments))
                }
                if (metadataErrors.pendingReviewError != null) {
                    add(stringResource(R.string.pr_diff_metadata_pending_review))
                }
                if (metadataErrors.commitsError != null) {
                    add(stringResource(R.string.pr_diff_metadata_commits))
                }
            }
        val categoriesSummary =
            failedCategories.joinToString(
                separator = stringResource(R.string.pr_diff_metadata_list_separator),
            )
        LitHubInlineStatusPill(
            message =
                stringResource(
                    R.string.pr_diff_metadata_error_pill,
                    categoriesSummary,
                    primaryError.asString(),
                ),
            retryLabel = retryLabel,
            onRetry = onRetryMetadata,
            modifier = modifier,
        )
    }
}
