package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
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
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.TimelineComment

private data class ReactionSpec(
    val apiContent: String,
    val emoji: String,
)

private val IssueReactionSpecs = listOf(
    ReactionSpec("+1", "👍"),
    ReactionSpec("heart", "❤️"),
    ReactionSpec("hooray", "🎉"),
    ReactionSpec("rocket", "🚀"),
    ReactionSpec("eyes", "👀"),
)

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
    modifier: Modifier = Modifier,
    viewModel: IssueDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(owner, repo, issueNumber) {
        viewModel.bind(owner, repo, issueNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    val snackbarHostState = remember { SnackbarHostState() }
    val commentFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var isExplicitImmersive by rememberSaveable(owner, repo, issueNumber) { mutableStateOf(false) }
    val scrollChromeState = rememberZenScrollChromeState(
        enabled = zenMode.isImmersiveReadingActive,
    )
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive
    val hideTopChrome = zenMode.isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible)
    val hideBottomChrome = zenMode.isImmersiveReadingActive &&
        uiState.commentDraft.isBlank() &&
        (isExplicitImmersive || !scrollChromeState.isChromeVisible)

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
                    showImmersiveToggle = zenMode.isImmersiveReadingActive,
                    onEnterImmersive = { isExplicitImmersive = true },
                    onBack = onBack,
                    onRepoClick = { onRepoClick(owner, repo) },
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
                    onDraftChange = viewModel::updateCommentDraft,
                    onSend = viewModel::postComment,
                )
            }
        },
    ) { innerPadding ->
        LitHubPullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .then(if (hideTopChrome) Modifier.statusBarsPadding() else Modifier)
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            when {
                uiState.isLoading && uiState.issue == null -> {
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
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            bottom = innerPadding.calculateBottomPadding() + 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        item(key = "issue-header") {
                            IssueHeaderCard(
                                issue = issue,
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

                        item(key = "issue-body-reactions", contentType = "issue_reactions") {
                            IssueBodyReactionsFooter(
                                reactionCounts = uiState.reactionCounts,
                                userReactedContents = uiState.userReactedContents,
                                onReact = viewModel::addReaction,
                            )
                        }

                        item(key = "issue-comments-header") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                LitHubSectionHeader(
                                    title = if (issue.comments.isEmpty()) {
                                        "Discussion"
                                    } else {
                                        "Discussion (${issue.comments.size})"
                                    },
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = extended.hairline,
                                )
                            }
                        }

                        if (issue.comments.isEmpty()) {
                            item(key = "issue-no-comments") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                ) {
                                    Text(
                                        text = "No comments yet. Start the conversation below.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            items(
                                items = issue.comments,
                                key = { it.id },
                                contentType = { "issue_comment" },
                            ) { comment ->
                                val canEditOrDelete = comment.databaseId > 0L &&
                                    comment.authorLogin.equals(uiState.currentUserLogin, ignoreCase = true)
                                IssueCommentCard(
                                    comment = comment,
                                    canEditOrDelete = canEditOrDelete,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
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
    showImmersiveToggle: Boolean = false,
    onEnterImmersive: () -> Unit = {},
    onBack: () -> Unit,
    onRepoClick: () -> Unit,
    onEditClick: () -> Unit,
    onToggleStateClick: () -> Unit,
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
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    .clip(LitHubControlShape)
                    .clickable(onClick = onRepoClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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
                IconButton(onClick = onEnterImmersive) {
                    Icon(
                        imageVector = LitHubIcons.Zen,
                        contentDescription = "Immersive reading",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (hasIssue) {
                FlatStatusTag(
                    label = if (isOpen) "Open" else "Closed",
                    tone = if (isOpen) LitHubStatusTone.OPEN else LitHubStatusTone.CLOSED,
                    modifier = Modifier.height(24.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.IssueOpened,
                            contentDescription = null,
                            tint = if (isOpen) extended.emerald else extended.coral,
                            modifier = Modifier.size(13.dp),
                        )
                    },
                )

                if (viewerCanEdit) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = LitHubIcons.MoreVert,
                                contentDescription = "Issue actions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        LitHubDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            offset = DpOffset((-12).dp, 4.dp),
                        ) {
                            LitHubDropdownMenuItem(
                                text = "Edit Issue",
                                leadingIcon = LitHubIcons.Edit,
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                },
                            )
                            LitHubDropdownMenuItem(
                                text = if (isOpen) "Close Issue" else "Reopen Issue",
                                leadingIcon = if (isOpen) LitHubIcons.Close else LitHubIcons.CheckCircleOutline,
                                destructive = isOpen,
                                enabled = !isUpdatingState,
                                onClick = {
                                    menuExpanded = false
                                    onToggleStateClick()
                                },
                            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueHeaderCard(
    issue: IssueDetail,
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
        ) {
            Text(
                text = issue.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = avatarUrl,
                    fallbackName = issue.author,
                    size = 28.dp,
                    onClick = { onUserClick(issue.author) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = issue.author,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onUserClick(issue.author) },
                    )
                    val openedText = listOfNotNull(
                        "Opened",
                        relativeTime.takeIf { it.isNotBlank() },
                    ).joinToString(" ")
                    Text(
                        text = openedText,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }
            }

            if (issue.labels.isNotEmpty() || issue.assignees.isNotEmpty() || !issue.milestone.isNullOrBlank() || issue.viewerCanEdit) {
                Spacer(modifier = Modifier.height(12.dp))
                TriageMetadataSection(
                    labels = issue.labels,
                    assignees = issue.assignees,
                    milestone = issue.milestone,
                    canTriage = issue.viewerCanEdit,
                    onUserClick = onUserClick,
                    onEditTriage = onEditTriage,
                )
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
private fun IssueBodyReactionsFooter(
    reactionCounts: Map<String, Int>,
    userReactedContents: Set<String>,
    onReact: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 16.dp),
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IssueReactionSpecs.forEach { spec ->
                    val count = reactionCounts[spec.apiContent] ?: reactionCounts[spec.emoji] ?: 0
                    val reacted = spec.apiContent in userReactedContents
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "React with ${spec.emoji}",
                            ) { onReact(spec.apiContent) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = LitHubControlShape,
                            color = if (reacted) MaterialTheme.colorScheme.primaryContainer else extended.surfaceInset,
                        ) {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 30.dp)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(text = spec.emoji, fontSize = 13.sp)
                                if (count > 0) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = if (reacted) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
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
private fun IssueCommentCard(
    comment: TimelineComment,
    canEditOrDelete: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onReplyClick: () -> Unit,
    onQuoteReplyClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleReaction: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(comment.createdAtRelative) { formatRelativeTime(comment.createdAtRelative) }
    val commentAvatarUrl = remember(comment.authorLogin, comment.authorAvatarUrl) {
        comment.authorAvatarUrl.ifBlank { githubAvatarUrl(comment.authorLogin) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = commentAvatarUrl,
                    fallbackName = comment.authorLogin,
                    size = 28.dp,
                    onClick = { onUserClick(comment.authorLogin) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        if (comment.authorRole.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(LitHubControlShape)
                                    .background(extended.surfaceInset)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = comment.authorRole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (relativeTime.isNotBlank()) {
                        Text(
                            text = relativeTime,
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                        )
                    }
                }

                CommentOverflowMenu(
                    canEditOrDelete = canEditOrDelete,
                    onQuoteReply = onQuoteReplyClick,
                    onEdit = onEditClick,
                    onDelete = onDeleteClick,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            CollapsibleLitHubMarkdown(
                markdown = comment.body,
                stateKey = "issue-comment-${comment.id}",
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                contentHorizontalPadding = 16.dp,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                CommentReactionBar(
                    reactions = comment.reactions,
                    viewerReactions = comment.viewerReactions,
                    onToggleReaction = onToggleReaction,
                    onReply = onReplyClick,
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun IssueFloatingCommentBar(
    draft: String,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val controlShape = LitHubControlShape

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = extended.hairline,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LitHubOutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    placeholder = {
                        Text(
                            text = "Write a comment…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textTertiary,
                        )
                    },
                    maxLines = 4,
                    shape = controlShape,
                    textStyle = MaterialTheme.typography.bodyMedium,
                )

                Button(
                    onClick = onSend,
                    enabled = draft.isNotBlank() && !isPosting,
                    shape = controlShape,
                    modifier = Modifier.height(38.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (isPosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = "Send",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isSaving) onDismiss() },
        showScrim = false,
        maxScaleDelta = 0.06f,
        maxShiftDp = 18.dp,
        maxCornerRadius = 24.dp,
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
                            IconButton(onClick = onDismiss, enabled = !isSaving) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = "Edit Issue",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        actions = {
                            Button(
                                onClick = onSave,
                                enabled = titleDraft.isNotBlank() && !isSaving,
                                shape = LitHubControlShape,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .height(34.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Text(
                                        text = "Save",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        },
                    )
                    LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
