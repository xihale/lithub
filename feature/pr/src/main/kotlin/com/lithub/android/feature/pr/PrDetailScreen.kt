package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.TimelineComment

private val QuickReactionOptions = listOf("👍", "🚀", "🎉", "👀", "❤️")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrDetailScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
    onOpenDiff: (repoFullName: String, prNumber: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PrDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber) {
        viewModel.bind(repoFullName, prNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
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
                    isUpdatingState = uiState.isUpdatingState,
                    onBack = onBack,
                    onOpenDiff = { onOpenDiff(effectiveRepo, effectiveNumber) },
                    onOpenCommits = viewModel::openCommitsSheet,
                    onOpenMerge = viewModel::openMergeSheet,
                    onTogglePrState = viewModel::togglePullRequestState,
                    onToggleChecks = viewModel::toggleChecksExpanded,
                )
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                LitHubSnackbar(snackbarData = data)
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = pr != null,
                enter = slideInVertically(defaultSpatialOffsetSpec) { it } + fadeIn(fastEffectsFloatSpec),
                exit = slideOutVertically(defaultSpatialOffsetSpec) { it } + fadeOut(fastEffectsFloatSpec),
            ) {
                val dockPr = pr ?: lastNonNullPr
                if (dockPr != null) {
                    val isOpen = uiState.effectivePrState == PrState.OPEN
                    PrActionFloatingDock(
                        additions = dockPr.additions,
                        deletions = dockPr.deletions,
                        changedFilesCount = dockPr.changedFilesCount,
                        viewerCanMerge = dockPr.viewerCanMerge && isOpen,
                        viewerCanReview = dockPr.viewerCanReview && isOpen,
                        isViewerAuthor = dockPr.isViewerAuthor,
                        reviewDecision = uiState.reviewDecision,
                        onCommentClick = { viewModel.openCommentSheet() },
                        onFilesClick = { onOpenDiff(effectiveRepo, effectiveNumber) },
                        onReviewAction = viewModel::performReviewAction,
                        onOpenMergeSheet = viewModel::openMergeSheet,
                    )
                }
            }
        },
    ) { innerPadding ->
        val contentState = when {
            pr != null -> "content"
            uiState.isLoading -> "loading"
            else -> "error"
        }

        AnimatedContent(
            targetState = contentState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            transitionSpec = {
                fadeIn(defaultEffectsSpec) togetherWith fadeOut(defaultEffectsSpec)
            },
            label = "prDetailContent",
        ) { target ->
            when (target) {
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
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = innerPadding.calculateBottomPadding() + 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            if (uiState.errorMessage != null) {
                                item(key = "pr-error-banner", contentType = "error-banner") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = LitHubTheme.extendedColors.hairline,
                                        )
                                    }
                                }
                            }

                            item(key = "pr-header", contentType = "pr-header") {
                                PrHeaderBlock(
                                    pr = loadedPr,
                                    effectiveState = uiState.effectivePrState,
                                    reviewDecision = uiState.reviewDecision,
                                    onUserClick = onUserClick,
                                    onOpenCommits = viewModel::openCommitsSheet,
                                )
                            }

                            if (loadedPr.checks.total > 0) {
                                item(key = "ci-checks", contentType = "ci-checks") {
                                    PrChecksCard(
                                        summary = loadedPr.checks,
                                        checkRuns = uiState.checkRuns,
                                        expanded = uiState.checksExpanded,
                                        onToggleExpand = viewModel::toggleChecksExpanded,
                                    )
                                }
                            }

                            item(key = "pr-description", contentType = "pr-description") {
                                PrDescriptionCard(
                                    pr = loadedPr,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    reactions = uiState.descriptionReactions,
                                    isReactedByUser = { emoji ->
                                        uiState.isReactedByUser(
                                            PrDetailViewModel.DESCRIPTION_REACTION_ID,
                                            emoji,
                                        )
                                    },
                                    onToggleReaction = { emoji ->
                                        viewModel.toggleReaction(
                                            targetId = PrDetailViewModel.DESCRIPTION_REACTION_ID,
                                            emoji = emoji,
                                            baseReactions = uiState.descriptionReactions,
                                        )
                                    },
                                    onUserClick = onUserClick,
                                    onOpenUrl = onOpenUrl,
                                )
                            }

                            items(
                                items = loadedPr.comments,
                                key = { it.id },
                                contentType = { "timeline-comment" },
                            ) { comment ->
                                val reactions = uiState.reactionsFor(comment.id, comment.reactions)
                                TimelineCommentCard(
                                    comment = comment,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    reactions = reactions,
                                    isReactedByUser = { emoji ->
                                        uiState.isReactedByUser(comment.id, emoji)
                                    },
                                    onToggleReaction = { emoji ->
                                        viewModel.toggleReaction(
                                            targetId = comment.id,
                                            emoji = emoji,
                                            baseReactions = comment.reactions,
                                        )
                                    },
                                    onReply = { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                                    onUserClick = onUserClick,
                                    onOpenUrl = onOpenUrl,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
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
            selectedMethod = uiState.selectedMergeMethod,
            isMerging = uiState.isMerging,
            onSelectMethod = viewModel::selectMergeMethod,
            onDismiss = viewModel::dismissMergeSheet,
            onConfirmMerge = viewModel::confirmMerge,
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
}

@Composable
private fun PrDetailTopBar(
    repoFullName: String,
    prNumber: Int,
    effectiveState: PrState,
    hasChecks: Boolean,
    viewerCanMerge: Boolean,
    viewerCanClose: Boolean,
    isUpdatingState: Boolean,
    onBack: () -> Unit,
    onOpenDiff: () -> Unit,
    onOpenCommits: () -> Unit,
    onOpenMerge: () -> Unit,
    onTogglePrState: () -> Unit,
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

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = LitHubIcons.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(6.dp),
                    containerColor = extended.cardSurface,
                    border = BorderStroke(0.5.dp, extended.hairline),
                    shadowElevation = 4.dp,
                ) {
                DropdownMenuItem(
                    text = { Text("Open diff review") },
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenDiff()
                    },
                )
                DropdownMenuItem(
                    text = { Text("View commits") },
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.Commit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onOpenCommits()
                    },
                )
                if (hasChecks) {
                    DropdownMenuItem(
                        text = { Text("Toggle CI checks") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.CheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleChecks()
                        },
                    )
                }
                if (viewerCanMerge || viewerCanClose) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = extended.hairline,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                if (viewerCanMerge) {
                    DropdownMenuItem(
                        text = { Text("Merge pull request…") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.GitMerge,
                                contentDescription = null,
                                tint = extended.purple,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenMerge()
                        },
                    )
                }
                if (viewerCanClose) {
                    DropdownMenuItem(
                        text = {
                            val closing = effectiveState != PrState.CLOSED
                            Text(
                                text = if (closing) "Close pull request" else "Reopen pull request",
                                color = if (closing) extended.coral else extended.emerald,
                            )
                        },
                        enabled = !isUpdatingState,
                        leadingIcon = {
                            val closing = effectiveState != PrState.CLOSED
                            Icon(
                                imageVector = if (closing) LitHubIcons.Close else LitHubIcons.CheckCircleOutline,
                                contentDescription = null,
                                tint = if (closing) extended.coral else extended.emerald,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePrState()
                        },
                    )
                }
            }
        }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrHeaderBlock(
    pr: PullRequestDetail,
    effectiveState: PrState,
    reviewDecision: PrReviewAction?,
    onUserClick: (String) -> Unit,
    onOpenCommits: () -> Unit,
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
                        shape = RoundedCornerShape(4.dp),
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
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val prAvatarUrl = remember(pr.authorLogin, pr.authorAvatarUrl) {
                    pr.authorAvatarUrl.ifBlank { githubAvatarUrl(pr.authorLogin) }
                }
                LitHubAvatar(
                    avatarUrl = prAvatarUrl,
                    fallbackName = pr.authorLogin,
                    size = 22.dp,
                    onClick = { onUserClick(pr.authorLogin) },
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
                        withStyle(SpanStyle(color = extended.textTertiary)) {
                            append(if (relativeCreatedAt.isNotBlank()) " opened $relativeCreatedAt" else " opened")
                        }
                    },
                    style = LitHubMetaTextStyle,
                    modifier = Modifier.clickable { onUserClick(pr.authorLogin) },
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrChecksCard(
    summary: PrCheckSummary,
    checkRuns: List<PrCheckRunItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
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
            enter = expandVertically(expandSizeSpec) + fadeIn(expandFadeSpec),
            exit = shrinkVertically(expandSizeSpec) + fadeOut(expandFadeSpec),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = extended.hairline,
                )
                checkRuns.forEachIndexed { index, check ->
                    CheckRunRow(item = check)
                    if (index < checkRuns.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun CheckRunRow(item: PrCheckRunItem) {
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
        Text(
            text = item.duration,
            style = LitHubMetaTextStyle,
            color = if (item.status == CheckStatus.RUNNING) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrDescriptionCard(
    pr: PullRequestDetail,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            if (pr.body.isBlank()) {
                Text(
                    text = "No description provided.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.textTertiary,
                )
            } else {
                LitHubMarkdown(
                    markdown = pr.body,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                )
            }

            if (pr.labels.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pr.labels.forEach { label ->
                        FlatInlineTag(text = label)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ReactionBar(
                reactions = reactions,
                isReactedByUser = isReactedByUser,
                onToggleReaction = onToggleReaction,
                onReply = null,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun TimelineCommentCard(
    comment: TimelineComment,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
    onReply: () -> Unit,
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

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    LitHubAvatar(
                        avatarUrl = commentAvatarUrl,
                        fallbackName = comment.authorLogin,
                        size = 28.dp,
                        onClick = { onUserClick(comment.authorLogin) },
                    )
                    Text(
                        text = comment.authorLogin,
                        style = MaterialTheme.typography.titleSmall,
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
                }
                val metaText = listOfNotNull(
                    comment.authorRole.takeIf { it.isNotBlank() },
                    relativeTime.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LitHubMarkdown(
                markdown = comment.body,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )

            if (!comment.codeSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                HighlightedCodeSnippetBlock(code = comment.codeSnippet!!)
            }

            Spacer(modifier = Modifier.height(8.dp))

            ReactionBar(
                reactions = reactions,
                isReactedByUser = isReactedByUser,
                onToggleReaction = onToggleReaction,
                onReply = onReply,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun HighlightedCodeSnippetBlock(code: String) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val codeTheme = LocalCodeTheme.current
    val shape = RoundedCornerShape(6.dp)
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

    // Uses LitHubCodeBlock styling & horizontalScroll with syntax-highlighted AnnotatedString
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.codeWell)
            .border(0.5.dp, extended.hairline, shape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = highlighted,
            style = LitHubCodeTextStyle,
            color = defaultColor,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReactionBar(
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
    onReply: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    var pickerExpanded by remember { mutableStateOf(false) }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        reactions.forEach { (emoji, count) ->
            val selected = isReactedByUser(emoji)
            val chipBg by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    extended.subtlePill
                },
                animationSpec = colorSpec,
                label = "reactionBg_$emoji",
            )
            val chipTextColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                animationSpec = colorSpec,
                label = "reactionText_$emoji",
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Toggle $emoji reaction",
                    ) { onToggleReaction(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = chipBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = count.toString(),
                            style = LitHubMetaTextStyle,
                            color = chipTextColor,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Add reaction",
                ) { pickerExpanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = extended.subtlePill,
            ) {
                Icon(
                    imageVector = LitHubIcons.AddReaction,
                    contentDescription = "Add reaction",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                        .size(16.dp),
                )
            }
            DropdownMenu(
                expanded = pickerExpanded,
                onDismissRequest = { pickerExpanded = false },
                shape = RoundedCornerShape(6.dp),
                containerColor = extended.cardSurface,
                border = BorderStroke(0.5.dp, extended.hairline),
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuickReactionOptions.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    pickerExpanded = false
                                    onToggleReaction(emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 18.sp)
                        }
                    }
                }
            }
        }

        if (onReply != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(role = Role.Button, onClick = onReply)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrActionFloatingDock(
    additions: Int,
    deletions: Int,
    changedFilesCount: Int,
    viewerCanMerge: Boolean,
    viewerCanReview: Boolean,
    isViewerAuthor: Boolean,
    reviewDecision: PrReviewAction?,
    onCommentClick: () -> Unit,
    onFilesClick: () -> Unit,
    onReviewAction: (PrReviewAction) -> Unit,
    onOpenMergeSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var actionMenuExpanded by remember { mutableStateOf(false) }
    val fastEffectsColorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val buttonShape = RoundedCornerShape(6.dp)
    val showActionMenu = viewerCanMerge || viewerCanReview

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = extended.hairline,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: Quiet borderless input-style tap bar
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(buttonShape)
                        .background(extended.surfaceInset)
                        .clickable(role = Role.Button, onClick = onCommentClick)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Chat,
                        contentDescription = "Add a comment",
                        tint = extended.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Add a comment…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Middle: Subtle borderless Files diff stats button
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(buttonShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .clickable(role = Role.Button, onClick = onFilesClick)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (additions == 0 && deletions == 0) {
                        Text(
                            text = if (changedFilesCount > 0) "Files ($changedFilesCount)" else "Files",
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    } else {
                        Text(
                            text = "Files",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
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

                // Right: Permission-gated tonal Review / Merge action button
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

                    Box {
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(buttonShape)
                                .background(actionTint.copy(alpha = 0.14f))
                                .clickable(role = Role.Button, onClick = { actionMenuExpanded = true })
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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

                        DropdownMenu(
                            expanded = actionMenuExpanded,
                            onDismissRequest = { actionMenuExpanded = false },
                            shape = RoundedCornerShape(6.dp),
                            containerColor = extended.cardSurface,
                            border = BorderStroke(0.5.dp, extended.hairline),
                            shadowElevation = 4.dp,
                        ) {
                            if (viewerCanReview) {
                                DropdownMenuItem(
                                    text = { Text("Approve") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = LitHubIcons.CheckCircle,
                                            contentDescription = null,
                                            tint = extended.emerald,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        actionMenuExpanded = false
                                        onReviewAction(PrReviewAction.APPROVE)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Request Changes") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = LitHubIcons.EditNote,
                                            contentDescription = null,
                                            tint = extended.amber,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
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
                                DropdownMenuItem(
                                    text = { Text("Merge / Squash / Rebase…") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = LitHubIcons.GitMerge,
                                            contentDescription = null,
                                            tint = extended.purple,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickCommentBottomSheet(
    draft: String,
    replyToAuthor: String?,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (replyToAuthor != null) "Reply to @$replyToAuthor" else "Add comment",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = {
                    Text(
                        text = "Leave a calm, constructive review comment…",
                        color = MaterialTheme.colorScheme.outline,
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.hairline,
                    focusedContainerColor = extended.codeWell,
                    unfocusedContainerColor = extended.codeWell,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { onDraftChange(if (draft.isBlank()) "LGTM! " else "$draft LGTM!") },
                        shape = RoundedCornerShape(4.dp),
                        color = extended.subtlePill,
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                        shape = RoundedCornerShape(4.dp),
                        color = extended.subtlePill,
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onSubmit,
                        enabled = draft.isNotBlank(),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text("Post")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrMergeBottomSheet(
    prNumber: Int,
    selectedMethod: PrMergeMethod,
    isMerging: Boolean,
    onSelectMethod: (PrMergeMethod) -> Unit,
    onDismiss: () -> Unit,
    onConfirmMerge: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Merge Pull Request #$prNumber",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                PrMergeMethod.entries.forEachIndexed { index, method ->
                    val selected = method == selectedMethod
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMethod(method) }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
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
                    if (index < PrMergeMethod.entries.lastIndex) {
                        LitHubHairlineDivider(startIndent = 36.dp, endIndent = 4.dp)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onConfirmMerge,
                    enabled = !isMerging,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.purple,
                        contentColor = Color.White,
                    ),
                ) {
                    if (isMerging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Text(selectedMethod.label)
                    }
                }
            }
        }
    }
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (commits.isEmpty()) "Commits" else "Commits (${commits.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            when {
                isLoading -> {
                    FlatDetailSkeleton(sectionCount = 3)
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
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        item(key = "commits-top-divider") {
                            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                        }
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
                                        .padding(horizontal = 4.dp, vertical = 12.dp),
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
                                        shape = RoundedCornerShape(4.dp),
                                        color = extended.surfaceInset,
                                    ) {
                                        Text(
                                            text = commit.shortSha.ifBlank { commit.sha.take(7) },
                                            style = LitHubMonoMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                if (index < commits.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 42.dp, endIndent = 4.dp)
                                }
                            }
                        }
                        item(key = "commits-bottom-divider") {
                            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                        }
                    }
                }
            }
        }
    }
}
