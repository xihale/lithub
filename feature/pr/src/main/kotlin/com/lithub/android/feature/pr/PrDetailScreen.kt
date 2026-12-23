package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.DpOffset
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
import com.lithub.android.core.designsystem.component.LitHubCommentTextArea
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMenuShape
import com.lithub.android.core.designsystem.theme.LitHubPillShape
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.SyncOverlayZenStatusBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.TimelineComment

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrDetailScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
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
    val snackbarHostState = remember { SnackbarHostState() }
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

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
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
                val canMerge = pr?.viewerCanMerge == true && uiState.effectivePrState == PrState.OPEN
                val canClose = pr?.viewerCanClose == true && uiState.effectivePrState != PrState.MERGED
                PrDetailTopBar(
                    repoFullName = effectiveRepo,
                    prNumber = effectiveNumber,
                    effectiveState = uiState.effectivePrState,
                    hasChecks = (pr?.checks?.total ?: 0) > 0,
                    viewerCanMerge = canMerge,
                    viewerCanClose = canClose,
                    canToggleDraft = uiState.canToggleDraft,
                    isDraft = uiState.effectiveIsDraft,
                    canLock = uiState.canTriage,
                    isLocked = pr?.locked == true,
                    isUpdatingState = uiState.isUpdatingState,
                    isUpdatingDraft = uiState.isUpdatingDraft,
                    isUpdatingLock = uiState.isUpdatingLock,
                    isTracked = uiState.isTracked,
                    showImmersiveToggle = zenMode.isImmersiveReadingActive,
                    onEnterImmersive = { isExplicitImmersive = true },
                    onBack = onBack,
                    onToggleTracked = viewModel::toggleTracked,
                    onOpenDiff = { onOpenDiff(effectiveRepo, effectiveNumber) },
                    onOpenCommits = viewModel::openCommitsSheet,
                    onOpenMerge = viewModel::openMergeSheet,
                    onToggleDraft = viewModel::toggleDraftState,
                    onTogglePrState = viewModel::togglePullRequestState,
                    onLockClick = viewModel::openLockDialog,
                    onUnlockClick = viewModel::unlockPullRequest,
                    onToggleChecks = viewModel::toggleChecksExpanded,
                )
            }
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (pr == null) Modifier.navigationBarsPadding() else Modifier,
            ) { data ->
                LitHubSnackbar(snackbarData = data)
            }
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
                        viewerCanReview = dockPr.viewerCanReview && isOpen,
                        isViewerAuthor = dockPr.isViewerAuthor,
                        reviewDecision = uiState.reviewDecision,
                        onDraftChange = viewModel::updateCommentDraft,
                        onExpand = { isCommentFullscreen = true },
                        onSend = viewModel::submitComment,
                        onFilesClick = { onOpenDiff(effectiveRepo, effectiveNumber) },
                        onReviewAction = viewModel::performReviewAction,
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
                            title = "Pull request unavailable",
                            message = uiState.errorMessage ?: "Could not load #$effectiveNumber from GitHub.",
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
                    val commentsById = remember(loadedPr.comments) {
                        loadedPr.comments.associateBy { it.id }
                    }
                    val commentsByDbId = remember(loadedPr.comments) {
                        loadedPr.comments
                            .filter { it.databaseId > 0L }
                            .associateBy { it.databaseId.toString() }
                    }
                    val displayEvents = remember(uiState.timelineEvents) {
                        var seenMerged = false
                        uiState.timelineEvents
                            .filter(::isSupportedPrTimelineEvent)
                            .filter { event ->
                                val type = event.eventType.lowercase()
                                if (type == "merged") {
                                    seenMerged = true
                                    true
                                } else if (type == "closed" && seenMerged) {
                                    false
                                } else {
                                    true
                                }
                            }
                    }
                    val primaryEvents = remember(displayEvents, collapseLowSignal) {
                        if (collapseLowSignal) {
                            displayEvents.filterNot(::isLowSignalPrTimelineEvent)
                        } else {
                            displayEvents
                        }
                    }
                    val lowSignalEvents = remember(displayEvents, collapseLowSignal) {
                        if (collapseLowSignal) {
                            displayEvents.filter(::isLowSignalPrTimelineEvent)
                        } else {
                            emptyList()
                        }
                    }
                    val commentedEventIds = remember(displayEvents) {
                        displayEvents
                            .filter { it.eventType.equals("commented", ignoreCase = true) }
                            .mapTo(HashSet()) { it.id }
                    }
                    val unmatchedComments = remember(loadedPr.comments, commentedEventIds) {
                        loadedPr.comments.filter { comment ->
                            val dbIdKey = comment.databaseId.takeIf { it > 0L }?.toString()
                            comment.id !in commentedEventIds && (dbIdKey == null || dbIdKey !in commentedEventIds)
                        }
                    }

                    LitHubPullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val lowSignalTrailingCount = if (lowSignalEvents.isNotEmpty()) {
                            1 + if (timelineEventsExpanded) lowSignalEvents.size else 0
                        } else {
                            0
                        }
                        val targetOffsetFromEnd = remember(
                            targetCommentId,
                            uiState.timelineEvents,
                            primaryEvents,
                            unmatchedComments,
                            loadedPr.comments,
                            lowSignalTrailingCount,
                        ) {
                            if (targetCommentId == null || targetCommentId <= 0L) {
                                null
                            } else if (uiState.timelineEvents.isNotEmpty()) {
                                val primaryIdx = primaryEvents.indexOfFirst { event ->
                                    if (!event.eventType.equals("commented", ignoreCase = true)) {
                                        false
                                    } else {
                                        val matched = commentsById[event.id] ?: commentsByDbId[event.id]
                                        val dbId = matched?.databaseId ?: event.id.toLongOrNull() ?: 0L
                                        dbId == targetCommentId ||
                                            event.id == targetCommentId.toString() ||
                                            matched?.id == targetCommentId.toString()
                                    }
                                }
                                if (primaryIdx >= 0) {
                                    (primaryEvents.size - primaryIdx) + lowSignalTrailingCount + unmatchedComments.size
                                } else {
                                    val unmatchedIdx = unmatchedComments.indexOfFirst {
                                        it.databaseId == targetCommentId || it.id == targetCommentId.toString()
                                    }
                                    if (unmatchedIdx >= 0) unmatchedComments.size - unmatchedIdx else null
                                }
                            } else {
                                val commentIdx = loadedPr.comments.indexOfFirst {
                                    it.databaseId == targetCommentId || it.id == targetCommentId.toString()
                                }
                                if (commentIdx >= 0) loadedPr.comments.size - commentIdx else null
                            }
                        }
                        LaunchedEffect(targetCommentId, targetOffsetFromEnd, hasScrolledToTargetComment) {
                            val target = targetCommentId ?: return@LaunchedEffect
                            val offsetFromEnd = targetOffsetFromEnd ?: return@LaunchedEffect
                            if (hasScrolledToTargetComment) return@LaunchedEffect
                            val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
                            val targetIndex = (totalItems - offsetFromEnd).coerceIn(0, totalItems - 1)
                            hasScrolledToTargetComment = true
                            listState.animateScrollToItem(targetIndex)
                            highlightedCommentId = target
                            delay(2400L)
                            if (highlightedCommentId == target) {
                                highlightedCommentId = null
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
                                            .background(LitHubTheme.extendedColors.coralContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = uiState.errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LitHubTheme.extendedColors.coral,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = viewModel::refresh) {
                                            Text("Retry")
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
                                        text = "No description provided.",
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

                            item(key = "pr-description-bottom-spacer", contentType = "spacer") {
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            if (uiState.timelineEvents.isNotEmpty()) {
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
                                        TimelineCommentCard(
                                            comment = effectiveComment,
                                            prAuthor = loadedPr.authorLogin,
                                            canEditOrDelete = canEditOrDelete,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            surfaceColor = slabColor,
                                            isHighlighted = highlightedCommentId != null &&
                                                (effectiveComment.databaseId == highlightedCommentId ||
                                                    effectiveComment.id == highlightedCommentId.toString()),
                                            onToggleReaction = { apiContent ->
                                                viewModel.toggleCommentReaction(effectiveComment, apiContent)
                                            },
                                            onReply = { viewModel.openCommentSheet(replyTo = effectiveComment.authorLogin) },
                                            onQuoteReply = { viewModel.quoteReply(effectiveComment.body) },
                                            onEdit = { viewModel.openEditComment(effectiveComment) },
                                            onDelete = { viewModel.requestDeleteComment(effectiveComment) },
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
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
                                            label = "$count timeline ${if (count == 1) "event" else "events"}",
                                            expanded = timelineEventsExpanded,
                                            onToggle = { timelineEventsExpanded = !timelineEventsExpanded },
                                        )
                                    }
                                    if (timelineEventsExpanded) {
                                        itemsIndexed(
                                            items = lowSignalEvents,
                                            key = { index, event -> "timeline-low-${event.id.ifBlank { "event" }}-$index" },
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
                                        TimelineCommentCard(
                                            comment = comment,
                                            prAuthor = loadedPr.authorLogin,
                                            canEditOrDelete = canEditOrDelete,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            surfaceColor = slabColor,
                                            isHighlighted = highlightedCommentId != null &&
                                                (comment.databaseId == highlightedCommentId ||
                                                    comment.id == highlightedCommentId.toString()),
                                            onToggleReaction = { apiContent ->
                                                viewModel.toggleCommentReaction(comment, apiContent)
                                            },
                                            onReply = { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                                            onQuoteReply = { viewModel.quoteReply(comment.body) },
                                            onEdit = { viewModel.openEditComment(comment) },
                                            onDelete = { viewModel.requestDeleteComment(comment) },
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
                                        )
                                    }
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
                                    TimelineCommentCard(
                                        comment = comment,
                                        prAuthor = loadedPr.authorLogin,
                                        canEditOrDelete = canEditOrDelete,
                                        baseRawImageUrl = baseRawImageUrl,
                                        baseWebUrl = baseWebUrl,
                                        surfaceColor = slabColor,
                                        isHighlighted = highlightedCommentId != null &&
                                            (comment.databaseId == highlightedCommentId ||
                                                comment.id == highlightedCommentId.toString()),
                                        onToggleReaction = { apiContent ->
                                            viewModel.toggleCommentReaction(comment, apiContent)
                                        },
                                        onReply = { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                                        onQuoteReply = { viewModel.quoteReply(comment.body) },
                                        onEdit = { viewModel.openEditComment(comment) },
                                        onDelete = { viewModel.requestDeleteComment(comment) },
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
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

    if (uiState.isCommentSheetOpen) {
        QuickCommentBottomSheet(
            draft = uiState.commentDraft,
            replyToAuthor = uiState.replyToAuthor,
            onDraftChange = viewModel::updateCommentDraft,
            onDismiss = viewModel::dismissCommentSheet,
            onSubmit = viewModel::submitComment,
        )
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
            onBodyChange = viewModel::updateEditCommentDraft,
            onDismiss = viewModel::dismissEditComment,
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
private fun PrDetailTopBar(
    repoFullName: String,
    prNumber: Int,
    effectiveState: PrState,
    hasChecks: Boolean,
    viewerCanMerge: Boolean,
    viewerCanClose: Boolean,
    canToggleDraft: Boolean,
    isDraft: Boolean,
    canLock: Boolean,
    isLocked: Boolean,
    isUpdatingState: Boolean,
    isUpdatingDraft: Boolean,
    isUpdatingLock: Boolean,
    isTracked: Boolean = false,
    showImmersiveToggle: Boolean = false,
    onEnterImmersive: () -> Unit = {},
    onBack: () -> Unit,
    onToggleTracked: () -> Unit = {},
    onOpenDiff: () -> Unit,
    onOpenCommits: () -> Unit,
    onOpenMerge: () -> Unit,
    onToggleDraft: () -> Unit,
    onTogglePrState: () -> Unit,
    onLockClick: () -> Unit,
    onUnlockClick: () -> Unit,
    onToggleChecks: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = LitHubIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = repoFullName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ).tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = " #$prNumber",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ).tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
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

            IconButton(
                onClick = onToggleTracked,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.PushPin,
                    contentDescription = if (isTracked) "Untrack pull request" else "Track pull request",
                    tint = if (isTracked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = LitHubIcons.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                LitHubDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    offset = DpOffset((-12).dp, 4.dp),
                ) {
                    LitHubDropdownMenuItem(
                        text = "Open diff review",
                        leadingIcon = LitHubIcons.Code,
                        onClick = {
                            menuExpanded = false
                            onOpenDiff()
                        },
                    )
                    LitHubDropdownMenuItem(
                        text = "View commits",
                        leadingIcon = LitHubIcons.Commit,
                        onClick = {
                            menuExpanded = false
                            onOpenCommits()
                        },
                    )
                    if (hasChecks) {
                        LitHubDropdownMenuItem(
                            text = "Toggle CI checks",
                            leadingIcon = LitHubIcons.CheckCircleOutline,
                            onClick = {
                                menuExpanded = false
                                onToggleChecks()
                            },
                        )
                    }
                    if (viewerCanMerge || viewerCanClose || canToggleDraft || canLock) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = extended.hairline,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    if (canToggleDraft) {
                        LitHubDropdownMenuItem(
                            text = if (isDraft) "Mark ready for review" else "Convert to draft",
                            leadingIcon = if (isDraft) LitHubIcons.CheckCircleOutline else LitHubIcons.EditNote,
                            enabled = !isUpdatingDraft,
                            onClick = {
                                menuExpanded = false
                                onToggleDraft()
                            },
                        )
                    }
                    if (viewerCanMerge) {
                        LitHubDropdownMenuItem(
                            text = "Merge pull request…",
                            leadingIcon = LitHubIcons.GitMerge,
                            onClick = {
                                menuExpanded = false
                                onOpenMerge()
                            },
                        )
                    }
                    if (viewerCanClose) {
                        val closing = effectiveState != PrState.CLOSED
                        LitHubDropdownMenuItem(
                            text = if (closing) "Close pull request" else "Reopen pull request",
                            leadingIcon = if (closing) LitHubIcons.Close else LitHubIcons.CheckCircleOutline,
                            destructive = closing,
                            enabled = !isUpdatingState,
                            onClick = {
                                menuExpanded = false
                                onTogglePrState()
                            },
                        )
                    }
                    if (canLock) {
                        LitHubDropdownMenuItem(
                            text = if (isLocked) "Unlock conversation" else "Lock conversation…",
                            leadingIcon = LitHubIcons.Key,
                            enabled = !isUpdatingLock,
                            onClick = {
                                menuExpanded = false
                                if (isLocked) onUnlockClick() else onLockClick()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
                        label = "Approved",
                        tone = LitHubStatusTone.OPEN,
                        modifier = Modifier.height(24.dp),
                    )
                } else if (reviewDecision == PrReviewAction.REQUEST_CHANGES) {
                    FlatStatusTag(
                        label = "Changes requested",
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
                    text = "Auto-merge enabled",
                    style = LitHubMetaTextStyle,
                    color = extended.emerald,
                    maxLines = 1,
                )
            }

            if (pr.labels.isNotEmpty() || pr.assignees.isNotEmpty() || !pr.milestone.isNullOrBlank() || pr.requestedReviewers.isNotEmpty() || canTriage) {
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
                text = "${summary.passed}/${summary.total} checks passing",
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
                contentDescription = if (expanded) "Collapse checks" else "Expand checks",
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
private fun CheckRunRow(
    item: PrCheckRunItem,
    onClick: () -> Unit,
) {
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
                contentDescription = "View check details",
                tint = extended.textTertiary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun TimelineCommentCard(
    comment: TimelineComment,
    prAuthor: String,
    canEditOrDelete: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    surfaceColor: Color = Color.Unspecified,
    isHighlighted: Boolean = false,
    onToggleReaction: (String) -> Unit,
    onReply: () -> Unit,
    onQuoteReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(comment.createdAtRelative) {
        formatRelativeTime(comment.createdAtRelative)
    }
    val commentAvatarUrl = remember(comment.authorLogin, comment.authorAvatarUrl) {
        comment.authorAvatarUrl.ifBlank { githubAvatarUrl(comment.authorLogin) }
    }
    val isPrAuthor = remember(comment.authorLogin, prAuthor) {
        prAuthor.isNotBlank() && comment.authorLogin.equals(prAuthor, ignoreCase = true)
    }
    val roleLabel = remember(comment.authorRole, isPrAuthor) {
        comment.authorRole.ifBlank { if (isPrAuthor) "Author" else "" }
    }
    val isHighlightedRole = remember(roleLabel) {
        roleLabel.equals("Author", ignoreCase = true) ||
            roleLabel.equals("Owner", ignoreCase = true) ||
            roleLabel.equals("Maintainer", ignoreCase = true)
    }
    val resolvedSurface = if (surfaceColor != Color.Unspecified) {
        surfaceColor
    } else {
        MaterialTheme.colorScheme.background
    }
    val targetSurface by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            resolvedSurface
        },
        animationSpec = tween(durationMillis = 360),
        label = "prCommentHighlight",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(targetSurface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = commentAvatarUrl,
                    fallbackName = comment.authorLogin,
                    size = 24.dp,
                    onClick = { onUserClick(comment.authorLogin) },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = comment.authorLogin,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onUserClick(comment.authorLogin) },
                    )
                    if (comment.isPendingSync) {
                        FlatStatusTag(
                            label = "Queued",
                            tone = LitHubStatusTone.NEUTRAL,
                        )
                    }
                    if (roleLabel.isNotBlank()) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isHighlightedRole) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                            maxLines = 1,
                        )
                    }
                    if (relativeTime.isNotBlank()) {
                        Text(
                            text = "· $relativeTime",
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                CommentOverflowMenu(
                    canEditOrDelete = canEditOrDelete,
                    onQuoteReply = onQuoteReply,
                    onEdit = onEdit,
                    onDelete = onDelete,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            CollapsibleLitHubMarkdown(
                markdown = comment.body,
                stateKey = "pr-comment-${comment.id}",
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                contentHorizontalPadding = 16.dp,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )

            if (!comment.codeSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                HighlightedCodeSnippetBlock(code = comment.codeSnippet!!)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .defaultMinSize(minHeight = 36.dp)
                    .clickable(onClick = onReply),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun HighlightedCodeSnippetBlock(code: String) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val codeTheme = LocalCodeTheme.current
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val plainText = remember(code) { AnnotatedString(code) }
    val highlighted by produceState(initialValue = plainText, code, isDark, codeTheme) {
        value = plainText
        value = withContext(Dispatchers.Default) {
            highlightCodeSnippet(
                code = code,
                isDark = isDark,
                codeTheme = codeTheme,
            )
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.surfaceInset.copy(alpha = 0.55f))
            .drawBehind {
                drawRect(
                    color = accentColor,
                    size = Size(width = 2.dp.toPx(), height = size.height),
                )
            },
    ) {
        LitHubFreePanInlineCodeViewport(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            SelectionContainer {
                Text(
                    text = highlighted,
                    style = LitHubCodeTextStyle,
                    color = defaultColor,
                    softWrap = false,
                )
            }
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
    onDraftChange: (String) -> Unit,
    onExpand: () -> Unit,
    onSend: () -> Unit,
    onFilesClick: () -> Unit,
    onReviewAction: (PrReviewAction) -> Unit,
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
        placeholder = "Comment…",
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
                        text = if (changedFilesCount > 0) "Files ($changedFilesCount)" else "Files",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium).tabularNumbers(),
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
                    val isMergePrimary = viewerCanMerge && (isViewerAuthor || !viewerCanReview)
                    val actionLabel = when {
                        isMergePrimary -> "Merge"
                        reviewDecision == PrReviewAction.APPROVE -> "Approved"
                        else -> "Review"
                    }
                    val targetTint = if (!isMergePrimary && reviewDecision == PrReviewAction.APPROVE) {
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
                            Icon(
                                imageVector = LitHubIcons.KeyboardArrowDown,
                                contentDescription = "Review and merge actions",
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
                                                text = "Approve",
                                                leadingIcon = LitHubIcons.CheckCircle,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onReviewAction(PrReviewAction.APPROVE)
                                                },
                                            )
                                            LitHubDropdownMenuItem(
                                                text = "Request Changes",
                                                leadingIcon = LitHubIcons.EditNote,
                                                onClick = {
                                                    actionMenuExpanded = false
                                                    onReviewAction(PrReviewAction.REQUEST_CHANGES)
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
                                                text = "Merge / Squash / Rebase…",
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
private fun QuickCommentBottomSheet(
    draft: String,
    replyToAuthor: String?,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (replyToAuthor != null) "Reply to @$replyToAuthor" else "Add comment",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LitHubCommentTextArea(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = "Leave a calm, constructive review comment…",
                    minLines = 3,
                    maxLines = 6,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { onDraftChange(if (draft.isBlank()) "LGTM! " else "$draft LGTM!") },
                        shape = LitHubControlShape,
                        color = extended.subtlePill,
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "LGTM",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        onClick = { onDraftChange("$draft`code`") },
                        shape = LitHubControlShape,
                        color = extended.subtlePill,
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "`code`",
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = draft.isNotBlank(),
                shape = LitHubControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    disabledContentColor = extended.textTertiary,
                ),
            ) {
                Text("Post")
            }
        },
    )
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
                text = "Merge Pull Request #$prNumber",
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
                                .background(if (selected) extended.purpleContainer.copy(alpha = 0.45f) else Color.Transparent)
                                .clickable(enabled = !isMerging) { onSelectMethod(method) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) LitHubIcons.CheckCircle else LitHubIcons.RadioButtonUnchecked,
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
                Text("Cancel")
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
                    Text("Delete")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrCommitsBottomSheet(
    commits: List<CommitSummary>,
    isLoading: Boolean,
    errorMessage: String?,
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
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = if (commits.isEmpty()) "Commits" else "Commits (${commits.size})",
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
                            title = "Unable to load commits",
                            message = errorMessage,
                            onRetry = onRetry,
                        )
                    }
                    commits.isEmpty() -> {
                        Text(
                            text = "No commits found on this pull request.",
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
