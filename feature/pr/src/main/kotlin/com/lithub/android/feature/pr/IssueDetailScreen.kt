package com.lithub.android.feature.pr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubOfflineSyncBanner
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.designsystem.R as DesignSystemR

@Composable
fun IssueDetailScreen(
    owner: String,
    repo: String,
    issueNumber: Int,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit = {},
    onRepoClick: (String, String) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = {},
    onOpenSyncSettings: () -> Unit = {},
    onOpenSavedReplies: (() -> Unit)? = null,
    onRedirectToPullRequest: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    targetCommentId: Long? = null,
    modifier: Modifier = Modifier,
    viewModel: IssueDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(owner, repo, issueNumber) {
        viewModel.bind(owner, repo, issueNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hasCommentDraft by viewModel.hasCommentDraft.collectAsStateWithLifecycle()
    val loadedIssue = uiState.issue
    LaunchedEffect(owner, repo, issueNumber, loadedIssue?.number, loadedIssue?.isPullRequest) {
        if (loadedIssue != null && loadedIssue.number == issueNumber && loadedIssue.isPullRequest) {
            onRedirectToPullRequest?.invoke("$owner/$repo", issueNumber, targetCommentId)
        }
    }
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    val onComposerTriggerChanged: (ComposerTriggerToken?) -> Unit =
        remember(viewModel) {
            { token -> viewModel.onComposerTriggerChanged(token?.kind, token?.query.orEmpty()) }
        }
    val zenMode = LitHubTheme.zenMode
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val shareTitle =
        stringResource(
            DesignSystemR.string.designsystem_share_chooser_title,
            "$owner/$repo#$issueNumber",
        )
    val copyToClipboard: (label: String, text: String, feedback: String) -> Unit = { label, text, feedback ->
        copyTextWithFeedback(
            context = context,
            request = ClipboardCopyRequest(label = label, text = text),
            messages =
                ClipboardFeedbackMessages(
                    copied = feedback,
                    failed = copyFailedMessage,
                ),
            feedbackHost = ClipboardFeedbackHost(coroutineScope, snackbarHostState, haptics),
        )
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
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive,
        )
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive
    val hideTopChrome = zenMode.isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible)
    val isAtBottom by remember(listState) {
        derivedStateOf { !listState.canScrollForward }
    }
    val hideBottomChrome =
        zenMode.isImmersiveReadingActive &&
            !hasCommentDraft &&
            (isExplicitImmersive || (!scrollChromeState.isChromeVisible && !isAtBottom))

    LaunchedEffect(zenMode.isImmersiveReadingActive) {
        if (!zenMode.isImmersiveReadingActive) {
            isExplicitImmersive = false
            scrollChromeState.show()
        }
    }

    val commentDraftGuard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasCommentDraft,
            isSubmitting = uiState.isPostingComment,
            onConfirmExit = {
                viewModel.updateCommentDraft("")
                onBack()
            },
            interceptSystemBack = !explicitImmersiveActive,
        )

    LitHubBackHandler(
        enabled = explicitImmersiveActive,
        onBack = { isExplicitImmersive = false },
    )

    LaunchedEffect(uiState.commentFocusRequestId) {
        if (uiState.commentFocusRequestId > 0) {
            runCatching { commentFocusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
        }
    }

    LaunchedEffect(uiState.snackbar, uiState.snackbarError) {
        val error = uiState.snackbarError
        val snackbar = uiState.snackbar
        val message = error?.resolve(context) ?: snackbar?.message ?: return@LaunchedEffect
        val actionLabel = if (error == null) snackbar?.actionLabel else null
        val undoAction = if (error == null) snackbar?.undoAction else null
        val result =
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        viewModel.clearSnackbar(snackbar?.id)
        if (result == SnackbarResult.ActionPerformed && undoAction != null) {
            viewModel.performSnackbarUndo(undoAction)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollChromeState.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ZenAutoHideHeader(
                    state = scrollChromeState,
                    forceHidden = explicitImmersiveActive,
                ) {
                    Box(modifier = Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())) {
                        val extendedTopBar = LitHubTheme.extendedColors
                        val viewerCanEdit = uiState.issue?.viewerCanEdit == true
                        val isLocked = uiState.issue?.locked == true
                        ThreadDetailTopBar(
                            repoFullName = "$owner/$repo",
                            number = issueNumber,
                            hasEntity = uiState.issue != null,
                            entityLabel = "issue",
                            isTracked = uiState.isTracked,
                            showImmersiveToggle = zenMode.isImmersiveReadingActive,
                            onEnterImmersive = { isExplicitImmersive = true },
                            onBack = commentDraftGuard::requestExit,
                            onRepoClick = { onRepoClick(owner, repo) },
                            onCopyRef = {
                                val ref = "$owner/$repo#$issueNumber"
                                copyToClipboard("Issue reference", ref, "Copied $ref")
                            },
                            onShare = {
                                val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
                                val issueUrl = "$normalizedBase/$owner/$repo/issues/$issueNumber"
                                shareTextUrl(
                                    context = context,
                                    url = issueUrl,
                                    title = shareTitle,
                                    subject = "$owner/$repo#$issueNumber",
                                )
                            },
                            onCopyUrl = {
                                val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
                                val issueUrl = "$normalizedBase/$owner/$repo/issues/$issueNumber"
                                copyToClipboard("Issue URL", issueUrl, String.format(copiedValueFormat, issueUrl))
                            },
                            onOpenInBrowser = {
                                val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
                                val issueUrl = "$normalizedBase/$owner/$repo/issues/$issueNumber"
                                externalUrlOpener?.invoke(issueUrl) ?: onOpenUrl(issueUrl)
                            },
                            showSubscriptionToggle = uiState.canToggleSubscription,
                            isSubscribed = uiState.isSubscribed,
                            isUpdatingSubscription = uiState.isUpdatingSubscription,
                            onToggleSubscription = viewModel::toggleSubscription,
                            onToggleTracked = viewModel::toggleTracked,
                        ) { dismiss ->
                            if (viewerCanEdit) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = extendedTopBar.hairline,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.pr_edit_issue),
                                    leadingIcon = LitHubIcons.Edit,
                                    onClick = {
                                        dismiss()
                                        viewModel.openEditSheet()
                                    },
                                )
                                if (uiState.isOpen) {
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.pr_close_completed),
                                        leadingIcon = LitHubIcons.CheckCircleOutline,
                                        leadingIconTint = extendedTopBar.purple,
                                        enabled = !uiState.isUpdatingState,
                                        onClick = {
                                            dismiss()
                                            viewModel.toggleIssueState("completed")
                                        },
                                    )
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.pr_close_not_planned),
                                        leadingIcon = LitHubIcons.Close,
                                        leadingIconTint = extendedTopBar.coral,
                                        enabled = !uiState.isUpdatingState,
                                        onClick = {
                                            dismiss()
                                            viewModel.toggleIssueState("not_planned")
                                        },
                                    )
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.pr_close_duplicate),
                                        leadingIcon = LitHubIcons.Close,
                                        leadingIconTint = extendedTopBar.amber,
                                        enabled = !uiState.isUpdatingState,
                                        onClick = {
                                            dismiss()
                                            viewModel.toggleIssueState("duplicate")
                                        },
                                    )
                                } else {
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.pr_reopen_issue),
                                        leadingIcon = LitHubIcons.CheckCircleOutline,
                                        leadingIconTint = extendedTopBar.emerald,
                                        enabled = !uiState.isUpdatingState,
                                        onClick = {
                                            dismiss()
                                            viewModel.toggleIssueState(null)
                                        },
                                    )
                                }
                                LitHubDropdownMenuItem(
                                    text =
                                        stringResource(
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
                                        if (isLocked) viewModel.unlockIssue() else viewModel.openLockDialog()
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
                    windowInsets =
                        if (uiState.issue == null || hideBottomChrome) {
                            WindowInsets.navigationBars
                        } else {
                            WindowInsets(0, 0, 0, 0)
                        },
                )
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = uiState.issue != null && !hideBottomChrome,
                    enter = LitHubMotion.bottomBarEnter(),
                    exit = LitHubMotion.bottomBarExit(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val issueOfflineBannerMessage =
                            when {
                                uiState.queuedCommentsCount > 0 && uiState.failedOfflineActionsCount > 0 ->
                                    pluralStringResource(
                                        R.plurals.pr_offline_comments_queued_and_failed,
                                        uiState.queuedCommentsCount,
                                        uiState.queuedCommentsCount,
                                        uiState.failedOfflineActionsCount,
                                    )
                                uiState.queuedCommentsCount > 0 ->
                                    pluralStringResource(
                                        R.plurals.pr_offline_comments_queued,
                                        uiState.queuedCommentsCount,
                                        uiState.queuedCommentsCount,
                                    )
                                else -> null
                            }
                        LitHubOfflineSyncBanner(
                            pendingCount = uiState.queuedCommentsCount,
                            failedCount = uiState.failedOfflineActionsCount,
                            onOpenSyncSettings = onOpenSyncSettings,
                            message = issueOfflineBannerMessage,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val screenBaseWebUrl =
                            remember(owner, repo) {
                                if (owner.isNotBlank() && repo.isNotBlank()) {
                                    GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD")
                                } else {
                                    null
                                }
                            }
                        IssueDetailFloatingCommentBar(
                            viewModel = viewModel,
                            isPosting = uiState.isPostingComment,
                            focusRequester = commentFocusRequester,
                            cursorToStartRequestId = uiState.commentCursorToStartId,
                            onExpand = { isCommentFullscreen = true },
                            savedReplies = savedReplies,
                            onOpenSavedRepliesSettings = onOpenSavedReplies,
                            suggestions = composerAutocomplete.suggestions,
                            isLoadingSuggestions = composerAutocomplete.isLoading,
                            onTriggerChanged = onComposerTriggerChanged,
                            baseWebUrl = screenBaseWebUrl,
                            onOpenUrl = onOpenUrl,
                            onUserClick = onUserClick,
                        )
                    }
                }
            },
        ) { innerPadding ->
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            LitHubPullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = maxOf(innerPadding.calculateTopPadding(), statusBarTop)),
            ) {
                when {
                    uiState.issue == null && (uiState.isLoading || uiState.errorMessage == null) -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    top = 0.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                                ),
                        ) {
                            item(key = "issue-skeleton") { FlatDetailSkeleton(sectionCount = 4) }
                        }
                    }

                    uiState.issue == null -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LitHubErrorState(
                                error = uiState.errorMessage ?: com.lithub.android.core.model.GitHubError.Unknown,
                                title = stringResource(R.string.pr_unable_load_issue, issueNumber),
                                onRetry = viewModel::refresh,
                            )
                        }
                    }

                    else -> {
                        val issue = uiState.issue!!
                        val extended = LitHubTheme.extendedColors
                        val baseRawImageUrl =
                            remember(owner, repo, webBaseUrl) {
                                GitHubUrlBuilder.rawBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl)
                            }
                        val baseWebUrl =
                            remember(owner, repo, webBaseUrl) {
                                GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl)
                            }
                        val pageWebUrl =
                            remember(owner, repo, issueNumber, webBaseUrl) {
                                "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/issues/$issueNumber"
                            }
                        val issueBodyBlocks =
                            rememberParsedMarkdown(
                                markdown = issue.body,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                            )
                        val issueBodyDetailsState = rememberMarkdownDetailsState(owner, repo, issueNumber)
                        val collapseLowSignal = zenMode.isMinimalistUiActive
                        val timelinePartition =
                            remember(uiState.timelineEvents, issue.comments, collapseLowSignal) {
                                partitionDetailTimeline(
                                    timelineEvents = uiState.timelineEvents,
                                    comments = issue.comments,
                                    collapseLowSignal = collapseLowSignal,
                                    dedupeClosedAfterMerged = false,
                                )
                            }
                        val displayEvents = timelinePartition.displayEvents
                        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val stableBottomPadding = navBarBottom + 96.dp
                        val listBottomPadding =
                            if (!hasCommentDraft) {
                                stableBottomPadding
                            } else {
                                maxOf(innerPadding.calculateBottomPadding() + 24.dp, stableBottomPadding)
                            }
                        DetailTimelineEffects(
                            targetCommentId = targetCommentId,
                            timelinePartition = timelinePartition,
                            comments = issue.comments,
                            timelineEventsExpanded = timelineEventsExpanded,
                            hasScrolledToTargetComment = hasScrolledToTargetComment,
                            listState = listState,
                            timelineHasMore = uiState.timelineHasMore,
                            isLoadingMoreTimeline = uiState.isLoadingMoreTimeline,
                            isLoadingTimeline = uiState.isLoadingTimeline,
                            timelineLoadMoreError = uiState.timelineLoadMoreError,
                            onMarkScrolled = { hasScrolledToTargetComment = true },
                            onHighlightedCommentChange = { highlightedCommentId = it },
                            getHighlightedCommentId = { highlightedCommentId },
                            onLoadNextTimelinePage = viewModel::loadNextTimelinePage,
                        )
                        val onIssueBodyAnchorClick =
                            rememberMarkdownAnchorNavigator(
                                listState = listState,
                                blocks = issueBodyBlocks,
                                keyPrefix = "issue-body",
                                headerItemCount = {
                                    2 + (if (uiState.errorMessage != null) 1 else 0) + if (issue.locked) 1 else 0
                                },
                                detailsState = issueBodyDetailsState,
                            )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    top = 0.dp,
                                    bottom = listBottomPadding,
                                ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            val refreshError = uiState.errorMessage
                            if (refreshError != null) {
                                item(key = "issue-error-banner", contentType = "error-banner") {
                                    LitHubInlineStatusPill(
                                        message = refreshError.asString(),
                                        onRetry = viewModel::refresh,
                                        retryLabel = stringResource(R.string.pr_action_retry),
                                    )
                                }
                            }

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
                                        text = stringResource(R.string.pr_no_description),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extended.textTertiary,
                                        modifier =
                                            Modifier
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
                                    onAnchorClick = onIssueBodyAnchorClick,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    pageWebUrl = pageWebUrl,
                                    webBaseUrl = webBaseUrl,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    detailsState = issueBodyDetailsState,
                                    onTaskCheckboxToggle =
                                        if (issue.viewerCanEdit) {
                                            viewModel::toggleIssueTaskCheckbox
                                        } else {
                                            null
                                        },
                                )
                            }

                            item(key = "issue-description-reactions", contentType = "issue_description_reactions") {
                                CommentReactionBar(
                                    reactions = uiState.reactionCounts,
                                    viewerReactions = uiState.userReactedContents,
                                    onToggleReaction = viewModel::addReaction,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                                )
                            }

                            item(key = "issue-comments-header") {
                                val commentCount = timelinePartition.totalCommentCount
                                val showActivityOnly = commentCount == 0 && displayEvents.isNotEmpty()
                                LitHubCommentSectionHeader(
                                    title =
                                        stringResource(
                                            if (showActivityOnly) {
                                                R.string.pr_section_activity
                                            } else {
                                                R.string.pr_section_discussion
                                            },
                                        ),
                                    count = if (showActivityOnly) displayEvents.size else commentCount,
                                    modifier =
                                        Modifier.padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 18.dp,
                                            bottom = 10.dp,
                                        ),
                                )
                            }

                            detailTimelineItems(
                                partition = timelinePartition,
                                comments = issue.comments,
                                threadAuthor = issue.author,
                                currentUserLogin = uiState.currentUserLogin,
                                currentRepoFullName = "$owner/$repo",
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                pageWebUrl = pageWebUrl,
                                highlightedCommentId = highlightedCommentId,
                                timelineEventsExpanded = timelineEventsExpanded,
                                timelineHasMore = uiState.timelineHasMore,
                                isLoadingMoreTimeline = uiState.isLoadingMoreTimeline,
                                timelineError = uiState.timelineError,
                                timelineLoadMoreError = uiState.timelineLoadMoreError,
                                keys = IssueDetailTimelineKeys,
                                isPullRequest = false,
                                fallbackCloseReason = if (!uiState.isOpen) issue.stateReason else null,
                                onTimelineEventsExpandedChange = { timelineEventsExpanded = it },
                                onLoadNextTimelinePage = viewModel::loadNextTimelinePage,
                                onRetryTimeline = viewModel::retryTimeline,
                                onToggleCommentReaction = viewModel::toggleCommentReaction,
                                onToggleCommentTaskCheckbox = viewModel::toggleCommentTaskCheckbox,
                                onReplyClick = viewModel::startReply,
                                onQuoteReplyClick = viewModel::quoteReply,
                                onEditCommentClick = viewModel::openEditComment,
                                onDeleteCommentClick = viewModel::requestDeleteComment,
                                onEmptyCommentsClick = { commentFocusRequester.requestFocus() },
                                onUserClick = onUserClick,
                                onOpenUrl = onOpenUrl,
                            )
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

    val modalBaseWebUrl =
        remember(owner, repo) {
            if (owner.isNotBlank() && repo.isNotBlank()) {
                GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD")
            } else {
                null
            }
        }

    if (isCommentFullscreen) {
        LitHubPredictiveBackContainer(
            enabled = true,
            onBack = { if (!uiState.isPostingComment) isCommentFullscreen = false },
            modifier = Modifier.fillMaxSize(),
        ) {
            IssueDetailCommentFullscreenComposer(
                viewModel = viewModel,
                subtitle = "$owner/$repo#$issueNumber",
                isPosting = uiState.isPostingComment,
                cursorToStartRequestId = uiState.commentCursorToStartId,
                onCollapse = { isCommentFullscreen = false },
                onSend = {
                    viewModel.postComment()
                    isCommentFullscreen = false
                },
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedReplies,
                suggestions = composerAutocomplete.suggestions,
                isLoadingSuggestions = composerAutocomplete.isLoading,
                onTriggerChanged = onComposerTriggerChanged,
                baseWebUrl = modalBaseWebUrl,
                onOpenUrl = onOpenUrl,
                onUserClick = onUserClick,
            )
        }
    }

    if (uiState.isEditSheetOpen) {
        EditIssueBottomSheet(
            viewModel = viewModel,
            isSaving = uiState.isSavingEdit,
            showDiscardDialog = uiState.showEditIssueDiscardDialog,
            savedReplies = savedReplies,
            onOpenSavedRepliesSettings = onOpenSavedReplies,
            suggestions = composerAutocomplete.suggestions,
            isLoadingSuggestions = composerAutocomplete.isLoading,
            onTriggerChanged = onComposerTriggerChanged,
            baseWebUrl = modalBaseWebUrl,
            onOpenUrl = onOpenUrl,
            onUserClick = onUserClick,
        )
    }

    DetailTriageAndCommentSheets(
        activeTriagePicker = uiState.activeTriagePicker,
        isLoadingTriageOptions = uiState.isLoadingTriageOptions,
        isSavingTriage = uiState.isSavingTriage,
        triageLoadError = uiState.triageLoadError,
        availableLabels = uiState.repoLabels,
        selectedLabels = uiState.triageSelectedLabels,
        availableUsers = uiState.repoAssignees,
        selectedUsers = uiState.triageSelectedAssignees,
        availableMilestones = uiState.repoMilestones,
        selectedMilestoneNumber = uiState.triageSelectedMilestoneNumber,
        onToggleLabel = viewModel::toggleTriageLabel,
        onToggleUser = viewModel::toggleTriageAssignee,
        onSelectMilestone = viewModel::selectTriageMilestone,
        onRetryTriageLoad = viewModel::retryLoadTriageOptions,
        onSaveTriageSelection = viewModel::saveTriageSelection,
        onDismissTriagePicker = viewModel::dismissTriagePicker,
        editingCommentId = uiState.editingCommentId,
        editCommentDraft = { viewModel.editCommentDraft.collectAsStateWithLifecycle().value },
        isSavingCommentEdit = uiState.isSavingCommentEdit,
        hasUnsavedCommentEdit = { viewModel.hasUnsavedCommentEdit.collectAsStateWithLifecycle().value },
        showEditCommentDiscardDialog = uiState.showEditCommentDiscardDialog,
        onEditCommentDraftChange = viewModel::updateEditCommentDraft,
        onRequestDismissEditComment = viewModel::requestDismissEditComment,
        onKeepEditingComment = viewModel::keepEditingComment,
        onConfirmDiscardEditComment = viewModel::dismissEditComment,
        onSaveCommentEdit = viewModel::saveCommentEdit,
        deletingCommentId = uiState.deletingCommentId,
        isDeletingComment = uiState.isDeletingComment,
        onDismissDeleteComment = viewModel::dismissDeleteComment,
        onConfirmDeleteComment = viewModel::confirmDeleteComment,
        isLockDialogOpen = uiState.isLockDialogOpen,
        isUpdatingLock = uiState.isUpdatingLock,
        onDismissLockDialog = viewModel::dismissLockDialog,
        onConfirmLock = viewModel::lockIssue,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedReplies,
        suggestions = composerAutocomplete.suggestions,
        isLoadingSuggestions = composerAutocomplete.isLoading,
        onTriggerChanged = onComposerTriggerChanged,
        baseWebUrl = modalBaseWebUrl,
        onOpenUrl = onOpenUrl,
        onUserClick = onUserClick,
    )
}

@Composable
private fun IssueHeaderCard(
    issue: IssueDetail,
    isOpen: Boolean,
    onCopyTitle: () -> Unit = {},
    onUserClick: (String) -> Unit,
    onEditTriage: (TriagePickerKind) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(issue.createdAt)
    val relativeClosedAt = rememberFormattedRelativeTime(issue.closedAt.orEmpty())
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val avatarUrl =
        remember(issue.author, issue.authorAvatarUrl, webBaseUrl) {
            issue.authorAvatarUrl.ifBlank { githubAvatarUrl(issue.author, webBaseUrl) }
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = issue.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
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
                val statusLabel =
                    when {
                        isOpen -> "Open"
                        isNotPlanned -> "Not planned"
                        isDuplicate -> "Duplicate"
                        normalizedReason == "completed" -> "Completed"
                        else -> "Closed"
                    }
                val statusTone =
                    when {
                        isOpen -> LitHubStatusTone.OPEN
                        isNotPlanned || isDuplicate -> LitHubStatusTone.NEUTRAL
                        else -> LitHubStatusTone.MERGED
                    }
                val statusIcon =
                    when {
                        isOpen -> LitHubIcons.IssueOpened
                        isNotPlanned || isDuplicate -> LitHubIcons.Close
                        else -> LitHubIcons.CheckCircleOutline
                    }
                val statusTint =
                    when {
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

                LitHubTouchTarget(
                    onClick = { onUserClick(issue.author) },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LitHubAvatar(
                            avatarUrl = avatarUrl,
                            fallbackName = issue.author,
                            size = 20.dp,
                        )
                        val authorDisplay =
                            if (issue.authorRole.isNotBlank()) {
                                "${issue.author} (${issue.authorRole})"
                            } else {
                                issue.author
                            }
                        val openedText =
                            if (relativeTime.isNotBlank()) {
                                stringResource(
                                    R.string.pr_issue_opened_by_time,
                                    authorDisplay,
                                    relativeTime,
                                )
                            } else {
                                stringResource(R.string.pr_issue_opened_by, authorDisplay)
                            }
                        Text(
                            text =
                                buildAnnotatedString {
                                    withStyle(SpanStyle(color = extended.textTertiary)) {
                                        append(openedText)
                                    }
                                    val authorStart = openedText.indexOf(issue.author)
                                    if (authorStart >= 0) {
                                        addStyle(
                                            style =
                                                SpanStyle(
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                ),
                                            start = authorStart,
                                            end = authorStart + issue.author.length,
                                        )
                                    }
                                },
                            style = LitHubMetaTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!isOpen && (!issue.closedBy.isNullOrBlank() || relativeClosedAt.isNotBlank())) {
                    val closedBy = issue.closedBy?.takeIf { it.isNotBlank() }
                    val closedSummary =
                        when {
                            closedBy != null && relativeClosedAt.isNotBlank() ->
                                stringResource(R.string.pr_issue_closed_by_at, closedBy, relativeClosedAt)
                            closedBy != null ->
                                stringResource(R.string.pr_issue_closed_by, closedBy)
                            relativeClosedAt.isNotBlank() ->
                                stringResource(R.string.pr_issue_closed_at, relativeClosedAt)
                            else ->
                                stringResource(R.string.pr_issue_closed)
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

            if (
                !issue.issueType.isNullOrBlank() ||
                issue.labels.isNotEmpty() ||
                issue.assignees.isNotEmpty() ||
                !issue.milestone.isNullOrBlank() ||
                issue.viewerCanEdit
            ) {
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
private fun IssueDetailFloatingCommentBar(
    viewModel: IssueDetailViewModel,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    cursorToStartRequestId: Int,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val draft by viewModel.commentDraft.collectAsStateWithLifecycle()
    IssueFloatingCommentBar(
        draft = draft,
        isPosting = isPosting,
        focusRequester = focusRequester,
        cursorToStartRequestId = cursorToStartRequestId,
        onDraftChange = viewModel::updateCommentDraft,
        onExpand = onExpand,
        onSend = viewModel::postComment,
        modifier = modifier,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        baseWebUrl = baseWebUrl,
        onOpenUrl = onOpenUrl,
        onUserClick = onUserClick,
    )
}

@Composable
private fun IssueDetailCommentFullscreenComposer(
    viewModel: IssueDetailViewModel,
    subtitle: String,
    isPosting: Boolean,
    cursorToStartRequestId: Int,
    onCollapse: () -> Unit,
    onSend: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val draft by viewModel.commentDraft.collectAsStateWithLifecycle()
    CommentFullscreenComposer(
        subtitle = subtitle,
        draft = draft,
        isPosting = isPosting,
        cursorToStartRequestId = cursorToStartRequestId,
        onDraftChange = viewModel::updateCommentDraft,
        onCollapse = onCollapse,
        onSend = onSend,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        baseWebUrl = baseWebUrl,
        onOpenUrl = onOpenUrl,
        onUserClick = onUserClick,
    )
}

@Composable
internal fun IssueFloatingCommentBar(
    draft: String,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    cursorToStartRequestId: Int,
    onDraftChange: (String) -> Unit,
    onExpand: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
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
        surfaceColor = LitHubTheme.extendedColors.codeWell,
        cursorToStartRequestId = cursorToStartRequestId,
        baseWebUrl = baseWebUrl,
        previewContent = {
            LitHubMarkdown(
                markdown = draft,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )
        },
        onExpand = onExpand,
        savedReplies = savedReplies,
        showSavedRepliesAction = true,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        onLinkClick = onOpenUrl,
        onUserClick = onUserClick,
        modifier = modifier,
    )
}

@Composable
private fun EditIssueBottomSheet(
    viewModel: IssueDetailViewModel,
    isSaving: Boolean,
    showDiscardDialog: Boolean,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val titleDraft by viewModel.editTitleDraft.collectAsStateWithLifecycle()
    val bodyDraft by viewModel.editBodyDraft.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedIssueEdit.collectAsStateWithLifecycle()
    DetailEditSheetScaffold(
        title = stringResource(R.string.pr_edit_issue),
        isSaving = isSaving,
        canSave = titleDraft.isNotBlank(),
        contentHorizontalPadding = 0.dp,
        hasUnsavedChanges = hasUnsavedChanges,
        showDiscardDialog = showDiscardDialog,
        onDismiss = viewModel::requestDismissEditSheet,
        onKeepEditing = viewModel::keepEditingIssue,
        onConfirmDiscard = viewModel::dismissEditSheet,
        onSave = viewModel::saveIssueEdit,
    ) {
        LitHubOutlinedTextField(
            value = titleDraft,
            onValueChange = viewModel::updateEditTitle,
            label = { Text(stringResource(R.string.pr_field_title)) },
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
        )

        LitHubMarkdownComposer(
            text = bodyDraft,
            onTextChange = viewModel::updateEditBody,
            placeholder = stringResource(R.string.pr_field_description_md),
            enabled = !isSaving,
            minEditorHeight = 200.dp,
            savedReplies = savedReplies,
            showSavedRepliesAction = true,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            suggestions = suggestions,
            isLoadingSuggestions = isLoadingSuggestions,
            onTriggerChanged = onTriggerChanged,
            horizontalContentPadding = 20.dp,
            baseWebUrl = baseWebUrl,
            onLinkClick = onOpenUrl,
            onUserClick = onUserClick,
        )
    }
}

internal fun githubAvatarUrl(
    login: String,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String {
    val cleaned = login.trim().removePrefix("@")
    return if (cleaned.isNotEmpty() && !cleaned.equals("you", ignoreCase = true)) {
        "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$cleaned.png?size=96"
    } else {
        ""
    }
}
