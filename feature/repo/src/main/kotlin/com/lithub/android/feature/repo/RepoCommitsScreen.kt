package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubCommentErrorCard
import com.lithub.android.core.designsystem.component.LitHubCommentLoadingCard
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLineType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.util.Locale

// --- 5. Commits History & Commit Detail / Unified Diff Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoCommitsScreen(
    activeBranch: String,
    state: RepoCommitsSheetState,
    onRetryCommits: () -> Unit,
    onLoadMore: () -> Unit = {},
    onSelectCommit: (String) -> Unit,
    onCloseCommitDetail: () -> Unit,
    onRetryCommitDetail: () -> Unit,
    onCopySha: (String) -> Unit,
    onOpenCommitInBrowser: (String) -> Unit = {},
    onOpenBranchSwitcher: (() -> Unit)? = null,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
    isDirectCommitDetail: Boolean = false,
    owner: String = "",
    repoName: String = "",
    repoViewModel: RepoViewModel = hiltViewModel(),
    powerViewModel: RepoCodePowerViewModel = hiltViewModel(),
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val selectedSha = state.selectedCommitSha
    val repoUiState by repoViewModel.uiState.collectAsStateWithLifecycle()
    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
    val resolvedOwner = owner.ifBlank { repoUiState.repo?.owner.orEmpty() }
    val resolvedRepo = repoName.ifBlank { repoUiState.repo?.name.orEmpty() }
    val handleBack: () -> Unit = {
        if (selectedSha != null) onCloseCommitDetail() else onDismiss()
    }

    LaunchedEffect(resolvedOwner, resolvedRepo, selectedSha) {
        if (selectedSha != null && resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()) {
            powerViewModel.loadCommitComments(
                owner = resolvedOwner,
                repo = resolvedRepo,
                sha = selectedSha,
            )
        }
    }

    val zenMode = LitHubTheme.zenMode
    val detailListState = rememberLazyListState()
    val commitsListState = rememberLazyListState()
    val activeListState = if (selectedSha != null) detailListState else commitsListState
    val scrollChromeState = rememberZenScrollChromeState(
        enabled = zenMode.isImmersiveReadingActive,
    )
    SyncZenChromeAtTop(listState = activeListState, chromeState = scrollChromeState)
    val isAtBottom by remember(detailListState) {
        derivedStateOf { !detailListState.canScrollForward }
    }
    val hideTopChrome = zenMode.isImmersiveReadingActive && !scrollChromeState.isChromeVisible
    val hideBottomChrome = zenMode.isImmersiveReadingActive &&
        powerState.commitCommentDraft.isBlank() &&
        !scrollChromeState.isChromeVisible &&
        !isAtBottom
    val canComment = selectedSha != null && resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()
    val composerFocusRequester = remember(selectedSha) { FocusRequester() }

    LaunchedEffect(zenMode.isImmersiveReadingActive, selectedSha) {
        if (!zenMode.isImmersiveReadingActive) {
            scrollChromeState.show()
        } else {
            scrollChromeState.show()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollChromeState.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ZenAutoHideHeader(state = scrollChromeState) {
                Box(modifier = Modifier.statusBarsPadding()) {
                    LitHubTopAppBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = handleBack) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = if (selectedSha != null && !isDirectCommitDetail && state.returnSubpage == null) {
                                        "Back to commits"
                                    } else {
                                        "Back"
                                    },
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            if (selectedSha != null) {
                                Column {
                                    Text(
                                        text = "Commit ${selectedSha.take(7)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val detail = state.commitDetail
                                    if (detail != null) {
                                        Text(
                                            text = "${detail.files.size} ${if (detail.files.size == 1) "file" else "files"} changed",
                                            style = LitHubMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Commits",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        actions = {
                            if (selectedSha != null) {
                                if (resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            onOpenCommitInBrowser(
                                                "https://github.com/$resolvedOwner/$resolvedRepo/commit/$selectedSha",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.OpenInNew,
                                            contentDescription = "Open commit in browser",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(onClick = { onCopySha(selectedSha) }) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = "Copy SHA",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                val canSwitchBranch = onOpenBranchSwitcher != null && activeBranch.isNotBlank()
                                Row(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(LitHubControlShape)
                                        .then(
                                            if (onOpenBranchSwitcher != null && activeBranch.isNotBlank()) {
                                                Modifier.clickable(
                                                    role = Role.Button,
                                                    onClickLabel = "Switch branch or tag",
                                                    onClick = onOpenBranchSwitcher,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.AccountTree,
                                        contentDescription = null,
                                        tint = if (canSwitchBranch) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = activeBranch,
                                        style = LitHubMonoMetaTextStyle,
                                        color = if (canSwitchBranch) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 140.dp),
                                    )
                                    if (canSwitchBranch) {
                                        Icon(
                                            imageVector = LitHubIcons.KeyboardArrowDown,
                                            contentDescription = "Switch branch or tag",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = canComment && !hideBottomChrome,
                enter = LitHubMotion.bottomBarEnter(),
                exit = LitHubMotion.bottomBarExit(),
            ) {
                LitHubCommentComposerBar(
                    draft = powerState.commitCommentDraft,
                    isPosting = powerState.isPostingCommitComment,
                    errorMessage = powerState.commitCommentError,
                    focusRequester = composerFocusRequester,
                    docked = true,
                    applyBottomInsets = true,
                    maxLines = 15,
                    surfaceColor = LitHubTheme.extendedColors.codeWell,
                    onDraftChange = powerViewModel::updateCommitCommentDraft,
                    onSubmit = {
                        selectedSha?.let { sha ->
                            powerViewModel.submitCommitComment(
                                owner = resolvedOwner,
                                repo = resolvedRepo,
                                sha = sha,
                            )
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (hideTopChrome) Modifier.statusBarsPadding() else Modifier),
        ) {
            if (selectedSha != null) {
                val baseWebUrl = remember(resolvedOwner, resolvedRepo) {
                    if (canComment) "https://github.com/$resolvedOwner/$resolvedRepo" else null
                }
                CommitDetailDiffView(
                    sha = selectedSha,
                    detail = state.commitDetail,
                    isLoading = state.isLoadingDetail,
                    errorMessage = state.detailErrorMessage,
                    onRetry = onRetryCommitDetail,
                    onUserClick = onUserClick,
                    comments = powerState.commitComments,
                    isLoadingComments = powerState.isLoadingCommitComments,
                    commentsError = powerState.commitCommentsError,
                    onRetryComments = {
                        powerViewModel.loadCommitComments(
                            owner = resolvedOwner,
                            repo = resolvedRepo,
                            sha = selectedSha,
                            force = true,
                        )
                    },
                    onFocusComposer = if (canComment) {
                        { composerFocusRequester.requestFocus() }
                    } else {
                        null
                    },
                    baseWebUrl = baseWebUrl,
                    bottomPadding = 24.dp,
                    listState = detailListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                when {
                    state.isLoading -> LitHubListSkeleton(itemCount = 7)
                    state.errorMessage != null -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            message = state.errorMessage,
                            onRetry = onRetryCommits,
                        )
                    }
                    state.commits.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = "No commits found",
                            subtitle = "No commits were returned for $activeBranch.",
                            icon = LitHubIcons.Commit,
                        )
                    }
                    else -> {
                        LaunchedEffect(
                            commitsListState,
                            state.commits.size,
                            state.hasMore,
                            state.isLoading,
                            state.isLoadingMore,
                        ) {
                            if (!state.hasMore || state.isLoading || state.isLoadingMore || state.commits.isEmpty()) {
                                return@LaunchedEffect
                            }
                            snapshotFlow {
                                val lastVisible = commitsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                lastVisible >= (state.commits.size - 4).coerceAtLeast(0)
                            }
                                .distinctUntilChanged()
                                .collect { nearBottom ->
                                    if (nearBottom) {
                                        onLoadMore()
                                    }
                                }
                        }
                        LazyColumn(
                            state = commitsListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                        ) {
                            itemsIndexed(
                                items = state.commits,
                                key = { _, commit -> commit.sha },
                                contentType = { _, _ -> "commit_row" },
                            ) { index, commit ->
                                CommitHistoryRow(
                                    commit = commit,
                                    onClick = { onSelectCommit(commit.sha) },
                                    onAuthorClick = {
                                        val login = commit.authorLogin.ifBlank { commit.authorName }
                                        if (login.isNotBlank()) onUserClick(login)
                                    },
                                )
                                if (index < state.commits.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                            if (state.isLoadingMore) {
                                item(key = "commits_loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                                text = "Loading more…",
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
    }
}

@Composable
private fun CommitHistoryRow(
    commit: CommitSummary,
    onClick: () -> Unit,
    onAuthorClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val displayAuthor = commit.authorLogin.ifBlank { commit.authorName }
    val relativeTime = remember(commit.authoredAt) { formatRelativeTime(commit.authoredAt) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = commit.authorAvatarUrl,
            fallbackName = displayAuthor.ifBlank { "?" },
            size = 30.dp,
            onClick = if (commit.authorLogin.isNotBlank()) onAuthorClick else null,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = commit.messageHeadline.ifBlank { "(no commit message)" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (displayAuthor.isNotBlank()) {
                    Text(
                        text = displayAuthor,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(
                                if (commit.authorLogin.isNotBlank()) {
                                    Modifier.clickable(onClick = onAuthorClick)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(LitHubControlShape)
                        .background(Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = commit.shortSha.ifBlank { commit.sha.take(7) },
                        style = LitHubInlineCodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitDetailDiffView(
    sha: String,
    detail: CommitDetail?,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    comments: ImmutableList<CommitCommentItem>,
    isLoadingComments: Boolean,
    commentsError: String?,
    onRetryComments: () -> Unit,
    onFocusComposer: (() -> Unit)?,
    baseWebUrl: String?,
    bottomPadding: androidx.compose.ui.unit.Dp,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val uriHandler = LocalUriHandler.current

    when {
        isLoading -> LitHubListSkeleton(itemCount = 6)
        errorMessage != null -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            LitHubErrorState(message = errorMessage, onRetry = onRetry)
        }
        detail == null -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            LitHubEmptyState(
                title = "Commit unavailable",
                subtitle = "Unable to load diff details for ${sha.take(7)}.",
                icon = LitHubIcons.Commit,
            )
        }
        else -> {
            LazyColumn(
                state = listState,
                modifier = modifier,
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                item(key = "commit_header") {
                    val summary = detail.summary
                    val displayAuthor = summary.authorLogin.ifBlank { summary.authorName }
                    val relativeTime = remember(summary.authoredAt) { formatRelativeTime(summary.authoredAt) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = summary.messageHeadline,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (summary.messageBody.isNotBlank()) {
                            Text(
                                text = summary.messageBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LitHubAvatar(
                                avatarUrl = summary.authorAvatarUrl,
                                fallbackName = displayAuthor.ifBlank { "?" },
                                size = 22.dp,
                                onClick = if (summary.authorLogin.isNotBlank()) {
                                    { onUserClick(summary.authorLogin) }
                                } else {
                                    null
                                },
                            )
                            Text(
                                text = listOf(displayAuthor, relativeTime)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "+${detail.additions}",
                                style = LitHubNumericTextStyle,
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${detail.deletions}",
                                style = LitHubNumericTextStyle,
                                color = extended.coral,
                            )
                        }
                    }
                }

                if (detail.files.isEmpty()) {
                    item(key = "no_diff_files") {
                        Box(modifier = Modifier.padding(16.dp)) {
                            LitHubEmptyState(
                                title = "No file diffs available",
                                subtitle = "This commit may be empty or too large for inline patches.",
                                icon = LitHubIcons.Description,
                            )
                        }
                    }
                } else {
                    detail.files.forEach { diffFile ->
                        item(
                            key = "diff_header_${diffFile.path}",
                            contentType = "diff_file_header",
                        ) {
                            CommitDiffFileHeader(diffFile = diffFile)
                        }
                        if (diffFile.hunks.isNotEmpty()) {
                            itemsIndexed(
                                items = diffFile.hunks,
                                key = { hunkIndex, _ -> "diff_hunk_${diffFile.path}_$hunkIndex" },
                                contentType = { _, _ -> "diff_hunk" },
                            ) { hunkIndex, hunk ->
                                val inferredLanguage = remember(diffFile.path) {
                                    LitHubSyntaxHighlighter.inferLanguage(diffFile.path)
                                }
                                val codeTheme = LocalCodeTheme.current
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(extended.codeWell),
                                ) {
                                    CommitDiffHunkBlock(
                                        hunk = hunk,
                                        inferredLanguage = inferredLanguage,
                                        isDark = extended.isDark,
                                        codeTheme = codeTheme,
                                    )
                                }
                            }
                        }
                    }
                }

                // Commit comments section
                item(key = "commit_comments_header") {
                    LitHubCommentSectionHeader(
                        title = "Comments",
                        count = comments.size,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
                    )
                }

                when {
                    isLoadingComments && comments.isEmpty() -> {
                        item(key = "commit_comments_loading") {
                            LitHubCommentLoadingCard()
                        }
                    }
                    commentsError != null && comments.isEmpty() -> {
                        item(key = "commit_comments_error") {
                            LitHubCommentErrorCard(
                                message = commentsError,
                                onRetry = onRetryComments,
                            )
                        }
                    }
                    comments.isEmpty() -> {
                        item(key = "commit_comments_empty") {
                            LitHubCommentEmptyCard(
                                title = "No comments",
                                subtitle = null,
                                onClick = onFocusComposer,
                            )
                        }
                    }
                    else -> {
                        itemsIndexed(
                            items = comments,
                            key = { _, comment -> "commit_comment_${comment.id}" },
                            contentType = { _, _ -> "commit_comment" },
                        ) { index, comment ->
                            if (index > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            CommitCommentRow(
                                comment = comment,
                                baseWebUrl = baseWebUrl,
                                onUserClick = onUserClick,
                                onLinkClick = { url ->
                                    runCatching { uriHandler.openUri(url) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val DIFF_HUNK_INITIAL_MAX_LINES = 200

@Composable
private fun CommitDiffFileHeader(diffFile: DiffFile) {
    val extended = LitHubTheme.extendedColors
    val (badgeLabel, badgeContainer, badgeContent) = when (diffFile.status.lowercase(Locale.US)) {
        "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
        "removed", "deleted" -> Triple("D", extended.coralContainer, extended.coral)
        "renamed" -> Triple("R", extended.amberContainer, extended.amber)
        else -> Triple("M", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(LitHubControlShape)
                    .background(badgeContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeLabel,
                    style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = badgeContent,
                )
            }
            Text(
                text = diffFile.path,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (diffFile.additions > 0) {
                Text(
                    text = "+${diffFile.additions}",
                    style = LitHubMonoMetaTextStyle,
                    color = extended.emerald,
                )
            }
            if (diffFile.deletions > 0) {
                Text(
                    text = "-${diffFile.deletions}",
                    style = LitHubMonoMetaTextStyle,
                    color = extended.coral,
                )
            }
        }
    }
}

@Composable
private fun CommitDiffHunkBlock(
    hunk: DiffHunk,
    inferredLanguage: String,
    isDark: Boolean,
    codeTheme: CodeTheme,
) {
    val extended = LitHubTheme.extendedColors
    var showAllLines by remember(hunk) { mutableStateOf(false) }
    val hasMoreLines = !showAllLines && hunk.lines.size > DIFF_HUNK_INITIAL_MAX_LINES
    val visibleLines = remember(hunk.lines, showAllLines) {
        if (showAllLines || hunk.lines.size <= DIFF_HUNK_INITIAL_MAX_LINES) {
            hunk.lines
        } else {
            hunk.lines.take(DIFF_HUNK_INITIAL_MAX_LINES)
        }
    }
    val normalizedLines = remember(visibleLines) {
        visibleLines.map {
            it.content
                .replace("\t", "    ")
                .replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ')
        }
    }
    val joinedCode = remember(normalizedLines) { normalizedLines.joinToString("\n") }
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
    val highlightedLines by produceState(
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

    if (hunk.header.isNotBlank()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = hunk.header,
                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val minContentWidth = maxWidth
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val codeTextStyle = remember { LitHubCodeTextStyle.copy(fontSize = 12.sp) }
        val lineNumTextStyle = remember { LitHubCodeTextStyle.copy(fontSize = 11.sp) }
        val measuredContentWidth = remember(visibleLines, textMeasurer, density, minContentWidth) {
            val widestText = visibleLines.maxByOrNull { line ->
                var weight = 0
                val s = line.content
                for (i in s.indices) {
                    weight += if (s[i].code > 0x7F) 2 else 1
                }
                weight
            }?.content.orEmpty()
            val gutterPx = textMeasurer.measure(AnnotatedString("00000000"), style = lineNumTextStyle).size.width +
                textMeasurer.measure(AnnotatedString("+"), style = codeTextStyle).size.width
            val textPx = if (widestText.isEmpty()) {
                0
            } else {
                textMeasurer.measure(AnnotatedString(widestText), style = codeTextStyle, softWrap = false).size.width
            }
            val totalDp = with(density) { (gutterPx + textPx).toDp() } + 36.dp
            maxOf(minContentWidth, totalDp)
        }
        LitHubFreePanInlineCodeViewport(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.width(measuredContentWidth),
            ) {
                visibleLines.forEachIndexed { index, line ->
                    val rowBg = when (line.type) {
                        DiffLineType.ADD -> extended.diffAddBackground
                        DiffLineType.DELETE -> extended.diffDeleteBackground
                        DiffLineType.CONTEXT -> Color.Transparent
                    }
                    val prefix = when (line.type) {
                        DiffLineType.ADD -> "+"
                        DiffLineType.DELETE -> "-"
                        DiffLineType.CONTEXT -> " "
                    }
                    val prefixColor = when (line.type) {
                        DiffLineType.ADD -> extended.emerald
                        DiffLineType.DELETE -> extended.coral
                        DiffLineType.CONTEXT -> extended.textTertiary
                    }
                    val highlightedLine = highlightedLines.getOrElse(index) { plainLines[index] }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 8.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = line.oldLineNumber?.toString()?.padStart(4) ?: "    ",
                            style = LitHubCodeTextStyle.copy(fontSize = 11.sp),
                            color = extended.textTertiary,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = line.newLineNumber?.toString()?.padStart(4) ?: "    ",
                            style = LitHubCodeTextStyle.copy(fontSize = 11.sp),
                            color = extended.textTertiary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = prefix,
                            style = LitHubCodeTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = prefixColor,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = highlightedLine,
                            style = LitHubCodeTextStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
    if (hasMoreLines) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extended.codeWell)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Showing first $DIFF_HUNK_INITIAL_MAX_LINES of ${hunk.lines.size} lines",
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { showAllLines = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "Show all ${hunk.lines.size} lines",
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                )
            }
        }
    }
}


@Composable
private fun CommitCommentRow(
    comment: CommitCommentItem,
    baseWebUrl: String?,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(comment.createdAt) { formatRelativeTime(comment.createdAt) }
    val author = comment.authorLogin.ifBlank { "ghost" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = comment.authorAvatarUrl,
                    fallbackName = author,
                    size = 26.dp,
                    onClick = if (comment.authorLogin.isNotBlank()) {
                        { onUserClick(comment.authorLogin) }
                    } else {
                        null
                    },
                )
                Text(
                    text = author,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(
                            if (comment.authorLogin.isNotBlank()) {
                                Modifier.clickable { onUserClick(comment.authorLogin) }
                            } else {
                                Modifier
                            },
                        ),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }

            if (!comment.path.isNullOrBlank()) {
                val commentLine = comment.line
                val locationLabel = buildString {
                    append(comment.path)
                    if (commentLine != null && commentLine > 0) {
                        append(":L$commentLine")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Code,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = locationLabel,
                        style = LitHubMonoMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LitHubMarkdown(
                markdown = comment.body,
                baseWebUrl = baseWebUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
    }
    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
}
