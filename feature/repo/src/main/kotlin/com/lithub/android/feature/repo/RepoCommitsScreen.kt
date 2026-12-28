package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubCommentErrorCard
import com.lithub.android.core.designsystem.component.LitHubCommentLoadingCard
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.SavedReply
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import com.lithub.android.core.designsystem.R as DesignSystemR

// --- 5. Commits History & Commit Detail / Unified Diff Sheet ---

@Composable
private fun CommitCommentComposerBottomBar(
    draftFlow: StateFlow<String>,
    isPosting: Boolean,
    errorMessage: String?,
    focusRequester: FocusRequester,
    savedReplies: List<SavedReply>,
    onOpenSavedRepliesSettings: (() -> Unit)?,
    suggestions: List<ComposerSuggestion>,
    isLoadingSuggestions: Boolean,
    onTriggerChanged: (ComposerTriggerToken?) -> Unit,
    baseWebUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val draft by draftFlow.collectAsStateWithLifecycle()
    LitHubCommentComposerBar(
        draft = draft,
        isPosting = isPosting,
        errorMessage = errorMessage,
        focusRequester = focusRequester,
        docked = true,
        applyBottomInsets = true,
        maxLines = 15,
        surfaceColor = LitHubTheme.extendedColors.codeWell,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        baseWebUrl = baseWebUrl,
        onLinkClick = onLinkClick,
        onUserClick = onUserClick,
        onDraftChange = onDraftChange,
        onSubmit = onSubmit,
    )
}

@Composable
internal fun RepoCommitsScreen(
    activeBranch: String,
    state: RepoCommitsSheetState,
    onRetryCommits: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit = {},
    onSelectCommit: (String) -> Unit,
    onCloseCommitDetail: () -> Unit,
    onRetryCommitDetail: () -> Unit,
    onCopySha: (String) -> Unit,
    onCopyCommitUrl: (String) -> Unit,
    onOpenCommitInBrowser: (String) -> Unit = {},
    onOpenUrl: ((String) -> Unit)? = null,
    onOpenBranchSwitcher: (() -> Unit)? = null,
    onOpenCompare: (() -> Unit)? = null,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenSavedReplies: (() -> Unit)? = null,
    isDirectCommitDetail: Boolean = false,
    owner: String = "",
    repoName: String = "",
    repoViewModel: RepoViewModel = hiltViewModel(),
    powerViewModel: RepoCodePowerViewModel = hiltViewModel(),
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val selectedSha = state.selectedCommitSha
    val repoIdentity by repoViewModel.repoIdentity.collectAsStateWithLifecycle()
    val savedReplies by repoViewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by repoViewModel.composerAutocomplete.collectAsStateWithLifecycle()
    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
    val hasCommitCommentDraft by powerViewModel.hasCommitCommentDraft.collectAsStateWithLifecycle()
    val resolvedOwner = owner.ifBlank { repoIdentity?.owner.orEmpty() }
    val resolvedRepo = repoName.ifBlank { repoIdentity?.name.orEmpty() }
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
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive,
        )
    SyncZenChromeAtTop(listState = activeListState, chromeState = scrollChromeState)
    val isAtBottom by remember(detailListState) {
        derivedStateOf { !detailListState.canScrollForward }
    }
    val hideTopChrome = zenMode.isImmersiveReadingActive && !scrollChromeState.isChromeVisible
    val hideBottomChrome =
        zenMode.isImmersiveReadingActive &&
            !hasCommitCommentDraft &&
            !scrollChromeState.isChromeVisible &&
            !isAtBottom
    val canComment = selectedSha != null && resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()
    val commitBaseWebUrl =
        remember(resolvedOwner, resolvedRepo, selectedSha) {
            if (selectedSha != null && resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()) {
                GitHubUrlBuilder.blobBaseUrl(resolvedOwner, resolvedRepo, selectedSha)
            } else {
                null
            }
        }
    val composerFocusRequester = remember(selectedSha) { FocusRequester() }

    LaunchedEffect(zenMode.isImmersiveReadingActive, selectedSha) {
        if (!zenMode.isImmersiveReadingActive) {
            scrollChromeState.show()
        } else {
            scrollChromeState.show()
        }
    }

    RepoSubpageScaffold(
        isRefreshing = state.isRefreshing,
        onRefresh = {
            onRefresh()
            if (selectedSha != null && canComment) {
                powerViewModel.loadCommitComments(
                    owner = resolvedOwner,
                    repo = resolvedRepo,
                    sha = selectedSha,
                    force = true,
                )
            }
        },
        modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
        contentModifier =
            if (hideTopChrome) {
                Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
            } else {
                Modifier
            },
        topBar = {
            ZenAutoHideHeader(state = scrollChromeState) {
                Box(modifier = Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())) {
                    // Enclosing Box already applies defaultLitHubTopAppBarWindowInsets().
                    @Suppress("LitHubDesignSystemGuardrail")
                    LitHubTopAppBar(
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = handleBack) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription =
                                        stringResource(
                                            if (selectedSha != null &&
                                                !isDirectCommitDetail &&
                                                state.returnSubpage == null
                                            ) {
                                                R.string.repo_commits_back_to_commits_cd
                                            } else {
                                                R.string.repo_back_cd
                                            },
                                        ),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            if (selectedSha != null) {
                                Column {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.repo_commits_commit_sha_title,
                                                selectedSha.take(7),
                                            ),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val detail = state.commitDetail
                                    if (detail != null) {
                                        Text(
                                            text =
                                                pluralStringResource(
                                                    R.plurals.repo_commits_files_changed,
                                                    detail.files.size,
                                                    detail.files.size,
                                                ),
                                            style = LitHubMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.repo_commits_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        actions = {
                            if (selectedSha != null) {
                                val context = LocalContext.current
                                val webBaseUrl = LocalGitHubWebBaseUrl.current
                                val commitUrl =
                                    if (resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()) {
                                        val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
                                        "$base/$resolvedOwner/$resolvedRepo/commit/$selectedSha"
                                    } else {
                                        ""
                                    }
                                val shareTitle =
                                    stringResource(
                                        DesignSystemR.string.designsystem_share_chooser_title,
                                        selectedSha.take(7),
                                    )
                                var overflowExpanded by remember(selectedSha) { mutableStateOf(false) }
                                if (commitUrl.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            shareTextUrl(
                                                context = context,
                                                url = commitUrl,
                                                title = shareTitle,
                                                subject = "$resolvedOwner/$resolvedRepo@${selectedSha.take(7)}",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Share,
                                            contentDescription =
                                                stringResource(
                                                    DesignSystemR.string.designsystem_action_share,
                                                ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Box {
                                    IconButton(onClick = { overflowExpanded = true }) {
                                        Icon(
                                            imageVector = LitHubIcons.MoreVert,
                                            contentDescription =
                                                stringResource(
                                                    DesignSystemR.string.designsystem_action_more_options,
                                                ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    LitHubDropdownMenu(
                                        expanded = overflowExpanded,
                                        onDismissRequest = { overflowExpanded = false },
                                        offset = DpOffset((-12).dp, 4.dp),
                                    ) {
                                        if (commitUrl.isNotBlank()) {
                                            LitHubDropdownMenuItem(
                                                text =
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_copy_url,
                                                    ),
                                                leadingIcon = LitHubIcons.ContentCopy,
                                                onClick = {
                                                    overflowExpanded = false
                                                    onCopyCommitUrl(commitUrl)
                                                },
                                            )
                                            LitHubDropdownMenuItem(
                                                text =
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_open_in_browser,
                                                    ),
                                                leadingIcon = LitHubIcons.OpenInNew,
                                                onClick = {
                                                    overflowExpanded = false
                                                    onOpenCommitInBrowser(commitUrl)
                                                },
                                            )
                                        }
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.repo_commits_copy_sha),
                                            leadingIcon = LitHubIcons.ContentCopy,
                                            onClick = {
                                                overflowExpanded = false
                                                onCopySha(selectedSha)
                                            },
                                        )
                                    }
                                }
                            } else {
                                if (onOpenCompare != null) {
                                    IconButton(onClick = onOpenCompare) {
                                        Icon(
                                            imageVector = LitHubIcons.CompareArrows,
                                            contentDescription = stringResource(R.string.repo_commits_compare_cd),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                val canSwitchBranch = onOpenBranchSwitcher != null && activeBranch.isNotBlank()
                                val switchBranchLabel = stringResource(R.string.repo_switch_branch_or_tag_cd)
                                Row(
                                    modifier =
                                        Modifier
                                            .padding(end = 8.dp)
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(LitHubControlShape)
                                            .then(
                                                if (onOpenBranchSwitcher != null && activeBranch.isNotBlank()) {
                                                    Modifier.clickable(
                                                        role = Role.Button,
                                                        onClickLabel = switchBranchLabel,
                                                        onClick = onOpenBranchSwitcher,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ).padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.AccountTree,
                                        contentDescription = null,
                                        tint =
                                            if (canSwitchBranch) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = activeBranch,
                                        style = LitHubMonoMetaTextStyle,
                                        color =
                                            if (canSwitchBranch) {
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
                                            contentDescription = switchBranchLabel,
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
                CommitCommentComposerBottomBar(
                    draftFlow = powerViewModel.commitCommentDraft,
                    isPosting = powerState.isPostingCommitComment,
                    errorMessage = powerState.commitCommentError?.asString(),
                    focusRequester = composerFocusRequester,
                    savedReplies = savedReplies,
                    onOpenSavedRepliesSettings = onOpenSavedReplies,
                    suggestions = composerAutocomplete.suggestions,
                    isLoadingSuggestions = composerAutocomplete.isLoading,
                    onTriggerChanged = { trigger ->
                        repoViewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                    },
                    baseWebUrl = commitBaseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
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
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            if (selectedSha != null) {
                val webBaseUrl = LocalGitHubWebBaseUrl.current
                val pageWebUrl =
                    remember(resolvedOwner, resolvedRepo, selectedSha, canComment, webBaseUrl) {
                        if (canComment) {
                            val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
                            "$base/$resolvedOwner/$resolvedRepo/commit/$selectedSha"
                        } else {
                            null
                        }
                    }
                CommitDetailDiffView(
                    sha = selectedSha,
                    detail = state.commitDetail,
                    isLoading = state.isLoadingDetail,
                    errorMessage = state.detailErrorMessage,
                    onRetry = onRetryCommitDetail,
                    onUserClick = onUserClick,
                    onOpenUrl = onOpenUrl,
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
                    onFocusComposer =
                        if (canComment) {
                            { composerFocusRequester.requestFocus() }
                        } else {
                            null
                        },
                    baseWebUrl = commitBaseWebUrl,
                    pageWebUrl = pageWebUrl,
                    bottomPadding = 24.dp,
                    listState = detailListState,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                )
            } else {
                when {
                    state.isLoading && state.commits.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                    state.errorMessage != null && state.commits.isEmpty() ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                        ) {
                            LitHubErrorState(
                                error = state.errorMessage,
                                onRetry = onRetryCommits,
                            )
                        }
                    state.commits.isEmpty() ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                        ) {
                            LitHubEmptyState(
                                title = stringResource(R.string.repo_commits_empty_title),
                                subtitle = stringResource(R.string.repo_commits_empty_subtitle, activeBranch),
                                icon = LitHubIcons.Commit,
                            )
                        }
                    else -> {
                        if (state.errorMessage != null) {
                            LitHubInlineStatusPill(
                                message = state.errorMessage.asString(),
                                onRetry = onRetryCommits,
                                retryLabel = stringResource(R.string.repo_action_retry),
                            )
                        }
                        val paginationState =
                            LitHubPaginationState(
                                hasMore = state.hasMore,
                                isLoading = state.isLoading,
                                isLoadingMore = state.isLoadingMore,
                                loadMoreError = state.loadMoreError,
                            )
                        LitHubPaginationEffect(
                            listState = commitsListState,
                            itemCount = state.commits.size,
                            state = paginationState,
                            onLoadMore = onLoadMore,
                        )
                        LazyColumn(
                            state = commitsListState,
                            modifier =
                                Modifier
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
                            litHubPaginationFooter(
                                state = paginationState,
                                onRetry = onLoadMore,
                                key = "commits_loading_more",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CommitHistoryRow(
    commit: CommitSummary,
    onClick: () -> Unit,
    onAuthorClick: (() -> Unit)? = null,
    avatarSize: Dp = 30.dp,
    headlineStyle: TextStyle = MaterialTheme.typography.titleMedium,
    authorStyle: TextStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
    contentSpacing: Dp = 5.dp,
) {
    val extended = LitHubTheme.extendedColors
    val displayAuthor = commit.authorLogin.ifBlank { commit.authorName }
    val relativeTime = rememberFormattedRelativeTime(commit.authoredAt)
    val effectiveAuthorClick =
        if (onAuthorClick != null && commit.authorLogin.isNotBlank()) {
            onAuthorClick
        } else {
            null
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = commit.authorAvatarUrl,
            fallbackName = displayAuthor.ifBlank { "?" },
            size = avatarSize,
            onClick = effectiveAuthorClick,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = commit.messageHeadline.ifBlank { stringResource(R.string.repo_commits_no_message) },
                    style = headlineStyle,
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
                        style = authorStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .then(
                                    if (effectiveAuthorClick != null) {
                                        Modifier.clickable(onClick = effectiveAuthorClick)
                                    } else {
                                        Modifier
                                    },
                                ),
                    )
                }
                Box(
                    modifier =
                        Modifier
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
    errorMessage: GitHubError?,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: ((String) -> Unit)? = null,
    comments: ImmutableList<CommitCommentItem>,
    isLoadingComments: Boolean,
    commentsError: GitHubError?,
    onRetryComments: () -> Unit,
    onFocusComposer: (() -> Unit)?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    bottomPadding: androidx.compose.ui.unit.Dp,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val uriHandler = LocalUriHandler.current

    when {
        isLoading -> LitHubListSkeleton(itemCount = 6)
        errorMessage != null ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                LitHubErrorState(error = errorMessage, onRetry = onRetry)
            }
        detail == null ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                LitHubEmptyState(
                    title = stringResource(R.string.repo_commits_unavailable_title),
                    subtitle = stringResource(R.string.repo_commits_unavailable_subtitle, sha.take(7)),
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
                    val relativeTime = rememberFormattedRelativeTime(summary.authoredAt)
                    Column(
                        modifier =
                            Modifier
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
                                onClick =
                                    if (summary.authorLogin.isNotBlank()) {
                                        { onUserClick(summary.authorLogin) }
                                    } else {
                                        null
                                    },
                            )
                            Text(
                                text =
                                    listOf(displayAuthor, relativeTime)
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
                                title = stringResource(R.string.repo_commits_no_diffs_title),
                                subtitle = stringResource(R.string.repo_commits_no_diffs_subtitle),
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
                                val inferredLanguage =
                                    remember(diffFile.path) {
                                        LitHubSyntaxHighlighter.inferLanguage(diffFile.path)
                                    }
                                val codeTheme = LocalCodeTheme.current
                                Column(
                                    modifier =
                                        Modifier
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
                        title = stringResource(DesignSystemR.string.designsystem_comments_header),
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
                                message = commentsError.asString(),
                                onRetry = onRetryComments,
                            )
                        }
                    }
                    comments.isEmpty() -> {
                        item(key = "commit_comments_empty") {
                            LitHubCommentEmptyCard(
                                title = stringResource(DesignSystemR.string.designsystem_comments_empty),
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
                                pageWebUrl = pageWebUrl,
                                onUserClick = onUserClick,
                                onLinkClick =
                                    onOpenUrl ?: { url ->
                                        runCatching { uriHandler.openUri(url) }.getOrElse {}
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
internal fun CommitDiffFileHeader(diffFile: DiffFile) {
    val extended = LitHubTheme.extendedColors
    val (badgeLabel, badgeContainer, badgeContent) =
        when (diffFile.status.lowercase(Locale.US)) {
            "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
            "removed", "deleted" -> Triple("D", extended.coralContainer, extended.coral)
            "renamed" -> Triple("R", extended.amberContainer, extended.amber)
            else -> Triple("M", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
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
internal fun CommitDiffHunkBlock(
    hunk: DiffHunk,
    inferredLanguage: String,
    isDark: Boolean,
    codeTheme: CodeTheme,
) {
    val extended = LitHubTheme.extendedColors
    var showAllLines by remember(hunk) { mutableStateOf(false) }
    val hasMoreLines = !showAllLines && hunk.lines.size > DIFF_HUNK_INITIAL_MAX_LINES
    val visibleLines =
        remember(hunk.lines, showAllLines) {
            if (showAllLines || hunk.lines.size <= DIFF_HUNK_INITIAL_MAX_LINES) {
                hunk.lines
            } else {
                hunk.lines.take(DIFF_HUNK_INITIAL_MAX_LINES)
            }
        }
    val normalizedLines =
        remember(visibleLines) {
            visibleLines.map {
                it.content
                    .replace("\t", "    ")
                    .replace("\r\n", " ")
                    .replace('\r', ' ')
                    .replace('\n', ' ')
            }
        }
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = normalizedLines,
            languageOrFileName = inferredLanguage,
            isDark = isDark,
            codeTheme = codeTheme,
        )

    if (hunk.header.isNotBlank()) {
        Box(
            modifier =
                Modifier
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
        val wrapLines = LocalCodeWordWrapDefault.current
        val codeTextStyle = LitHubTheme.codeTextStyle
        val prefixTextStyle =
            remember(codeTextStyle) {
                codeTextStyle.copy(fontWeight = FontWeight.SemiBold)
            }
        val lineNumTextStyle =
            remember(codeTextStyle) {
                codeTextStyle.copy(
                    fontSize = (codeTextStyle.fontSize.value - 1f).coerceAtLeast(10f).sp,
                    lineHeight = codeTextStyle.lineHeight,
                )
            }
        val measuredContentWidth =
            remember(
                visibleLines,
                textMeasurer,
                density,
                minContentWidth,
                codeTextStyle,
                prefixTextStyle,
                lineNumTextStyle,
            ) {
                val widestText =
                    visibleLines
                        .maxByOrNull { line ->
                            var weight = 0
                            val s = line.content
                            for (i in s.indices) {
                                weight += if (s[i].code > 0x7F) 2 else 1
                            }
                            weight
                        }?.content
                        .orEmpty()
                val gutterPx =
                    textMeasurer
                        .measure(AnnotatedString("00000000"), style = lineNumTextStyle)
                        .size.width +
                        textMeasurer.measure(AnnotatedString("+"), style = prefixTextStyle).size.width
                val textPx =
                    if (widestText.isEmpty()) {
                        0
                    } else {
                        textMeasurer
                            .measure(AnnotatedString(widestText), style = codeTextStyle, softWrap = false)
                            .size.width
                    }
                val totalDp = with(density) { (gutterPx + textPx).toDp() } + 36.dp
                maxOf(minContentWidth, totalDp)
            }

        @Composable
        fun CommitDiffLinesColumn(modifier: Modifier) {
            Column(modifier = modifier) {
                visibleLines.forEachIndexed { index, line ->
                    val rowBg =
                        when (line.type) {
                            DiffLineType.ADD -> extended.diffAddBackground
                            DiffLineType.DELETE -> extended.diffDeleteBackground
                            DiffLineType.CONTEXT -> Color.Transparent
                        }
                    val prefix =
                        when (line.type) {
                            DiffLineType.ADD -> "+"
                            DiffLineType.DELETE -> "-"
                            DiffLineType.CONTEXT -> " "
                        }
                    val prefixColor =
                        when (line.type) {
                            DiffLineType.ADD -> extended.emerald
                            DiffLineType.DELETE -> extended.coral
                            DiffLineType.CONTEXT -> extended.textTertiary
                        }
                    val highlightedLine =
                        highlightedLines.getOrElse(index) {
                            AnnotatedString(normalizedLines[index])
                        }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 8.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = line.oldLineNumber?.toString()?.padStart(4) ?: "    ",
                            style = lineNumTextStyle,
                            color = extended.textTertiary,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = line.newLineNumber?.toString()?.padStart(4) ?: "    ",
                            style = lineNumTextStyle,
                            color = extended.textTertiary,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = prefix,
                            style = prefixTextStyle,
                            color = prefixColor,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = highlightedLine,
                            style = codeTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = wrapLines,
                            modifier = if (wrapLines) Modifier.weight(1f) else Modifier,
                        )
                    }
                }
            }
        }

        if (wrapLines) {
            CommitDiffLinesColumn(modifier = Modifier.fillMaxWidth())
        } else {
            LitHubFreePanInlineCodeViewport(
                modifier = Modifier.fillMaxWidth(),
            ) {
                CommitDiffLinesColumn(modifier = Modifier.width(measuredContentWidth))
            }
        }
    }
    if (hasMoreLines) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(extended.codeWell)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.repo_commits_showing_first_lines,
                        hunk.lines.size,
                        DIFF_HUNK_INITIAL_MAX_LINES,
                        hunk.lines.size,
                    ),
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { showAllLines = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.repo_commits_show_all_lines,
                            hunk.lines.size,
                            hunk.lines.size,
                        ),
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
    pageWebUrl: String? = null,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(comment.createdAt)
    val author = comment.authorLogin.ifBlank { "ghost" }

    Column(
        modifier =
            Modifier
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
                onClick =
                    if (comment.authorLogin.isNotBlank()) {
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
                modifier =
                    Modifier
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
            val locationLabel =
                buildString {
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
            pageWebUrl = pageWebUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
    }
    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
}
