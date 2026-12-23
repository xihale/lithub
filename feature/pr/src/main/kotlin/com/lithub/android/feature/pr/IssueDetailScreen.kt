package com.lithub.android.feature.pr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IssueDetailScreen(
    owner: String,
    repo: String,
    issueNumber: Int,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit = {},
    onRepoClick: (String, String) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = {},
    targetCommentId: Long? = null,
    modifier: Modifier = Modifier,
    viewModel: IssueDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(owner, repo, issueNumber) {
        viewModel.bind(owner, repo, issueNumber)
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
        val copied = clipboard != null && runCatching {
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
    var isExplicitImmersive by rememberSaveable(owner, repo, issueNumber) { mutableStateOf(false) }
    var isCommentFullscreen by rememberSaveable(owner, repo, issueNumber) { mutableStateOf(false) }
    var timelineEventsExpanded by rememberSaveable(owner, repo, issueNumber) { mutableStateOf(false) }
    var hasScrolledToTargetComment by rememberSaveable(owner, repo, issueNumber, targetCommentId) {
        mutableStateOf(false)
    }
    var highlightedCommentId by remember(owner, repo, issueNumber, targetCommentId) {
        mutableStateOf<Long?>(null)
    }
    val scrollChromeState = rememberZenScrollChromeState(
        enabled = zenMode.isImmersiveReadingActive,
    )
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive
    val hideTopChrome = zenMode.isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible)
    val isAtBottom by remember(listState) {
        derivedStateOf { !listState.canScrollForward }
    }
    val hideBottomChrome = zenMode.isImmersiveReadingActive &&
        uiState.commentDraft.isBlank() &&
        (isExplicitImmersive || (!scrollChromeState.isChromeVisible && !isAtBottom))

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

    LaunchedEffect(uiState.commentFocusRequestId) {
        if (uiState.commentFocusRequestId > 0) {
            runCatching { commentFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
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
                IssueDetailTopBar(
                    owner = owner,
                    repo = repo,
                    issueNumber = issueNumber,
                    isOpen = uiState.isOpen,
                    hasIssue = uiState.issue != null,
                    viewerCanEdit = uiState.issue?.viewerCanEdit == true,
                    isLocked = uiState.issue?.locked == true,
                    isUpdatingState = uiState.isUpdatingState,
                    isUpdatingLock = uiState.isUpdatingLock,
                    isTracked = uiState.isTracked,
                    showImmersiveToggle = zenMode.isImmersiveReadingActive,
                    onEnterImmersive = { isExplicitImmersive = true },
                    onBack = onBack,
                    onRepoClick = { onRepoClick(owner, repo) },
                    onCopyRef = {
                        val ref = "$owner/$repo#$issueNumber"
                        copyToClipboard("Issue reference", ref, "Copied $ref")
                    },
                    onOpenInBrowser = {
                        val issueUrl = "https://github.com/$owner/$repo/issues/$issueNumber"
                        externalUrlOpener?.invoke(issueUrl) ?: onOpenUrl(issueUrl)
                    },
                    onToggleTracked = viewModel::toggleTracked,
                    onEditClick = viewModel::openEditSheet,
                    onToggleStateClick = viewModel::toggleIssueState,
                    onLockClick = viewModel::openLockDialog,
                    onUnlockClick = viewModel::unlockIssue,
                )
            }
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (uiState.issue == null) Modifier.navigationBarsPadding() else Modifier,
            ) { data ->
                LitHubSnackbar(snackbarData = data)
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = uiState.issue != null && !hideBottomChrome,
                enter = LitHubMotion.bottomBarEnter(),
                exit = LitHubMotion.bottomBarExit(),
            ) {
                IssueFloatingCommentBar(
                    draft = uiState.commentDraft,
                    isPosting = uiState.isPostingComment,
                    focusRequester = commentFocusRequester,
                    cursorToStartRequestId = uiState.commentCursorToStartId,
                    onDraftChange = viewModel::updateCommentDraft,
                    onExpand = { isCommentFullscreen = true },
                    onSend = viewModel::postComment,
                )
            }
        },
    ) { innerPadding ->
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        LitHubPullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = maxOf(innerPadding.calculateTopPadding(), statusBarTop)),
        ) {
            when {
                uiState.issue == null && (uiState.isLoading || uiState.errorMessage == null) -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            bottom = innerPadding.calculateBottomPadding() + 16.dp,
                        ),
                    ) {
                        item(key = "issue-skeleton") { FlatDetailSkeleton(sectionCount = 4) }
                    }
                }

                uiState.issue == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            title = "Unable to load issue #$issueNumber",
                            message = uiState.errorMessage ?: "Check your connection and try again.",
                            onRetry = viewModel::refresh,
                        )
                    }
                }

                else -> {
                    val issue = uiState.issue!!
                    val extended = LitHubTheme.extendedColors
                    val baseRawImageUrl = remember(owner, repo) {
                        "https://raw.githubusercontent.com/$owner/$repo/HEAD/"
                    }
                    val baseWebUrl = remember(owner, repo) {
                        "https://github.com/$owner/$repo/blob/HEAD/"
                    }
                    val issueBodyBlocks = rememberParsedMarkdown(
                        markdown = issue.body,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                    )
                    val issueBodyDetailsState = rememberMarkdownDetailsState(issue.body)
                    val collapseLowSignal = false
                    val timelinePartition = remember(uiState.timelineEvents, issue.comments, collapseLowSignal) {
                        partitionDetailTimeline(
                            timelineEvents = uiState.timelineEvents,
                            comments = issue.comments,
                            collapseLowSignal = collapseLowSignal,
                            dedupeClosedAfterMerged = false,
                        )
                    }
                    val commentsById = timelinePartition.commentsById
                    val commentsByDbId = timelinePartition.commentsByDbId
                    val displayEvents = timelinePartition.displayEvents
                    val primaryEvents = timelinePartition.primaryEvents
                    val lowSignalEvents = timelinePartition.lowSignalEvents
                    val unmatchedComments = timelinePartition.unmatchedComments
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val stableBottomPadding = navBarBottom + 96.dp
                    val listBottomPadding = if (uiState.commentDraft.isBlank()) {
                        stableBottomPadding
                    } else {
                        maxOf(innerPadding.calculateBottomPadding() + 24.dp, stableBottomPadding)
                    }
                    val useTimelineBranch = displayEvents.isNotEmpty()
                    val targetOffsetFromEnd = remember(
                        targetCommentId,
                        timelinePartition,
                        issue.comments,
                        useTimelineBranch,
                        timelineEventsExpanded,
                    ) {
                        calculateTargetCommentOffsetFromEnd(
                            targetCommentId = targetCommentId,
                            partition = timelinePartition,
                            comments = issue.comments,
                            useTimelineBranch = useTimelineBranch,
                            timelineEventsExpanded = timelineEventsExpanded,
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
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            bottom = listBottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        item(key = "issue-header") {
                            IssueHeaderCard(
                                issue = issue,
                                isOpen = uiState.isOpen,
                                onCopyTitle = {
                                    copyToClipboard("Issue title", issue.title, "Copied issue title")
                                },
                                onUserClick = onUserClick,
                                onEditTriage = viewModel::openTriagePicker,
                            )
                        }

                        if (issue.locked) {
                            item(key = "issue-locked-banner") {
                                LockedConversationBanner(lockReason = issue.activeLockReason)
                            }
                        }

                        if (issue.body.isBlank()) {
                            item(key = "issue-body-empty", contentType = "issue_body_empty") {
                                Text(
                                    text = "No description provided.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.textTertiary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                                )
                            }
                        } else {
                            item(key = "issue-body-top-spacer", contentType = "spacer") {
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                            litHubMarkdownItems(
                                blocks = issueBodyBlocks,
                                keyPrefix = "issue-body",
                                onLinkClick = onOpenUrl,
                                onUserClick = onUserClick,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                detailsState = issueBodyDetailsState,
                            )
                        }

                        item(key = "issue-comments-header") {
                            val showActivityOnly = issue.comments.isEmpty() && displayEvents.isNotEmpty()
                            LitHubCommentSectionHeader(
                                title = if (showActivityOnly) "Activity" else "Discussion",
                                count = if (showActivityOnly) displayEvents.size else issue.comments.size,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                            )
                        }

                        if (displayEvents.isNotEmpty()) {
                            val latestClosedEventId = if (!uiState.isOpen) {
                                displayEvents.lastOrNull { it.eventType.equals("closed", ignoreCase = true) }?.id
                            } else {
                                null
                            }
                            itemsIndexed(
                                items = primaryEvents,
                                key = { index, event -> "issue-timeline-${event.id.ifBlank { "event" }}-$index" },
                                contentType = { _, event ->
                                    if (event.eventType.equals("commented", ignoreCase = true)) {
                                        "issue_comment"
                                    } else {
                                        "issue_timeline_event"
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
                                        effectiveComment.authorLogin.equals(uiState.currentUserLogin, ignoreCase = true)
                                    val slabColor = if (eventIndex % 2 == 0) {
                                        LitHubTheme.extendedColors.codeWell
                                    } else {
                                        MaterialTheme.colorScheme.background
                                    }
                                    DetailCommentCard(
                                        comment = effectiveComment,
                                        threadAuthor = issue.author,
                                        canEditOrDelete = canEditOrDelete,
                                        baseRawImageUrl = baseRawImageUrl,
                                        baseWebUrl = baseWebUrl,
                                        stateKeyPrefix = "issue-comment",
                                        highlightLabel = "issueCommentHighlight",
                                        surfaceColor = slabColor,
                                        isHighlighted = highlightedCommentId != null &&
                                            (effectiveComment.databaseId == highlightedCommentId ||
                                                effectiveComment.id == highlightedCommentId.toString()),
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
                                        onReplyClick = { viewModel.startReply(effectiveComment.authorLogin) },
                                        onQuoteReplyClick = { viewModel.quoteReply(effectiveComment.body) },
                                        onEditClick = { viewModel.openEditComment(effectiveComment) },
                                        onDeleteClick = { viewModel.requestDeleteComment(effectiveComment) },
                                        onToggleReaction = { apiContent ->
                                            viewModel.toggleCommentReaction(effectiveComment, apiContent)
                                        },
                                    )
                                } else {
                                    PrTimelineEventRow(
                                        event = event,
                                        baseRawImageUrl = baseRawImageUrl,
                                        baseWebUrl = baseWebUrl,
                                        currentRepoFullName = "$owner/$repo",
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
                                        isPullRequest = false,
                                        fallbackCloseReason = if (event.id == latestClosedEventId) issue.stateReason else null,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }

                            if (lowSignalEvents.isNotEmpty()) {
                                item(key = "issue-low-signal-events-toggle") {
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
                                        key = { index, event -> "issue-timeline-low-${event.id.ifBlank { "event" }}-$index" },
                                        contentType = { _, _ -> "issue_timeline_event" },
                                    ) { _, event ->
                                        PrTimelineEventRow(
                                            event = event,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            currentRepoFullName = "$owner/$repo",
                                            onUserClick = onUserClick,
                                            onOpenUrl = onOpenUrl,
                                            isPullRequest = false,
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            }

                            if (unmatchedComments.isNotEmpty()) {
                                itemsIndexed(
                                    items = unmatchedComments,
                                    key = { _, item -> "issue-extra-comment-${item.id}" },
                                    contentType = { _, _ -> "issue_comment" },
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
                                        threadAuthor = issue.author,
                                        canEditOrDelete = canEditOrDelete,
                                        baseRawImageUrl = baseRawImageUrl,
                                        baseWebUrl = baseWebUrl,
                                        stateKeyPrefix = "issue-comment",
                                        highlightLabel = "issueCommentHighlight",
                                        surfaceColor = slabColor,
                                        isHighlighted = highlightedCommentId != null &&
                                            (comment.databaseId == highlightedCommentId ||
                                                comment.id == highlightedCommentId.toString()),
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
                                        onReplyClick = { viewModel.startReply(comment.authorLogin) },
                                        onQuoteReplyClick = { viewModel.quoteReply(comment.body) },
                                        onEditClick = { viewModel.openEditComment(comment) },
                                        onDeleteClick = { viewModel.requestDeleteComment(comment) },
                                        onToggleReaction = { apiContent ->
                                            viewModel.toggleCommentReaction(comment, apiContent)
                                        },
                                    )
                                }
                            }
                        } else if (issue.comments.isEmpty()) {
                            item(key = "issue-no-comments") {
                                LitHubCommentEmptyCard(
                                    title = "No comments",
                                    subtitle = null,
                                    onClick = { commentFocusRequester.requestFocus() },
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = issue.comments,
                                key = { _, item -> item.id },
                                contentType = { _, _ -> "issue_comment" },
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
                                    threadAuthor = issue.author,
                                    canEditOrDelete = canEditOrDelete,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    stateKeyPrefix = "issue-comment",
                                    highlightLabel = "issueCommentHighlight",
                                    surfaceColor = slabColor,
                                    isHighlighted = highlightedCommentId != null &&
                                        (comment.databaseId == highlightedCommentId ||
                                            comment.id == highlightedCommentId.toString()),
                                    onUserClick = onUserClick,
                                    onOpenUrl = onOpenUrl,
                                    onReplyClick = { viewModel.startReply(comment.authorLogin) },
                                    onQuoteReplyClick = { viewModel.quoteReply(comment.body) },
                                    onEditClick = { viewModel.openEditComment(comment) },
                                    onDeleteClick = { viewModel.requestDeleteComment(comment) },
                                    onToggleReaction = { apiContent ->
                                        viewModel.toggleCommentReaction(comment, apiContent)
                                    },
                                )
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
    }

    if (isCommentFullscreen) {
        LitHubPredictiveBackContainer(
            enabled = true,
            onBack = { if (!uiState.isPostingComment) isCommentFullscreen = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            CommentFullscreenComposer(
                subtitle = "$owner/$repo#$issueNumber",
                draft = uiState.commentDraft,
                isPosting = uiState.isPostingComment,
                cursorToStartRequestId = uiState.commentCursorToStartId,
                onDraftChange = viewModel::updateCommentDraft,
                onCollapse = { isCommentFullscreen = false },
                onSend = {
                    viewModel.postComment()
                    isCommentFullscreen = false
                },
            )
        }
    }

    if (uiState.isEditSheetOpen) {
        EditIssueBottomSheet(
            titleDraft = uiState.editTitleDraft,
            bodyDraft = uiState.editBodyDraft,
            isSaving = uiState.isSavingEdit,
            onTitleChange = viewModel::updateEditTitle,
            onBodyChange = viewModel::updateEditBody,
            onDismiss = viewModel::dismissEditSheet,
            onSave = viewModel::saveIssueEdit,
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
            selectedUsers = uiState.triageSelectedAssignees,
            availableMilestones = uiState.repoMilestones,
            selectedMilestoneNumber = uiState.triageSelectedMilestoneNumber,
            onToggleLabel = viewModel::toggleTriageLabel,
            onToggleUser = viewModel::toggleTriageAssignee,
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
            onConfirm = viewModel::lockIssue,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IssueDetailTopBar(
    owner: String,
    repo: String,
    issueNumber: Int,
    isOpen: Boolean,
    hasIssue: Boolean,
    viewerCanEdit: Boolean,
    isLocked: Boolean,
    isUpdatingState: Boolean,
    isUpdatingLock: Boolean,
    isTracked: Boolean = false,
    showImmersiveToggle: Boolean = false,
    onEnterImmersive: () -> Unit = {},
    onBack: () -> Unit,
    onRepoClick: () -> Unit,
    onCopyRef: () -> Unit = {},
    onOpenInBrowser: () -> Unit = {},
    onToggleTracked: () -> Unit = {},
    onEditClick: () -> Unit,
    onToggleStateClick: (String?) -> Unit,
    onLockClick: () -> Unit,
    onUnlockClick: () -> Unit,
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
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(LitHubControlShape)
                    .combinedClickable(
                        onClick = onRepoClick,
                        onLongClick = onCopyRef,
                        onLongClickLabel = "Copy issue reference",
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$owner/$repo",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ).tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = " #$issueNumber",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ).tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            if (showImmersiveToggle) {
                IconButton(
                    onClick = onEnterImmersive,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Zen,
                        contentDescription = "Immersive reading",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (hasIssue) {
                IconButton(
                    onClick = onToggleTracked,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.PushPin,
                        contentDescription = if (isTracked) "Untrack issue" else "Track issue",
                        tint = if (isTracked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.MoreVert,
                            contentDescription = "Issue actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    LitHubDropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        offset = DpOffset((-12).dp, 4.dp),
                    ) {
                        LitHubDropdownMenuItem(
                            text = "Open in browser",
                            leadingIcon = LitHubIcons.OpenInNew,
                            onClick = {
                                menuExpanded = false
                                onOpenInBrowser()
                            },
                        )
                        if (viewerCanEdit) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = extended.hairline,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            LitHubDropdownMenuItem(
                                text = "Edit Issue",
                                leadingIcon = LitHubIcons.Edit,
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                },
                            )
                            if (isOpen) {
                                LitHubDropdownMenuItem(
                                    text = "Close as completed",
                                    leadingIcon = LitHubIcons.CheckCircleOutline,
                                    leadingIconTint = extended.purple,
                                    enabled = !isUpdatingState,
                                    onClick = {
                                        menuExpanded = false
                                        onToggleStateClick("completed")
                                    },
                                )
                                LitHubDropdownMenuItem(
                                    text = "Close as not planned",
                                    leadingIcon = LitHubIcons.Close,
                                    leadingIconTint = extended.coral,
                                    enabled = !isUpdatingState,
                                    onClick = {
                                        menuExpanded = false
                                        onToggleStateClick("not_planned")
                                    },
                                )
                                LitHubDropdownMenuItem(
                                    text = "Close as duplicate",
                                    leadingIcon = LitHubIcons.Close,
                                    leadingIconTint = extended.amber,
                                    enabled = !isUpdatingState,
                                    onClick = {
                                        menuExpanded = false
                                        onToggleStateClick("duplicate")
                                    },
                                )
                            } else {
                                LitHubDropdownMenuItem(
                                    text = "Reopen Issue",
                                    leadingIcon = LitHubIcons.CheckCircleOutline,
                                    leadingIconTint = extended.emerald,
                                    enabled = !isUpdatingState,
                                    onClick = {
                                        menuExpanded = false
                                        onToggleStateClick(null)
                                    },
                                )
                            }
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(extended.hairline),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun IssueHeaderCard(
    issue: IssueDetail,
    isOpen: Boolean,
    onCopyTitle: () -> Unit = {},
    onUserClick: (String) -> Unit,
    onEditTriage: (TriagePickerKind) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(issue.createdAt) { formatRelativeTime(issue.createdAt) }
    val avatarUrl = remember(issue.author, issue.authorAvatarUrl) {
        issue.authorAvatarUrl.ifBlank { githubAvatarUrl(issue.author) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = issue.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LitHubControlShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onCopyTitle,
                        onLongClickLabel = "Copy issue title",
                    ),
            )

            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val normalizedReason = issue.stateReason?.lowercase()
                val isNotPlanned = normalizedReason == "not_planned"
                val isDuplicate = normalizedReason == "duplicate"
                val statusLabel = when {
                    isOpen -> "Open"
                    isNotPlanned -> "Not planned"
                    isDuplicate -> "Duplicate"
                    normalizedReason == "completed" -> "Completed"
                    else -> "Closed"
                }
                val statusTone = when {
                    isOpen -> LitHubStatusTone.OPEN
                    isNotPlanned || isDuplicate -> LitHubStatusTone.NEUTRAL
                    else -> LitHubStatusTone.MERGED
                }
                val statusIcon = when {
                    isOpen -> LitHubIcons.IssueOpened
                    isNotPlanned || isDuplicate -> LitHubIcons.Close
                    else -> LitHubIcons.CheckCircleOutline
                }
                val statusTint = when {
                    isOpen -> extended.emerald
                    isNotPlanned || isDuplicate -> extended.textTertiary
                    else -> extended.purple
                }
                FlatStatusTag(
                    label = statusLabel,
                    tone = statusTone,
                    modifier = Modifier.height(24.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                )

                Row(
                    modifier = Modifier
                        .clip(LitHubControlShape)
                        .clickable { onUserClick(issue.author) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LitHubAvatar(
                        avatarUrl = avatarUrl,
                        fallbackName = issue.author,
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
                                    append(issue.author)
                                }
                                if (issue.authorRole.isNotBlank()) {
                                    withStyle(SpanStyle(color = extended.textTertiary)) {
                                        append(" (${issue.authorRole})")
                                    }
                                }
                                withStyle(SpanStyle(color = extended.textTertiary)) {
                                    append(
                                        if (relativeTime.isNotBlank()) " opened $relativeTime" else " opened",
                                    )
                                }
                            },
                            style = LitHubMetaTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!isOpen && (!issue.closedBy.isNullOrBlank() || !issue.closedAt.isNullOrBlank())) {
                        val closedSummary = buildString {
                            append("Closed")
                            if (!issue.closedBy.isNullOrBlank()) append(" by ${issue.closedBy}")
                            if (!issue.closedAt.isNullOrBlank()) append(" ${issue.closedAt}")
                        }
                        Text(
                            text = closedSummary,
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
            }

            if (!issue.issueType.isNullOrBlank() || issue.labels.isNotEmpty() || issue.assignees.isNotEmpty() || !issue.milestone.isNullOrBlank() || issue.viewerCanEdit) {
                TriageMetadataSection(
                    labels = issue.labels,
                    assignees = issue.assignees,
                    milestone = issue.milestone,
                    labelColors = issue.labelColors,
                    issueType = issue.issueType,
                    issueTypeColor = issue.issueTypeColor,
                    canTriage = issue.viewerCanEdit,
                    onUserClick = onUserClick,
                    onEditTriage = onEditTriage,
                )
            }
        }
    }
}

@Composable
private fun IssueFloatingCommentBar(
    draft: String,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    cursorToStartRequestId: Int = 0,
    onDraftChange: (String) -> Unit,
    onExpand: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
        surfaceColor = LitHubTheme.extendedColors.codeWell,
        cursorToStartRequestId = cursorToStartRequestId,
        previewContent = {
            LitHubMarkdown(markdown = draft)
        },
        onExpand = onExpand,
        modifier = modifier,
    )
}

@Composable
private fun EditIssueBottomSheet(
    titleDraft: String,
    bodyDraft: String,
    isSaving: Boolean,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    DetailEditSheetScaffold(
        title = "Edit Issue",
        isSaving = isSaving,
        canSave = titleDraft.isNotBlank(),
        contentHorizontalPadding = 20.dp,
        onDismiss = onDismiss,
        onSave = onSave,
    ) {
        LitHubOutlinedTextField(
            value = titleDraft,
            onValueChange = onTitleChange,
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        LitHubOutlinedTextField(
            value = bodyDraft,
            onValueChange = onBodyChange,
            label = { Text("Description (Markdown)") },
            minLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun githubAvatarUrl(login: String): String {
    val cleaned = login.trim().removePrefix("@")
    return if (cleaned.isNotEmpty() && !cleaned.equals("you", ignoreCase = true)) {
        "https://github.com/$cleaned.png?size=96"
    } else {
        ""
    }
}
