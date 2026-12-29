package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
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
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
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
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.SavedReply
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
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
    targetCommentId: Long? = null,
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
    val displayBranch = state.loadedBranch?.ifBlank { null } ?: activeBranch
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
    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var wrapLinesOverride by rememberSaveable(selectedSha) { mutableStateOf<Boolean?>(null) }
    val wrapLines = wrapLinesOverride ?: defaultWordWrap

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
                                        GitHubUrlBuilder.commitUrl(
                                            owner = resolvedOwner,
                                            repo = resolvedRepo,
                                            sha = selectedSha,
                                            webBaseUrl = webBaseUrl,
                                        )
                                    } else {
                                        ""
                                    }
                                val shareTitle =
                                    stringResource(
                                        DesignSystemR.string.designsystem_share_chooser_title,
                                        selectedSha.take(7),
                                    )
                                var overflowExpanded by remember(selectedSha) { mutableStateOf(false) }
                                LitHubLineWrapToggleButton(
                                    wrapped = wrapLines,
                                    onToggle = { wrapLinesOverride = !wrapLines },
                                )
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
                                val canSwitchBranch = onOpenBranchSwitcher != null && displayBranch.isNotBlank()
                                val switchBranchLabel = stringResource(R.string.repo_switch_branch_or_tag_cd)
                                Row(
                                    modifier =
                                        Modifier
                                            .padding(end = 8.dp)
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(LitHubControlShape)
                                            .then(
                                                if (onOpenBranchSwitcher != null && displayBranch.isNotBlank()) {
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
                                        text = displayBranch,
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
                            GitHubUrlBuilder.commitUrl(
                                owner = resolvedOwner,
                                repo = resolvedRepo,
                                sha = selectedSha,
                                webBaseUrl = webBaseUrl,
                            )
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
                    onOpenInBrowser = onOpenCommitInBrowser,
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
                    targetCommentId = targetCommentId,
                    onFocusComposer =
                        if (canComment) {
                            { composerFocusRequester.requestFocus() }
                        } else {
                            null
                        },
                    baseWebUrl = commitBaseWebUrl,
                    pageWebUrl = pageWebUrl,
                    bottomPadding = 24.dp,
                    wrapLines = wrapLines,
                    listState = detailListState,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                )
            } else {
                val activePathFilter = state.pathFilter?.takeIf { it.isNotBlank() }
                if (activePathFilter != null) {
                    CommitsPathFilterBar(
                        pathFilter = activePathFilter,
                        onClear = repoViewModel::clearCommitsPathFilter,
                    )
                    LitHubHairlineDivider()
                }
                val webBaseUrl = LocalGitHubWebBaseUrl.current
                val deepLinkFallbackUrl =
                    remember(resolvedOwner, resolvedRepo, state.rawRefAndPath, webBaseUrl) {
                        val tail = state.rawRefAndPath?.takeIf { it.isNotBlank() }
                        if (tail != null && resolvedOwner.isNotBlank() && resolvedRepo.isNotBlank()) {
                            GitHubUrlBuilder.commitsUrlFromTail(
                                owner = resolvedOwner,
                                repo = resolvedRepo,
                                refAndPath = tail,
                                webBaseUrl = webBaseUrl,
                            )
                        } else {
                            null
                        }
                    }
                when {
                    state.isLoading && state.commits.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                    state.errorMessage != null && state.commits.isEmpty() ->
                        CommitsEmptyErrorState(
                            error = state.errorMessage,
                            onRetry = onRetryCommits,
                            onOpenInBrowser =
                                deepLinkFallbackUrl?.let { url ->
                                    { onOpenCommitInBrowser(url) }
                                },
                        )
                    state.commits.isEmpty() ->
                        CommitsEmptyState(
                            activePathFilter = activePathFilter,
                            displayBranch = displayBranch,
                            onClearPathFilter = repoViewModel::clearCommitsPathFilter,
                        )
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
internal fun CommitsEmptyState(
    activePathFilter: String?,
    displayBranch: String,
    onClearPathFilter: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
    ) {
        LitHubEmptyState(
            title = stringResource(R.string.repo_commits_empty_title),
            subtitle =
                if (activePathFilter != null) {
                    stringResource(
                        R.string.repo_commits_empty_path_subtitle,
                        activePathFilter,
                        displayBranch,
                    )
                } else {
                    stringResource(R.string.repo_commits_empty_subtitle, displayBranch)
                },
            icon = LitHubIcons.Commit,
            actionLabel =
                activePathFilter?.let {
                    stringResource(R.string.repo_commits_clear_path_filter_cd)
                },
            onAction = activePathFilter?.let { onClearPathFilter },
        )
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

internal fun findTargetCommitCommentIndex(
    comments: List<CommitCommentItem>,
    targetCommentId: Long?,
): Int? {
    val target = targetCommentId?.takeIf { it > 0L } ?: return null
    return comments.indexOfFirst { it.id == target }.takeIf { it >= 0 }
}

private const val COMMIT_COMMENT_HIGHLIGHT_DURATION_MS = 2_400L
private const val COMMIT_COMMENT_HIGHLIGHT_ANIM_MS = 360
private const val COMMIT_COMMENT_ANCHOR_HIGHLIGHT_ALPHA = 0.35f
private const val COMMIT_DETAIL_FIXED_HEADER_ITEMS = 2

@Composable
private fun rememberCommitCommentAnchorHighlight(
    sha: String,
    detail: CommitDetail?,
    comments: List<CommitCommentItem>,
    targetCommentId: Long?,
    listState: LazyListState,
): Long? {
    val targetOffsetFromEnd =
        remember(comments, targetCommentId) {
            findTargetCommitCommentIndex(comments, targetCommentId)?.let { comments.size - it }
        }
    val expectedMinItems =
        remember(detail, comments.size) {
            detail?.let { commitDetail ->
                val diffItems =
                    if (commitDetail.files.isEmpty()) {
                        1
                    } else {
                        commitDetail.files.sumOf { 1 + it.hunks.size }
                    }
                COMMIT_DETAIL_FIXED_HEADER_ITEMS + diffItems + comments.size
            }
        }
    var hasScrolledToTargetComment by
        rememberSaveable(sha, targetCommentId) {
            mutableStateOf(false)
        }
    var highlightedCommentId by
        remember(sha, targetCommentId) {
            mutableStateOf<Long?>(null)
        }
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    LaunchedEffect(expectedMinItems, targetCommentId, targetOffsetFromEnd, hasScrolledToTargetComment) {
        val target = targetCommentId?.takeIf { it > 0L } ?: return@LaunchedEffect
        val offsetFromEnd = targetOffsetFromEnd ?: return@LaunchedEffect
        val minTotalItems = expectedMinItems ?: return@LaunchedEffect
        if (hasScrolledToTargetComment) return@LaunchedEffect
        val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it >= minTotalItems }
        val targetIndex = (totalItems - offsetFromEnd).coerceIn(0, totalItems - 1)
        hasScrolledToTargetComment = true
        listState.scrollToItemRespectingMotion(targetIndex, currentReducedMotion)
        highlightedCommentId = target
        delay(COMMIT_COMMENT_HIGHLIGHT_DURATION_MS)
        if (highlightedCommentId == target) {
            highlightedCommentId = null
        }
    }
    return highlightedCommentId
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
    onOpenInBrowser: ((String) -> Unit)? = null,
    comments: ImmutableList<CommitCommentItem>,
    isLoadingComments: Boolean,
    commentsError: GitHubError?,
    onRetryComments: () -> Unit,
    onFocusComposer: (() -> Unit)?,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    bottomPadding: Dp,
    targetCommentId: Long? = null,
    wrapLines: Boolean = LocalCodeWordWrapDefault.current,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val highlightedCommentId =
        rememberCommitCommentAnchorHighlight(
            sha = sha,
            detail = if (!isLoading && errorMessage == null) detail else null,
            comments = comments,
            targetCommentId = targetCommentId,
            listState = listState,
        )

    when {
        isLoading -> LitHubListSkeleton(itemCount = 6)
        errorMessage != null ->
            CommitDetailErrorState(
                errorMessage = errorMessage,
                pageWebUrl = pageWebUrl,
                onRetry = onRetry,
                onOpenInBrowser = onOpenInBrowser,
                onOpenUrl = onOpenUrl,
            )
        detail == null ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubEmptyState(
                    title = stringResource(R.string.repo_commits_unavailable_title),
                    subtitle = stringResource(R.string.repo_commits_unavailable_subtitle, sha.take(7)),
                    icon = LitHubIcons.Commit,
                )
            }
        else ->
            CommitDetailLoadedContent(
                detail = detail,
                wrapLines = wrapLines,
                listState = listState,
                bottomPadding = bottomPadding,
                onUserClick = onUserClick,
                commentSection =
                    CommitDetailCommentSection(
                        comments = comments,
                        isLoading = isLoadingComments,
                        error = commentsError,
                        onRetry = onRetryComments,
                        onFocusComposer = onFocusComposer,
                        baseWebUrl = baseWebUrl,
                        pageWebUrl = pageWebUrl,
                        onUserClick = onUserClick,
                        onLinkClick =
                            onOpenUrl ?: { url ->
                                runCatching { uriHandler.openUri(url) }.getOrElse {}
                            },
                        highlightedCommentId = highlightedCommentId,
                    ),
                modifier = modifier,
            )
    }
}

@Composable
private fun CommitDetailErrorState(
    errorMessage: GitHubError,
    pageWebUrl: String?,
    onRetry: () -> Unit,
    onOpenInBrowser: ((String) -> Unit)?,
    onOpenUrl: ((String) -> Unit)?,
) {
    val uriHandler = LocalUriHandler.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val fallbackCommitUrl = pageWebUrl?.trim()?.takeIf { it.isNotEmpty() }
    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        LitHubErrorState(
            error = errorMessage,
            onRetry = onRetry,
            secondaryActionLabel =
                if (fallbackCommitUrl != null) {
                    stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                } else {
                    null
                },
            onSecondaryAction =
                fallbackCommitUrl?.let { url ->
                    {
                        externalUrlOpener?.invoke(url)
                            ?: onOpenInBrowser?.invoke(url)
                            ?: onOpenUrl?.invoke(url)
                            ?: runCatching { uriHandler.openUri(url) }.getOrElse {}
                    }
                },
        )
    }
}

@Composable
private fun CommitDetailLoadedContent(
    detail: CommitDetail,
    wrapLines: Boolean,
    listState: LazyListState,
    bottomPadding: Dp,
    onUserClick: (String) -> Unit,
    commentSection: CommitDetailCommentSection,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "commit_header") {
            CommitDetailHeaderCard(detail = detail, onUserClick = onUserClick)
        }
        commitDetailDiffItems(
            detail = detail,
            wrapLines = wrapLines,
            codeWellColor = extended.codeWell,
            isDark = extended.isDark,
        )
        commitDetailCommentItems(section = commentSection)
    }
}

private data class CommitDetailCommentSection(
    val comments: ImmutableList<CommitCommentItem>,
    val isLoading: Boolean,
    val error: GitHubError?,
    val onRetry: () -> Unit,
    val onFocusComposer: (() -> Unit)?,
    val baseWebUrl: String?,
    val pageWebUrl: String?,
    val onUserClick: (String) -> Unit,
    val onLinkClick: (String) -> Unit,
    val highlightedCommentId: Long? = null,
)

@Composable
private fun CommitDetailHeaderCard(
    detail: CommitDetail,
    onUserClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val summary = detail.summary
    val displayAuthor = summary.authorLogin.ifBlank { summary.authorName }
    val relativeTime = rememberFormattedRelativeTime(summary.authoredAt)
    val authorSubtitle = listOf(displayAuthor, relativeTime).filter { it.isNotBlank() }.joinToString(" · ")
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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
                onClick = summary.authorLogin.takeIf { it.isNotBlank() }?.let { login -> { onUserClick(login) } },
            )
            Text(
                text = authorSubtitle,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = "+${detail.additions}", style = LitHubNumericTextStyle, color = extended.emerald)
            Text(text = "-${detail.deletions}", style = LitHubNumericTextStyle, color = extended.coral)
        }
    }
}

private fun LazyListScope.commitDetailDiffItems(
    detail: CommitDetail,
    wrapLines: Boolean,
    codeWellColor: Color,
    isDark: Boolean,
) {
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
        return
    }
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
            ) { _, hunk ->
                val inferredLanguage =
                    remember(diffFile.path) {
                        LitHubSyntaxHighlighter.inferLanguage(diffFile.path)
                    }
                val codeTheme = LocalCodeTheme.current
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(codeWellColor),
                ) {
                    CommitDiffHunkBlock(
                        hunk = hunk,
                        inferredLanguage = inferredLanguage,
                        isDark = isDark,
                        codeTheme = codeTheme,
                        wrapLines = wrapLines,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.commitDetailCommentItems(section: CommitDetailCommentSection) {
    item(key = "commit_comments_header") {
        LitHubCommentSectionHeader(
            title = stringResource(DesignSystemR.string.designsystem_comments_header),
            count = section.comments.size,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        )
    }
    when {
        section.isLoading && section.comments.isEmpty() -> {
            item(key = "commit_comments_loading") { LitHubCommentLoadingCard() }
        }
        section.error != null && section.comments.isEmpty() -> {
            item(key = "commit_comments_error") {
                LitHubCommentErrorCard(
                    message = section.error.asString(),
                    onRetry = section.onRetry,
                )
            }
        }
        section.comments.isEmpty() -> {
            item(key = "commit_comments_empty") {
                LitHubCommentEmptyCard(
                    title = stringResource(DesignSystemR.string.designsystem_comments_empty),
                    subtitle = null,
                    onClick = section.onFocusComposer,
                )
            }
        }
        else -> {
            itemsIndexed(
                items = section.comments,
                key = { _, comment -> "commit_comment_${comment.id}" },
                contentType = { _, _ -> "commit_comment" },
            ) { index, comment ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                CommitCommentRow(
                    comment = comment,
                    baseWebUrl = section.baseWebUrl,
                    pageWebUrl = section.pageWebUrl,
                    isHighlighted = section.highlightedCommentId == comment.id,
                    onUserClick = section.onUserClick,
                    onLinkClick = section.onLinkClick,
                )
            }
        }
    }
}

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
private fun CommitCommentRow(
    comment: CommitCommentItem,
    baseWebUrl: String?,
    pageWebUrl: String? = null,
    isHighlighted: Boolean = false,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(comment.createdAt)
    val author = comment.authorLogin.ifBlank { "ghost" }
    val containerColor by animateColorAsState(
        targetValue =
            if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = COMMIT_COMMENT_ANCHOR_HIGHLIGHT_ALPHA)
            } else {
                Color.Transparent
            },
        animationSpec = LitHubMotion.specOrSnap(tween(durationMillis = COMMIT_COMMENT_HIGHLIGHT_ANIM_MS)),
        label = "commitCommentHighlight",
    )

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(containerColor)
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
