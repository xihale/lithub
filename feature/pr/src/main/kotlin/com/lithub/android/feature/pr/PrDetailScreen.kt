package com.lithub.android.feature.pr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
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
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubUnsavedChangesDialog
import com.lithub.android.core.designsystem.component.SyncOverlayZenStatusBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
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
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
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
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.designsystem.R as DesignSystemR

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrDetailScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
    onRepoClick: (owner: String, repo: String) -> Unit = { _, _ -> },
    onOpenDiff: (repoFullName: String, prNumber: Int) -> Unit = { _, _ -> },
    onCommitClick: (owner: String, repo: String, sha: String) -> Unit = { _, _, _ -> },
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onOpenSavedReplies: (() -> Unit)? = null,
    targetCommentId: Long? = null,
    initialSection: PrDetailInitialSection = PrDetailInitialSection.CONVERSATION,
    modifier: Modifier = Modifier,
    viewModel: PrDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber, initialSection) {
        viewModel.bind(repoFullName, prNumber, initialSection)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hasCommentDraft by viewModel.hasCommentDraft.collectAsStateWithLifecycle()
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    val onComposerTriggerChanged: (ComposerTriggerToken?) -> Unit =
        remember(viewModel) {
            { token -> viewModel.onComposerTriggerChanged(token?.kind, token?.query.orEmpty()) }
        }
    val zenMode = LitHubTheme.zenMode
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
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
    var isExplicitImmersive by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var isCommentFullscreen by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var timelineEventsExpanded by rememberSaveable(repoFullName, prNumber) { mutableStateOf(false) }
    var hasScrolledToTargetComment by rememberSaveable(repoFullName, prNumber, targetCommentId) {
        mutableStateOf(false)
    }
    var highlightedCommentId by remember(repoFullName, prNumber, targetCommentId) {
        mutableStateOf<Long?>(null)
    }
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive,
        )
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive
    val hideTopChrome =
        zenMode.isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible)
    val isAtBottom by remember(listState) {
        androidx.compose.runtime.derivedStateOf { !listState.canScrollForward }
    }
    val hideBottomChrome =
        zenMode.isImmersiveReadingActive &&
            !hasCommentDraft &&
            (isExplicitImmersive || (!scrollChromeState.isChromeVisible && !isAtBottom))

    LaunchedEffect(uiState.commentFocusRequestId) {
        if (uiState.commentFocusRequestId > 0) {
            runCatching { commentFocusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
        }
    }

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

    val pr = uiState.pr
    val effectiveRepo = pr?.repoFullName ?: repoFullName
    val effectiveNumber = pr?.number ?: prNumber
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fastEffectsFloatSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    var lastNonNullPr by remember { mutableStateOf(pr) }
    if (pr != null) {
        lastNonNullPr = pr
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
                        val hasChecks = (pr?.checks?.total ?: 0) > 0
                        val canMerge = pr?.viewerCanMerge == true && uiState.effectivePrState == PrState.OPEN
                        val canClose = pr?.viewerCanClose == true && uiState.effectivePrState != PrState.MERGED
                        val isLocked = pr?.locked == true
                        val prUrl = "https://github.com/$effectiveRepo/pull/$effectiveNumber"
                        val prShareTitle =
                            stringResource(
                                DesignSystemR.string.designsystem_share_chooser_title,
                                "$effectiveRepo#$effectiveNumber",
                            )
                        ThreadDetailTopBar(
                            repoFullName = effectiveRepo,
                            number = effectiveNumber,
                            hasEntity = pr != null,
                            entityLabel = "pull request",
                            isTracked = uiState.isTracked,
                            showImmersiveToggle = zenMode.isImmersiveReadingActive,
                            onEnterImmersive = { isExplicitImmersive = true },
                            onBack = commentDraftGuard::requestExit,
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
                            onShare = {
                                shareTextUrl(
                                    context = context,
                                    url = prUrl,
                                    title = prShareTitle,
                                    subject = "$effectiveRepo#$effectiveNumber",
                                )
                            },
                            onCopyUrl = {
                                copyToClipboard("Pull request URL", prUrl, String.format(copiedValueFormat, prUrl))
                            },
                            onOpenInBrowser = {
                                externalUrlOpener?.invoke(prUrl) ?: onOpenUrl(prUrl)
                            },
                            showSubscriptionToggle = uiState.canToggleSubscription,
                            isSubscribed = uiState.isSubscribed,
                            isUpdatingSubscription = uiState.isUpdatingSubscription,
                            onToggleSubscription = viewModel::toggleSubscription,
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
                            val hasLifecycleActions = canMerge || canClose || uiState.canToggleDraft
                            if (uiState.canEditPr || hasLifecycleActions || uiState.canTriage) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = extendedTopBar.hairline,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            }
                            if (uiState.canEditPr) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.pr_edit_pr),
                                    leadingIcon = LitHubIcons.Edit,
                                    onClick = {
                                        dismiss()
                                        viewModel.openEditPrSheet()
                                    },
                                )
                            }
                            if (uiState.canToggleDraft) {
                                LitHubDropdownMenuItem(
                                    text =
                                        stringResource(
                                            if (uiState.effectiveIsDraft) {
                                                R.string.pr_mark_ready_review
                                            } else {
                                                R.string.pr_convert_to_draft
                                            },
                                        ),
                                    leadingIcon =
                                        if (uiState.effectiveIsDraft) {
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
                                    text =
                                        stringResource(
                                            if (closing) R.string.pr_close_pr else R.string.pr_reopen_pr,
                                        ),
                                    leadingIcon =
                                        if (closing) LitHubIcons.Close else LitHubIcons.CheckCircleOutline,
                                    destructive = closing,
                                    enabled = !uiState.isUpdatingState,
                                    onClick = {
                                        dismiss()
                                        if (closing) {
                                            viewModel.openClosePrDialog()
                                        } else {
                                            viewModel.togglePullRequestState()
                                        }
                                    },
                                )
                            }
                            if (uiState.canTriage) {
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
                                        if (isLocked) viewModel.unlockPullRequest() else viewModel.openLockDialog()
                                    },
                                )
                            }
                        }
                    }
                }
            },
            snackbarHost = {
                if (uiState.selectedCheckRun == null) {
                    LitHubSnackbarHost(
                        hostState = snackbarHostState,
                        windowInsets =
                            if (pr == null || hideBottomChrome) {
                                WindowInsets.navigationBars
                            } else {
                                WindowInsets(0, 0, 0, 0)
                            },
                    )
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
                        PrDetailActionFloatingDock(
                            viewModel = viewModel,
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
                            onExpand = { isCommentFullscreen = true },
                            onFilesClick = { onOpenDiff(effectiveRepo, effectiveNumber) },
                            savedReplies = savedReplies,
                            onOpenSavedRepliesSettings = onOpenSavedReplies,
                            suggestions = composerAutocomplete.suggestions,
                            isLoadingSuggestions = composerAutocomplete.isLoading,
                            onTriggerChanged = onComposerTriggerChanged,
                        )
                    }
                }
            },
        ) { innerPadding ->
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val stableBottomPadding = navBarBottom + 96.dp
            val contentState =
                when {
                    pr != null -> "content"
                    uiState.errorMessage != null -> "error"
                    uiState.isLoading -> "loading"
                    else -> "pending"
                }

            LitHubAnimatedContent(
                targetState = contentState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = maxOf(innerPadding.calculateTopPadding(), statusBarTop)),
                transitionSpec = { reducedMotion ->
                    LitHubMotion.skeletonToContentTransform(reducedMotion = reducedMotion)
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
                            contentPadding =
                                PaddingValues(
                                    top = 0.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                                ),
                        ) {
                            item(key = "pr-skeleton") { FlatDetailSkeleton(sectionCount = 4) }
                        }
                    }

                    "error" -> {
                        Box(
                            modifier =
                                Modifier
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
                        val loadedPr = pr ?: return@LitHubAnimatedContent
                        val baseRawImageUrl =
                            remember(loadedPr.repoFullName) {
                                loadedPr.repoFullName.takeIf { it.contains("/") }?.let {
                                    "https://raw.githubusercontent.com/$it/HEAD/"
                                }
                            }
                        val baseWebUrl =
                            remember(loadedPr.repoFullName) {
                                loadedPr.repoFullName.takeIf { it.contains("/") }?.let {
                                    "https://github.com/$it/blob/HEAD/"
                                }
                            }
                        val pageWebUrl =
                            remember(loadedPr.repoFullName, loadedPr.number) {
                                loadedPr.repoFullName.takeIf { it.contains("/") }?.let {
                                    "https://github.com/$it/pull/${loadedPr.number}"
                                }
                            }
                        val prBodySegments =
                            remember(loadedPr.body) {
                                parsePrMarkdownSegments(loadedPr.body)
                            }
                        val hasPrBodySuggestions =
                            remember(prBodySegments) {
                                prBodySegments.any { it is PrMarkdownSegment.Suggestion }
                            }
                        val prBodyBlocks =
                            rememberParsedMarkdown(
                                markdown = if (hasPrBodySuggestions) "" else loadedPr.body,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                            )
                        val prBodyDetailsState =
                            rememberMarkdownDetailsState(loadedPr.repoFullName, loadedPr.number)

                        val collapseLowSignal = zenMode.isMinimalistUiActive
                        val timelinePartition =
                            remember(uiState.timelineEvents, loadedPr.comments, collapseLowSignal) {
                                partitionDetailTimeline(
                                    timelineEvents = uiState.timelineEvents,
                                    comments = loadedPr.comments,
                                    collapseLowSignal = collapseLowSignal,
                                    dedupeClosedAfterMerged = true,
                                )
                            }
                        val displayEvents = timelinePartition.displayEvents

                        LitHubPullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            DetailTimelineEffects(
                                targetCommentId = targetCommentId,
                                timelinePartition = timelinePartition,
                                comments = loadedPr.comments,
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
                            val onPrBodyAnchorClick =
                                rememberMarkdownAnchorNavigator(
                                    listState = listState,
                                    blocks = prBodyBlocks,
                                    keyPrefix = "pr-body",
                                    headerItemCount = {
                                        var count = 2 // pr-header + pr-description-top-spacer
                                        if (uiState.errorMessage != null) count++
                                        if (loadedPr.locked) count++
                                        if (uiState.reviewerSummaries.isNotEmpty()) count++
                                        if (
                                            uiState.pendingReview != null &&
                                            uiState.effectivePrState == PrState.OPEN
                                        ) {
                                            count++
                                        }
                                        if (loadedPr.checks.total > 0) count++
                                        count
                                    },
                                    detailsState = prBodyDetailsState,
                                )
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        top = 0.dp,
                                        bottom = stableBottomPadding,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                if (uiState.errorMessage != null) {
                                    item(key = "pr-error-banner", contentType = "error-banner") {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        LitHubTheme.extendedColors.coralContainer.copy(alpha = 0.5f),
                                                    ).padding(horizontal = 16.dp, vertical = 10.dp),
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

                                if (uiState.canUpdateBranch) {
                                    item(key = "pr-branch-out-of-date", contentType = "branch-out-of-date") {
                                        PrBranchOutOfDateCard(
                                            sourceBranch = loadedPr.sourceBranch,
                                            targetBranch = loadedPr.targetBranch,
                                            isUpdating = uiState.isUpdatingBranch,
                                            onUpdateBranch = viewModel::updatePullRequestBranch,
                                        )
                                    }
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
                                            rerunningWorkflowRunId = uiState.rerunningWorkflowRunId,
                                            onToggleExpand = viewModel::toggleChecksExpanded,
                                            onCheckClick = viewModel::openCheckRunDetail,
                                            onRerunFailedJobs = { runId ->
                                                viewModel.rerunCheckWorkflow(runId, failedJobsOnly = true)
                                            },
                                        )
                                    }
                                }

                                if (loadedPr.body.isBlank()) {
                                    item(key = "pr-description-empty", contentType = "pr-description") {
                                        Text(
                                            text = stringResource(R.string.pr_no_description),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = LitHubTheme.extendedColors.textTertiary,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                                        )
                                    }
                                } else {
                                    item(key = "pr-description-top-spacer", contentType = "spacer") {
                                        Spacer(modifier = Modifier.height(16.dp))
                                    }
                                    val onPrBodyTaskCheckboxToggle: ((Int, Boolean) -> Unit)? =
                                        if (loadedPr.viewerCanClose || loadedPr.viewerCanWrite) {
                                            viewModel::togglePullRequestTaskCheckbox
                                        } else {
                                            null
                                        }
                                    if (hasPrBodySuggestions) {
                                        prMarkdownWithSuggestionsItems(
                                            segments = prBodySegments,
                                            keyPrefix = "pr-body",
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            pageWebUrl = pageWebUrl,
                                            contentHorizontalPadding = 16.dp,
                                            onLinkClick = onOpenUrl,
                                            onUserClick = onUserClick,
                                            onTaskCheckboxToggle = onPrBodyTaskCheckboxToggle,
                                        )
                                    } else {
                                        litHubMarkdownItems(
                                            blocks = prBodyBlocks,
                                            keyPrefix = "pr-body",
                                            onLinkClick = onOpenUrl,
                                            onUserClick = onUserClick,
                                            onAnchorClick = onPrBodyAnchorClick,
                                            baseRawImageUrl = baseRawImageUrl,
                                            baseWebUrl = baseWebUrl,
                                            pageWebUrl = pageWebUrl,
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            detailsState = prBodyDetailsState,
                                            onTaskCheckboxToggle = onPrBodyTaskCheckboxToggle,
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
                                    comments = loadedPr.comments,
                                    threadAuthor = loadedPr.authorLogin,
                                    currentUserLogin = uiState.currentUserLogin,
                                    currentRepoFullName = loadedPr.repoFullName,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    pageWebUrl = pageWebUrl,
                                    highlightedCommentId = highlightedCommentId,
                                    timelineEventsExpanded = timelineEventsExpanded,
                                    timelineHasMore = uiState.timelineHasMore,
                                    isLoadingMoreTimeline = uiState.isLoadingMoreTimeline,
                                    timelineError = uiState.timelineError,
                                    timelineLoadMoreError = uiState.timelineLoadMoreError,
                                    keys = PrDetailTimelineKeys,
                                    isPullRequest = true,
                                    showPendingSyncBadge = true,
                                    codeSnippetContent = { code -> HighlightedCodeSnippetBlock(code = code) },
                                    onTimelineEventsExpandedChange = { timelineEventsExpanded = it },
                                    onLoadNextTimelinePage = viewModel::loadNextTimelinePage,
                                    onRetryTimeline = viewModel::retryTimeline,
                                    onToggleCommentReaction = viewModel::toggleCommentReaction,
                                    onToggleCommentTaskCheckbox = viewModel::toggleCommentTaskCheckbox,
                                    onReplyClick = { author -> viewModel.openCommentSheet(replyTo = author) },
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
        }

        ZenImmersiveRevealPill(
            visible = explicitImmersiveActive,
            onReveal = { isExplicitImmersive = false },
            modifier = Modifier.align(Alignment.BottomEnd),
        )

        uiState.selectedCheckRun?.let { selectedCheck ->
            val checkUrl =
                if (selectedCheck.checkRunId > 0L) {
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
                rerunningWorkflowRunId = uiState.rerunningWorkflowRunId,
                snackbarHostState = snackbarHostState,
                onRetry = viewModel::retryCheckRunDetail,
                onOpenUrl = onOpenUrl,
                onLogsCopied = { result ->
                    if (result.copied) {
                        haptics.confirm()
                    }
                    viewModel.onCheckLogsCopied(copied = result.copied, truncated = result.truncated)
                },
                onRerunFailedJobs = { runId -> viewModel.rerunCheckWorkflow(runId, failedJobsOnly = true) },
                onRerunAllJobs = { runId -> viewModel.rerunCheckWorkflow(runId, failedJobsOnly = false) },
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
            PrDetailCommentFullscreenComposer(
                viewModel = viewModel,
                subtitle = "$effectiveRepo#$effectiveNumber",
                isPosting = uiState.isPostingComment,
                cursorToStartRequestId = uiState.commentCursorToStartId,
                onCollapse = { isCommentFullscreen = false },
                onSend = {
                    viewModel.submitComment()
                    isCommentFullscreen = false
                },
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedReplies,
                suggestions = composerAutocomplete.suggestions,
                isLoadingSuggestions = composerAutocomplete.isLoading,
                onTriggerChanged = onComposerTriggerChanged,
            )
        }
    }

    if (uiState.isEditPrSheetOpen) {
        EditPullRequestBottomSheet(
            viewModel = viewModel,
            isSaving = uiState.isSavingPrEdit,
            showDiscardDialog = uiState.showEditPrDiscardDialog,
        )
    }

    if (uiState.isMergeSheetOpen) {
        PrDetailMergeSheet(
            viewModel = viewModel,
            prNumber = effectiveNumber,
            allowedMethods = uiState.allowedMergeMethods,
            selectedMethod = uiState.selectedMergeMethod,
            isLoadingSettings = uiState.isLoadingMergeSettings,
            isMerging = uiState.isMerging,
            isBranchOutOfDate = uiState.isBranchOutOfDate,
            canUpdateBranch = uiState.canUpdateBranch,
            isUpdatingBranch = uiState.isUpdatingBranch,
            sourceBranch = pr?.sourceBranch.orEmpty(),
            targetBranch = pr?.targetBranch.orEmpty(),
        )
    }

    if (uiState.isClosePrDialogOpen) {
        LitHubAlertDialog(
            onDismissRequest = viewModel::dismissClosePrDialog,
            title = { Text("Close pull request #$effectiveNumber?") },
            text = {
                Text(
                    "Close PR #$effectiveNumber? Participants will be notified " +
                        "and this pull request will no longer be open.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmClosePullRequest,
                    enabled = !uiState.isUpdatingState,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Text(stringResource(R.string.pr_close_pr))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissClosePrDialog) {
                    Text(stringResource(R.string.pr_action_cancel))
                }
            },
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
        PrDetailReviewSubmitSheet(
            viewModel = viewModel,
            selectedOption = uiState.selectedReviewOption,
            pendingReview = uiState.pendingReview,
            pendingCommentCount = uiState.pendingCommentCount,
            isSubmitting = uiState.isSubmittingReview,
            isDiscarding = uiState.isDiscardingReview,
        )
    }

    if (uiState.showReviewDiscardDialog) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = viewModel::keepEditingReview,
            onDiscard = viewModel::confirmDiscardReviewSheet,
        )
    }

    if (uiState.isCommitsSheetOpen) {
        PrCommitsBottomSheet(
            commits = uiState.commits,
            isLoading = uiState.isLoadingCommits,
            errorMessage = uiState.commitsError,
            onCommitClick = { sha ->
                val parts = effectiveRepo.split("/")
                val trimmedSha = sha.trim()
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank() && trimmedSha.isNotEmpty()) {
                    onCommitClick(parts[0], parts[1], trimmedSha)
                }
            },
            onUserClick = onUserClick,
            onRetry = viewModel::openCommitsSheet,
            onDismiss = viewModel::dismissCommitsSheet,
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
        selectedUsers = uiState.triageSelectedUsers,
        availableTeams = uiState.repoOrgTeams,
        selectedTeams = uiState.triageSelectedTeams,
        availableMilestones = uiState.repoMilestones,
        selectedMilestoneNumber = uiState.triageSelectedMilestoneNumber,
        onToggleLabel = viewModel::toggleTriageLabel,
        onToggleUser = viewModel::toggleTriageUser,
        onToggleTeam = viewModel::toggleTriageTeam,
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
        onConfirmLock = viewModel::lockPullRequest,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedReplies,
        suggestions = composerAutocomplete.suggestions,
        isLoadingSuggestions = composerAutocomplete.isLoading,
        onTriggerChanged = onComposerTriggerChanged,
    )
}

@Composable
private fun PrDetailActionFloatingDock(
    viewModel: PrDetailViewModel,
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
    onExpand: () -> Unit,
    onFilesClick: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val draft by viewModel.commentDraft.collectAsStateWithLifecycle()
    PrActionFloatingDock(
        draft = draft,
        isPosting = isPosting,
        focusRequester = focusRequester,
        cursorToStartRequestId = cursorToStartRequestId,
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFilesCount,
        viewerCanMerge = viewerCanMerge,
        viewerCanReview = viewerCanReview,
        isViewerAuthor = isViewerAuthor,
        reviewDecision = reviewDecision,
        hasPendingReview = hasPendingReview,
        pendingCommentCount = pendingCommentCount,
        onDraftChange = viewModel::updateCommentDraft,
        onExpand = onExpand,
        onSend = viewModel::submitComment,
        onFilesClick = onFilesClick,
        onOpenReviewSheet = viewModel::openReviewSheet,
        onOpenMergeSheet = viewModel::openMergeSheet,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
    )
}

@Composable
private fun PrDetailCommentFullscreenComposer(
    viewModel: PrDetailViewModel,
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
    )
}

@Composable
private fun EditPullRequestBottomSheet(
    viewModel: PrDetailViewModel,
    isSaving: Boolean,
    showDiscardDialog: Boolean,
) {
    val titleDraft by viewModel.editPrTitleDraft.collectAsStateWithLifecycle()
    val bodyDraft by viewModel.editPrBodyDraft.collectAsStateWithLifecycle()
    val hasUnsavedChanges by viewModel.hasUnsavedPrEdit.collectAsStateWithLifecycle()
    DetailEditSheetScaffold(
        title = stringResource(R.string.pr_edit_pr),
        isSaving = isSaving,
        canSave = titleDraft.isNotBlank(),
        contentHorizontalPadding = 20.dp,
        hasUnsavedChanges = hasUnsavedChanges,
        showDiscardDialog = showDiscardDialog,
        onDismiss = viewModel::requestDismissEditPrSheet,
        onKeepEditing = viewModel::keepEditingPr,
        onConfirmDiscard = viewModel::dismissEditPrSheet,
        onSave = viewModel::savePullRequestEdit,
    ) {
        LitHubOutlinedTextField(
            value = titleDraft,
            onValueChange = viewModel::updateEditPrTitle,
            label = { Text(stringResource(R.string.pr_field_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        LitHubOutlinedTextField(
            value = bodyDraft,
            onValueChange = viewModel::updateEditPrBody,
            label = { Text(stringResource(R.string.pr_field_description_md)) },
            minLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PrDetailMergeSheet(
    viewModel: PrDetailViewModel,
    prNumber: Int,
    allowedMethods: List<PrMergeMethod>,
    selectedMethod: PrMergeMethod,
    isLoadingSettings: Boolean,
    isMerging: Boolean,
    isBranchOutOfDate: Boolean,
    canUpdateBranch: Boolean,
    isUpdatingBranch: Boolean,
    sourceBranch: String,
    targetBranch: String,
) {
    val commitTitle by viewModel.mergeCommitTitle.collectAsStateWithLifecycle()
    val commitMessage by viewModel.mergeCommitMessage.collectAsStateWithLifecycle()
    PrMergeBottomSheet(
        prNumber = prNumber,
        allowedMethods = allowedMethods,
        selectedMethod = selectedMethod,
        commitTitle = commitTitle,
        commitMessage = commitMessage,
        isLoadingSettings = isLoadingSettings,
        isMerging = isMerging,
        isBranchOutOfDate = isBranchOutOfDate,
        canUpdateBranch = canUpdateBranch,
        isUpdatingBranch = isUpdatingBranch,
        sourceBranch = sourceBranch,
        targetBranch = targetBranch,
        onUpdateBranch = viewModel::updatePullRequestBranch,
        onSelectMethod = viewModel::selectMergeMethod,
        onCommitTitleChange = viewModel::updateMergeCommitTitle,
        onCommitMessageChange = viewModel::updateMergeCommitMessage,
        onDismiss = viewModel::dismissMergeSheet,
        onConfirmMerge = viewModel::confirmMerge,
    )
}

@Composable
private fun PrDetailReviewSubmitSheet(
    viewModel: PrDetailViewModel,
    selectedOption: DiffReviewSubmitOption,
    pendingReview: com.lithub.android.core.model.PendingPullRequestReview?,
    pendingCommentCount: Int,
    isSubmitting: Boolean,
    isDiscarding: Boolean,
) {
    val summaryDraft by viewModel.reviewSummaryDraft.collectAsStateWithLifecycle()
    UnifiedReviewComposerBottomSheet(
        selectedOption = selectedOption,
        summaryDraft = summaryDraft,
        pendingReview = pendingReview,
        pendingCommentCount = pendingCommentCount,
        isSubmitting = isSubmitting,
        isDiscarding = isDiscarding,
        onSelectOption = viewModel::setReviewOption,
        onSummaryChange = viewModel::updateReviewSummaryDraft,
        onDismiss = viewModel::dismissReviewSheet,
        onSubmit = viewModel::submitReview,
        onDiscardPendingReview = viewModel::discardPendingReview,
    )
}

internal fun isSupportedPrTimelineEvent(event: PrTimelineEvent): Boolean =
    when (event.eventType.lowercase()) {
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
    val (statusLabel, statusTone, dotColor) =
        when (effectiveState) {
            PrState.OPEN -> Triple("Open", LitHubStatusTone.OPEN, extended.emerald)
            PrState.MERGED -> Triple("Merged", LitHubStatusTone.MERGED, extended.purple)
            PrState.CLOSED -> Triple("Closed", LitHubStatusTone.CLOSED, extended.coral)
            PrState.DRAFT -> Triple("Draft", LitHubStatusTone.DRAFT, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    val headBranch = remember(pr.sourceBranch) { pr.sourceBranch.trim() }
    val baseBranch = remember(pr.targetBranch) { pr.targetBranch.trim() }
    val relativeCreatedAt = rememberFormattedRelativeTime(pr.createdAtRelative)
    val relativeMergedAt = rememberFormattedRelativeTime(pr.mergedAt.orEmpty())

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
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
                            imageVector =
                                if (effectiveState == PrState.MERGED) {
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
                    LitHubTouchTarget(
                        onClick = onOpenCommits,
                        role = Role.Button,
                    ) {
                        Surface(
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
                    modifier =
                        Modifier
                            .clip(LitHubControlShape)
                            .clickable { onUserClick(pr.authorLogin) }
                            .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val prAvatarUrl =
                        remember(pr.authorLogin, pr.authorAvatarUrl) {
                            pr.authorAvatarUrl.ifBlank { githubAvatarUrl(pr.authorLogin) }
                        }
                    LitHubAvatar(
                        avatarUrl = prAvatarUrl,
                        fallbackName = pr.authorLogin,
                        size = 20.dp,
                    )
                    val authorDisplay =
                        if (pr.authorRole.isNotBlank()) {
                            "${pr.authorLogin} (${pr.authorRole})"
                        } else {
                            pr.authorLogin
                        }
                    val openedText =
                        if (relativeCreatedAt.isNotBlank()) {
                            stringResource(R.string.pr_issue_opened_by_time, authorDisplay, relativeCreatedAt)
                        } else {
                            stringResource(R.string.pr_issue_opened_by, authorDisplay)
                        }
                    Text(
                        text =
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = extended.textTertiary)) {
                                    append(openedText)
                                }
                                val authorStart = openedText.indexOf(pr.authorLogin)
                                if (authorStart >= 0) {
                                    addStyle(
                                        style =
                                            SpanStyle(
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            ),
                                        start = authorStart,
                                        end = authorStart + pr.authorLogin.length,
                                    )
                                }
                            },
                        style = LitHubMetaTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val hasMergedMetadata = !pr.mergedBy.isNullOrBlank() || relativeMergedAt.isNotBlank()
            if (effectiveState == PrState.MERGED &&
                (hasMergedMetadata || canDeleteHeadBranch || isHeadBranchDeleted)
            ) {
                val mergedBy = pr.mergedBy?.takeIf { it.isNotBlank() }
                val mergedSummary =
                    when {
                        mergedBy != null && relativeMergedAt.isNotBlank() ->
                            stringResource(R.string.pr_merged_by_at, mergedBy, relativeMergedAt)
                        mergedBy != null ->
                            stringResource(R.string.pr_merged_by, mergedBy)
                        relativeMergedAt.isNotBlank() ->
                            stringResource(R.string.pr_merged_at, relativeMergedAt)
                        else ->
                            stringResource(R.string.pr_merged)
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

            if (
                pr.labels.isNotEmpty() ||
                pr.assignees.isNotEmpty() ||
                !pr.milestone.isNullOrBlank() ||
                pr.requestedReviewers.isNotEmpty() ||
                pr.requestedTeamReviewers.isNotEmpty() ||
                canTriage
            ) {
                TriageMetadataSection(
                    labels = pr.labels,
                    assignees = pr.assignees,
                    milestone = pr.milestone,
                    labelColors = pr.labelColors,
                    reviewers = pr.requestedReviewers,
                    teamReviewers = pr.requestedTeamReviewers,
                    repoOwner = pr.repoFullName.substringBefore("/", missingDelimiterValue = ""),
                    showReviewers = true,
                    canTriage = canTriage,
                    onUserClick = onUserClick,
                    onEditTriage = onEditTriage,
                )
            }
        }
    }
}

@Composable
private fun PrBranchOutOfDateCard(
    sourceBranch: String,
    targetBranch: String,
    isUpdating: Boolean,
    onUpdateBranch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(10.dp),
        color = extended.amberContainer.copy(alpha = if (extended.isDark) 0.45f else 0.55f),
        border = BorderStroke(1.dp, extended.amber.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Sync,
                contentDescription = null,
                tint = extended.amber,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.pr_branch_out_of_date_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.pr_branch_out_of_date_body, sourceBranch, targetBranch),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onUpdateBranch,
                enabled = !isUpdating,
                shape = LitHubControlShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.pr_action_update_branch),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrChecksCard(
    summary: PrCheckSummary,
    checkRuns: List<PrCheckRunItem>,
    expanded: Boolean,
    rerunningWorkflowRunId: Long?,
    onToggleExpand: () -> Unit,
    onCheckClick: (PrCheckRunItem) -> Unit,
    onRerunFailedJobs: (Long) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    if (summary.total == 0) return
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = LitHubMotion.spatialSpec(fast = true),
        label = "checks_chevron",
    )
    val rerunFailedWorkflowRunId =
        remember(checkRuns) {
            checkRuns.firstOrNull { it.status == CheckStatus.FAILING && it.canRerunWorkflow() }?.workflowRunId
        }

    val remaining = (summary.total - summary.passed).coerceAtLeast(1)
    val (statusIcon, statusTint, trailingStatusText) =
        when (summary.status) {
            CheckStatus.RUNNING ->
                Triple(
                    LitHubIcons.Sync,
                    MaterialTheme.colorScheme.primary,
                    "$remaining running",
                )
            CheckStatus.PASSING ->
                Triple(
                    LitHubIcons.CheckCircle,
                    extended.emerald,
                    "All passing",
                )
            CheckStatus.FAILING ->
                Triple(
                    LitHubIcons.ErrorOutline,
                    extended.coral,
                    "$remaining failed",
                )
            CheckStatus.PENDING ->
                Triple(
                    LitHubIcons.Schedule,
                    extended.amber,
                    "Pending",
                )
        }
    val trailingStatusColor =
        if (summary.status == CheckStatus.FAILING) {
            extended.coral.copy(alpha = 0.85f)
        } else {
            extended.textTertiary
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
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
                    stringResource(
                        if (expanded) R.string.pr_collapse_checks_cd else R.string.pr_expand_checks_cd,
                    ),
                tint = extended.textTertiary,
                modifier =
                    Modifier
                        .size(16.dp)
                        .rotate(chevronRotation),
            )
        }

        if (rerunFailedWorkflowRunId != null) {
            val isRerunningThis = rerunningWorkflowRunId == rerunFailedWorkflowRunId
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onRerunFailedJobs(rerunFailedWorkflowRunId) },
                    enabled = rerunningWorkflowRunId == null,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    if (isRerunningThis) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = LitHubIcons.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.pr_rerun_failed_jobs),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            Column(
                modifier =
                    Modifier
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
    val (icon, tint) =
        when (item.status) {
            CheckStatus.PASSING -> LitHubIcons.CheckCircle to extended.emerald
            CheckStatus.RUNNING -> LitHubIcons.Sync to MaterialTheme.colorScheme.primary
            CheckStatus.FAILING -> LitHubIcons.ErrorOutline to extended.coral
            CheckStatus.PENDING -> LitHubIcons.Schedule to extended.amber
        }

    Row(
        modifier =
            Modifier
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
                color =
                    if (item.status == CheckStatus.RUNNING) {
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

@Composable
internal fun PrActionFloatingDock(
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
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var actionMenuExpanded by remember { mutableStateOf(false) }
    val fastEffectsColorSpec = LitHubMotion.colorSpec()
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
        savedReplies = savedReplies,
        showSavedRepliesAction = true,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        contextBanner = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LitHubTouchTarget(
                    onClick = onFilesClick,
                    role = Role.Button,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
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
                            text =
                                if (changedFilesCount > 0) {
                                    stringResource(R.string.pr_files_count, changedFilesCount)
                                } else {
                                    stringResource(R.string.pr_files_label)
                                },
                            style =
                                MaterialTheme.typography.labelMedium
                                    .copy(fontWeight = FontWeight.Medium)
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
                }

                if (showActionMenu) {
                    val isMergePrimary = viewerCanMerge && !hasPendingReview && (isViewerAuthor || !viewerCanReview)
                    val actionLabel =
                        when {
                            isMergePrimary -> "Merge"
                            hasPendingReview -> stringResource(R.string.pr_review_label)
                            reviewDecision == PrReviewAction.APPROVE -> stringResource(R.string.pr_status_approved)
                            else -> stringResource(R.string.pr_review_label)
                        }
                    val targetTint =
                        if (
                            !isMergePrimary &&
                            !hasPendingReview &&
                            reviewDecision == PrReviewAction.APPROVE
                        ) {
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
                    val popupPositionProvider =
                        remember(density) {
                            BottomAnchoredMenuPositionProvider(
                                gapAboveAnchorPx = with(density) { 10.dp.roundToPx() },
                                horizontalMarginPx = with(density) { 8.dp.roundToPx() },
                                topMarginPx = with(density) { 16.dp.roundToPx() },
                            )
                        }

                    Box {
                        LitHubTouchTarget(
                            onClick = { actionMenuExpanded = true },
                            role = Role.Button,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = actionLabel,
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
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
                                        modifier =
                                            Modifier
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
        val preferredX =
            if (layoutDirection == LayoutDirection.Ltr) {
                anchorBounds.right - popupContentSize.width
            } else {
                anchorBounds.left
            }
        val maxX =
            (windowSize.width - horizontalMarginPx - popupContentSize.width)
                .coerceAtLeast(horizontalMarginPx)
        val x = preferredX.coerceIn(horizontalMarginPx, maxX)
        val y =
            (anchorBounds.top - popupContentSize.height - gapAboveAnchorPx)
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
    isBranchOutOfDate: Boolean = false,
    canUpdateBranch: Boolean = false,
    isUpdatingBranch: Boolean = false,
    sourceBranch: String = "",
    targetBranch: String = "",
    onUpdateBranch: () -> Unit = {},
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
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isBranchOutOfDate) {
                    PrMergeBranchOutOfDateNotice(
                        sourceBranch = sourceBranch,
                        targetBranch = targetBranch,
                        canUpdateBranch = canUpdateBranch,
                        isUpdatingBranch = isUpdatingBranch,
                        isMerging = isMerging,
                        onUpdateBranch = onUpdateBranch,
                    )
                }
                if (isLoadingSettings) {
                    Row(
                        modifier =
                            Modifier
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
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (selected) {
                                            extended.purpleContainer.copy(alpha = 0.45f)
                                        } else {
                                            Color.Transparent
                                        },
                                    ).clickable(enabled = !isMerging) { onSelectMethod(method) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector =
                                    if (selected) {
                                        LitHubIcons.CheckCircle
                                    } else {
                                        LitHubIcons.RadioButtonUnchecked
                                    },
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
                colors =
                    ButtonDefaults.buttonColors(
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
private fun PrMergeBranchOutOfDateNotice(
    sourceBranch: String,
    targetBranch: String,
    canUpdateBranch: Boolean,
    isUpdatingBranch: Boolean,
    isMerging: Boolean,
    onUpdateBranch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = extended.amberContainer.copy(alpha = if (extended.isDark) 0.45f else 0.55f),
        border = BorderStroke(1.dp, extended.amber.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Sync,
                    contentDescription = null,
                    tint = extended.amber,
                    modifier = Modifier.size(18.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pr_branch_out_of_date_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (sourceBranch.isNotBlank() && targetBranch.isNotBlank()) {
                        Text(
                            text =
                                stringResource(
                                    R.string.pr_branch_out_of_date_body,
                                    sourceBranch,
                                    targetBranch,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (canUpdateBranch) {
                Button(
                    onClick = onUpdateBranch,
                    enabled = !isUpdatingBranch && !isMerging,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (isUpdatingBranch) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.pr_action_update_branch),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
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
                colors =
                    ButtonDefaults.buttonColors(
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

@Composable
internal fun PrCommitsBottomSheet(
    commits: List<CommitSummary>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onCommitClick: (String) -> Unit = {},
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
                                text =
                                    if (commits.isEmpty()) {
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
                modifier =
                    Modifier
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
                                val clickableAuthorLogin =
                                    commit.authorLogin
                                        .trim()
                                        .takeIf { it.isNotEmpty() && !it.equals("ghost", ignoreCase = true) }
                                val commitSha = commit.sha.trim().takeIf { it.isNotEmpty() }
                                val avatarUrl = commit.authorAvatarUrl.ifBlank { githubAvatarUrl(authorLogin) }
                                val relativeDate = rememberFormattedRelativeTime(commit.authoredAt)

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (commitSha != null) {
                                                        Modifier.clickable {
                                                            onDismiss()
                                                            onCommitClick(commitSha)
                                                        }
                                                    } else {
                                                        Modifier
                                                    },
                                                ).padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        LitHubAvatar(
                                            avatarUrl = avatarUrl,
                                            fallbackName = authorLogin,
                                            size = 28.dp,
                                            onClick =
                                                clickableAuthorLogin?.let { login ->
                                                    {
                                                        onDismiss()
                                                        onUserClick(login)
                                                    }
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
                                            val meta =
                                                listOfNotNull(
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
