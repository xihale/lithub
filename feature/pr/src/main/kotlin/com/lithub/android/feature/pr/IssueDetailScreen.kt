package com.lithub.android.feature.pr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubOfflineSyncBanner
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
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
import com.lithub.android.core.model.LinkedIssueSummary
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
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onPrClick: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = {},
    onOpenSyncSettings: () -> Unit = {},
    onOpenSavedReplies: (() -> Unit)? = null,
    onRedirectToPullRequest: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onIssueTransferred: ((owner: String, repo: String, number: Int) -> Unit)? = null,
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
    val transferredIssue = uiState.transferredIssue
    LaunchedEffect(transferredIssue) {
        if (transferredIssue != null) {
            viewModel.consumeTransferredIssue()
            onIssueTransferred?.invoke(transferredIssue.owner, transferredIssue.repo, transferredIssue.number)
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
    val repoFullName = "$owner/$repo"
    val urls =
        rememberDetailThreadUrls(
            repoFullName = repoFullName,
            number = issueNumber,
            entityPathSegment = "issues",
            webBaseUrl = webBaseUrl,
        )
    val composerExtras =
        DetailComposerExtras(
            savedReplies = savedReplies,
            onOpenSavedRepliesSettings = onOpenSavedReplies,
            autocomplete = composerAutocomplete,
            onTriggerChanged = onComposerTriggerChanged,
            links =
                DetailComposerLinkHandlers(
                    baseWebUrl = urls.defaultBlobBaseUrl,
                    onOpenUrl = onOpenUrl,
                    onUserClick = onUserClick,
                ),
        )
    val shareTitle =
        stringResource(
            DesignSystemR.string.designsystem_share_chooser_title,
            "$repoFullName#$issueNumber",
        )
    val issueUrl = urls.fallbackPageWebUrl
    val chrome =
        rememberDetailScreenChromeState(
            repoFullName = repoFullName,
            entityNumber = issueNumber,
            targetCommentId = targetCommentId,
            hasCommentDraft = hasCommentDraft,
            isPostingComment = uiState.isPostingComment,
            onClearCommentDraft = { viewModel.updateCommentDraft("") },
            onBack = onBack,
        )
    DetailScreenChromeEffects(
        chrome = chrome,
        commentFocusRequestId = uiState.commentFocusRequestId,
        snackbar = uiState.snackbar,
        snackbarError = uiState.snackbarError,
        onClearSnackbar = viewModel::clearSnackbar,
        onPerformSnackbarUndo = viewModel::performSnackbarUndo,
    )

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(chrome.scrollChromeState.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ZenAutoHideHeader(
                    state = chrome.scrollChromeState,
                    forceHidden = chrome.explicitImmersiveActive,
                ) {
                    Box(modifier = Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())) {
                        val extendedTopBar = LitHubTheme.extendedColors
                        val viewerCanEdit = uiState.issue?.viewerCanEdit == true
                        val isLocked = uiState.issue?.locked == true
                        ThreadDetailTopBar(
                            repoFullName = repoFullName,
                            number = issueNumber,
                            hasEntity = uiState.issue != null,
                            entityLabel = "issue",
                            isTracked = uiState.isTracked,
                            showImmersiveToggle = zenMode.isImmersiveReadingActive,
                            onEnterImmersive = { chrome.isExplicitImmersive = true },
                            onBack = chrome.commentDraftGuard::requestExit,
                            onRepoClick = { onRepoClick(owner, repo) },
                            onCopyRef = {
                                val ref = "$repoFullName#$issueNumber"
                                chrome.copyToClipboard("Issue reference", ref, "Copied $ref")
                            },
                            onShare =
                                issueUrl.takeIf { it.isNotBlank() }?.let { url ->
                                    {
                                        shareTextUrl(
                                            context = context,
                                            url = url,
                                            title = shareTitle,
                                            subject = "$repoFullName#$issueNumber",
                                        )
                                    }
                                },
                            onCopyUrl =
                                issueUrl.takeIf { it.isNotBlank() }?.let { url ->
                                    { chrome.copyUrl("Issue URL", url) }
                                },
                            onOpenInBrowser =
                                issueUrl.takeIf { it.isNotBlank() }?.let { url ->
                                    { externalUrlOpener?.invoke(url) ?: onOpenUrl(url) }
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
                                val isPinned = uiState.issue?.isPinned == true
                                LitHubDropdownMenuItem(
                                    text =
                                        stringResource(
                                            if (isPinned) {
                                                R.string.pr_unpin_issue
                                            } else {
                                                R.string.pr_pin_issue
                                            },
                                        ),
                                    leadingIcon = LitHubIcons.PushPin,
                                    enabled = !uiState.isUpdatingPin,
                                    onClick = {
                                        dismiss()
                                        if (isPinned) viewModel.unpinIssue() else viewModel.pinIssue()
                                    },
                                )
                                if (uiState.isOpen && uiState.issue?.isPullRequest != true) {
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.pr_transfer_issue),
                                        leadingIcon = LitHubIcons.SwapHoriz,
                                        enabled = !uiState.isTransferring,
                                        onClick = {
                                            dismiss()
                                            viewModel.openTransferSheet()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            snackbarHost = {
                LitHubSnackbarHost(
                    hostState = chrome.snackbarHostState,
                    windowInsets =
                        if (uiState.issue == null || chrome.hideBottomChrome) {
                            WindowInsets.navigationBars
                        } else {
                            WindowInsets(0, 0, 0, 0)
                        },
                )
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = uiState.issue != null && !chrome.hideBottomChrome,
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
                        IssueDetailFloatingCommentBar(
                            viewModel = viewModel,
                            isPosting = uiState.isPostingComment,
                            focusRequester = chrome.commentFocusRequester,
                            cursorToStartRequestId = uiState.commentCursorToStartId,
                            onExpand = { chrome.isCommentFullscreen = true },
                            composerExtras = composerExtras,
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
                                secondaryActionLabel =
                                    if (issueUrl.isNotBlank()) {
                                        stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                    } else {
                                        null
                                    },
                                onSecondaryAction =
                                    issueUrl.takeIf { it.isNotBlank() }?.let { url ->
                                        { externalUrlOpener?.invoke(url) ?: onOpenUrl(url) }
                                    },
                            )
                        }
                    }

                    else -> {
                        val issue = uiState.issue!!
                        val extended = LitHubTheme.extendedColors
                        val issueBodyBlocks =
                            rememberParsedMarkdown(
                                markdown = issue.body,
                                baseRawImageUrl = urls.baseRawImageUrl,
                                baseWebUrl = urls.baseWebUrl,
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
                        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val stableBottomPadding = navBarBottom + 96.dp
                        val listBottomPadding =
                            if (!hasCommentDraft) {
                                stableBottomPadding
                            } else {
                                maxOf(innerPadding.calculateBottomPadding() + 24.dp, stableBottomPadding)
                            }
                        val pagination =
                            LitHubPaginationState(
                                hasMore = uiState.timelineHasMore,
                                isLoading = uiState.isLoadingTimeline,
                                isLoadingMore = uiState.isLoadingMoreTimeline,
                                loadMoreError = uiState.timelineLoadMoreError,
                            )
                        DetailTimelineEffects(
                            targetCommentId = targetCommentId,
                            timelinePartition = timelinePartition,
                            comments = issue.comments,
                            chrome = chrome,
                            pagination = pagination,
                            onLoadNextTimelinePage = viewModel::loadNextTimelinePage,
                        )
                        val relationships = uiState.relationships
                        val showSubIssues = relationships?.hasSubIssues == true
                        val showDevelopment = relationships?.linkedPullRequests?.isNotEmpty() == true
                        val showRelationshipsError =
                            relationships == null && uiState.relationshipsError != null
                        val onLinkedIssueClick: (LinkedIssueSummary) -> Unit = { linked ->
                            if (linked.owner.isNotBlank() && linked.repo.isNotBlank()) {
                                onIssueClick(linked.owner, linked.repo, linked.number)
                            }
                        }
                        val onIssueBodyAnchorClick =
                            rememberMarkdownAnchorNavigator(
                                listState = chrome.listState,
                                blocks = issueBodyBlocks,
                                keyPrefix = "issue-body",
                                headerItemCount = {
                                    var count = 2
                                    if (issue.locked) count++
                                    if (showSubIssues) count++
                                    if (showDevelopment) count++
                                    if (showRelationshipsError) count++
                                    count
                                },
                                detailsState = issueBodyDetailsState,
                            )
                        LazyColumn(
                            state = chrome.listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    top = 0.dp,
                                    bottom = listBottomPadding,
                                ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            item(key = "issue-header") {
                                IssueHeaderCard(
                                    issue = issue,
                                    isOpen = uiState.isOpen,
                                    parentIssue = relationships?.parent,
                                    currentRepoFullName = repoFullName,
                                    showBottomDivider = showSubIssues || showDevelopment || showRelationshipsError,
                                    onParentIssueClick = {
                                        relationships?.parent?.let(onLinkedIssueClick)
                                    },
                                    onCopyTitle = {
                                        chrome.copyToClipboard("Issue title", issue.title, "Copied issue title")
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

                            if (relationships != null && showSubIssues) {
                                item(key = "issue-sub-issues", contentType = "issue_sub_issues") {
                                    SubIssuesSection(
                                        summary = relationships.subIssuesSummary,
                                        subIssues = relationships.subIssues,
                                        currentRepoFullName = repoFullName,
                                        hasNextPage = relationships.subIssuesHasNextPage,
                                        isLoadingMore = uiState.isLoadingMoreSubIssues,
                                        loadMoreError = uiState.subIssuesLoadMoreError,
                                        onSubIssueClick = onLinkedIssueClick,
                                        onLoadMore = viewModel::loadMoreSubIssues,
                                    )
                                }
                            }

                            if (relationships != null && showDevelopment) {
                                item(key = "issue-development", contentType = "issue_development") {
                                    IssueDevelopmentSection(
                                        linkedPullRequests = relationships.linkedPullRequests,
                                        currentRepoFullName = repoFullName,
                                        onPrClick = { pr -> onPrClick(pr.repoFullName, pr.number) },
                                    )
                                }
                            }

                            if (showRelationshipsError) {
                                item(key = "issue-relationships-error", contentType = "issue_relationships_error") {
                                    RelationshipsErrorStrip(onRetry = viewModel::retryRelationships)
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
                                    baseRawImageUrl = urls.baseRawImageUrl,
                                    baseWebUrl = urls.baseWebUrl,
                                    pageWebUrl = urls.pageWebUrl,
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

                            detailDiscussionSectionHeader(
                                key = "issue-comments-header",
                                timelinePartition = timelinePartition,
                            )

                            detailTimelineItems(
                                thread =
                                    DetailTimelineThreadContext(
                                        partition = timelinePartition,
                                        comments = issue.comments,
                                        threadAuthor = issue.author,
                                        currentUserLogin = uiState.currentUserLogin,
                                        currentRepoFullName = repoFullName,
                                        urls = urls,
                                    ),
                                display =
                                    DetailTimelineDisplayState(
                                        highlightedCommentId = chrome.highlightedCommentId,
                                        timelineEventsExpanded = chrome.timelineEventsExpanded,
                                        pagination = pagination,
                                        timelineError = uiState.timelineError,
                                        keys = IssueDetailTimelineKeys,
                                        options =
                                            DetailTimelineOptions(
                                                isPullRequest = false,
                                                fallbackCloseReason = if (!uiState.isOpen) issue.stateReason else null,
                                            ),
                                    ),
                                commentCallbacks =
                                    DetailCommentCallbacks(
                                        onToggleReaction = viewModel::toggleCommentReaction,
                                        onToggleTaskCheckbox = viewModel::toggleCommentTaskCheckbox,
                                        onReplyClick = viewModel::startReply,
                                        onQuoteReplyClick = viewModel::quoteReply,
                                        onEditClick = viewModel::openEditComment,
                                        onDeleteClick = viewModel::requestDeleteComment,
                                    ),
                                timelineCallbacks =
                                    DetailTimelineCallbacks(
                                        onTimelineEventsExpandedChange = { chrome.timelineEventsExpanded = it },
                                        onLoadNextTimelinePage = viewModel::loadNextTimelinePage,
                                        onRetryTimeline = viewModel::retryTimeline,
                                        onEmptyCommentsClick = { chrome.commentFocusRequester.requestFocus() },
                                        onUserClick = onUserClick,
                                        onOpenUrl = onOpenUrl,
                                    ),
                            )
                        }
                    }
                }
            }
        }

        ZenImmersiveRevealPill(
            visible = chrome.explicitImmersiveActive,
            onReveal = { chrome.isExplicitImmersive = false },
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }

    if (chrome.isCommentFullscreen) {
        DetailCommentFullscreenComposerOverlay(
            commentDraft = viewModel.commentDraft,
            subtitle = "$repoFullName#$issueNumber",
            isPosting = uiState.isPostingComment,
            cursorToStartRequestId = uiState.commentCursorToStartId,
            onDraftChange = viewModel::updateCommentDraft,
            onCollapse = { chrome.isCommentFullscreen = false },
            onSend = {
                viewModel.postComment()
                chrome.isCommentFullscreen = false
            },
            composerExtras = composerExtras,
        )
    }

    if (uiState.isEditSheetOpen) {
        DetailEditEntityBottomSheet(
            titleRes = R.string.pr_edit_issue,
            titleDraftFlow = viewModel.editTitleDraft,
            bodyDraftFlow = viewModel.editBodyDraft,
            hasUnsavedChangesFlow = viewModel.hasUnsavedIssueEdit,
            isSaving = uiState.isSavingEdit,
            showDiscardDialog = uiState.showEditIssueDiscardDialog,
            onTitleChange = viewModel::updateEditTitle,
            onBodyChange = viewModel::updateEditBody,
            onDismiss = viewModel::requestDismissEditSheet,
            onKeepEditing = viewModel::keepEditingIssue,
            onConfirmDiscard = viewModel::dismissEditSheet,
            onSave = viewModel::saveIssueEdit,
            composerExtras = composerExtras,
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
        editCommentDraftFlow = viewModel.editCommentDraft,
        isSavingCommentEdit = uiState.isSavingCommentEdit,
        hasUnsavedCommentEditFlow = viewModel.hasUnsavedCommentEdit,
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
        composerExtras = composerExtras,
    )

    if (uiState.isTransferSheetOpen) {
        TransferIssueBottomSheet(
            owner = owner,
            issueNumber = issueNumber,
            repos = uiState.transferableRepos,
            isLoading = uiState.isLoadingTransferRepos,
            errorMessage = uiState.transferReposError,
            selectedRepoId = uiState.selectedTransferRepoId,
            createMissingLabels = uiState.transferCreateMissingLabels,
            isTransferring = uiState.isTransferring,
            onSelectRepo = viewModel::selectTransferRepo,
            onCreateMissingLabelsChange = viewModel::setTransferCreateMissingLabels,
            onRetry = viewModel::loadTransferableRepos,
            onConfirm = viewModel::confirmTransferIssue,
            onDismiss = viewModel::dismissTransferSheet,
        )
    }
}

@Composable
private fun IssueHeaderCard(
    issue: IssueDetail,
    isOpen: Boolean,
    parentIssue: LinkedIssueSummary? = null,
    currentRepoFullName: String = "${issue.owner}/${issue.repo}",
    showBottomDivider: Boolean = false,
    onParentIssueClick: () -> Unit = {},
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
        if (parentIssue != null) {
            ParentIssueBreadcrumb(
                parent = parentIssue,
                currentRepoFullName = currentRepoFullName,
                onClick = onParentIssueClick,
            )
        }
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

                Row(
                    modifier =
                        Modifier
                            .clip(LitHubControlShape)
                            .litHubMinTouchTarget()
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
                    val authorDisplay =
                        if (issue.authorRole.isNotBlank()) {
                            "${issue.author} (${issue.authorRole})"
                        } else {
                            issue.author
                        }
                    val openedText =
                        if (relativeTime.isNotBlank()) {
                            stringResource(R.string.pr_issue_opened_by_time, authorDisplay, relativeTime)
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
        if (showBottomDivider) {
            LitHubHairlineDivider()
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
    composerExtras: DetailComposerExtras,
    modifier: Modifier = Modifier,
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
        savedReplies = composerExtras.savedReplies,
        onOpenSavedRepliesSettings = composerExtras.onOpenSavedRepliesSettings,
        suggestions = composerExtras.autocomplete.suggestions,
        isLoadingSuggestions = composerExtras.autocomplete.isLoading,
        onTriggerChanged = composerExtras.onTriggerChanged,
        baseWebUrl = composerExtras.links.baseWebUrl,
        onOpenUrl = composerExtras.links.onOpenUrl,
        onUserClick = composerExtras.links.onUserClick,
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
    DetailFloatingCommentComposerBar(
        draft = draft,
        isPosting = isPosting,
        focusRequester = focusRequester,
        cursorToStartRequestId = cursorToStartRequestId,
        onDraftChange = onDraftChange,
        onExpand = onExpand,
        onSend = onSend,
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
