package com.lithub.android.feature.pr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.SyncOverlayZenStatusBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMenuShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrDetailScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
    onRepoClick: (owner: String, repo: String) -> Unit = { _, _ -> },
    onOpenDiff: (repoFullName: String, prNumber: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    targetCommentId: Long? = null,
    modifier: Modifier = Modifier,
    viewModel: PrDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber) {
        viewModel.bind(repoFullName, prNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copyToClipboard: (label: String, text: String, feedback: String) -> Unit = { label, text, feedback ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val copied = clipboard != null &&
            runCatching {
                clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            }.isSuccess
        if (copied) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(feedback)
            }
        }
    }
    val commentFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var isExplicitImmersive by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var isCommentFullscreen by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var timelineEventsExpanded by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var hasScrolledToTargetComment by rememberSaveable(repoFullName, prNumber, targetCommentId) {
        mutableStateOf(false)
    }
    var highlightedCommentId by remember(repoFullName, prNumber, targetCommentId) {
        mutableStateOf<Long?>(null)
    }
    val scrollChromeState = rememberZenScrollChromeState(
        enabled = zenMode.isImmersiveReadingActive,
    )
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive
    val hideTopChrome = zenMode.isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible)
    val isAtBottom by remember(listState) {
        androidx.compose.runtime.derivedStateOf { !listState.canScrollForward }
    }
    val hideBottomChrome = zenMode.isImmersiveReadingActive &&
        uiState.commentDraft.isBlank() &&
        (isExplicitImmersive || (!scrollChromeState.isChromeVisible && !isAtBottom))

    LaunchedEffect(uiState.commentFocusRequestId) {
        if (uiState.commentFocusRequestId > 0) {
            runCatching { commentFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(zenMode.isImmersiveReadingActive) {
        if (!zenMode.isImmersiveReadingActive) {
            isExplicitImmersive = false
            scrollChromeState.show()
        }
    }

    LitHubBackHandler(
        enabled = explicitImmersiveActive,
        onBack = { isExplicitImmersive = false },
    )

    LaunchedEffect(uiState.snackbarMessage, uiState.snackbarError) {
        val message = uiState.snackbarError?.resolve(context) ?: uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val pr = uiState.pr
    val effectiveRepo = pr?.repoFullName ?: repoFullName
    val effectiveNumber = pr?.number ?: prNumber
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val defaultSpatialOffsetSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffectsFloatSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    var lastNonNullPr by remember { mutableStateOf(pr) }
    if (pr != null) {
        lastNonNullPr = pr
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollChromeState.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ZenAutoHideHeader(
                    state = scrollChromeState,
                    forceHidden = explicitImmersiveActive,
                ) {
                    Box(modifier = Modifier.statusBarsPadding()) {
                        val extendedTopBar = LitHubTheme.extendedColors
                        val hasChecks = (pr?.checks?.total ?: 0) > 0
                        val canMerge = pr?.viewerCanMerge == true && uiState.effectivePrState == PrState.OPEN
                        val canClose = pr?.viewerCanClose == true && uiState.effectivePrState != PrState.MERGED
                        val isLocked = pr?.locked == true
                        ThreadDetailTopBar(
                            repoFullName = effectiveRepo,
                            number = effectiveNumber,
                            hasEntity = pr != null,
                            entityLabel = "pull request",
                            isTracked = uiState.isTracked,
                            showImmersiveToggle = zenMode.isImmersiveReadingActive,
                            onEnterImmersive = { isExplicitImmersive = true },
                            onBack = onBack,
                            onRepoClick = {
                                val parts = effectiveRepo.split("/")
                                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                                    onRepoClick(parts[0], parts[1])
                                }
                            },
                            onCopyRef = {
                                val ref = "$effectiveRepo#$effectiveNumber"
                                copyToClipboard("Pull request reference", ref, "Copied $ref")
                            },
                            onOpenInBrowser = {
                                val prUrl = "https://github.com/$effectiveRepo/pull/$effectiveNumber"
                                externalUrlOpener?.invoke(prUrl) ?: onOpenUrl(prUrl)
                            },
                            onToggleTracked = viewModel::toggleTracked,
                        ) { dismiss ->
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = extendedTopBar.hairline,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            LitHubDropdownMenuItem(
                                text = stringResource(R.string.pr_open_diff_review),
                                leadingIcon = LitHubIcons.Code,
                                onClick = {
                                    dismiss()
                                    onOpenDiff(effectiveRepo, effectiveNumber)
                                },
                            )
                            LitHubDropdownMenuItem(
                                text = stringResource(R.string.pr_view_commits),
                                leadingIcon = LitHubIcons.Commit,
                                onClick = {
                                    dismiss()
                                    viewModel.openCommitsSheet()
                                },
                            )
                            if (hasChecks) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.pr_toggle_ci_checks),
                                    leadingIcon = LitHubIcons.CheckCircleOutline,
                                    onClick = {
                                        dismiss()
                                        viewModel.toggleChecksExpanded()
                                    },
                                )
                            }
                            if (canMerge || canClose || uiState.canToggleDraft || uiState.canTriage) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = extendedTopBar.hairline,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                            if (uiState.canToggleDraft) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(
                                        if (uiState.effectiveIsDraft) {
                                            R.string.pr_mark_ready_review
                                        } else {
                                            R.string.pr_convert_to_draft
                                        },
                                    ),
                                    leadingIcon = if (uiState.effectiveIsDraft) {
                                        LitHubIcons.CheckCircleOutline
                                    } else {
                                        LitHubIcons.EditNote
                                    },
                                    enabled = !uiState.isUpdatingDraft,
                                    onClick = {
                                        dismiss()
                                        viewModel.toggleDraftState()
                                    },
                                )
                            }
                            if (canMerge) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.pr_merge_pr_ellipsis),
                                    leadingIcon = LitHubIcons.GitMerge,
                                    onClick = {
                                        dismiss()
                                        viewModel.openMergeSheet()
                                    },
                                )
                            }
                            if (canClose) {
                                val closing = uiState.effectivePrState != PrState.CLOSED
                                LitHubDropdownMenuItem(
                                    text = stringResource(if (closing) R.string.pr_close_pr else R.string.pr_reopen_pr),
                                    leadingIcon = if (closing) LitHubIcons.Close else LitHubIcons.CheckCircleOutline,
                                    destructive = closing,
                                    enabled = !uiState.isUpdatingState,
                                    onClick = {
                                        dismiss()
                                        viewModel.togglePullRequestState()
                                    },
                                )
                            }
                            if (uiState.canTriage) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(
                                        if (isLocked) {
                                            R.string.pr_unlock_conversation
                                        } else {
                                            R.string.pr_lock_conversation_ellipsis
                                        },
                                    ),
                                    leadingIcon = LitHubIcons.Key,
                                    enabled = !uiState.isUpdatingLock,
                                    onClick = {
                                        dismiss()
                                        if (isLocked) viewModel.unlockPullRequest() else viewModel.openLockDialog()
                                    },
                                )
                            }
                        }
                    }
                }
            },
            snackbarHost = {
                LitHubSnackbarHost(
                    hostState = snackbarHostState,
                    windowInsets = if (pr == null || hideBottomChrome) {
                        WindowInsets.navigationBars
                    } else {
                        WindowInsets(0, 0, 0, 0)
                    },
                )
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = pr != null && !hideBottomChrome,
                    enter = LitHubMotion.bottomBarEnter(),
                    exit = LitHubMotion.bottomBarExit(),
                ) {
                    val dockPr = pr ?: lastNonNullPr
                    if (dockPr != null) {
                        val isOpen = uiState.effectivePrState == PrState.OPEN
                        PrActionFloatingDock(
                            draft = uiState.commentDraft,
                            isPosting = uiState.isPostingComment,
                            focusRequester = commentFocusRequester,
                            cursorToStartRequestId = uiState.commentCursorToStartId,
                            additions = dockPr.additions,
                            deletions = dockPr.deletions,
                            changedFilesCount = dockPr.changedFilesCount,
                            viewerCanMerge = dockPr.viewerCanMerge && isOpen,
                            viewerCanReview = (dockPr.viewerCanReview || uiState.hasPendingReview) && isOpen,
                            isViewerAuthor = dockPr.isViewerAuthor,
                            reviewDecision = uiState.reviewDecision,
                            hasPendingReview = uiState.hasPendingReview,
                            pendingCommentCount = uiState.pendingCommentCount,
                            onDraftChange = viewModel::updateCommentDraft,
                            onExpand = { isCommentFullscreen = true },
                            onSend = viewModel::submitComment,
                            onFilesClick = { onOpenDiff(effectiveRepo, effectiveNumber) },
                            onOpenReviewSheet = viewModel::openReviewSheet,
                            onOpenMergeSheet = viewModel::openMergeSheet,
                        )
                    }
                }
            },
        ) { innerPadding ->
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val stableBottomPadding = navBarBottom + 96.dp
            val contentState = when {
                pr != null -> "content"
                uiState.errorMessage != null -> "error"
                uiState.isLoading -> "loading"
                else -> "pending"
            }

            AnimatedContent(
                targetState = contentState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = maxOf(innerPadding.calculateTopPadding(), statusBarTop)),
                transitionSpec = {
                    LitHubMotion.skeletonToContentTransform()
                },
                label = "prDetailContent",
            ) { target ->
                when (target) {
                    "pending" -> {
                        Box(modifier = Modifier.fillMaxSize())
                    }

                    "loading" -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = innerPadding.calculateBottomPadding() + 16.dp,
                            ),
                        ) {
                            item(key = "pr-skeleton") { FlatDetailSkeleton(sectionCount = 4) }
                        }
                    }

                    "error" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LitHubErrorState(
                                error = uiState.errorMessage ?: GitHubError.Unknown,
                                title = stringResource(R.string.pr_unavailable_title),
                                onRetry = viewModel::refresh,
                            )
                        }
                    }

                    else -> {
                        val loadedPr = pr ?: return@AnimatedContent
                        val baseRawImageUrl = remember(loadedPr.repoFullName) {
                            loadedPr.repoFullName.takeIf { it.contains("/") }?.let {
                                "https://raw.githubusercontent.com/$it/HEAD/"
                            }
                        }
                        val baseWebUrl = remember(loadedPr.repoFullName) {
                            loadedPr.repoFullName.takeIf { it.contains("/") }?.let {
                                "https://github.com/$it/blob/HEAD/"
                            }
                        }
                        val prBodySegments = remember(loadedPr.body) {
                            parsePrMarkdownSegments(loadedPr.body)
                        }
                        val hasPrBodySuggestions = remember(prBodySegments) {
                            prBodySegments.any { it is PrMarkdownSegment.Suggestion }
                        }
                        val prBodyBlocks = rememberParsedMarkdown(
                            markdown = if (hasPrBodySuggestions) "" else loadedPr.body,
                            baseRawImageUrl = baseRawImageUrl,
                            baseWebUrl = baseWebUrl,
                        )
                        val prBodyDetailsState = rememberMarkdownDetailsState(loadedPr.body)

                        val collapseLowSignal = zenMode.isMinimalistUiActive
                        val timelinePartition = remember(uiState.timelineEvents, loadedPr.comments, collapseLowSignal) {
                            partitionDetailTimeline(
                                timelineEvents = uiState.timelineEvents,
                                comments = loadedPr.comments,
                                collapseLowSignal = collapseLowSignal,
                                dedupeClosedAfterMerged = true,
                            )
                        }
                        val commentsById = timelinePartition.commentsById
                        val commentsByDbId = timelinePartition.commentsByDbId
                        val displayEvents = timelinePartition.displayEvents
                        val primaryEvents = timelinePartition.primaryEvents
                        val lowSignalEvents = timelinePartition.lowSignalEvents
                        val unmatchedComments = timelinePartition.unmatchedComments

                        LitHubPullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            val loadingMoreTrailingCount = if (uiState.isLoadingMoreTimeline) 1 else 0
                            val useTimelineBranch = displayEvents.isNotEmpty()
                            val targetOffsetFromEnd = remember(
                                targetCommentId,
                                timelinePartition,
                                loadedPr.comments,
                                useTimelineBranch,
                                timelineEventsExpanded,
                                loadingMoreTrailingCount,
                            ) {
                                calculateTargetCommentOffsetFromEnd(
                                    targetCommentId = targetCommentId,
                                    partition = timelinePartition,
                                    comments = loadedPr.comments,
                                    useTimelineBranch = useTimelineBranch,
                                    timelineEventsExpanded = timelineEventsExpanded,
                                    loadingMoreTrailingCount = loadingMoreTrailingCount,
                                )
                            }
                            DetailCommentDeepLinkEffect(
                                targetCommentId = targetCommentId,
                                targetOffsetFromEnd = targetOffsetFromEnd,
                                hasScrolledToTargetComment = hasScrolledToTargetComment,
                                listState = listState,
                                onMarkScrolled = { hasScrolledToTargetComment = true },
                                onHighlightedCommentChange = { highlightedCommentId = it },
                                getHighlightedCommentId = { highlightedCommentId },
                            )
                            LaunchedEffect(
                                listState,
                                uiState.timelineHasMore,
                                uiState.isLoadingMoreTimeline,
                                uiState.isLoadingTimeline,
                            ) {
                                if (!uiState.timelineHasMore ||
                                    uiState.isLoadingMoreTimeline ||
                                    uiState.isLoadingTimeline
                                ) {
                                    return@LaunchedEffect
                                }
                                snapshotFlow {
                                    val layoutInfo = listState.layoutInfo
                                    val totalItems = layoutInfo.totalItemsCount
                                    val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                    totalItems > 0 && lastVisibleIndex >= (totalItems - 5).coerceAtLeast(0)
                                }
                                    .distinctUntilChanged()
                                    .collect { nearEnd ->
                                        if (nearEnd) {
                                            viewModel.loadNextTimelinePage()
                                        }
                                    }
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = 0.dp,
                                    bottom = stableBottomPadding,
                                ),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                if (uiState.errorMessage != null) {
                                    item(key = "pr-error-banner", contentType = "error-banner") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    LitHubTheme.extendedColors.coralContainer.copy(
                                                        alpha =
                                                        0.5f,
                                                    ),
                                                )
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = uiState.errorMessage?.asString().orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LitHubTheme.extendedColors.coral,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = viewModel::refresh) {
                                                Text(stringResource(R.string.pr_action_retry))
                                            }
                                        }
                                    }
                                }

                                item(key = "pr-header", contentType = "pr-header") {
                                    PrHeaderBlock(
                                        pr = loadedPr,
                                        effectiveState = uiState.effectivePrState,
                                        reviewDecision = uiState.reviewDecision,
                                        canTriage = uiState.canTriage,
                                        canDeleteHeadBranch = uiState.canDeleteHeadBranch,
                                        isDeletingHeadBranch = uiState.isDeletingHeadBranch,
                                        isHeadBranchDeleted = uiState.isHeadBranchDeleted,
                                        onUserClick = onUserClick,
                                        onOpenCommits = viewModel::openCommitsSheet,
                                        onEditTriage = viewModel::openTriagePicker,
                                        onRequestDeleteBranch = viewModel::requestDeleteHeadBranch,
                                    )
                                }

                                if (loadedPr.locked) {
                                    item(key = "pr-locked-banner", contentType = "locked-banner") {
                                        LockedConversationBanner(lockReason = loadedPr.activeLockReason)
                                    }
                                }

                                if (uiState.reviewerSummaries.isNotEmpty()) {
                                    item(key = "pr-reviewers-summary", contentType = "reviewers-summary") {
                                        PrReviewersSummaryStrip(
                                            reviews = uiState.reviewerSummaries,
                                            onUserClick = onUserClick,
                                        )
                                    }
                                }

                                val activePendingReview = uiState.pendingReview
                                if (activePendingReview != null && uiState.effectivePrState == PrState.OPEN) {
                                    item(key = "pr-pending-review-banner", contentType = "pending-review-banner") {
                                        PendingReviewBanner(
                                            pendingReview = activePendingReview,
                                            onOpenReviewSheet = { viewModel.openReviewSheet() },
                                        )
                                    }
                                }

                                if (loadedPr.checks.total > 0) {
                                    item(key = "ci-checks", contentType = "ci-checks") {
                                        PrChecksCard(
                                            summary = loadedPr.checks,
                                            checkRuns = uiState.checkRuns,
                                            expanded = uiState.checksExpanded,
                                            onToggleExpand = viewModel::toggleChecksExpanded,
                                            onCheckClick = viewModel::openCheckRunDetail,
                                        )
                                    }
                                }

                                if (loadedPr.body.isBlank()) {
                                    item(key = "pr-description-empty", contentType = "pr-description") {
                                        Text(
                                            text = stringResource(R.string.pr_no_description),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LitHubTheme.extendedColors.textTertiary,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                                        )
                                    }
                                } else {
                                    item(key = "pr-description-top-spacer", contentType = "spacer") {
                                        Spacer(modifier = Modifier.height(16.dp))
                                    }
                                    if (hasPrBodySuggestions) {
                                        prMarkdownWithSuggestionsItems(
                                            segments = prBodySegments,
                                            keyPrefix = "pr-body",
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            contentHorizontalPadding = 16.dp,
                                            onLinkClick = onOpenUrl,
                                            onUserClick = onUserClick,
                                        )
                                    } else {
                                        litHubMarkdownItems(
                                            blocks = prBodyBlocks,
                                            keyPrefix = "pr-body",
                                            onLinkClick = onOpenUrl,
                                            onUserClick = onUserClick,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            detailsState = prBodyDetailsState,
                                        )
                                    }
                                }

                                item(key = "pr-description-reactions", contentType = "pr-description-reactions") {
                                    CommentReactionBar(
                                        reactions = uiState.descriptionReactions,
                                        viewerReactions = uiState.descriptionViewerReactions,
                                        onToggleReaction = viewModel::toggleDescriptionReaction,
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                                    )
                                }

                                item(key = "pr-description-bottom-spacer", contentType = "spacer") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                item(key = "pr-comments-header", contentType = "comments-header") {
                                    val showActivityOnly = loadedPr.comments.isEmpty() && displayEvents.isNotEmpty()
                                    LitHubCommentSectionHeader(
                                        title = stringResource(
                                            if (showActivityOnly) {
                                                R.string.pr_section_activity
                                            } else {
                                                R.string.pr_section_discussion
                                            },
                                        ),
                                        count = if (showActivityOnly) displayEvents.size else loadedPr.comments.size,
                                        modifier =
                                        Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                                    )
                                }

                                if (displayEvents.isNotEmpty()) {
                                    itemsIndexed(
                                        items = primaryEvents,
                                        key = { index, event -> "timeline-${event.id.ifBlank { "event" }}-$index" },
                                        contentType = { _, event ->
                                            if (event.eventType.equals("commented", ignoreCase = true)) {
                                                "timeline-comment"
                                            } else {
                                                "timeline-event"
                                            }
                                        },
                                    ) { eventIndex, event ->
                                        if (event.eventType.equals("commented", ignoreCase = true)) {
                                            val matchedComment = commentsById[event.id]
                                                ?: commentsByDbId[event.id]
                                            val effectiveComment = matchedComment ?: TimelineComment(
                                                id = event.id,
                                                authorLogin = event.actorLogin,
                                                body = event.body,
                                                createdAtRelative = event.createdAt,
                                                authorAvatarUrl = event.actorAvatarUrl,
                                                databaseId = event.id.toLongOrNull() ?: 0L,
                                            )
                                            val canEditOrDelete = effectiveComment.databaseId > 0L &&
                                                effectiveComment.authorLogin.equals(
                                                    uiState.currentUserLogin,
                                                    ignoreCase = true,
                                                )
                                            val slabColor = if (eventIndex % 2 == 0) {
                                                LitHubTheme.extendedColors.codeWell
                                            } else {
                                                MaterialTheme.colorScheme.background
                                            }
                                            DetailCommentCard(
                                                comment = effectiveComment,
                                                threadAuthor = loadedPr.authorLogin,
                                                canEditOrDelete = canEditOrDelete,
                                                baseRawImageUrl = baseRawImageUrl,
                                                baseWebUrl = baseWebUrl,
                                                stateKeyPrefix = "pr-comment",
                                                highlightLabel = "prCommentHighlight",
                                                surfaceColor = slabColor,
                                                isHighlighted = highlightedCommentId != null &&
                                                    (
                                                        effectiveComment.databaseId == highlightedCommentId ||
                                                            effectiveComment.id == highlightedCommentId.toString()
                                                        ),
                                                showPendingSyncBadge = true,
                                                onUserClick = onUserClick,
                                                onOpenUrl = onOpenUrl,
                                                onReplyClick =
                                                {
                                                    viewModel.openCommentSheet(
                                                        replyTo =
                                                        effectiveComment.authorLogin,
                                                    )
                                                },
                                                onQuoteReplyClick = { viewModel.quoteReply(effectiveComment.body) },
                                                onEditClick = { viewModel.openEditComment(effectiveComment) },
                                                onDeleteClick = { viewModel.requestDeleteComment(effectiveComment) },
                                                onToggleReaction = { apiContent ->
                                                    viewModel.toggleCommentReaction(effectiveComment, apiContent)
                                                },
                                                codeSnippetContent =
                                                { code -> HighlightedCodeSnippetBlock(code = code) },
                                            )
                                        } else {
                                            PrTimelineEventRow(
                                                event = event,
                                                baseRawImageUrl = baseRawImageUrl,
                                                baseWebUrl = baseWebUrl,
                                                currentRepoFullName = loadedPr.repoFullName,
                                                onUserClick = onUserClick,
                                                onOpenUrl = onOpenUrl,
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                    }

                                    if (lowSignalEvents.isNotEmpty()) {
                                        item(key = "pr-low-signal-events-toggle") {
                                            val count = lowSignalEvents.size
                                            LitHubZenDisclosureRow(
                                                label = stringResource(
                                                    if (count == 1) {
                                                        R.string.pr_timeline_event_one
                                                    } else {
                                                        R.string.pr_timeline_event_many
                                                    },
                                                    count,
                                                ),
                                                expanded = timelineEventsExpanded,
                                                onToggle = {
                                                    val nextExpanded = !timelineEventsExpanded
                                                    timelineEventsExpanded = nextExpanded
                                                    if (nextExpanded &&
                                                        uiState.timelineHasMore &&
                                                        !uiState.isLoadingMoreTimeline
                                                    ) {
                                                        viewModel.loadNextTimelinePage()
                                                    }
                                                },
                                            )
                                        }
                                        if (timelineEventsExpanded) {
                                            itemsIndexed(
                                                items = lowSignalEvents,
                                                key = { index, event ->
                                                    "timeline-low-${event.id.ifBlank { "event" }}-$index"
                                                },
                                                contentType = { _, _ -> "timeline-event" },
                                            ) { _, event ->
                                                PrTimelineEventRow(
                                                    event = event,
                                                    baseRawImageUrl = baseRawImageUrl,
                                                    baseWebUrl = baseWebUrl,
                                                    currentRepoFullName = loadedPr.repoFullName,
                                                    onUserClick = onUserClick,
                                                    onOpenUrl = onOpenUrl,
                                                    modifier = Modifier.animateItem(),
                                                )
                                            }
                                        }
                                    }

                                    if (unmatchedComments.isNotEmpty()) {
                                        itemsIndexed(
                                            items = unmatchedComments,
                                            key = { _, item -> "extra-comment-${item.id}" },
                                            contentType = { _, _ -> "timeline-comment" },
                                        ) { index, comment ->
                                            val canEditOrDelete = comment.databaseId > 0L &&
                                                comment.authorLogin.equals(uiState.currentUserLogin, ignoreCase = true)
                                            val slabColor = if (index % 2 == 0) {
                                                LitHubTheme.extendedColors.codeWell
                                            } else {
                                                MaterialTheme.colorScheme.background
                                            }
                                            DetailCommentCard(
                                                comment = comment,
                                                threadAuthor = loadedPr.authorLogin,
                                                canEditOrDelete = canEditOrDelete,
                                                baseRawImageUrl = baseRawImageUrl,
                                                baseWebUrl = baseWebUrl,
                                                stateKeyPrefix = "pr-comment",
                                                highlightLabel = "prCommentHighlight",
                                                surfaceColor = slabColor,
                                                isHighlighted = highlightedCommentId != null &&
                                                    (
                                                        comment.databaseId == highlightedCommentId ||
                                                            comment.id == highlightedCommentId.toString()
                                                        ),
                                                showPendingSyncBadge = true,
                                                onUserClick = onUserClick,
                                                onOpenUrl = onOpenUrl,
                                                onReplyClick =
                                                { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                                                onQuoteReplyClick = { viewModel.quoteReply(comment.body) },
                                                onEditClick = { viewModel.openEditComment(comment) },
                                                onDeleteClick = { viewModel.requestDeleteComment(comment) },
                                                onToggleReaction = { apiContent ->
                                                    viewModel.toggleCommentReaction(comment, apiContent)
                                                },
                                                codeSnippetContent =
                                                { code -> HighlightedCodeSnippetBlock(code = code) },
                                            )
                                        }
                                    }

                                    if (uiState.isLoadingMoreTimeline) {
                                        item(key = "pr-timeline-loading-more", contentType = "timeline-loading") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            }
                                        }
                                    }
                                } else if (loadedPr.comments.isEmpty()) {
                                    item(key = "pr-no-comments", contentType = "comments-empty") {
                                        LitHubCommentEmptyCard(
                                            title = stringResource(R.string.pr_no_comments),
                                            subtitle = null,
                                            onClick = { commentFocusRequester.requestFocus() },
                                        )
                                    }
                                } else {
                                    itemsIndexed(
                                        items = loadedPr.comments,
                                        key = { _, item -> item.id },
                                        contentType = { _, _ -> "timeline-comment" },
                                    ) { index, comment ->
                                        val canEditOrDelete = comment.databaseId > 0L &&
                                            comment.authorLogin.equals(uiState.currentUserLogin, ignoreCase = true)
                                        val slabColor = if (index % 2 == 0) {
                                            LitHubTheme.extendedColors.codeWell
                                        } else {
                                            MaterialTheme.colorScheme.background
                                        }
                                        DetailCommentCard(
                                            comment = comment,
                                            threadAuthor = loadedPr.authorLogin,
                                            canEditOrDelete = canEditOrDelete,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            stateKeyPrefix = "pr-comment",
                                            highlightLabel = "prCommentHighlight",
                                            surfaceColor = slabColor,
                                            isHighlighted = highlightedCommentId != null &&
                                                (
                                                    comment.databaseId == highlightedCommentId ||
                                                        comment.id == highlightedCommentId.toString()
                                                    ),
                                            showPendingSyncBadge = true,
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
                                            onReplyClick =
                                            { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                                            onQuoteReplyClick = { viewModel.quoteReply(comment.body) },
                                            onEditClick = { viewModel.openEditComment(comment) },
                                            onDeleteClick = { viewModel.requestDeleteComment(comment) },
                                            onToggleReaction = { apiContent ->
                                                viewModel.toggleCommentReaction(comment, apiContent)
                                            },
                                            codeSnippetContent = { code -> HighlightedCodeSnippetBlock(code = code) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ZenImmersiveRevealPill(
            visible = explicitImmersiveActive,
            onReveal = { isExplicitImmersive = false },
            modifier = Modifier.align(Alignment.BottomEnd),
        )

        uiState.selectedCheckRun?.let { selectedCheck ->
            val checkUrl = if (selectedCheck.checkRunId > 0L) {
                "https://github.com/$effectiveRepo/runs/${selectedCheck.checkRunId}"
            } else {
                "https://github.com/$effectiveRepo/pull/$effectiveNumber/checks"
            }
            CheckRunDetailSheet(
                check = selectedCheck,
                externalUrl = checkUrl,
                annotations = uiState.checkAnnotations,
                isLoadingAnnotations = uiState.isLoadingCheckAnnotations,
                annotationsError = uiState.checkAnnotationsError,
                jobLogs = uiState.checkJobLogs,
                jobLogsTruncated = uiState.checkJobLogsTruncated,
                isLoadingJobLogs = uiState.isLoadingCheckJobLogs,
                jobLogsError = uiState.checkJobLogsError,
                onRetry = viewModel::retryCheckRunDetail,
                onOpenUrl = onOpenUrl,
                onLogsCopied = viewModel::onCheckLogsCopied,
                onDismiss = viewModel::dismissCheckRunDetail,
            )
        }
    }

    if (isCommentFullscreen) {
        LitHubPredictiveBackContainer(
            enabled = true,
            onBack = { if (!uiState.isPostingComment) isCommentFullscreen = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            CommentFullscreenComposer(
                subtitle = "$effectiveRepo#$effectiveNumber",
                draft = uiState.commentDraft,
                isPosting = uiState.isPostingComment,
                cursorToStartRequestId = uiState.commentCursorToStartId,
                onDraftChange = viewModel::updateCommentDraft,
                onCollapse = { isCommentFullscreen = false },
                onSend = {
                    viewModel.submitComment()
                    isCommentFullscreen = false
                },
            )
        }
    }

    if (uiState.isMergeSheetOpen) {
        PrMergeBottomSheet(
            prNumber = effectiveNumber,
            allowedMethods = uiState.allowedMergeMethods,
            selectedMethod = uiState.selectedMergeMethod,
            commitTitle = uiState.mergeCommitTitle,
            commitMessage = uiState.mergeCommitMessage,
            isLoadingSettings = uiState.isLoadingMergeSettings,
            isMerging = uiState.isMerging,
            onSelectMethod = viewModel::selectMergeMethod,
            onCommitTitleChange = viewModel::updateMergeCommitTitle,
            onCommitMessageChange = viewModel::updateMergeCommitMessage,
            onDismiss = viewModel::dismissMergeSheet,
            onConfirmMerge = viewModel::confirmMerge,
        )
    }

    if (uiState.isDeleteBranchDialogOpen) {
        val branchToDelete = pr?.sourceBranch?.trim().orEmpty()
        if (branchToDelete.isNotEmpty()) {
            DeleteHeadBranchConfirmDialog(
                branchName = branchToDelete,
                repoFullName = pr?.repoFullName ?: effectiveRepo,
                isDeleting = uiState.isDeletingHeadBranch,
                onDismiss = viewModel::dismissDeleteHeadBranch,
                onConfirm = viewModel::confirmDeleteHeadBranch,
            )
        }
    }

    if (uiState.isReviewSheetOpen) {
        UnifiedReviewComposerBottomSheet(
            selectedOption = uiState.selectedReviewOption,
            summaryDraft = uiState.reviewSummaryDraft,
            pendingReview = uiState.pendingReview,
            pendingCommentCount = uiState.pendingCommentCount,
            isSubmitting = uiState.isSubmittingReview,
            isDiscarding = uiState.isDiscardingReview,
            onSelectOption = viewModel::setReviewOption,
            onSummaryChange = viewModel::updateReviewSummaryDraft,
            onDismiss = viewModel::dismissReviewSheet,
            onSubmit = viewModel::submitReview,
            onDiscardPendingReview = viewModel::discardPendingReview,
        )
    }

    if (uiState.isCommitsSheetOpen) {
        PrCommitsBottomSheet(
            commits = uiState.commits,
            isLoading = uiState.isLoadingCommits,
            errorMessage = uiState.commitsError,
            onUserClick = onUserClick,
            onRetry = viewModel::openCommitsSheet,
            onDismiss = viewModel::dismissCommitsSheet,
        )
    }

    uiState.activeTriagePicker?.let { pickerKind ->
        TriagePickerSheet(
            kind = pickerKind,
            isLoading = uiState.isLoadingTriageOptions,
            isSaving = uiState.isSavingTriage,
            errorMessage = uiState.triageLoadError,
            availableLabels = uiState.repoLabels,
            selectedLabels = uiState.triageSelectedLabels,
            availableUsers = uiState.repoAssignees,
            selectedUsers = uiState.triageSelectedUsers,
            availableMilestones = uiState.repoMilestones,
            selectedMilestoneNumber = uiState.triageSelectedMilestoneNumber,
            onToggleLabel = viewModel::toggleTriageLabel,
            onToggleUser = viewModel::toggleTriageUser,
            onSelectMilestone = viewModel::selectTriageMilestone,
            onRetry = viewModel::retryLoadTriageOptions,
            onSave = viewModel::saveTriageSelection,
            onDismiss = viewModel::dismissTriagePicker,
        )
    }

    if (uiState.editingCommentId != null) {
        EditCommentBottomSheet(
            bodyDraft = uiState.editCommentDraft,
            isSaving = uiState.isSavingCommentEdit,
            hasUnsavedChanges = uiState.hasUnsavedCommentEdit,
            showDiscardDialog = uiState.showEditCommentDiscardDialog,
            onBodyChange = viewModel::updateEditCommentDraft,
            onDismiss = viewModel::requestDismissEditComment,
            onKeepEditing = viewModel::keepEditingComment,
            onConfirmDiscard = viewModel::dismissEditComment,
            onSave = viewModel::saveCommentEdit,
        )
    }

    if (uiState.deletingCommentId != null) {
        DeleteCommentConfirmDialog(
            isDeleting = uiState.isDeletingComment,
            onDismiss = viewModel::dismissDeleteComment,
            onConfirm = viewModel::confirmDeleteComment,
        )
    }

    if (uiState.isLockDialogOpen) {
        LockConversationDialog(
            isSubmitting = uiState.isUpdatingLock,
            onDismiss = viewModel::dismissLockDialog,
            onConfirm = viewModel::lockPullRequest,
        )
    }
}

internal fun isSupportedPrTimelineEvent(event: PrTimelineEvent): Boolean = when (event.eventType.lowercase()) {
    "commented",
    "committed",
    "reviewed",
    "labeled",
    "unlabeled",
    "issue_type_added",
    "issue_type_removed",
    "issue_type_changed",
    "milestoned",
    "demilestoned",
    "assigned",
    "unassigned",
    "review_requested",
    "review_request_removed",
    "renamed",
    "head_ref_force_pushed",
    "referenced",
    "cross-referenced",
    "connected",
    "disconnected",
    "merged",
    "closed",
    "reopened",
    "locked",
    "unlocked",
    "pinned",
    "unpinned",
    "marked_as_duplicate",
    "unmarked_as_duplicate",
    "transferred",
    "review_dismissed",
    "comment_deleted",
    "convert_to_draft",
    "ready_for_review",
    -> true
    else -> false
}

@Composable
private fun PrHeaderBlock(
    pr: PullRequestDetail,
    effectiveState: PrState,
    reviewDecision: PrReviewAction?,
    canTriage: Boolean,
    canDeleteHeadBranch: Boolean,
    isDeletingHeadBranch: Boolean,
    isHeadBranchDeleted: Boolean,
    onUserClick: (String) -> Unit,
    onOpenCommits: () -> Unit,
    onEditTriage: (TriagePickerKind) -> Unit,
    onRequestDeleteBranch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusLabel, statusTone, dotColor) = when (effectiveState) {
        PrState.OPEN -> Triple("Open", LitHubStatusTone.OPEN, extended.emerald)
        PrState.MERGED -> Triple("Merged", LitHubStatusTone.MERGED, extended.purple)
        PrState.CLOSED -> Triple("Closed", LitHubStatusTone.CLOSED, extended.coral)
        PrState.DRAFT -> Triple("Draft", LitHubStatusTone.DRAFT, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val headBranch = remember(pr.sourceBranch) { pr.sourceBranch.trim() }
    val baseBranch = remember(pr.targetBranch) { pr.targetBranch.trim() }
    val relativeCreatedAt = remember(pr.createdAtRelative) {
        formatRelativeTime(pr.createdAtRelative)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = pr.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlatStatusTag(
                    label = statusLabel,
                    tone = statusTone,
                    modifier = Modifier.height(24.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = if (effectiveState == PrState.MERGED) {
                                LitHubIcons.GitMerge
                            } else {
                                LitHubIcons.GitPullRequest
                            },
                            contentDescription = null,
                            tint = dotColor,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                )

                if (headBranch.isNotEmpty() || baseBranch.isNotEmpty()) {
                    Surface(
                        onClick = onOpenCommits,
                        modifier = Modifier.height(24.dp),
                        shape = LitHubControlShape,
                        color = extended.surfaceInset,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            when {
                                headBranch.isNotEmpty() && baseBranch.isNotEmpty() -> {
                                    Text(
                                        text = headBranch,
                                        style = LitHubMonoMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Text(
                                        text = " → ",
                                        style = LitHubMonoMetaTextStyle,
                                        color = extended.textTertiary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        text = baseBranch,
                                        style = LitHubMonoMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                else -> {
                                    Text(
                                        text = headBranch.ifEmpty { baseBranch },
                                        style = LitHubMonoMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (reviewDecision == PrReviewAction.APPROVE && effectiveState != PrState.MERGED) {
                    FlatStatusTag(
                        label = stringResource(R.string.pr_status_approved),
                        tone = LitHubStatusTone.OPEN,
                        modifier = Modifier.height(24.dp),
                    )
                } else if (reviewDecision == PrReviewAction.REQUEST_CHANGES) {
                    FlatStatusTag(
                        label = stringResource(R.string.pr_status_changes_requested),
                        tone = LitHubStatusTone.WARNING,
                        modifier = Modifier.height(24.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(LitHubControlShape)
                        .clickable { onUserClick(pr.authorLogin) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val prAvatarUrl = remember(pr.authorLogin, pr.authorAvatarUrl) {
                        pr.authorAvatarUrl.ifBlank { githubAvatarUrl(pr.authorLogin) }
                    }
                    LitHubAvatar(
                        avatarUrl = prAvatarUrl,
                        fallbackName = pr.authorLogin,
                        size = 20.dp,
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                append(pr.authorLogin)
                            }
                            if (pr.authorRole.isNotBlank()) {
                                withStyle(SpanStyle(color = extended.textTertiary)) {
                                    append(" (${pr.authorRole})")
                                }
                            }
                            withStyle(SpanStyle(color = extended.textTertiary)) {
                                append(if (relativeCreatedAt.isNotBlank()) " opened $relativeCreatedAt" else " opened")
                            }
                        },
                        style = LitHubMetaTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val hasMergedMetadata = !pr.mergedBy.isNullOrBlank() || !pr.mergedAt.isNullOrBlank()
            if (effectiveState == PrState.MERGED && (hasMergedMetadata || canDeleteHeadBranch || isHeadBranchDeleted)) {
                val mergedSummary = buildString {
                    append("Merged")
                    if (!pr.mergedBy.isNullOrBlank()) append(" by ${pr.mergedBy}")
                    if (!pr.mergedAt.isNullOrBlank()) append(" ${pr.mergedAt}")
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = mergedSummary,
                        style = LitHubMetaTextStyle,
                        color = extended.purple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isHeadBranchDeleted) {
                        Surface(
                            shape = LitHubControlShape,
                            color = extended.surfaceInset,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = extended.textTertiary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Branch deleted",
                                    style = LitHubMetaTextStyle,
                                    color = extended.textTertiary,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else if (canDeleteHeadBranch) {
                        Surface(
                            onClick = onRequestDeleteBranch,
                            enabled = !isDeletingHeadBranch,
                            shape = LitHubControlShape,
                            color = extended.coralContainer.copy(alpha = if (isDeletingHeadBranch) 0.35f else 0.7f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (isDeletingHeadBranch) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.75.dp,
                                        color = extended.coral,
                                    )
                                } else {
                                    Icon(
                                        imageVector = LitHubIcons.DeleteOutline,
                                        contentDescription = null,
                                        tint = extended.coral,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Text(
                                    text = if (isDeletingHeadBranch) "Deleting branch…" else "Delete branch",
                                    style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                                    color = extended.coral,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            } else if (effectiveState == PrState.OPEN && pr.autoMergeEnabled) {
                Text(
                    text = stringResource(R.string.pr_auto_merge_enabled),
                    style = LitHubMetaTextStyle,
                    color = extended.emerald,
                    maxLines = 1,
                )
            }

            if (pr.labels.isNotEmpty() ||
                pr.assignees.isNotEmpty() ||
                !pr.milestone.isNullOrBlank() ||
                pr.requestedReviewers.isNotEmpty() ||
                canTriage
            ) {
                TriageMetadataSection(
                    labels = pr.labels,
                    assignees = pr.assignees,
                    milestone = pr.milestone,
                    labelColors = pr.labelColors,
                    reviewers = pr.requestedReviewers,
                    showReviewers = true,
                    canTriage = canTriage,
                    onUserClick = onUserClick,
                    onEditTriage = onEditTriage,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrChecksCard(
    summary: PrCheckSummary,
    checkRuns: List<PrCheckRunItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCheckClick: (PrCheckRunItem) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    if (summary.total == 0) return
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "checks_chevron",
    )
    val expandSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val expandFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    val remaining = (summary.total - summary.passed).coerceAtLeast(1)
    val (statusIcon, statusTint, trailingStatusText) = when (summary.status) {
        CheckStatus.RUNNING -> Triple(
            LitHubIcons.Sync,
            MaterialTheme.colorScheme.primary,
            "$remaining running",
        )
        CheckStatus.PASSING -> Triple(
            LitHubIcons.CheckCircle,
            extended.emerald,
            "All passing",
        )
        CheckStatus.FAILING -> Triple(
            LitHubIcons.ErrorOutline,
            extended.coral,
            "$remaining failed",
        )
        CheckStatus.PENDING -> Triple(
            LitHubIcons.Schedule,
            extended.amber,
            "Pending",
        )
    }
    val trailingStatusColor = if (summary.status == CheckStatus.FAILING) {
        extended.coral.copy(alpha = 0.85f)
    } else {
        extended.textTertiary
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = summary.status.name,
                tint = statusTint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.pr_checks_passing, summary.passed, summary.total),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = trailingStatusText,
                style = LitHubMetaTextStyle,
                color = trailingStatusColor,
                maxLines = 1,
            )
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription =
                stringResource(if (expanded) R.string.pr_collapse_checks_cd else R.string.pr_expand_checks_cd),
                tint = extended.textTertiary,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                checkRuns.forEachIndexed { index, check ->
                    CheckRunRow(
                        item = check,
                        onClick = { onCheckClick(check) },
                    )
                    if (index < checkRuns.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRunRow(item: PrCheckRunItem, onClick: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    val (icon, tint) = when (item.status) {
        CheckStatus.PASSING -> LitHubIcons.CheckCircle to extended.emerald
        CheckStatus.RUNNING -> LitHubIcons.Sync to MaterialTheme.colorScheme.primary
        CheckStatus.FAILING -> LitHubIcons.ErrorOutline to extended.coral
        CheckStatus.PENDING -> LitHubIcons.Schedule to extended.amber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.status.name,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.duration,
                style = LitHubMetaTextStyle,
                color = if (item.status == CheckStatus.RUNNING) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
            )
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = stringResource(R.string.pr_view_check_details_cd),
                tint = extended.textTertiary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrActionFloatingDock(
    draft: String,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    cursorToStartRequestId: Int,
    additions: Int,
    deletions: Int,
    changedFilesCount: Int,
    viewerCanMerge: Boolean,
    viewerCanReview: Boolean,
    isViewerAuthor: Boolean,
    reviewDecision: PrReviewAction?,
    hasPendingReview: Boolean,
    pendingCommentCount: Int,
    onDraftChange: (String) -> Unit,
    onExpand: () -> Unit,
    onSend: () -> Unit,
    onFilesClick: () -> Unit,
    onOpenReviewSheet: (DiffReviewSubmitOption) -> Unit,
    onOpenMergeSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var actionMenuExpanded by remember { mutableStateOf(false) }
    val fastEffectsColorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val showActionMenu = viewerCanMerge || viewerCanReview

    LitHubCommentComposerBar(
        draft = draft,
        onDraftChange = onDraftChange,
        onSubmit = onSend,
        placeholder = stringResource(R.string.pr_comment_placeholder),
        isPosting = isPosting,
        focusRequester = focusRequester,
        docked = true,
        applyBottomInsets = true,
        maxLines = 15,
        submitContentDescription = "Send comment",
        surfaceColor = extended.codeWell,
        cursorToStartRequestId = cursorToStartRequestId,
        previewContent = {
            LitHubMarkdown(markdown = draft)
        },
        onExpand = onExpand,
        contextBanner = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(LitHubControlShape)
                        .clickable(role = Role.Button, onClick = onFilesClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Code,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (changedFilesCount > 0) {
                            stringResource(R.string.pr_files_count, changedFilesCount)
                        } else {
                            stringResource(R.string.pr_files_label)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                            .tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (additions > 0 || deletions > 0) {
                        Text(
                            text = "+$additions",
                            style = LitHubMonoMetaTextStyle.tabularNumbers(),
                            color = extended.emerald,
                        )
                        Text(
                            text = "-$deletions",
                            style = LitHubMonoMetaTextStyle.tabularNumbers(),
                            color = extended.coral,
                        )
                    }
                }

                if (showActionMenu) {
                    val isMergePrimary = viewerCanMerge && !hasPendingReview && (isViewerAuthor || !viewerCanReview)
                    val actionLabel = when {
                        isMergePrimary -> "Merge"
                        hasPendingReview -> stringResource(R.string.pr_review_label)
                        reviewDecision == PrReviewAction.APPROVE -> stringResource(R.string.pr_status_approved)
                        else -> stringResource(R.string.pr_review_label)
                    }
                    val targetTint =
                        if (!isMergePrimary && !hasPendingReview && reviewDecision == PrReviewAction.APPROVE) {
                            extended.emerald
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    val actionTint by animateColorAsState(
                        targetValue = targetTint,
                        animationSpec = fastEffectsColorSpec,
                        label = "prDockActionTint",
                    )

                    val density = LocalDensity.current
                    val popupPositionProvider = remember(density) {
                        BottomAnchoredMenuPositionProvider(
                            gapAboveAnchorPx = with(density) { 10.dp.roundToPx() },
                            horizontalMarginPx = with(density) { 8.dp.roundToPx() },
                            topMarginPx = with(density) { 16.dp.roundToPx() },
                        )
                    }

                    Box {
                        Row(
                            modifier = Modifier
                                .clip(LitHubControlShape)
                                .clickable(role = Role.Button, onClick = { actionMenuExpanded = true })
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = actionTint,
                                maxLines = 1,
                            )
                            if (hasPendingReview && viewerCanReview) {
                                PendingReviewCountBadge(count = pendingCommentCount)
                            }
                            Icon(
                                imageVector = LitHubIcons.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.pr_review_merge_actions_cd),
                                tint = actionTint,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        if (actionMenuExpanded) {
                            Popup(
                                popupPositionProvider = popupPositionProvider,
                                onDismissRequest = { actionMenuExpanded = false },
                                properties = PopupProperties(focusable = true),
                            ) {
                                SyncOverlayZenStatusBar()
                                Surface(
                                    shape = LitHubMenuShape,
                                    color = litHubOverlayContainerColor(),
                                    tonalElevation = 0.dp,
                                    shadowElevation = if (extended.isDark) 0.dp else 2.dp,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(IntrinsicSize.Max)
                                            .padding(vertical = 8.dp),
                                    ) {
                                        if (viewerCanReview) {
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.pr_action_approve),
                                                leadingIcon = LitHubIcons.CheckCircle,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onOpenReviewSheet(DiffReviewSubmitOption.APPROVE)
                                                },
                                            )
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.pr_comment_label),
                                                leadingIcon = LitHubIcons.ChatBubbleOutline,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onOpenReviewSheet(DiffReviewSubmitOption.COMMENT)
                                                },
                                            )
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.pr_action_request_changes),
                                                leadingIcon = LitHubIcons.EditNote,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onOpenReviewSheet(DiffReviewSubmitOption.REQUEST_CHANGES)
                                                },
                                            )
                                        }
                                        if (viewerCanReview && viewerCanMerge) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = extended.hairline,
                                                modifier = Modifier.padding(vertical = 4.dp),
                                            )
                                        }
                                        if (viewerCanMerge) {
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.pr_merge_methods_ellipsis),
                                                leadingIcon = LitHubIcons.GitMerge,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onOpenMergeSheet()
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier,
    )
}

private class BottomAnchoredMenuPositionProvider(
    private val gapAboveAnchorPx: Int,
    private val horizontalMarginPx: Int,
    private val topMarginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val preferredX = if (layoutDirection == LayoutDirection.Ltr) {
            anchorBounds.right - popupContentSize.width
        } else {
            anchorBounds.left
        }
        val maxX = (windowSize.width - horizontalMarginPx - popupContentSize.width)
            .coerceAtLeast(horizontalMarginPx)
        val x = preferredX.coerceIn(horizontalMarginPx, maxX)
        val y = (anchorBounds.top - popupContentSize.height - gapAboveAnchorPx)
            .coerceAtLeast(topMarginPx)
        return IntOffset(x, y)
    }
}

@Composable
private fun PrMergeBottomSheet(
    prNumber: Int,
    allowedMethods: List<PrMergeMethod>,
    selectedMethod: PrMergeMethod,
    commitTitle: String,
    commitMessage: String,
    isLoadingSettings: Boolean,
    isMerging: Boolean,
    onSelectMethod: (PrMergeMethod) -> Unit,
    onCommitTitleChange: (String) -> Unit,
    onCommitMessageChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmMerge: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val visibleMethods = allowedMethods.ifEmpty { PrMergeMethod.entries }
    val showCommitFields = selectedMethod != PrMergeMethod.REBASE

    LitHubAlertDialog(
        onDismissRequest = { if (!isMerging) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.pr_merge_dialog_title, prNumber),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLoadingSettings) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.75.dp,
                            color = extended.purple,
                        )
                        Text(
                            text = "Checking repository merge rules…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    visibleMethods.forEach { method ->
                        val selected = method == selectedMethod
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) {
                                        extended.purpleContainer.copy(alpha = 0.45f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable(enabled = !isMerging) { onSelectMethod(method) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector =
                                if (selected) LitHubIcons.CheckCircle else LitHubIcons.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) extended.purple else extended.textTertiary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = method.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = method.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (showCommitFields) {
                    LitHubOutlinedTextField(
                        value = commitTitle,
                        onValueChange = onCommitTitleChange,
                        enabled = !isMerging,
                        singleLine = true,
                        label = { Text("Commit title") },
                        placeholder = { Text("Default GitHub commit title") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LitHubOutlinedTextField(
                        value = commitMessage,
                        onValueChange = onCommitMessageChange,
                        enabled = !isMerging,
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Commit message") },
                        placeholder = { Text("Add an optional extended description…") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isMerging) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmMerge,
                enabled = !isMerging,
                shape = LitHubControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
            ) {
                if (isMerging) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onTertiary,
                    )
                } else {
                    Text(selectedMethod.label)
                }
            }
        },
    )
}

@Composable
private fun DeleteHeadBranchConfirmDialog(
    branchName: String,
    repoFullName: String,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    LitHubAlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                text = "Delete branch?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "Delete \"$branchName\" from $repoFullName? This removes the branch from GitHub.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = LitHubControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    Text(stringResource(R.string.pr_action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrCommitsBottomSheet(
    commits: List<CommitSummary>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onUserClick: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.pr_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = if (commits.isEmpty()) {
                                    stringResource(R.string.pr_commits_title)
                                } else {
                                    stringResource(R.string.pr_commits_count, commits.size)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            ) {
                when {
                    isLoading -> {
                        Box(modifier = Modifier.padding(16.dp)) {
                            FlatDetailSkeleton(sectionCount = 3)
                        }
                    }
                    errorMessage != null -> {
                        LitHubErrorState(
                            error = errorMessage,
                            title = stringResource(R.string.pr_unable_load_commits),
                            onRetry = onRetry,
                        )
                    }
                    commits.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.pr_no_commits_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            itemsIndexed(
                                items = commits,
                                key = { index, commit -> commit.sha.ifBlank { "commit-$index" } },
                                contentType = { _, _ -> "commit-row" },
                            ) { index, commit ->
                                val authorLogin = commit.authorLogin.ifBlank { commit.authorName }
                                val avatarUrl = commit.authorAvatarUrl.ifBlank { githubAvatarUrl(authorLogin) }
                                val relativeDate = remember(commit.authoredAt) { formatRelativeTime(commit.authoredAt) }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        LitHubAvatar(
                                            avatarUrl = avatarUrl,
                                            fallbackName = authorLogin,
                                            size = 28.dp,
                                            onClick = if (commit.authorLogin.isNotBlank()) {
                                                {
                                                    onDismiss()
                                                    onUserClick(commit.authorLogin)
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = commit.messageHeadline,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = listOfNotNull(
                                                authorLogin.takeIf { it.isNotBlank() },
                                                relativeDate.takeIf { it.isNotBlank() },
                                            ).joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = extended.textTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = LitHubControlShape,
                                            color = Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f),
                                        ) {
                                            Text(
                                                text = commit.shortSha.ifBlank { commit.sha.take(7) },
                                                style = LitHubInlineCodeTextStyle,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    if (index < commits.lastIndex) {
                                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
