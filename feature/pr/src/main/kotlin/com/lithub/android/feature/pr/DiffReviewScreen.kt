package com.lithub.android.feature.pr

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentTextArea
import com.lithub.android.core.designsystem.component.LitHubDiffSkeleton
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.copySensitiveTextToClipboard
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PullRequestReviewThread
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiffReviewScreen(
    repoFullName: String,
    prNumber: Int,
    baseSha: String? = null,
    headSha: String? = null,
    onBack: () -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DiffReviewViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber, baseSha, headSha) {
        viewModel.bind(repoFullName, prNumber, baseSha, headSha)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    val snackbarHostState = remember { SnackbarHostState() }
    var isExplicitImmersive by rememberSaveable(repoFullName, prNumber, baseSha, headSha) { mutableStateOf(false) }
    val interactionActive = uiState.isSelectingRange ||
        uiState.activeComposerLine != null ||
        uiState.activeReplyThreadId != null
    val scrollChromeState = rememberZenScrollChromeState(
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

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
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

    val baseRawImageUrl = remember(repoFullName) {
        repoFullName.takeIf { it.contains("/") }?.let {
            "https://raw.githubusercontent.com/$it/HEAD/"
        }
    }
    val baseWebUrl = remember(repoFullName) {
        repoFullName.takeIf { it.contains("/") }?.let {
            "https://github.com/$it/blob/HEAD/"
        }
    }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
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
                    rangeLabel = if (!uiState.isRangeFallback && uiState.baseSha != null && uiState.headSha != null) {
                        "${uiState.baseSha!!.take(7)}..${uiState.headSha!!.take(7)}"
                    } else {
                        null
                    },
                    isSelectingRange = uiState.isSelectingRange,
                    rangeAnchorLine = uiState.rangeAnchorLine,
                    compactMode = compactHeader,
                    showImmersiveToggle = zenMode.isImmersiveReadingActive,
                    onEnterImmersive = { isExplicitImmersive = true },
                    onBack = onBack,
                    onToggleViewed = viewModel::toggleCurrentFileViewed,
                    onSelectDiffMode = viewModel::setDiffMode,
                    onToggleWrap = viewModel::toggleWrapLines,
                    onToggleRangeSelect = viewModel::toggleRangeSelectionMode,
                    onCancelRangeSelect = viewModel::cancelRangeSelection,
                )
            }

            val currentFile = uiState.currentFile
            val contentTargetKey = when {
                currentFile != null -> "file:${currentFile.path}"
                uiState.isLoading -> "loading"
                else -> "empty"
            }

            AnimatedContent(
                targetState = contentTargetKey,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    if (initialState == "loading" || targetState == "loading") {
                        LitHubMotion.skeletonToContentTransform()
                    } else {
                        LitHubMotion.tabSwitchTransform(0)
                    }
                },
                label = "diffFileSwitch",
            ) { targetKey ->
                when {
                    targetKey == "loading" -> {
                        LitHubDiffSkeleton(
                            hunkCount = 3,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 4.dp),
                        )
                    }

                    targetKey == "empty" || currentFile == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No diff files available.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = viewModel::retry) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    else -> {
                        val targetFile = remember(targetKey, uiState.files) {
                            uiState.files.firstOrNull { "file:${it.path}" == targetKey }
                        } ?: currentFile
                        val fileThreads = remember(targetFile.path, uiState.threadsByFile) {
                            uiState.threadsByFile[targetFile.path].orEmpty()
                        }
                        val (hunkThreadsMap, unmatchedThreads) = remember(targetFile.hunks, fileThreads) {
                            partitionThreadsForFile(targetFile.hunks, fileThreads)
                        }
                        val listState = rememberLazyListState()
                        val sharedHorizontalScroll = rememberScrollState()
                        val flingScope = rememberCoroutineScope()
                        val flingDecay = rememberSplineBasedDecay<Float>()
                        var flingJob by remember { mutableStateOf<Job?>(null) }
                        SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
                        LaunchedEffect(targetKey) {
                            flingJob?.cancel()
                            listState.scrollToItem(0)
                            sharedHorizontalScroll.scrollTo(0)
                            scrollChromeState.show()
                        }
                        LaunchedEffect(
                            listState,
                            uiState.selectedFileIndex,
                            uiState.files.size,
                            uiState.hasMoreFiles,
                            uiState.isLoadingMoreFiles,
                        ) {
                            if (
                                uiState.selectedFileIndex != uiState.files.lastIndex ||
                                !uiState.hasMoreFiles ||
                                uiState.isLoadingMoreFiles
                            ) {
                                return@LaunchedEffect
                            }
                            snapshotFlow {
                                val layoutInfo = listState.layoutInfo
                                val totalItems = layoutInfo.totalItemsCount
                                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                totalItems > 0 && lastVisible >= (totalItems - 3).coerceAtLeast(0)
                            }
                                .distinctUntilChanged()
                                .collect { nearBottom ->
                                    if (nearBottom) {
                                        viewModel.loadMoreFiles()
                                    }
                                }
                        }
                        val pan2dModifier = if (uiState.wrapLines) {
                            Modifier
                        } else {
                            Modifier.pointerInput(listState, sharedHorizontalScroll, flingDecay) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    flingJob?.cancel()
                                    val velocityTracker = VelocityTracker()
                                    velocityTracker.addPointerInputChange(down)
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalDrag = Offset.Zero
                                    var dragging = false
                                    var pointerId = down.id

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                            ?: event.changes.firstOrNull { it.pressed }?.also {
                                                pointerId = it.id
                                            }
                                            ?: break
                                        if (!change.pressed) {
                                            velocityTracker.addPointerInputChange(change)
                                            if (dragging) {
                                                change.consume()
                                                val velocity = velocityTracker.calculateVelocity()
                                                if (abs(velocity.x) > 50f || abs(velocity.y) > 50f) {
                                                    flingJob?.cancel()
                                                    flingJob = flingScope.launch {
                                                        coroutineScope {
                                                            if (abs(velocity.x) > 50f) {
                                                                launch {
                                                                    var lastX = 0f
                                                                    AnimationState(
                                                                        initialValue = 0f,
                                                                        initialVelocity = velocity.x,
                                                                    ).animateDecay(flingDecay) {
                                                                        val delta = value - lastX
                                                                        lastX = value
                                                                        val consumed = sharedHorizontalScroll.dispatchRawDelta(-delta)
                                                                        if (abs(delta) > 0.5f && abs(consumed) < 0.1f) cancelAnimation()
                                                                    }
                                                                }
                                                            }
                                                            if (abs(velocity.y) > 50f) {
                                                                launch {
                                                                    var lastY = 0f
                                                                    AnimationState(
                                                                        initialValue = 0f,
                                                                        initialVelocity = velocity.y,
                                                                    ).animateDecay(flingDecay) {
                                                                        val delta = value - lastY
                                                                        lastY = value
                                                                        val consumed = listState.dispatchRawDelta(-delta)
                                                                        if (abs(delta) > 0.5f && abs(consumed) < 0.1f) cancelAnimation()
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
                                        if (!dragging) {
                                            totalDrag += drag
                                            if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                                                dragging = true
                                                change.consume()
                                                sharedHorizontalScroll.dispatchRawDelta(-drag.x)
                                                listState.dispatchRawDelta(-drag.y)
                                            }
                                        } else {
                                            change.consume()
                                            sharedHorizontalScroll.dispatchRawDelta(-drag.x)
                                            listState.dispatchRawDelta(-drag.y)
                                        }
                                    }
                                }
                            }
                        }
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = uiState.wrapLines,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(pan2dModifier),
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = 96.dp + navBarBottomPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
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
                                    isSubmittingInlineComment = uiState.isSubmittingInlineComment,
                                    rangeAnchorLine = uiState.rangeAnchorLine,
                                    rangeAnchorSide = uiState.rangeAnchorSide,
                                    activeReplyThreadId = uiState.activeReplyThreadId,
                                    replyDraftFlow = viewModel.replyDraft,
                                    isSubmittingReply = uiState.isSubmittingReply,
                                    resolvingThreadIds = uiState.resolvingThreadIds,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    onLineClick = viewModel::onDiffLineClicked,
                                    onOpenThreadReply = viewModel::openThreadReply,
                                    onDismissThreadReply = viewModel::dismissThreadReply,
                                    onReplyDraftChange = viewModel::updateReplyDraft,
                                    onSubmitThreadReply = viewModel::submitThreadReply,
                                    onToggleResolveThread = viewModel::toggleResolveThread,
                                    onComposerDraftChange = viewModel::updateComposerDraft,
                                    onInsertSuggestion = viewModel::insertSuggestion,
                                    onStartRangeSelection = viewModel::startRangeSelectionFromComposer,
                                    onDismissComposer = viewModel::dismissLineComposer,
                                    onSubmitInlineComment = viewModel::submitInlineComment,
                                    onUserClick = onUserClick,
                                    onOpenUrl = onOpenUrl,
                                )
                            }

                            if (unmatchedThreads.isNotEmpty()) {
                                item(key = "${targetFile.path}-unmatched-threads-header") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(LitHubTheme.extendedColors.surfaceInset)
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "Outdated & other file conversations (${unmatchedThreads.size})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
                                        baseRawImageUrl = baseRawImageUrl,
                                        baseWebUrl = baseWebUrl,
                                        onOpenReply = { viewModel.openThreadReply(thread.threadId) },
                                        onDismissReply = viewModel::dismissThreadReply,
                                        onReplyDraftChange = viewModel::updateReplyDraft,
                                        onSubmitReply = { viewModel.submitThreadReply(thread.threadId) },
                                        onToggleResolve = { viewModel.toggleResolveThread(thread.threadId) },
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
                                    )
                                }
                            }

                            if (
                                uiState.selectedFileIndex == uiState.files.lastIndex &&
                                uiState.isLoadingMoreFiles
                            ) {
                                item(key = "diff-load-more-files-footer") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text = "Loading more files…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }

        AnimatedVisibility(
            visible = !hideBottomChrome,
            enter = LitHubMotion.bottomBarEnter(),
            exit = LitHubMotion.bottomBarExit(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            DiffReviewFloatingDock(
                canGoPrev = uiState.canGoPrev,
                canGoNext = uiState.canGoNext,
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
            onSelectFile = viewModel::selectFile,
            onToggleFileViewed = viewModel::toggleFileViewed,
            onLoadMoreFiles = { viewModel.loadMoreFiles() },
            onDismiss = viewModel::dismissFileTreeSheet,
        )
    }

    if (uiState.isReviewSheetOpen) {
        SubmitReviewBottomSheet(
            viewedCount = uiState.viewedCount,
            totalFiles = uiState.totalFiles,
            selectedOption = uiState.selectedReviewOption,
            summaryDraftFlow = viewModel.reviewSummaryDraft,
            onSelectOption = viewModel::setReviewOption,
            onSummaryChange = viewModel::updateReviewSummaryDraft,
            onDismiss = viewModel::dismissReviewSheet,
            onSubmit = viewModel::submitReview,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiffStickyHeader(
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
) {
    val extended = LitHubTheme.extendedColors
    val isViewed = file?.isViewed == true
    val colorSpec = LitHubMotion.ColorSpec
    val viewedIconTint by animateColorAsState(
        targetValue = if (isViewed) {
            MaterialTheme.colorScheme.primary
        } else {
            extended.textTertiary
        },
        animationSpec = colorSpec,
        label = "viewedPillIcon",
    )
    val viewedTextColor by animateColorAsState(
        targetValue = if (isViewed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "viewedPillText",
    )
    val wrapContentColor by animateColorAsState(
        targetValue = if (wrapLines) {
            MaterialTheme.colorScheme.primary
        } else {
            extended.textTertiary
        },
        animationSpec = colorSpec,
        label = "wrapPillContent",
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier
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
                            text = file?.let { smartTruncatePath(it.path) } ?: "Diff Review",
                            style = LitHubMonoMetaTextStyle.copy(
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
                                text = "· $viewedCount/$totalFiles viewed",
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
                            contentDescription = "Immersive reading",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Quiet borderless Viewed toggle matching Issue top bar chrome
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(LitHubControlShape)
                        .clickable(
                            role = Role.Checkbox,
                            onClickLabel = if (isViewed) "Mark file unviewed" else "Mark file viewed",
                            onClick = onToggleViewed,
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (isViewed) {
                            LitHubIcons.CheckCircle
                        } else {
                            LitHubIcons.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = viewedIconTint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Viewed",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isViewed) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = viewedTextColor,
                    )
                }
            }

            // Quiet hairline-separated tab strip matching Write / Preview editor chrome
            AnimatedVisibility(
                visible = !compactMode,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DiffViewMode.entries.forEach { mode ->
                                val selected = diffMode == mode
                                val segmentTextColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        extended.textTertiary
                                    },
                                    animationSpec = colorSpec,
                                    label = "diffModeText_${mode.name}",
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = segmentTextColor,
                                    modifier = Modifier
                                        .clip(LitHubControlShape)
                                        .clickable(role = Role.Tab) { onSelectDiffMode(mode) }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val rangeContentColor by animateColorAsState(
                                targetValue = if (isSelectingRange) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.textTertiary
                                },
                                animationSpec = colorSpec,
                                label = "rangePillContent",
                            )
                            Row(
                                modifier = Modifier
                                    .clip(LitHubControlShape)
                                    .clickable(onClick = onToggleRangeSelect)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.AddComment,
                                    contentDescription = "Select line range",
                                    tint = rangeContentColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Range",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelectingRange) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = rangeContentColor,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(LitHubControlShape)
                                    .clickable(onClick = onToggleWrap)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.WrapText,
                                    contentDescription = "Toggle line wrap",
                                    tint = wrapContentColor,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Wrap",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (wrapLines) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = wrapContentColor,
                                )
                            }
                        }
                    }
                }
            }

            if (isSelectingRange) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (rangeAnchorLine == null) {
                            "Tap start line, then end line to comment on a range"
                        } else {
                            "Start: L$rangeAnchorLine — tap end line to complete range"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onCancelRangeSelect)
                            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                    )
                }
            }
        }
    }
}

private fun diffLineSideAndNumber(line: DiffLine): Pair<String, Int?> = when (line.type) {
    DiffLineType.DELETE -> "LEFT" to line.oldLineNumber
    DiffLineType.ADD, DiffLineType.CONTEXT -> "RIGHT" to (line.newLineNumber ?: line.oldLineNumber)
}

private fun threadMatchesDiffLine(thread: PullRequestReviewThread, line: DiffLine): Boolean {
    val targetLine = thread.line ?: return false
    return if (thread.diffSide.equals("LEFT", ignoreCase = true)) {
        line.oldLineNumber == targetLine
    } else {
        line.newLineNumber == targetLine || (line.newLineNumber == null && line.oldLineNumber == targetLine)
    }
}

private fun partitionThreadsForFile(
    hunks: List<DiffHunk>,
    threads: List<PullRequestReviewThread>,
): Pair<Map<Int, ImmutableList<PullRequestReviewThread>>, ImmutableList<PullRequestReviewThread>> {
    if (threads.isEmpty()) return emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to persistentListOf()
    val byHunk = LinkedHashMap<Int, MutableList<PullRequestReviewThread>>()
    val unmatched = mutableListOf<PullRequestReviewThread>()
    threads.forEach { thread ->
        val matchedIdx = hunks.indexOfFirst { hunk ->
            hunk.lines.any { line -> threadMatchesDiffLine(thread, line) }
        }
        if (matchedIdx >= 0) {
            byHunk.getOrPut(matchedIdx) { mutableListOf() }.add(thread)
        } else {
            unmatched.add(thread)
        }
    }
    return byHunk.mapValues { (_, list) -> list.toImmutableList() } to unmatched.toImmutableList()
}

private fun isDiffLineHighlighted(
    line: DiffLine,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
): Boolean {
    val (side, number) = diffLineSideAndNumber(line)
    if (number == null) return false
    if (rangeAnchorLine != null && number == rangeAnchorLine && side.equals(rangeAnchorSide, ignoreCase = true)) {
        return true
    }
    if (composerRange != null && number in composerRange && side.equals(composerSide, ignoreCase = true)) {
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
        val (lineSide, lineNumber) = diffLineSideAndNumber(line)
        val hasComposerHere = activeComposerLine != null &&
            lineNumber == activeComposerLine &&
            lineSide.equals(composerSide, ignoreCase = true)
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
    data class CodeRun(val lines: ImmutableList<DiffLine>, val startIndex: Int) : HunkSegment
    @Immutable
    data class ReviewThreads(val threads: ImmutableList<PullRequestReviewThread>) : HunkSegment
    @Immutable
    data class Composer(val startLine: Int?, val endLine: Int, val side: String) : HunkSegment
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    isSubmittingInlineComment: Boolean,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    activeReplyThreadId: String?,
    replyDraftFlow: StateFlow<String>,
    isSubmittingReply: Boolean,
    resolvingThreadIds: ImmutableSet<String>,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onLineClick: (Int, String) -> Unit,
    onOpenThreadReply: (String) -> Unit,
    onDismissThreadReply: () -> Unit,
    onReplyDraftChange: (String) -> Unit,
    onSubmitThreadReply: (String) -> Unit,
    onToggleResolveThread: (String) -> Unit,
    onComposerDraftChange: (String) -> Unit,
    onInsertSuggestion: (List<String>) -> Unit,
    onStartRangeSelection: () -> Unit,
    onDismissComposer: () -> Unit,
    onSubmitInlineComment: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val codeTheme = LocalCodeTheme.current

    val threadsBySideLine = remember(hunkThreads) {
        buildThreadsBySideLine(hunkThreads)
    }

    val maxInitialLines = DIFF_HUNK_MAX_INITIAL_LINES
    var showAllLines by rememberSaveable(fileName, hunk.header) { mutableStateOf(false) }
    val hasActivityBeyondCap = remember(hunk.lines, threadsBySideLine, activeComposerLine, composerSide) {
        hasDiffHunkActivityBeyondCap(
            lines = hunk.lines,
            threadsBySideLine = threadsBySideLine,
            activeComposerLine = activeComposerLine,
            composerSide = composerSide,
            maxInitialLines = maxInitialLines,
        )
    }
    val isCapped = hunk.lines.size > maxInitialLines && !showAllLines && !hasActivityBeyondCap
    val visibleLines = remember(hunk.lines, isCapped) {
        sliceVisibleDiffLines(
            lines = hunk.lines,
            isCapped = isCapped,
            maxInitialLines = maxInitialLines,
        )
    }

    val normalizedLines = remember(visibleLines) {
        normalizeDiffLinesForHighlighting(visibleLines)
    }
    val joinedCode = remember(normalizedLines) { normalizedLines.joinToString("\n") }
    val inferredLanguage = remember(fileName) { LitHubSyntaxHighlighter.inferLanguage(fileName) }
    val cachedHighlightedLines = remember(joinedCode, inferredLanguage, isDark, codeTheme) {
        if (normalizedLines.isEmpty()) {
            emptyList()
        } else {
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = joinedCode,
                language = inferredLanguage,
                isDark = isDark,
                codeTheme = codeTheme,
            )
        }
    }
    val plainLines = remember(normalizedLines) { normalizedLines.map(::AnnotatedString) }
    val highlightedHunkLines by produceState(
        initialValue = cachedHighlightedLines ?: plainLines,
        joinedCode,
        inferredLanguage,
        isDark,
        codeTheme,
    ) {
        if (cachedHighlightedLines != null) {
            value = cachedHighlightedLines
            return@produceState
        }
        value = plainLines
        if (normalizedLines.isEmpty()) return@produceState
        value = withContext(Dispatchers.Default) {
            LitHubSyntaxHighlighter.highlightLines(
                code = joinedCode,
                language = inferredLanguage,
                isDark = isDark,
                codeTheme = codeTheme,
            )
        }
    }

    val composerRange = remember(activeComposerLine, composerStartLine) {
        activeComposerLine?.let { end ->
            val start = composerStartLine ?: end
            minOf(start, end)..maxOf(start, end)
        }
    }

    val selectedDiffLines = remember(hunk.lines, composerRange, composerSide) {
        if (composerRange == null) {
            persistentListOf()
        } else {
            hunk.lines
                .filter { line ->
                    val (side, number) = diffLineSideAndNumber(line)
                    number != null && number in composerRange && side.equals(composerSide, ignoreCase = true)
                }
                .map { it.content }
                .toImmutableList()
        }
    }

    val segments = remember(visibleLines, threadsBySideLine, activeComposerLine, composerStartLine, composerSide) {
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
                val threadsHere = if (leftThreads == null && rightThreads == null) {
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
                val (lineSide, lineNumber) = diffLineSideAndNumber(line)
                val hasComposerHere = !composerPlaced &&
                    activeComposerLine != null &&
                    lineNumber == activeComposerLine &&
                    lineSide.equals(composerSide, ignoreCase = true)

                if (threadsHere.isNotEmpty() || hasComposerHere) {
                    flushRun()
                    if (threadsHere.isNotEmpty()) {
                        threadsHere.forEach { placedThreadIds.add(it.threadId) }
                        add(HunkSegment.ReviewThreads(threadsHere.toImmutableList()))
                    }
                    if (hasComposerHere) {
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
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.codeWell),
    ) {
        // Quiet hunk header using subtle tonal lift instead of divider lines
        Box(
            modifier = Modifier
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
                    val runHighlighted = remember(highlightedHunkLines, plainLines, segment) {
                        List(segment.lines.size) { offset ->
                            val idx = segment.startIndex + offset
                            highlightedHunkLines.getOrElse(idx) {
                                plainLines.getOrElse(idx) { AnnotatedString(segment.lines[offset].content) }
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
                            onLineClick = onLineClick,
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
                            onLineClick = onLineClick,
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
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                onOpenReply = { onOpenThreadReply(thread.threadId) },
                                onDismissReply = onDismissThreadReply,
                                onReplyDraftChange = onReplyDraftChange,
                                onSubmitReply = { onSubmitThreadReply(thread.threadId) },
                                onToggleResolve = { onToggleResolveThread(thread.threadId) },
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
                        isSubmitting = isSubmittingInlineComment,
                        onDraftChange = onComposerDraftChange,
                        onInsertSuggestion = { onInsertSuggestion(selectedDiffLines) },
                        onStartRangeSelection = onStartRangeSelection,
                        onCancel = onDismissComposer,
                        onSubmit = onSubmitInlineComment,
                    )
                }
            }
        }

        if (isCapped) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAllLines = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Show all ${hunk.lines.size} lines",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnifiedCodeRun(
    lines: ImmutableList<DiffLine>,
    highlightedLines: ImmutableList<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    onLineClick: (Int, String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState, enabled = false)
    val defaultColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(scrollMod),
    ) {
        lines.forEachIndexed { index, line ->
            val (lineSide, effectiveLineNum) = diffLineSideAndNumber(line)
            val isSelected = isDiffLineHighlighted(
                line = line,
                composerRange = composerRange,
                composerSide = composerSide,
                rangeAnchorLine = rangeAnchorLine,
                rangeAnchorSide = rangeAnchorSide,
            )
            val rowBackground = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                line.type == DiffLineType.ADD -> extended.diffAddBackground
                line.type == DiffLineType.DELETE -> extended.diffDeleteBackground
                else -> Color.Transparent
            }
            val marker = when (line.type) {
                DiffLineType.ADD -> "+"
                DiffLineType.DELETE -> "-"
                DiffLineType.CONTEXT -> " "
            }
            val markerColor = when (line.type) {
                DiffLineType.ADD -> extended.emerald
                DiffLineType.DELETE -> extended.coral
                DiffLineType.CONTEXT -> Color.Transparent
            }
            val highlightedCode = highlightedLines.getOrElse(index) {
                AnnotatedString(line.content.replace("\t", "    "))
            }

            val hairlineColor = extended.hairline
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rowBackground)
                    .drawBehind {
                        val strokePx = 0.5.dp.toPx()
                        val hairlineX = (8.dp + 30.dp + 30.dp + 4.dp).toPx() + strokePx / 2f
                        drawLine(
                            color = hairlineColor,
                            start = Offset(hairlineX, 0f),
                            end = Offset(hairlineX, size.height),
                            strokeWidth = strokePx,
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            if (effectiveLineNum != null) {
                                onLineClick(effectiveLineNum, lineSide)
                            }
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val copyResult = copySensitiveTextToClipboard(context, "code", line.content)
                            val baseLabel = effectiveLineNum?.let { "Copied line $it" } ?: "Copied line"
                            val label = when {
                                !copyResult.copied -> "Failed to copy line"
                                copyResult.truncated -> "$baseLabel (truncated)"
                                else -> baseLabel
                            }
                            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // Dual mono gutter line numbers (old | new) + 0.5dp hairline drawn behind row
                Text(
                    text = (line.oldLineNumber?.toString() ?: "").padStart(4, ' '),
                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
                    color = extended.textTertiary,
                    modifier = Modifier.width(30.dp),
                    maxLines = 1,
                )
                Text(
                    text = (line.newLineNumber?.toString() ?: "").padStart(4, ' '),
                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
                    color = extended.textTertiary,
                    modifier = Modifier.width(30.dp),
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(10.5.dp))
                Text(
                    text = marker,
                    style = LitHubCodeTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = markerColor,
                    modifier = Modifier.width(14.dp),
                    maxLines = 1,
                )
                Text(
                    text = highlightedCode,
                    style = LitHubCodeTextStyle,
                    color = defaultColor,
                    softWrap = wrapLines,
                    maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                )
            }
        }
    }
}

private data class SplitRow(
    val left: DiffLine?,
    val leftHighlighted: AnnotatedString,
    val right: DiffLine?,
    val rightHighlighted: AnnotatedString,
)

@Composable
private fun SplitCodeRun(
    lines: ImmutableList<DiffLine>,
    highlightedLines: ImmutableList<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    composerRange: IntRange?,
    composerSide: String,
    rangeAnchorLine: Int?,
    rangeAnchorSide: String,
    onLineClick: (Int, String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val splitRows = remember(lines, highlightedLines) {
        pairLinesForSplitView(lines, highlightedLines)
    }

    val hairlineColor = extended.hairline
    Column(modifier = Modifier.fillMaxWidth()) {
        splitRows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val strokePx = 1.dp.toPx()
                        val x = size.width / 2f
                        drawLine(
                            color = hairlineColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = strokePx,
                        )
                    },
            ) {
                SplitHalfCell(
                    line = row.left,
                    sideOverride = "LEFT",
                    highlightedCode = row.leftHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    isSelected = row.left != null && isDiffLineHighlighted(
                        line = row.left,
                        composerRange = composerRange,
                        composerSide = composerSide,
                        rangeAnchorLine = rangeAnchorLine,
                        rangeAnchorSide = rangeAnchorSide,
                    ),
                    onLineClick = onLineClick,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(1.dp))
                SplitHalfCell(
                    line = row.right,
                    sideOverride = "RIGHT",
                    highlightedCode = row.rightHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    isSelected = row.right != null && isDiffLineHighlighted(
                        line = row.right,
                        composerRange = composerRange,
                        composerSide = composerSide,
                        rangeAnchorLine = rangeAnchorLine,
                        rangeAnchorSide = rangeAnchorSide,
                    ),
                    onLineClick = onLineClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SplitHalfCell(
    line: DiffLine?,
    sideOverride: String,
    highlightedCode: AnnotatedString,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    isSelected: Boolean,
    onLineClick: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val bg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        line?.type == DiffLineType.ADD -> extended.diffAddBackground
        line?.type == DiffLineType.DELETE -> extended.diffDeleteBackground
        else -> Color.Transparent
    }
    val lineNumber = if (sideOverride == "LEFT") {
        line?.oldLineNumber
    } else {
        line?.newLineNumber ?: line?.oldLineNumber
    }
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState, enabled = false)

    Row(
        modifier = modifier
            .background(bg)
            .combinedClickable(
                enabled = line != null,
                onClick = {
                    if (lineNumber != null) onLineClick(lineNumber, sideOverride)
                },
                onLongClick = {
                    if (line != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val copyResult = copySensitiveTextToClipboard(context, "code", line.content)
                        val baseLabel = lineNumber?.let { "Copied line $it" } ?: "Copied line"
                        val label = when {
                            !copyResult.copied -> "Failed to copy line"
                            copyResult.truncated -> "$baseLabel (truncated)"
                            else -> baseLabel
                        }
                        Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = (lineNumber?.toString() ?: "").padStart(4, ' '),
            style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(28.dp),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .then(scrollMod),
        ) {
            Text(
                text = highlightedCode,
                style = LitHubCodeTextStyle.copy(fontSize = 12.sp),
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
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onOpenReply: () -> Unit,
    onDismissReply: () -> Unit,
    onReplyDraftChange: (String) -> Unit,
    onSubmitReply: () -> Unit,
    onToggleResolve: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val canMutateThread = thread.threadId.isNotBlank() && !thread.threadId.startsWith("legacy-")
    val hasLineRange = thread.startLine != null && thread.line != null && thread.startLine != thread.line

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.codeWell),
    ) {
        // Thread status bar (line range / Outdated / Resolved)
        Row(
            modifier = Modifier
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
                if (thread.isOutdated) {
                    FlatStatusTag(
                        label = "Outdated",
                        tone = LitHubStatusTone.WARNING,
                    )
                }
            }

            if (thread.isResolved) {
                FlatStatusTag(
                    label = "Resolved",
                    tone = LitHubStatusTone.OPEN,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(extended.amber),
                )
            }
        }

        // All comments in thread
        thread.comments.forEach { comment ->
            ReviewThreadCommentRow(
                comment = comment,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                    .clickable(
                        enabled = !isReplyOpen,
                        role = Role.Button,
                        onClick = onOpenReply,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (canMutateThread && !isReplyOpen) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        extended.textTertiary
                    },
                )
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                    .clickable(
                        enabled = !isResolving,
                        role = Role.Button,
                        onClick = onToggleResolve,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = when {
                        isResolving -> "Updating…"
                        thread.isResolved -> "Unresolve"
                        else -> "Resolve"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (canMutateThread && !isResolving) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        extended.textTertiary
                    },
                )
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LitHubCommentTextArea(
            value = replyDraft,
            onValueChange = onReplyDraftChange,
            placeholder = "Write a reply…",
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
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = onSubmitReply,
                enabled = replyDraft.isNotBlank() && !isSubmittingReply,
                shape = LitHubControlShape,
                colors = ButtonDefaults.buttonColors(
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
                Text("Reply")
            }
        }
    }
}

@Composable
private fun ReviewThreadCommentRow(
    comment: PrReviewThreadComment,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val authorLogin = comment.authorLogin.ifBlank { "ghost" }
    val avatarUrl = remember(comment.authorAvatarUrl, authorLogin) {
        comment.authorAvatarUrl.ifBlank { githubAvatarUrl(authorLogin) }
    }
    val relativeTime = remember(comment.createdAt) {
        formatRelativeTime(comment.createdAt)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable { onUserClick(authorLogin) },
            )
            if (relativeTime.isNotBlank()) {
                Text(
                    text = "· $relativeTime",
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
        }

        PrMarkdownWithSuggestions(
            markdown = comment.body,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            onLinkClick = onOpenUrl,
            onUserClick = onUserClick,
        )
    }
}

@Composable
private fun InlineCommentComposerCard(
    startLine: Int?,
    endLine: Int,
    draftFlow: StateFlow<String>,
    selectedDiffLines: ImmutableList<String>,
    isSubmitting: Boolean,
    onDraftChange: (String) -> Unit,
    onInsertSuggestion: () -> Unit,
    onStartRangeSelection: () -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val draft by draftFlow.collectAsStateWithLifecycle()
    val isMultiLine = startLine != null && startLine != endLine
    val headerTitle = if (startLine != null && startLine != endLine) {
        "Comment on lines L${minOf(startLine, endLine)}–L${maxOf(startLine, endLine)}"
    } else {
        "Comment on line $endLine"
    }
    val previewSuggestions = remember(draft) {
        parsePrMarkdownSegments(draft).filterIsInstance<PrMarkdownSegment.Suggestion>()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.codeWell),
    ) {
        Column(
            modifier = Modifier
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
                            text = if (selectedDiffLines.size > 1) {
                                "Insert suggestion (${selectedDiffLines.size} lines)"
                            } else {
                                "Insert suggestion"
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
                                text = "Select range",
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
                placeholder = "Write an inline review comment…",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onCancel,
                    enabled = !isSubmitting,
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = onSubmit,
                    enabled = draft.isNotBlank() && !isSubmitting,
                    shape = LitHubControlShape,
                    colors = ButtonDefaults.buttonColors(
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
                    Text("Add comment")
                }
            }
        }
    }
}

@Composable
private fun DiffReviewFloatingDock(
    canGoPrev: Boolean,
    canGoNext: Boolean,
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
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onPrevClick,
                        enabled = canGoPrev,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Previous file",
                            tint = if (canGoPrev) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                extended.textTertiary.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(LitHubControlShape)
                            .clickable(role = Role.Button, onClick = onFilesClick)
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
                            text = "Files",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = onNextClick,
                        enabled = canGoNext,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ArrowForward,
                            contentDescription = "Next file",
                            tint = if (canGoNext) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                extended.textTertiary.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(LitHubControlShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .clickable(role = Role.Button, onClick = onReviewClick)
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
                        text = "Review",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DockCompactIconLabelButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 44.dp)
            .clip(LitHubControlShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = tint,
            maxLines = 1,
        )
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
    onSelectFile: (Int) -> Unit,
    onToggleFileViewed: (String) -> Unit,
    onLoadMoreFiles: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Changed files",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlatStatusTag(
                    label = if (hasMoreFiles) {
                        "$viewedCount/${files.size}+ viewed"
                    } else {
                        "$viewedCount/${files.size} viewed"
                    },
                    tone = if (viewedCount == files.size && files.isNotEmpty() && !hasMoreFiles) {
                        LitHubStatusTone.OPEN
                    } else {
                        LitHubStatusTone.INFO
                    },
                )
            }

            val fileTreeListState = rememberLazyListState()
            LaunchedEffect(
                fileTreeListState,
                files.size,
                hasMoreFiles,
                isLoadingMoreFiles,
            ) {
                if (!hasMoreFiles || isLoadingMoreFiles || files.isEmpty()) {
                    return@LaunchedEffect
                }
                snapshotFlow {
                    val lastVisible = fileTreeListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                    lastVisible >= (files.size - 4).coerceAtLeast(0)
                }
                    .distinctUntilChanged()
                    .collect { nearBottom ->
                        if (nearBottom) {
                            onLoadMoreFiles()
                        }
                    }
            }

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
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable { onSelectFile(idx) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { onToggleFileViewed(file.path) }) {
                            Icon(
                                imageVector = if (file.isViewed) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                                contentDescription = if (file.isViewed) "Viewed" else "Not viewed",
                                tint = if (file.isViewed) {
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

                if (isLoadingMoreFiles) {
                    item(key = "file-tree-load-more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "Loading more files…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubmitReviewBottomSheet(
    viewedCount: Int,
    totalFiles: Int,
    selectedOption: DiffReviewSubmitOption,
    summaryDraftFlow: StateFlow<String>,
    onSelectOption: (DiffReviewSubmitOption) -> Unit,
    onSummaryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val summaryDraft by summaryDraftFlow.collectAsStateWithLifecycle()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val submitContainerColor by animateColorAsState(
        targetValue = when (selectedOption) {
            DiffReviewSubmitOption.APPROVE -> extended.emerald
            DiffReviewSubmitOption.REQUEST_CHANGES -> extended.amber
            DiffReviewSubmitOption.COMMENT -> MaterialTheme.colorScheme.primary
        },
        animationSpec = colorSpec,
        label = "submitReviewContainerColor",
    )

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: title + quiet viewed count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Submit review",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$viewedCount/$totalFiles viewed",
                    style = LitHubMetaTextStyle.tabularNumbers(),
                    color = extended.textTertiary,
                )
            }

            // Roomy borderless tonal summary input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 104.dp)
                    .clip(LitHubControlShape)
                    .background(extended.surfaceInset)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (summaryDraft.isEmpty()) {
                    Text(
                        text = "Write a summary comment for the author…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                    )
                }
                BasicTextField(
                    value = summaryDraft,
                    onValueChange = onSummaryChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 80.dp),
                )
            }

            // Clean vertical decision options (no cramped 3-column pill box)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DiffReviewSubmitOption.entries.forEach { option ->
                    val selected = option == selectedOption
                    val (icon, tint, subtitle) = when (option) {
                        DiffReviewSubmitOption.COMMENT -> Triple(
                            LitHubIcons.ChatBubbleOutline,
                            MaterialTheme.colorScheme.primary,
                            "General feedback without explicit approval",
                        )
                        DiffReviewSubmitOption.APPROVE -> Triple(
                            LitHubIcons.CheckCircle,
                            extended.emerald,
                            "Approve merging these changes",
                        )
                        DiffReviewSubmitOption.REQUEST_CHANGES -> Triple(
                            LitHubIcons.ErrorOutline,
                            extended.amber,
                            "Feedback that must be addressed before merging",
                        )
                    }
                    val rowBg by animateColorAsState(
                        targetValue = if (selected) tint.copy(alpha = 0.12f) else Color.Transparent,
                        animationSpec = colorSpec,
                        label = "reviewOptionRowBg_${option.name}",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(LitHubControlShape)
                            .background(rowBg)
                            .clickable(role = Role.RadioButton) { onSelectOption(option) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) tint else extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (selected) {
                                LitHubIcons.CheckCircle
                            } else {
                                LitHubIcons.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (selected) tint else extended.textTertiary.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Action row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSubmit,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = submitContainerColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(
                        text = when (selectedOption) {
                            DiffReviewSubmitOption.APPROVE -> "Approve"
                            DiffReviewSubmitOption.REQUEST_CHANGES -> "Request changes"
                            DiffReviewSubmitOption.COMMENT -> "Submit comment"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiffStatusBadge(status: String) {
    val extended = LitHubTheme.extendedColors
    val (letter, bgColor, fgColor) = when (status.lowercase()) {
        "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
        "deleted", "removed" -> Triple("D", extended.coralContainer, extended.coral)
        "renamed" -> Triple("R", extended.purpleContainer, extended.purple)
        else -> Triple("M", extended.amberContainer, extended.amber)
    }
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(LitHubControlShape)
            .background(bgColor.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = LitHubMonoMetaTextStyle.copy(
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
