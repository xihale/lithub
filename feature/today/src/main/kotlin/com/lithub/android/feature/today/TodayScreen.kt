package com.lithub.android.feature.today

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineAction
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationLoadingFooter
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTodaySkeleton
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.RelativeTimeStyle
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.ActivityTargetKind
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.FollowingEventDisplayItem
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import com.lithub.android.core.model.dispatchTarget
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TodayScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenPrComment: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenIssue: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenIssueComment: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenSearch: () -> Unit = {},
    onOpenSavedSearch: (SavedSearch) -> Unit = {},
    onToggleTheme: (() -> Unit)? = null,
    onUserClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val followingFeedState by viewModel.followingFeedState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    val haptics = rememberLitHubHaptics()
    var otherPrsExpanded by rememberSaveable { mutableStateOf(false) }
    var followingExpanded by rememberSaveable { mutableStateOf(false) }
    val collapseFollowing = zenMode.isFocusFilteringActive || zenMode.isHideSocialMetricsActive
    val listState = rememberLazyListState()
    val zenChromeState = rememberZenScrollChromeState(enabled = zenMode.isMinimalistUiActive)
    SyncZenChromeAtTop(listState = listState, chromeState = zenChromeState)

    val onOpenEvent =
        remember(
            onOpenRepo,
            onOpenPr,
            onOpenPrComment,
            onOpenIssue,
            onOpenIssueComment,
            onOpenRelease,
            onOpenCommit,
            onOpenDiscussions,
        ) {
            { event: GitHubEventItem ->
                event.dispatchTarget(
                    onOpenRepo = onOpenRepo,
                    onOpenPr = { repoFullName, number, commentId ->
                        if (onOpenPrComment != null) {
                            onOpenPrComment(repoFullName, number, commentId)
                        } else {
                            onOpenPr(repoFullName, number)
                        }
                    },
                    onOpenIssue = { owner, repo, number, commentId ->
                        if (onOpenIssueComment != null) {
                            onOpenIssueComment(owner, repo, number, commentId)
                        } else {
                            onOpenIssue(owner, repo, number)
                        }
                    },
                    onOpenRelease = onOpenRelease,
                    onOpenCommit = onOpenCommit,
                    onOpenDiscussions = onOpenDiscussions,
                )
            }
        }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.quickFeedbackMessage, uiState.quickFeedbackError) {
        val message =
            uiState.quickFeedbackError?.resolve(context) ?: uiState.quickFeedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearQuickFeedback()
    }

    val displayRepos =
        remember(
            zenMode.isMinimalistUiActive,
            uiState.isUsingPinnedRepos,
            uiState.displayRepos,
        ) {
            if (zenMode.isMinimalistUiActive && !uiState.isUsingPinnedRepos) {
                uiState.displayRepos.take(4)
            } else {
                uiState.displayRepos
            }
        }
    val (primaryPrs, tuckedPrs) =
        remember(
            zenMode.isFocusFilteringActive,
            uiState.activePullRequests,
            uiState.visiblePullRequests,
        ) {
            if (uiState.activePullRequests.isEmpty()) {
                emptyList<PullRequestDetail>() to emptyList()
            } else if (zenMode.isFocusFilteringActive) {
                val (focusPrs, otherPrs) = partitionFocusPullRequests(uiState.activePullRequests)
                if (focusPrs.isNotEmpty()) {
                    focusPrs to otherPrs
                } else {
                    uiState.activePullRequests to emptyList()
                }
            } else {
                uiState.visiblePullRequests to emptyList()
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        val extended = LitHubTheme.extendedColors
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(zenChromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(state = zenChromeState) {
                LitHubScreenHeader(
                    title = stringResource(R.string.today_title),
                    modifier = Modifier.padding(top = 4.dp),
                    trailing = {
                        IconButton(onClick = onOpenSearch) {
                            Icon(
                                imageVector = LitHubIcons.Search,
                                contentDescription = stringResource(R.string.today_quick_search_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(onClick = viewModel::openQuickActions) {
                            Icon(
                                imageVector = LitHubIcons.Add,
                                contentDescription = stringResource(R.string.today_quick_actions_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )
            }
            LitHubPullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                ) {
                    val todaySectionState =
                        when (uiState.feedLoadState) {
                            is LoadState.Loading -> LitHubLoadableSectionState.LOADING
                            is LoadState.Error -> LitHubLoadableSectionState.ERROR_EMPTY
                            LoadState.Empty -> LitHubLoadableSectionState.EMPTY
                            is LoadState.StaleContent -> LitHubLoadableSectionState.CONTENT_WITH_ERROR
                            is LoadState.Content -> LitHubLoadableSectionState.CONTENT
                        }
                    val feedErrorMessage = uiState.feedLoadState.errorMessageOrNull

                    if (feedErrorMessage != null &&
                        todaySectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR
                    ) {
                        item(key = "today-error-banner", contentType = "banner") {
                            val localizedFeedErrorMessage =
                                uiState.feedLoadState.githubErrorOrNull?.asString()
                                    ?: feedErrorMessage
                            LitHubInlineStatusPill(
                                message = "Could not refresh · $localizedFeedErrorMessage",
                                onRetry = viewModel::refresh,
                                modifier =
                                    Modifier.animateItem(
                                        fadeInSpec = null,
                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                    ),
                            )
                        }
                    }

                    when (todaySectionState) {
                        LitHubLoadableSectionState.LOADING -> {
                            item(key = "today-loading-state", contentType = "loading") {
                                LitHubTodaySkeleton(
                                    modifier =
                                        Modifier.animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                                )
                            }
                        }

                        LitHubLoadableSectionState.ERROR_EMPTY -> {
                            item(key = "today-error-state", contentType = "error") {
                                LitHubErrorState(
                                    title = "Could not load Today",
                                    message =
                                        (uiState.feedLoadState as? LoadState.Error)
                                            ?.let {
                                                it.githubErrorOrNull?.asString() ?: it.message
                                            }.orEmpty(),
                                    retryLabel = stringResource(R.string.today_retry),
                                    onRetry = viewModel::refresh,
                                    modifier =
                                        Modifier
                                            .padding(horizontal = 16.dp)
                                            .padding(top = 12.dp)
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                )
                            }
                        }

                        LitHubLoadableSectionState.EMPTY -> {
                            item(key = "today-empty-state", contentType = "empty") {
                                LitHubEmptyState(
                                    title = stringResource(R.string.today_empty_title),
                                    subtitle = stringResource(R.string.today_empty_subtitle),
                                    icon = LitHubIcons.WbSunny,
                                    actionLabel = stringResource(R.string.today_empty_refresh),
                                    onAction = viewModel::refresh,
                                    modifier =
                                        Modifier
                                            .padding(horizontal = 16.dp)
                                            .padding(top = 12.dp)
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                )
                            }
                        }

                        LitHubLoadableSectionState.CONTENT,
                        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                        -> {
                            if (uiState.pinnedShortcuts.isNotEmpty()) {
                                item(key = "shortcuts-header", contentType = "section-header") {
                                    LitHubSectionHeader(
                                        title = stringResource(R.string.today_section_shortcuts),
                                        modifier =
                                            Modifier
                                                .padding(top = 12.dp, bottom = 2.dp)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                        trailing = {
                                            LitHubInlineAction(
                                                onClick = viewModel::openShortcutsSheet,
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.today_action_manage),
                                                    style =
                                                        MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = FontWeight.Medium,
                                                        ),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                    )
                                }
                                item(key = "shortcuts-card", contentType = "shortcuts-card") {
                                    LitHubGroupedCard(
                                        modifier =
                                            Modifier.animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                    ) {
                                        uiState.pinnedShortcuts.forEachIndexed { index, shortcut ->
                                            val onShortcutClick =
                                                remember(shortcut, onOpenSavedSearch) {
                                                    { onOpenSavedSearch(shortcut) }
                                                }
                                            SavedSearchShortcutRow(
                                                savedSearch = shortcut,
                                                onClick = onShortcutClick,
                                            )
                                            if (index < uiState.pinnedShortcuts.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                }
                            }
                            if (uiState.activePullRequests.isNotEmpty()) {
                                item(key = "active-prs-header", contentType = "section-header") {
                                    LitHubSectionHeader(
                                        title = stringResource(R.string.today_section_active_prs),
                                        modifier =
                                            Modifier
                                                .padding(top = 12.dp, bottom = 2.dp)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                        trailing = {
                                            Text(
                                                text =
                                                    if (zenMode.isHideSocialMetricsActive) {
                                                        "Open"
                                                    } else {
                                                        stringResource(R.string.today_open_count, uiState.openPrCount)
                                                    },
                                                style = LitHubMetaTextStyle,
                                                color = extended.textTertiary,
                                            )
                                        },
                                    )
                                }
                                itemsIndexed(
                                    items = primaryPrs,
                                    key = { _, pr -> "pr-${pr.id}" },
                                    contentType = { _, _ -> "pr-row" },
                                ) { index, pr ->
                                    val onPrClick =
                                        remember(pr.repoFullName, pr.number, onOpenPr) {
                                            { onOpenPr(pr.repoFullName, pr.number) }
                                        }
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                    ) {
                                        ActivePrRow(
                                            pr = pr,
                                            isMinimalistUi = zenMode.isMinimalistUiActive,
                                            onClick = onPrClick,
                                        )
                                        if (index < primaryPrs.lastIndex ||
                                            (!zenMode.isFocusFilteringActive && uiState.openPrCount > 4) ||
                                            tuckedPrs.isNotEmpty()
                                        ) {
                                            LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                                        }
                                    }
                                }
                                if (tuckedPrs.isNotEmpty()) {
                                    item(key = "other-open-prs-disclosure", contentType = "zen-disclosure") {
                                        LitHubZenDisclosureRow(
                                            label = stringResource(R.string.today_other_open_prs),
                                            expanded = otherPrsExpanded,
                                            onToggle = { otherPrsExpanded = !otherPrsExpanded },
                                            countText = "${tuckedPrs.size}",
                                            modifier =
                                                Modifier.animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                        )
                                    }
                                    if (otherPrsExpanded) {
                                        itemsIndexed(
                                            items = tuckedPrs,
                                            key = { _, pr -> "other-pr-${pr.id}" },
                                            contentType = { _, _ -> "pr-row" },
                                        ) { index, pr ->
                                            val onPrClick =
                                                remember(pr.repoFullName, pr.number, onOpenPr) {
                                                    { onOpenPr(pr.repoFullName, pr.number) }
                                                }
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .animateItem(
                                                            fadeInSpec = null,
                                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                        ),
                                            ) {
                                                ActivePrRow(
                                                    pr = pr,
                                                    isMinimalistUi = zenMode.isMinimalistUiActive,
                                                    onClick = onPrClick,
                                                )
                                                if (index < tuckedPrs.lastIndex) {
                                                    LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                                                }
                                            }
                                        }
                                    }
                                } else if (!zenMode.isFocusFilteringActive && uiState.openPrCount > 4) {
                                    item(key = "active-prs-toggle", contentType = "pr-toggle") {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                    ).clickable(onClick = viewModel::toggleShowAllPrs)
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Start,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text =
                                                    if (uiState.showAllPrs) {
                                                        stringResource(R.string.today_show_fewer)
                                                    } else {
                                                        stringResource(
                                                            R.string.today_view_all_open,
                                                            uiState.openPrCount,
                                                        )
                                                    },
                                                style =
                                                    MaterialTheme.typography.labelLarge
                                                        .copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "active-prs-empty", contentType = "empty-section") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .padding(top = 12.dp)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        LitHubSectionHeader(
                                            title = stringResource(R.string.today_section_active_prs),
                                        )
                                        LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
                                            Text(
                                                text = stringResource(R.string.today_no_open_prs),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tracked PRs & Issues (Assigned / Review / Created / Mentioned / Pinned)
                    // Hide while initial full-screen skeleton is shown so removing the tall skeleton
                    // doesn't trigger LazyColumn animateItem placement jumps from below.
                    if (!uiState.isLoading) {
                        item(key = "tracked-header", contentType = "section-header") {
                            LitHubSectionHeader(
                                title = stringResource(R.string.today_section_tracked),
                                modifier =
                                    Modifier
                                        .padding(top = 18.dp, bottom = 2.dp)
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                                trailing = {
                                    TrackedKindHeaderAction(
                                        trackedFilter = uiState.trackedFilter,
                                        trackedKind = uiState.trackedKind,
                                        onCycleTrackedKind = viewModel::cycleTrackedKind,
                                    )
                                },
                            )
                        }
                        item(key = "tracked-filters", contentType = "tracked-filters") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            ) {
                                items(
                                    items = TrackedFilter.entries,
                                    key = { it.storageKey },
                                ) { filter ->
                                    val selected = filter == uiState.trackedFilter
                                    LitHubFilterChip(
                                        selected = selected,
                                        onClick = {
                                            haptics.segmentTick()
                                            viewModel.selectTrackedFilter(filter)
                                        },
                                        label = {
                                            Text(
                                                text = filter.localizedLabel(),
                                                style =
                                                    MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight =
                                                            if (selected) {
                                                                FontWeight.SemiBold
                                                            } else {
                                                                FontWeight.Medium
                                                            },
                                                    ),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        if (uiState.trackedFilter == TrackedFilter.MAINTAINED) {
                            item(key = "tracked-maintained-controls", contentType = "tracked-controls") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                ) {
                                    items(
                                        items = TrackedItemKind.entries,
                                        key = { "kind-${it.storageKey}" },
                                    ) { kind ->
                                        val selected = kind == uiState.trackedKind
                                        LitHubFilterChip(
                                            selected = selected,
                                            onClick = {
                                                haptics.segmentTick()
                                                viewModel.selectTrackedKind(kind)
                                            },
                                            label = {
                                                Text(
                                                    text = kind.localizedLabel(),
                                                    style =
                                                        MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight =
                                                                if (selected) {
                                                                    FontWeight.SemiBold
                                                                } else {
                                                                    FontWeight.Medium
                                                                },
                                                        ),
                                                )
                                            },
                                        )
                                    }
                                    item(key = "manage-maintained-repos") {
                                        val watchCount = uiState.trackedWatchedRepos.size
                                        val manageLabel =
                                            if (watchCount == 0) {
                                                stringResource(R.string.today_auto_manage_repos)
                                            } else {
                                                stringResource(R.string.today_manage_repos_count, watchCount)
                                            }
                                        Surface(
                                            onClick = viewModel::openTrackedMaintainedReposSheet,
                                            shape = RoundedCornerShape(0.dp),
                                            color = extended.surfaceInset,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = LitHubIcons.Settings,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = manageLabel,
                                                    style =
                                                        MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                        ),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "tracked-refresh-indicator", contentType = "refresh-slot") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(2.dp),
                            ) {
                                if (uiState.isRefreshingTracked && !uiState.isLoadingTracked) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                        when (val trackedState = uiState.trackedLoadState) {
                            LoadState.Loading -> {
                                item(key = "tracked-loading", contentType = "loading-row") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.today_loading_tracked,
                                                        uiState.trackedFilter.localizedLabel().lowercase(),
                                                    ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            is LoadState.Error -> {
                                item(key = "tracked-error", contentType = "error-section") {
                                    LitHubSectionErrorRow(
                                        title =
                                            "Could not load " +
                                                "${uiState.trackedFilter.localizedLabel().lowercase()} items",
                                        message = trackedState.githubErrorOrNull?.asString() ?: trackedState.message,
                                        onRetry = viewModel::retryTrackedItems,
                                        modifier =
                                            Modifier
                                                .padding(top = 4.dp)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                    )
                                }
                            }

                            LoadState.Empty -> {
                                item(key = "tracked-empty", contentType = "empty-section") {
                                    LitHubGroupedCard(
                                        modifier = Modifier.padding(top = 4.dp),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text =
                                                    when (uiState.trackedFilter) {
                                                        TrackedFilter.PINNED ->
                                                            stringResource(R.string.today_tracked_empty_pinned)
                                                        TrackedFilter.MAINTAINED ->
                                                            if (uiState.trackedWatchedRepos.isEmpty()) {
                                                                stringResource(
                                                                    R.string.today_tracked_empty_maintained_auto,
                                                                )
                                                            } else {
                                                                stringResource(
                                                                    R.string.today_tracked_empty_maintained_watched,
                                                                )
                                                            }
                                                        else ->
                                                            stringResource(
                                                                R.string.today_tracked_empty_filter,
                                                                uiState.trackedFilter.localizedLabel().lowercase(),
                                                            )
                                                    },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (uiState.trackedFilter == TrackedFilter.MAINTAINED) {
                                                TextButton(
                                                    onClick = viewModel::openTrackedMaintainedReposSheet,
                                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.today_manage_repos),
                                                        style =
                                                            MaterialTheme.typography.labelLarge
                                                                .copy(fontWeight = FontWeight.Medium),
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is LoadState.Content,
                            is LoadState.StaleContent,
                            -> {
                                if (trackedState is LoadState.StaleContent) {
                                    item(key = "tracked-stale-status", contentType = "status-pill") {
                                        val staleErr =
                                            trackedState.githubErrorOrNull?.asString() ?: trackedState.errorMessage
                                        LitHubInlineStatusPill(
                                            message = "Showing cached items · $staleErr",
                                            onRetry = viewModel::retryTrackedItems,
                                            modifier =
                                                Modifier
                                                    .padding(top = 4.dp)
                                                    .animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                    ),
                                        )
                                    }
                                }
                                val trackedRows = trackedState.dataOrNull.orEmpty()
                                itemsIndexed(
                                    items = trackedRows,
                                    key = { _, item -> "tracked-${item.stableKey}" },
                                    contentType = { _, _ -> "tracked-row" },
                                ) { index, item ->
                                    val onItemClick =
                                        remember(item, onOpenPr, onOpenIssue) {
                                            {
                                                if (item.isPullRequest) {
                                                    onOpenPr(item.repoFullName, item.number)
                                                } else {
                                                    onOpenIssue(item.owner, item.repo, item.number)
                                                }
                                            }
                                        }
                                    val onTogglePin =
                                        remember(item, viewModel, haptics) {
                                            {
                                                if (item.isPinnedManual) haptics.toggleOff() else haptics.toggleOn()
                                                viewModel.togglePinTrackedItem(item)
                                            }
                                        }
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                    ) {
                                        TrackedItemRow(
                                            item = item,
                                            onClick = onItemClick,
                                            onTogglePin = onTogglePin,
                                        )
                                        if (index < trackedRows.lastIndex) {
                                            LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (displayRepos.isNotEmpty()) {
                        item(key = "pinned-repos-header", contentType = "section-header") {
                            LitHubSectionHeader(
                                title =
                                    stringResource(
                                        if (uiState.isUsingPinnedRepos) {
                                            R.string
                                                .today_section_pinned_repos
                                        } else {
                                            R.string.today_section_recent_repos
                                        },
                                    ),
                                trailing = {
                                    PinnedReposHeaderAction(
                                        isUsingPinnedRepos = uiState.isUsingPinnedRepos,
                                        onClick = viewModel::openPinnedReposSheet,
                                    )
                                },
                                modifier =
                                    Modifier
                                        .padding(top = 18.dp, bottom = 2.dp)
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            )
                        }
                        itemsIndexed(
                            items = displayRepos,
                            key = { _, repo -> "repo-${repo.id}" },
                            contentType = { _, _ -> "repo-row" },
                        ) { index, repo ->
                            val onRepoClick =
                                remember(repo.owner, repo.name, onOpenRepo) {
                                    { onOpenRepo(repo.owner, repo.name) }
                                }
                            val onRepoOwnerClick =
                                remember(repo.owner, onUserClick) {
                                    { onUserClick(repo.owner) }
                                }
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            ) {
                                LitHubRepoRow(
                                    owner = repo.owner,
                                    name = repo.name,
                                    ownerAvatarUrl = repo.ownerAvatarUrl,
                                    description = repo.description,
                                    language = repo.primaryLanguage,
                                    starsCount = repo.starsCount,
                                    forksCount = repo.forksCount,
                                    updatedAt = repo.updatedAtRelative,
                                    onClick = onRepoClick,
                                    onOwnerClick = onRepoOwnerClick,
                                )
                                if (index < displayRepos.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                        }
                    }

                    if (
                        uiState.followingEvents.isNotEmpty() ||
                        uiState.rawFollowingEventCount > 0 ||
                        uiState.followingEventsError != null
                    ) {
                        val showFollowingRows = !collapseFollowing || followingExpanded
                        if (collapseFollowing) {
                            item(key = "following-activity-disclosure", contentType = "zen-disclosure") {
                                LitHubZenDisclosureRow(
                                    label = stringResource(R.string.today_following_activity_label),
                                    expanded = followingExpanded,
                                    onToggle = { followingExpanded = !followingExpanded },
                                    countText =
                                        if (uiState.followingEvents.isNotEmpty()) {
                                            "${uiState.followingEvents.size}"
                                        } else {
                                            null
                                        },
                                    modifier =
                                        Modifier
                                            .padding(top = 12.dp)
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                )
                            }
                        }
                        if (showFollowingRows) {
                            item(key = "following-activity-header", contentType = "section-header") {
                                LitHubSectionHeader(
                                    title =
                                        stringResource(
                                            if (collapseFollowing) {
                                                R.string.today_section_following
                                            } else {
                                                R.string.today_section_following_activity
                                            },
                                        ),
                                    modifier =
                                        Modifier
                                            .padding(top = if (collapseFollowing) 4.dp else 18.dp, bottom = 2.dp)
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                            ),
                                    trailing = {
                                        FollowingFeedHeaderActions(
                                            muteCount = uiState.followingFeedPreferences.activeMuteCount,
                                            hideStarForkNoise = uiState.followingFeedPreferences.hideStarForkNoise,
                                            hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                                            onOpenFilter = viewModel::openFollowingFilterSheet,
                                            onSeeAll = viewModel::openFollowingFeed,
                                        )
                                    },
                                )
                            }
                            val followingError = uiState.followingEventsError
                            if (followingError != null && uiState.rawFollowingEventCount == 0) {
                                item(key = "following-activity-error", contentType = "error-section") {
                                    LitHubSectionErrorRow(
                                        title = stringResource(R.string.today_load_activity_failed),
                                        message = followingError.asString(),
                                        onRetry = viewModel::retryFollowingEvents,
                                        retryLabel = stringResource(R.string.today_retry),
                                        modifier =
                                            Modifier
                                                .padding(top = 4.dp)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                ),
                                    )
                                }
                            } else {
                                if (followingError != null) {
                                    item(key = "following-activity-stale-status", contentType = "status-pill") {
                                        LitHubInlineStatusPill(
                                            message = "Showing cached activity · ${followingError.asString()}",
                                            onRetry = viewModel::retryFollowingEvents,
                                            retryLabel = stringResource(R.string.today_retry),
                                            modifier =
                                                Modifier
                                                    .padding(top = 4.dp)
                                                    .animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                    ),
                                        )
                                    }
                                }
                                if (uiState.followingEvents.isEmpty()) {
                                    item(key = "following-activity-filtered-empty", contentType = "filtered-empty") {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable(onClick = viewModel::openFollowingFilterSheet)
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.today_all_filtered_inline),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LitHubTheme.extendedColors.textTertiary,
                                            )
                                            Text(
                                                text = stringResource(R.string.today_action_manage),
                                                style =
                                                    MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = uiState.followingEvents,
                                        key = { _, item -> "following-${item.event.id}" },
                                        contentType = { _, _ -> "following-row" },
                                    ) { index, displayItem ->
                                        val event = displayItem.event
                                        val onActorClick =
                                            remember(event.actorLogin, onUserClick) {
                                                { onUserClick(event.actorLogin) }
                                            }
                                        val onRepoClick =
                                            remember(event.repoFullName, onOpenRepo) {
                                                {
                                                    val parts = event.repoFullName.split("/")
                                                    if (parts.size == 2) {
                                                        onOpenRepo(parts[0], parts[1])
                                                    }
                                                }
                                            }
                                        val onLongClick =
                                            remember(event, viewModel) {
                                                { viewModel.openEventMuteSheet(event) }
                                            }
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(
                                                        fadeInSpec = null,
                                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                                    ),
                                        ) {
                                            FollowingEventRow(
                                                displayItem = displayItem,
                                                onActorClick = onActorClick,
                                                onRepoClick = onRepoClick,
                                                onLongClick = onLongClick,
                                            )
                                            if (index < uiState.followingEvents.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (uiState.recentActivity.isNotEmpty()) {
                        val visibleRecentActivity = uiState.recentActivity
                        item(key = "recent-activity-header", contentType = "section-header") {
                            LitHubSectionHeader(
                                title = stringResource(R.string.today_section_recent_activity),
                                modifier =
                                    Modifier
                                        .padding(top = 18.dp, bottom = 2.dp)
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            )
                        }
                        itemsIndexed(
                            items = visibleRecentActivity,
                            key = { _, event -> "activity-${event.id}" },
                            contentType = { _, _ -> "activity-row" },
                        ) { index, event ->
                            val onActorClick =
                                remember(event.actorLogin, onUserClick) {
                                    { onUserClick(event.actorLogin) }
                                }
                            val onActivityClick =
                                remember(event, onOpenPr, onOpenIssue, onOpenRepo) {
                                    {
                                        dispatchActivityEventClick(
                                            event = event,
                                            onOpenPr = onOpenPr,
                                            onOpenIssue = onOpenIssue,
                                            onOpenRepo = onOpenRepo,
                                        )
                                    }
                                }
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            ) {
                                ActivityEventRow(
                                    event = event,
                                    onActorClick = onActorClick,
                                    onClick = onActivityClick,
                                )
                                if (index < visibleRecentActivity.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        LitHubPredictiveBackContainer(
            enabled = followingFeedState.isOpen,
            dismissHandlesExit = true,
            onBack = viewModel::closeFollowingFeed,
        ) {
            LitHubAnimatedContent(
                targetState = followingFeedState.isOpen,
                transitionSpec = { reducedMotion ->
                    if (targetState) {
                        LitHubMotion.screenPushTransform(fromTabsHost = true, reducedMotion = reducedMotion)
                    } else {
                        LitHubMotion.screenPopTransform(toTabsHost = true, reducedMotion = reducedMotion)
                    }
                },
                label = "today_following_feed_subpage",
            ) { isOpen ->
                if (isOpen) {
                    FollowingActivitySubpage(
                        state = followingFeedState,
                        onBack = viewModel::closeFollowingFeed,
                        onRefresh = viewModel::refreshFollowingFeed,
                        onRetry = viewModel::retryFollowingFeed,
                        onLoadMore = viewModel::loadMoreFollowingEvents,
                        onOpenFilters = viewModel::openFollowingFilterSheet,
                        onMuteEvent = viewModel::openEventMuteSheet,
                        onOpenEvent = onOpenEvent,
                        onUserClick = onUserClick,
                    )
                }
            }
        }

        TodaySheetsHost(
            viewModel = viewModel,
            topRepo = uiState.pinnedRepos.firstOrNull() ?: uiState.allRepos.firstOrNull(),
            pinnedRepos = uiState.pinnedRepos,
            allRepos = uiState.allRepos,
            pinnedShortcuts = uiState.pinnedShortcuts,
            allSavedSearches = uiState.allSavedSearches,
            trackedWatchedRepos = uiState.trackedWatchedRepos,
            maintainedRepos = uiState.maintainedRepos,
            isLoadingMaintainedRepos = uiState.isLoadingMaintainedRepos,
            maintainedReposError = uiState.maintainedReposError,
            followingFeedPreferences = uiState.followingFeedPreferences,
            onOpenRepo = onOpenRepo,
            onOpenSearch = onOpenSearch,
        )

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding(),
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
    }
}

@Composable
private fun FollowingActivitySubpage(
    state: FollowingFeedState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilters: () -> Unit,
    onMuteEvent: (GitHubEventItem) -> Unit,
    onOpenEvent: (GitHubEventItem) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(
        listState,
        state.events.size,
        state.hasNextPage,
        state.isLoadingMore,
        state.loadMoreError,
    ) {
        if (!state.hasNextPage || state.isLoadingMore || state.loadMoreError != null || state.events.isEmpty()) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val lastVisible =
                listState.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: -1
            lastVisible >= (state.events.size - 4).coerceAtLeast(0)
        }.distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LitHubTopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = stringResource(R.string.today_back_cd),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.today_following_activity_title),
                        style =
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenFilters) {
                        Icon(
                            imageVector = LitHubIcons.VisibilityOff,
                            contentDescription = stringResource(R.string.today_filters_muted_cd),
                            tint =
                                if (state.preferences.activeMuteCount > 0 || state.preferences.hideStarForkNoise) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LitHubPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            when {
                state.isLoading && state.events.isEmpty() -> {
                    LitHubListSkeleton(
                        itemCount = 6,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                state.error != null && state.events.isEmpty() -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            error = state.error,
                            title = stringResource(R.string.today_load_activity_failed),
                            onRetry = onRetry,
                        )
                    }
                }
                state.events.isEmpty() -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.rawEventCount > 0) {
                            LitHubEmptyState(
                                title = stringResource(R.string.today_all_filtered_title),
                                subtitle = stringResource(R.string.today_all_filtered_subtitle),
                                icon = LitHubIcons.VisibilityOff,
                                actionLabel = stringResource(R.string.today_manage_filters),
                                onAction = onOpenFilters,
                            )
                        } else {
                            LitHubEmptyState(
                                title = stringResource(R.string.today_no_following_title),
                                subtitle = stringResource(R.string.today_no_following_subtitle),
                                icon = LitHubIcons.WbSunny,
                                actionLabel = stringResource(R.string.today_action_refresh),
                                onAction = onRefresh,
                            )
                        }
                    }
                }
                else -> {
                    val extended = LitHubTheme.extendedColors
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        if (state.error != null) {
                            item(key = "following-feed-error-banner", contentType = "banner") {
                                val localizedError = state.error.asString()
                                LitHubInlineStatusPill(
                                    message = "Could not refresh · $localizedError",
                                    onRetry = onRefresh,
                                    modifier =
                                        Modifier.animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                                )
                            }
                        }
                        itemsIndexed(
                            items = state.events,
                            key = { _, item -> "following-feed-${item.event.id}" },
                            contentType = { _, _ -> "following-row" },
                        ) { index, displayItem ->
                            val event = displayItem.event
                            val onActorClick =
                                remember(event.actorLogin, onUserClick) {
                                    { onUserClick(event.actorLogin) }
                                }
                            val onRepoClick =
                                remember(event, onOpenEvent) {
                                    { onOpenEvent(event) }
                                }
                            val onLongClick =
                                remember(event, onMuteEvent) {
                                    { onMuteEvent(event) }
                                }
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = LitHubMotion.ListItemPlacementSpec,
                                            fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                        ),
                            ) {
                                FollowingEventRow(
                                    displayItem = displayItem,
                                    onActorClick = onActorClick,
                                    onRepoClick = onRepoClick,
                                    onLongClick = onLongClick,
                                )
                                if (index < state.events.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)
                                }
                            }
                        }
                        item(key = "following-feed-footer", contentType = "pagination-footer") {
                            if (state.isLoadingMore) {
                                LitHubPaginationLoadingFooter(
                                    verticalPadding = 16.dp,
                                    textStyle = MaterialTheme.typography.labelMedium,
                                    textColor = extended.textTertiary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when {
                                        state.loadMoreError != null -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = state.loadMoreError.asString(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                LitHubTouchTarget(
                                                    onClick = onLoadMore,
                                                    role = Role.Button,
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(0.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        modifier = Modifier.height(28.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(horizontal = 12.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = stringResource(R.string.today_retry),
                                                                style =
                                                                    MaterialTheme.typography.labelMedium.copy(
                                                                        fontWeight = FontWeight.SemiBold,
                                                                    ),
                                                                color = MaterialTheme.colorScheme.primary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        !state.hasNextPage -> {
                                            Text(
                                                text = stringResource(R.string.today_all_caught_up),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = extended.textTertiary,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodaySheetsHost(
    viewModel: TodayViewModel,
    topRepo: RepoSummary?,
    pinnedRepos: List<RepoSummary>,
    allRepos: List<RepoSummary>,
    pinnedShortcuts: List<SavedSearch>,
    allSavedSearches: List<SavedSearch>,
    trackedWatchedRepos: List<String>,
    maintainedRepos: List<RepoSummary>,
    isLoadingMaintainedRepos: Boolean,
    maintainedReposError: GitHubError?,
    followingFeedPreferences: FollowingFeedPreferences,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()

    if (sheetState.isQuickActionSheetOpen) {
        val modalState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissQuickActions,
            sheetState = modalState,
        ) {
            TodayQuickActionSheetContent(
                topRepo = topRepo,
                onNewIssue = viewModel::onNewIssueSelected,
                onCreateRepo = viewModel::onCreateRepoSelected,
                onJumpToRepo = { repo ->
                    viewModel.dismissQuickActions()
                    onOpenRepo(repo.owner, repo.name)
                },
                onQuickSearch = {
                    viewModel.dismissQuickActions()
                    onOpenSearch()
                },
            )
        }
    }

    if (sheetState.isCreateRepoSheetOpen) {
        CreateRepoSheetContent(
            name = sheetState.repoNameDraft,
            description = sheetState.repoDescriptionDraft,
            isPrivate = sheetState.repoIsPrivate,
            autoInit = sheetState.repoAutoInit,
            isCreating = sheetState.isCreatingRepo,
            submitError = sheetState.createRepoError,
            onNameChange = viewModel::updateRepoNameDraft,
            onDescriptionChange = viewModel::updateRepoDescriptionDraft,
            onPrivateChange = viewModel::updateRepoIsPrivate,
            onAutoInitChange = viewModel::updateRepoAutoInit,
            onCancel = viewModel::dismissCreateRepoSheet,
            onSubmit = {
                viewModel.submitCreateRepo { owner, name ->
                    onOpenRepo(owner, name)
                }
            },
        )
    }

    if (sheetState.isNewIssueSheetOpen) {
        val resolvedSelectedRepo =
            remember(sheetState.selectedIssueRepoFullName, allRepos) {
                sheetState.selectedIssueRepoFullName
                    ?.takeIf { sel -> allRepos.any { it.fullName.equals(sel, ignoreCase = true) } }
                    ?: allRepos.firstOrNull()?.fullName.orEmpty()
            }
        NewIssueSheetContent(
            repos = allRepos,
            selectedRepoFullName = resolvedSelectedRepo,
            title = sheetState.issueTitleDraft,
            body = sheetState.issueBodyDraft,
            isSubmitting = sheetState.isSubmittingIssue,
            submitError = sheetState.issueSubmitError,
            onSelectRepo = viewModel::selectIssueRepo,
            onTitleChange = viewModel::updateIssueTitle,
            onBodyChange = viewModel::updateIssueBody,
            onCancel = viewModel::dismissNewIssueSheet,
            onSubmit = viewModel::submitNewIssue,
        )
    }

    if (sheetState.isPinnedReposSheetOpen) {
        val modalState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissPinnedReposSheet,
            sheetState = modalState,
        ) {
            PinnedReposSheetContent(
                pinnedRepos = pinnedRepos,
                allRepos = allRepos,
                onPinRepo = viewModel::pinRepo,
                onUnpinRepo = viewModel::unpinRepo,
                onMoveUp = viewModel::movePinnedRepoUp,
                onMoveDown = viewModel::movePinnedRepoDown,
                onClearAll = viewModel::clearPinnedRepos,
                onDismiss = viewModel::dismissPinnedReposSheet,
            )
        }
    }

    if (sheetState.isShortcutsSheetOpen) {
        val modalState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissShortcutsSheet,
            sheetState = modalState,
        ) {
            HomeShortcutsSheetContent(
                pinnedShortcuts = pinnedShortcuts,
                allSavedSearches = allSavedSearches,
                onPin = { id -> viewModel.setShortcutPinned(id, pinnedToHome = true) },
                onUnpin = { id -> viewModel.setShortcutPinned(id, pinnedToHome = false) },
                onMoveUp = viewModel::moveShortcutUp,
                onMoveDown = viewModel::moveShortcutDown,
                onDismiss = viewModel::dismissShortcutsSheet,
            )
        }
    }

    if (sheetState.isTrackedMaintainedReposSheetOpen) {
        val modalState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissTrackedMaintainedReposSheet,
            sheetState = modalState,
        ) {
            TrackedMaintainedReposSheet(
                watchedRepos = trackedWatchedRepos,
                maintainedRepos = maintainedRepos,
                isLoading = isLoadingMaintainedRepos,
                error = maintainedReposError,
                onLoadMaintainedRepos = viewModel::loadMaintainedRepos,
                onToggleRepo = viewModel::toggleWatchedRepo,
                onAddCustomRepo = viewModel::addCustomWatchedRepo,
                onResetToAuto = { viewModel.saveWatchedRepos(emptyList()) },
                onDismiss = viewModel::dismissTrackedMaintainedReposSheet,
            )
        }
    }

    if (sheetState.isFollowingFilterSheetOpen) {
        FollowingFeedFilterSheetContent(
            preferences = followingFeedPreferences,
            onToggleHideStarForkNoise = viewModel::setHideStarForkNoise,
            onToggleCollapseRepeated = viewModel::setCollapseRepeatedEvents,
            onMuteOrg = viewModel::muteOrg,
            onUnmuteOrg = viewModel::unmuteOrg,
            onMuteRepo = viewModel::muteRepo,
            onUnmuteRepo = viewModel::unmuteRepo,
            onMuteActor = viewModel::muteActor,
            onUnmuteActor = viewModel::unmuteActor,
            onClearAllMutes = viewModel::clearAllMutes,
            onDismiss = viewModel::dismissFollowingFilterSheet,
        )
    }

    val muteTarget = sheetState.muteSheetEvent
    if (muteTarget != null) {
        val modalState =
            rememberBottomSheetState(
                SheetValue.Hidden,
                setOf(SheetValue.Hidden, SheetValue.Expanded),
            )
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissEventMuteSheet,
            sheetState = modalState,
        ) {
            FollowingEventMuteSheetContent(
                event = muteTarget,
                onMuteActor = { viewModel.muteActor(muteTarget.actorLogin) },
                onMuteOrg = {
                    val org = muteTarget.repoFullName.substringBefore('/', "")
                    if (org.isNotEmpty()) viewModel.muteOrg(org)
                },
                onMuteRepo = { viewModel.muteRepo(muteTarget.repoFullName) },
                onManageFilters = {
                    viewModel.dismissEventMuteSheet()
                    viewModel.openFollowingFilterSheet()
                },
            )
        }
    }
}

@Composable
private fun TrackedItemRow(
    item: TrackedItemSummary,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val iconTint =
        when {
            item.isPullRequest && item.state == "MERGED" -> extended.purple
            item.state == "CLOSED" -> extended.coral
            else -> extended.emerald
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector =
                when {
                    item.isPullRequest && item.state == "MERGED" -> LitHubIcons.GitMerge
                    item.isPullRequest -> LitHubIcons.GitPullRequest
                    else -> LitHubIcons.ErrorOutline
                },
            contentDescription = null,
            tint = iconTint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val updatedRelative =
                rememberFormattedRelativeTime(
                    raw = item.updatedAt,
                    style = RelativeTimeStyle.COMPACT,
                )
            val meta =
                buildString {
                    append(item.repoFullName)
                    append(" · #")
                    append(item.number)
                    if (updatedRelative.isNotBlank()) {
                        append(" · ")
                        append(updatedRelative)
                    }
                }
            Text(
                text = meta,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LitHubIconButton(
            onClick = onTogglePin,
        ) {
            Icon(
                imageVector = LitHubIcons.PushPin,
                contentDescription =
                    stringResource(if (item.isPinnedManual) R.string.today_untrack_cd else R.string.today_track_cd),
                tint =
                    if (item.isPinnedManual) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        extended.textTertiary.copy(alpha = 0.55f)
                    },
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ActivePrRow(
    pr: PullRequestDetail,
    isMinimalistUi: Boolean = false,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val iconTint =
        when (pr.state) {
            PrState.OPEN -> extended.emerald
            PrState.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
            PrState.MERGED -> extended.purple
            PrState.CLOSED -> extended.coral
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector =
                if (pr.state == PrState.MERGED) {
                    LitHubIcons.GitMerge
                } else {
                    LitHubIcons.GitPullRequest
                },
            contentDescription = null,
            tint = iconTint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = pr.title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                )
                val compactCreatedAt =
                    rememberFormattedRelativeTime(
                        raw = pr.createdAtRelative,
                        style = RelativeTimeStyle.COMPACT,
                    )
                Text(
                    text = compactCreatedAt,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val reviewRequestedLabel = stringResource(R.string.today_review_requested)
                val metaSubtitle =
                    remember(
                        pr.repoFullName,
                        pr.number,
                        pr.sourceBranch,
                        pr.isReviewRequested,
                        isMinimalistUi,
                        reviewRequestedLabel,
                    ) {
                        buildAnnotatedString {
                            val base =
                                listOfNotNull(
                                    pr.repoFullName.takeIf { it.isNotBlank() },
                                    "#${pr.number}",
                                    reviewRequestedLabel.takeIf { pr.isReviewRequested },
                                ).joinToString(" · ")
                            append(base)
                            if (!isMinimalistUi && pr.sourceBranch.isNotBlank()) {
                                if (base.isNotEmpty()) append(" · ")
                                withStyle(SpanStyle(fontFamily = LitHubMonoFamily)) {
                                    append(pr.sourceBranch)
                                }
                            }
                        }
                    }
                Text(
                    text = metaSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                )

                when {
                    pr.state == PrState.DRAFT ->
                        LitHubStatusPill(
                            label = stringResource(R.string.today_pr_draft),
                            tone = LitHubStatusTone.DRAFT,
                        )
                    pr.checks.total > 0 -> {
                        val (ciLabel, ciTone) =
                            when (pr.checks.status) {
                                CheckStatus.PASSING -> "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.OPEN
                                CheckStatus.FAILING ->
                                    "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.CLOSED
                                CheckStatus.RUNNING, CheckStatus.PENDING ->
                                    "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.INFO
                            }
                        LitHubStatusPill(label = ciLabel, tone = ciTone)
                    }
                    else -> Unit
                }
            }

            if (pr.checks.total > 0 &&
                (pr.checks.status == CheckStatus.RUNNING || pr.checks.status == CheckStatus.PENDING)
            ) {
                val progressFraction = (pr.checks.passed.toFloat() / pr.checks.total.toFloat()).coerceIn(0f, 1f)

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.subtlePill,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text = "${pr.checks.passed}/${pr.checks.total}",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FollowingEventRow(
    displayItem: FollowingEventDisplayItem,
    onActorClick: () -> Unit,
    onRepoClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val event = displayItem.event
    val extended = LitHubTheme.extendedColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val avatarUrl =
        remember(event.actorLogin, event.actorAvatarUrl) {
            event.actorAvatarUrl.ifBlank { "https://github.com/${event.actorLogin}.png?size=64" }
        }
    val relativeTime =
        rememberFormattedRelativeTime(
            raw = event.createdAt,
            style = RelativeTimeStyle.COMPACT,
        )
    val formattedEvent =
        remember(event.actorLogin, displayItem.summaryText, onSurface, onSurfaceVariant) {
            buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
                    append(event.actorLogin)
                }
                append(" ")
                withStyle(SpanStyle(color = onSurfaceVariant)) {
                    append(displayItem.summaryText)
                }
            }
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onRepoClick,
                    onLongClick = onLongClick,
                ).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LitHubAvatar(
            avatarUrl = avatarUrl,
            fallbackName = event.actorLogin,
            size = 28.dp,
            onClick = onActorClick,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = formattedEvent,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = event.repoFullName,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (displayItem.count > 1) {
                    Text(
                        text = "×${displayItem.count}",
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontFamily = LitHubMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                ).padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }

        if (relativeTime.isNotBlank()) {
            Text(
                text = relativeTime,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
    }
}

internal fun dispatchActivityEventClick(
    event: ActivityEvent,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenIssue: (owner: String, repo: String, number: Int) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
) {
    val number =
        event.targetRef
            .removePrefix("#")
            .toIntOrNull()
            ?.takeIf { it > 0 }
    val repoParts = event.repoFullName.split("/")
    val owner = repoParts.getOrNull(0)?.takeIf { repoParts.size == 2 && it.isNotBlank() }
    val repo = repoParts.getOrNull(1)?.takeIf { repoParts.size == 2 && it.isNotBlank() }
    if (owner == null || repo == null) return

    when (event.targetKind) {
        ActivityTargetKind.PULL_REQUEST -> {
            if (number != null) {
                onOpenPr(event.repoFullName, number)
            } else {
                onOpenRepo(owner, repo)
            }
        }

        ActivityTargetKind.ISSUE -> {
            if (number != null) {
                onOpenIssue(owner, repo, number)
            } else {
                onOpenRepo(owner, repo)
            }
        }

        ActivityTargetKind.REPOSITORY -> onOpenRepo(owner, repo)
    }
}

@Composable
private fun ActivityEventRow(
    event: ActivityEvent,
    onActorClick: () -> Unit,
    onClick: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val formattedSummary =
        remember(
            event.actorLogin,
            event.actionSummary,
            event.targetRef,
            onSurface,
            onSurfaceVariant,
        ) {
            buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = onSurface,
                        fontWeight = FontWeight.Medium,
                    ),
                ) {
                    append(event.actorLogin)
                }
                append(" ")
                withStyle(SpanStyle(color = onSurfaceVariant)) {
                    append(event.actionSummary)
                }
                if (event.targetRef.isNotBlank() && !event.actionSummary.contains(event.targetRef)) {
                    append(" ")
                    withStyle(
                        SpanStyle(
                            fontFamily = LitHubMonoFamily,
                            color = onSurface,
                        ),
                    ) {
                        append(event.targetRef)
                    }
                }
            }
        }
    val avatarUrl =
        remember(event.actorLogin) {
            "https://github.com/${event.actorLogin}.png?size=64"
        }
    val compactTimestamp =
        rememberFormattedRelativeTime(
            raw = event.timestampRelative,
            style = RelativeTimeStyle.COMPACT,
        )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubAvatar(
            avatarUrl = avatarUrl,
            fallbackName = event.actorLogin,
            size = 28.dp,
            onClick = onActorClick,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = formattedSummary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = event.repoFullName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = compactTimestamp,
            style = LitHubMetaTextStyle,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
}

@Composable
private fun TodayQuickActionSheetContent(
    topRepo: RepoSummary?,
    onNewIssue: () -> Unit,
    onCreateRepo: () -> Unit,
    onJumpToRepo: (RepoSummary) -> Unit,
    onQuickSearch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.today_quick_actions_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LitHubGroupedCard {
            QuickActionRow(
                icon = LitHubIcons.AddCircleOutline,
                iconTint = extended.emerald,
                title = stringResource(R.string.today_quick_new_issue_title),
                subtitle =
                    topRepo?.fullName?.let {
                        stringResource(R.string.today_quick_new_issue_subtitle_repo, it)
                    }
                        ?: stringResource(R.string.today_quick_new_issue_subtitle_generic),
                onClick = onNewIssue,
            )
            QuickActionRow(
                icon = LitHubIcons.Add,
                iconTint = extended.purple,
                title = stringResource(R.string.today_quick_new_repo_title),
                subtitle = stringResource(R.string.today_quick_new_repo_subtitle),
                onClick = onCreateRepo,
            )
            if (topRepo != null) {
                QuickActionRow(
                    icon = LitHubIcons.FolderOpen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.today_quick_jump_repo_title),
                    subtitle = topRepo.fullName,
                    onClick = { onJumpToRepo(topRepo) },
                )
            }
            QuickActionRow(
                icon = LitHubIcons.Search,
                iconTint = extended.amber,
                title = stringResource(R.string.today_quick_search_title),
                subtitle = stringResource(R.string.today_quick_search_subtitle),
                onClick = onQuickSearch,
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NewIssueSheetContent(
    repos: List<RepoSummary>,
    selectedRepoFullName: String,
    title: String,
    body: String,
    isSubmitting: Boolean,
    submitError: GitHubError?,
    onSelectRepo: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onCancel,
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
                            IconButton(onClick = onCancel, enabled = !isSubmitting) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.today_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.today_new_issue_title),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    if (submitError != null) {
                        LitHubInlineStatusPill(
                            message = submitError.asString(),
                            onRetry = if (isSubmitting) null else onSubmit,
                            retryLabel = stringResource(R.string.today_retry),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.today_new_issue_repo_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = repos,
                            key = { it.id },
                            contentType = { "repo_chip" },
                        ) { repo ->
                            val selected = repo.fullName.equals(selectedRepoFullName, ignoreCase = true)
                            LitHubTouchTarget(
                                onClick = { onSelectRepo(repo.fullName) },
                                role = Role.Button,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(0.dp))
                                            .background(
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                } else {
                                                    extended.surfaceInset
                                                },
                                            ).padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = repo.fullName,
                                        style =
                                            MaterialTheme.typography.labelMedium.copy(
                                                fontWeight =
                                                    if (selected) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                            ),
                                        color =
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                LitHubOutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.today_field_title)) },
                    placeholder = { Text(stringResource(R.string.today_new_issue_title_placeholder)) },
                    singleLine = true,
                    enabled = !isSubmitting,
                )

                LitHubOutlinedTextField(
                    value = body,
                    onValueChange = onBodyChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.today_field_description_optional)) },
                    placeholder = { Text(stringResource(R.string.today_new_issue_desc_placeholder)) },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSubmitting,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCancel,
                        enabled = !isSubmitting,
                    ) {
                        Text(stringResource(R.string.today_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSubmit,
                        enabled = !isSubmitting && title.isNotBlank() && selectedRepoFullName.isNotBlank(),
                        shape = RoundedCornerShape(0.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            stringResource(
                                if (isSubmitting) R.string.today_creating else R.string.today_create_issue,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateRepoSheetContent(
    name: String,
    description: String,
    isPrivate: Boolean,
    autoInit: Boolean,
    isCreating: Boolean,
    submitError: GitHubError?,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPrivateChange: (Boolean) -> Unit,
    onAutoInitChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onCancel,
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
                            IconButton(onClick = onCancel, enabled = !isCreating) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.today_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.today_create_repo_title),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    if (submitError != null) {
                        LitHubInlineStatusPill(
                            message = submitError.asString(),
                            onRetry = if (isCreating) null else onSubmit,
                            retryLabel = stringResource(R.string.today_retry),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LitHubOutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.today_repo_name_label)) },
                    placeholder = { Text(stringResource(R.string.today_repo_name_placeholder)) },
                    singleLine = true,
                    enabled = !isCreating,
                )

                LitHubOutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.today_field_description_optional)) },
                    placeholder = { Text(stringResource(R.string.today_repo_desc_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isCreating,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.today_private_repo),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.today_private_repo_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val sheetHaptics = rememberLitHubHaptics()
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { checked ->
                            if (checked) sheetHaptics.toggleOn() else sheetHaptics.toggleOff()
                            onPrivateChange(checked)
                        },
                        enabled = !isCreating,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.today_init_readme),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.today_init_readme_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val autoInitHaptics = rememberLitHubHaptics()
                    Switch(
                        checked = autoInit,
                        onCheckedChange = { checked ->
                            if (checked) autoInitHaptics.toggleOn() else autoInitHaptics.toggleOff()
                            onAutoInitChange(checked)
                        },
                        enabled = !isCreating,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCancel,
                        enabled = !isCreating,
                    ) {
                        Text(stringResource(R.string.today_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val submitHaptics = rememberLitHubHaptics()
                    Button(
                        onClick = {
                            submitHaptics.confirm()
                            onSubmit()
                        },
                        enabled = !isCreating && name.isNotBlank(),
                        shape = RoundedCornerShape(0.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            stringResource(
                                if (isCreating) {
                                    R.string.today_creating
                                } else {
                                    R.string.today_create_repo_action
                                },
                            ),
                        )
                    }
                }
            }
        }
    }
}

private enum class MuteEntryKind(
    val label: String,
    val placeholder: String,
) {
    ORG("Org", "e.g. KDE"),
    REPO("Repo", "e.g. QwenLM/qwen-code"),
    USER("User / Bot", "e.g. qwen-code-review-bot"),
}

@Composable
private fun FollowingFeedFilterSheetContent(
    preferences: FollowingFeedPreferences,
    onToggleHideStarForkNoise: (Boolean) -> Unit,
    onToggleCollapseRepeated: (Boolean) -> Unit,
    onMuteOrg: (String) -> Unit,
    onUnmuteOrg: (String) -> Unit,
    onMuteRepo: (String) -> Unit,
    onUnmuteRepo: (String) -> Unit,
    onMuteActor: (String) -> Unit,
    onUnmuteActor: (String) -> Unit,
    onClearAllMutes: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var selectedKind by remember { mutableStateOf(MuteEntryKind.ORG) }
    var draftValue by remember { mutableStateOf("") }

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
                                    contentDescription = stringResource(R.string.today_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.today_following_filters_title),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        actions = {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.today_action_done))
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            val filterHaptics = rememberLitHubHaptics()
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Toggle 1: Hide Star & Fork noise
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(0.dp))
                            .clickable {
                                val next = !preferences.hideStarForkNoise
                                if (next) filterHaptics.toggleOn() else filterHaptics.toggleOff()
                                onToggleHideStarForkNoise(next)
                            }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.today_hide_star_fork_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = stringResource(R.string.today_hide_star_fork_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                        )
                    }
                    Switch(
                        checked = preferences.hideStarForkNoise,
                        onCheckedChange = { checked ->
                            if (checked) filterHaptics.toggleOn() else filterHaptics.toggleOff()
                            onToggleHideStarForkNoise(checked)
                        },
                    )
                }

                // Toggle 2: Collapse repeated events
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(0.dp))
                            .clickable {
                                val next = !preferences.collapseRepeatedEvents
                                if (next) filterHaptics.toggleOn() else filterHaptics.toggleOff()
                                onToggleCollapseRepeated(next)
                            }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.today_collapse_repeated_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = stringResource(R.string.today_collapse_repeated_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                        )
                    }
                    Switch(
                        checked = preferences.collapseRepeatedEvents,
                        onCheckedChange = { checked ->
                            if (checked) filterHaptics.toggleOn() else filterHaptics.toggleOff()
                            onToggleCollapseRepeated(checked)
                        },
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.today_add_mute_rule),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MuteEntryKind.entries.forEach { kind ->
                        val selected = selectedKind == kind
                        Surface(
                            onClick = {
                                filterHaptics.segmentTick()
                                selectedKind = kind
                            },
                            shape = RoundedCornerShape(0.dp),
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    extended.surfaceInset
                                },
                        ) {
                            Text(
                                text = kind.localizedLabel(),
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontWeight =
                                            if (selected) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Medium
                                            },
                                    ),
                                color =
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = draftValue,
                        onValueChange = { draftValue = it },
                        placeholder = { Text(selectedKind.placeholder) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val value = draftValue.trim().removePrefix("@")
                            if (value.isNotEmpty()) {
                                when (selectedKind) {
                                    MuteEntryKind.ORG -> onMuteOrg(value)
                                    MuteEntryKind.REPO -> onMuteRepo(value)
                                    MuteEntryKind.USER -> onMuteActor(value)
                                }
                                draftValue = ""
                            }
                        },
                        enabled = draftValue.isNotBlank(),
                        shape = RoundedCornerShape(0.dp),
                    ) {
                        Text(stringResource(R.string.today_action_mute))
                    }
                }

                if (preferences.activeMuteCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.today_muted_count, preferences.activeMuteCount),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        TextButton(onClick = onClearAllMutes) {
                            Text(stringResource(R.string.today_clear_all))
                        }
                    }

                    if (preferences.mutedOrgs.isNotEmpty()) {
                        MutedChipGroup(
                            label = stringResource(R.string.today_mute_orgs),
                            items = preferences.mutedOrgs.sorted(),
                            onRemove = onUnmuteOrg,
                        )
                    }
                    if (preferences.mutedRepos.isNotEmpty()) {
                        MutedChipGroup(
                            label = stringResource(R.string.today_mute_repos),
                            items = preferences.mutedRepos.sorted(),
                            onRemove = onUnmuteRepo,
                        )
                    }
                    if (preferences.mutedActors.isNotEmpty()) {
                        MutedChipGroup(
                            label = stringResource(R.string.today_mute_users),
                            items = preferences.mutedActors.sorted(),
                            onRemove = onUnmuteActor,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.today_mute_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MutedChipGroup(
    label: String,
    items: List<String>,
    onRemove: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extended.textTertiary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { entry ->
                Surface(
                    onClick = { onRemove(entry) },
                    shape = RoundedCornerShape(0.dp),
                    color = extended.surfaceInset,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = entry,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = LitHubMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = LitHubIcons.Close,
                            contentDescription = stringResource(R.string.today_unmute_cd, entry),
                            modifier = Modifier.size(13.dp),
                            tint = extended.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowingEventMuteSheetContent(
    event: GitHubEventItem,
    onMuteActor: () -> Unit,
    onMuteOrg: () -> Unit,
    onMuteRepo: () -> Unit,
    onManageFilters: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val org = event.repoFullName.substringBefore('/', "")

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.today_mute_sheet_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
            text = "${event.actorLogin} · ${event.repoFullName}",
            style = MaterialTheme.typography.bodySmall,
            color = extended.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))

        MuteActionRow(
            title = stringResource(R.string.today_mute_user_title, event.actorLogin),
            subtitle = stringResource(R.string.today_mute_user_desc),
            onClick = onMuteActor,
        )
        if (org.isNotEmpty()) {
            MuteActionRow(
                title = stringResource(R.string.today_mute_org_title, org),
                subtitle = stringResource(R.string.today_mute_org_desc, org),
                onClick = onMuteOrg,
            )
        }
        if (event.repoFullName.isNotBlank()) {
            MuteActionRow(
                title = stringResource(R.string.today_mute_repo_title, event.repoFullName),
                subtitle = stringResource(R.string.today_mute_repo_desc),
                onClick = onMuteRepo,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        MuteActionRow(
            title = stringResource(R.string.today_manage_filters_muted_title),
            subtitle = stringResource(R.string.today_manage_filters_muted_desc),
            onClick = onManageFilters,
        )
    }
}

@Composable
private fun MuteActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(0.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = extended.textTertiary,
        )
    }
}

@Composable
private fun PinnedReposSheetContent(
    pinnedRepos: List<RepoSummary>,
    allRepos: List<RepoSummary>,
    onPinRepo: (String) -> Unit,
    onUnpinRepo: (String) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var searchQuery by remember { mutableStateOf("") }
    val pinnedIds = remember(pinnedRepos) { pinnedRepos.mapTo(HashSet(pinnedRepos.size)) { it.id } }
    val availableRepos =
        remember(allRepos, pinnedIds, searchQuery) {
            val q = searchQuery.trim()
            allRepos.filter { repo ->
                repo.id !in pinnedIds &&
                    (
                        q.isEmpty() ||
                            repo.fullName.contains(
                                q,
                                ignoreCase =
                                true,
                            ) ||
                            repo.description.contains(q, ignoreCase = true)
                    )
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.today_pinned_repos_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.today_pinned_repos_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                )
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.today_action_done))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.today_pinned_count, pinnedRepos.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                )
                if (pinnedRepos.isNotEmpty()) {
                    PinnedReposClearAllAction(onClick = onClearAll)
                }
            }

            if (pinnedRepos.isEmpty()) {
                Text(
                    text = stringResource(R.string.today_pinned_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            } else {
                pinnedRepos.forEachIndexed { index, repo ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = repo.fullName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (repo.primaryLanguage.isNotBlank()) {
                                Text(
                                    text = repo.primaryLanguage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                        ) {
                            LitHubIconButton(
                                onClick = { onMoveUp(repo.id) },
                                enabled = index > 0,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.today_move_up_cd),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            LitHubIconButton(
                                onClick = { onMoveDown(repo.id) },
                                enabled = index < pinnedRepos.lastIndex,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.today_move_down_cd),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            LitHubIconButton(
                                onClick = { onUnpinRepo(repo.id) },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Close,
                                    contentDescription = stringResource(R.string.today_unpin_cd),
                                    tint = extended.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    if (index < pinnedRepos.lastIndex) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.today_add_repo_section),
                style = MaterialTheme.typography.labelSmall,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            if (allRepos.size > 5) {
                LitHubOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.today_filter_cached_repos)) },
                    singleLine = true,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            if (availableRepos.isEmpty()) {
                Text(
                    text =
                        stringResource(
                            if (searchQuery.isBlank()) {
                                R.string.today_all_cached_pinned
                            } else {
                                R.string.today_no_matching_repos
                            },
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            } else {
                availableRepos.forEachIndexed { index, repo ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPinRepo(repo.id) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = repo.fullName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (repo.primaryLanguage.isNotBlank()) {
                                Text(
                                    text = repo.primaryLanguage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = LitHubIcons.Add,
                            contentDescription = stringResource(R.string.today_action_pin),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (index < availableRepos.lastIndex) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackedMaintainedReposSheet(
    watchedRepos: List<String>,
    maintainedRepos: List<RepoSummary>,
    isLoading: Boolean,
    error: GitHubError?,
    onLoadMaintainedRepos: (forceRefresh: Boolean) -> Unit,
    onToggleRepo: (String) -> Unit,
    onAddCustomRepo: (String) -> Boolean,
    onResetToAuto: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var customInput by remember { mutableStateOf("") }
    var customInputError by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onLoadMaintainedRepos(false)
    }

    val watchedLowerSet =
        remember(watchedRepos) {
            watchedRepos.mapTo(HashSet(watchedRepos.size)) { it.lowercase() }
        }
    val maintainedLowerSet =
        remember(maintainedRepos) {
            maintainedRepos.mapTo(HashSet(maintainedRepos.size)) { it.fullName.lowercase() }
        }
    val customWatchedRepos =
        remember(watchedRepos, maintainedLowerSet) {
            watchedRepos.filter { it.lowercase() !in maintainedLowerSet }
        }
    val filteredMaintainedRepos =
        remember(maintainedRepos, searchQuery) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                maintainedRepos
            } else {
                maintainedRepos.filter { repo ->
                    repo.fullName.contains(q, ignoreCase = true) ||
                        repo.description.contains(q, ignoreCase = true)
                }
            }
        }

    val invalidInputErrorText = stringResource(R.string.today_custom_input_error)
    val submitCustomRepo = {
        val normalized = normalizeWatchedRepoInput(customInput)
        if (normalized == null) {
            customInputError = invalidInputErrorText
        } else {
            val accepted = onAddCustomRepo(customInput)
            if (accepted) {
                customInput = ""
                customInputError = null
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.today_maintained_repos_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.today_maintained_repos_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                )
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.today_action_done))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubOutlinedTextField(
                value = customInput,
                onValueChange = {
                    customInput = it
                    if (customInputError != null) customInputError = null
                },
                placeholder = { Text(stringResource(R.string.today_repo_input_placeholder)) },
                isError = customInputError != null,
                supportingText = customInputError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitCustomRepo() }),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = submitCustomRepo,
                enabled = customInput.isNotBlank(),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Text(stringResource(R.string.today_action_add))
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text =
                    if (watchedRepos.isEmpty()) {
                        stringResource(R.string.today_auto_mode_top_8)
                    } else {
                        stringResource(R.string.today_watching_count, watchedRepos.size)
                    },
                style = MaterialTheme.typography.labelSmall,
                color = extended.textTertiary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (watchedRepos.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.today_reset_to_auto),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = extended.coral,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .clickable(onClick = onResetToAuto)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                LitHubIconButton(
                    onClick = { onLoadMaintainedRepos(true) },
                    enabled = !isLoading,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Sync,
                        contentDescription = stringResource(R.string.today_refresh_maintained_cd),
                        tint = extended.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (isLoading && maintainedRepos.isNotEmpty()) {
            LinearProgressIndicator(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
        ) {
            if (customWatchedRepos.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.today_section_custom),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                customWatchedRepos.forEachIndexed { index, fullName ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onToggleRepo(fullName) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.CheckBox,
                            contentDescription = stringResource(R.string.today_watched_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fullName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.today_custom_repo_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                    }
                    if (index < customWatchedRepos.lastIndex) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (maintainedRepos.size > 6) {
                LitHubOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.today_filter_maintained_placeholder)) },
                    singleLine = true,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            when {
                isLoading && maintainedRepos.isEmpty() -> {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.today_loading_maintained),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                error != null && maintainedRepos.isEmpty() -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = error.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.coral,
                        )
                        TextButton(
                            onClick = { onLoadMaintainedRepos(true) },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.today_retry))
                        }
                    }
                }
                filteredMaintainedRepos.isEmpty() -> {
                    Text(
                        text =
                            if (searchQuery.isBlank()) {
                                stringResource(R.string.today_no_maintained_found)
                            } else {
                                stringResource(R.string.today_no_matching_repos)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
                else -> {
                    filteredMaintainedRepos.forEachIndexed { index, repo ->
                        val isWatched = repo.fullName.lowercase() in watchedLowerSet
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleRepo(repo.fullName) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector =
                                    if (isWatched) {
                                        LitHubIcons.CheckBox
                                    } else {
                                        LitHubIcons.CheckBoxOutlineBlank
                                    },
                                contentDescription =
                                    stringResource(
                                        if (isWatched) {
                                            R.string.today_watched_cd
                                        } else {
                                            R.string.today_not_watched_cd
                                        },
                                    ),
                                tint =
                                    if (isWatched) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.textTertiary
                                    },
                                modifier = Modifier.size(20.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = repo.fullName,
                                        style =
                                            MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isWatched) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (repo.isPrivate) {
                                        Text(
                                            text = stringResource(R.string.today_badge_private),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.textTertiary,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (repo.openIssuesCount > 0) {
                                        Text(
                                            text = stringResource(R.string.today_open_count, repo.openIssuesCount),
                                            style = LitHubMetaTextStyle,
                                            color = extended.emerald,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Star,
                                            contentDescription = null,
                                            tint = extended.textTertiary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = repo.starsCount.toString(),
                                            style = LitHubMetaTextStyle,
                                            color = extended.textTertiary,
                                        )
                                    }
                                    if (repo.primaryLanguage.isNotBlank()) {
                                        Text(
                                            text = repo.primaryLanguage,
                                            style = LitHubMetaTextStyle,
                                            color = extended.textTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (index < filteredMaintainedRepos.lastIndex) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackedKindHeaderAction(
    trackedFilter: TrackedFilter,
    trackedKind: TrackedItemKind,
    onCycleTrackedKind: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isReview = trackedFilter == TrackedFilter.REVIEW_REQUESTED
    val isMaintained = trackedFilter == TrackedFilter.MAINTAINED
    val toggleEnabled = !isReview && !isMaintained
    LitHubInlineAction(
        onClick = onCycleTrackedKind,
        enabled = toggleEnabled,
        contentPadding = PaddingValues(horizontal = 8.dp),
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier.alpha(if (isMaintained) 0f else 1f),
    ) {
        Text(
            text = if (isReview) stringResource(R.string.today_tracked_kind_prs) else trackedKind.localizedLabel(),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color =
                if (toggleEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.textTertiary
                },
        )
    }
}

@Composable
internal fun PinnedReposHeaderAction(
    isUsingPinnedRepos: Boolean,
    onClick: () -> Unit,
) {
    LitHubInlineAction(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            text = stringResource(if (isUsingPinnedRepos) R.string.today_action_edit else R.string.today_action_pin),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TrackedFilter.localizedLabel(): String =
    when (this) {
        TrackedFilter.ASSIGNED -> stringResource(R.string.today_tracked_filter_assigned)
        TrackedFilter.REVIEW_REQUESTED -> stringResource(R.string.today_tracked_filter_review)
        TrackedFilter.AUTHORED -> stringResource(R.string.today_tracked_filter_created)
        TrackedFilter.MENTIONED -> stringResource(R.string.today_tracked_filter_mentioned)
        TrackedFilter.MAINTAINED -> stringResource(R.string.today_tracked_filter_maintained)
        TrackedFilter.PINNED -> stringResource(R.string.today_tracked_filter_pinned)
    }

@Composable
private fun TrackedItemKind.localizedLabel(): String =
    when (this) {
        TrackedItemKind.ALL -> stringResource(R.string.today_tracked_kind_all)
        TrackedItemKind.PR -> stringResource(R.string.today_tracked_kind_prs)
        TrackedItemKind.ISSUE -> stringResource(R.string.today_tracked_kind_issues)
    }

@Composable
private fun MuteEntryKind.localizedLabel(): String =
    when (this) {
        MuteEntryKind.ORG -> stringResource(R.string.today_mute_kind_org)
        MuteEntryKind.REPO -> stringResource(R.string.today_mute_kind_repo)
        MuteEntryKind.USER -> stringResource(R.string.today_mute_kind_user)
    }

@Composable
internal fun FollowingFeedHeaderActions(
    muteCount: Int,
    hideStarForkNoise: Boolean,
    hideSocialMetrics: Boolean,
    onOpenFilter: () -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
    ) {
        LitHubTouchTarget(
            onClick = onOpenFilter,
            role = Role.Button,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.VisibilityOff,
                    contentDescription = stringResource(R.string.today_filter_activity_cd),
                    modifier = Modifier.size(14.dp),
                    tint =
                        if (muteCount > 0 || hideStarForkNoise) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            LitHubTheme.extendedColors.textTertiary
                        },
                )
                if (muteCount > 0 && !hideSocialMetrics) {
                    Text(
                        text = "$muteCount",
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        LitHubTouchTarget(
            onClick = onSeeAll,
            role = Role.Button,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.today_see_all),
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = LitHubIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
internal fun PinnedReposClearAllAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LitHubTouchTarget(
        onClick = onClick,
        role = Role.Button,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.today_clear_all),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = extended.coral,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SavedSearchShortcutRow(
    savedSearch: SavedSearch,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = savedSearchScopeIcon(savedSearch.scope),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = savedSearch.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = savedSearch.query,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = LitHubMonoFamily),
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        savedSearch.lastMatchCount?.let { count ->
            Spacer(modifier = Modifier.width(8.dp))
            ShortcutMatchCountPill(count = count)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ShortcutMatchCountPill(count: Int) {
    val extended = LitHubTheme.extendedColors
    val countCd = pluralStringResource(R.plurals.today_shortcut_count_cd, count, count)
    Surface(
        color = extended.subtlePill,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.semantics { contentDescription = countCd },
    ) {
        Text(
            text = formatShortcutMatchCount(count),
            style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun HomeShortcutsSheetContent(
    pinnedShortcuts: List<SavedSearch>,
    allSavedSearches: List<SavedSearch>,
    onPin: (Long) -> Unit,
    onUnpin: (Long) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val unpinnedSavedSearches =
        remember(allSavedSearches) {
            allSavedSearches.filterNot { it.pinnedToHome }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp),
    ) {
        HomeShortcutsSheetHeader(onDismiss = onDismiss)
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.today_pinned_count, pinnedShortcuts.size),
                style = MaterialTheme.typography.labelSmall,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            if (pinnedShortcuts.isEmpty()) {
                Text(
                    text = stringResource(R.string.today_shortcuts_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            } else {
                pinnedShortcuts.forEachIndexed { index, shortcut ->
                    PinnedShortcutSheetRow(
                        shortcut = shortcut,
                        canMoveUp = index > 0,
                        canMoveDown = index < pinnedShortcuts.lastIndex,
                        onMoveUp = { onMoveUp(shortcut.id) },
                        onMoveDown = { onMoveDown(shortcut.id) },
                        onUnpin = { onUnpin(shortcut.id) },
                    )
                }
            }
            if (unpinnedSavedSearches.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.today_more_saved_searches),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
                unpinnedSavedSearches.forEach { saved ->
                    UnpinnedSavedSearchSheetRow(saved = saved, onPin = { onPin(saved.id) })
                }
            }
        }
    }
}

@Composable
private fun HomeShortcutsSheetHeader(onDismiss: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.today_shortcuts_sheet_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.today_shortcuts_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
            )
        }
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.today_action_done))
        }
    }
}

@Composable
private fun PinnedShortcutSheetRow(
    shortcut: SavedSearch,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onUnpin: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = savedSearchScopeIcon(shortcut.scope),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = shortcut.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = shortcut.query,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = LitHubMonoFamily),
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
        ) {
            LitHubIconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.today_move_up_cd),
                    modifier = Modifier.size(20.dp),
                )
            }
            LitHubIconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.today_move_down_cd),
                    modifier = Modifier.size(20.dp),
                )
            }
            LitHubIconButton(onClick = onUnpin) {
                Icon(
                    imageVector = LitHubIcons.Close,
                    contentDescription = stringResource(R.string.today_unpin_cd),
                    tint = extended.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun UnpinnedSavedSearchSheetRow(
    saved: SavedSearch,
    onPin: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = savedSearchScopeIcon(saved.scope),
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = saved.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = saved.query,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = LitHubMonoFamily),
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onPin) {
            Text(stringResource(R.string.today_action_pin))
        }
    }
}

private fun savedSearchScopeIcon(scope: SearchScope): ImageVector =
    when (scope) {
        SearchScope.REPOSITORIES -> LitHubIcons.Folder
        SearchScope.USERS -> LitHubIcons.Person
        SearchScope.ISSUES -> LitHubIcons.ErrorOutline
        SearchScope.PULL_REQUESTS -> LitHubIcons.GitPullRequest
        SearchScope.CODE -> LitHubIcons.Code
        SearchScope.COMMITS -> LitHubIcons.Commit
    }

private const val SHORTCUT_COUNT_LARGE_THRESHOLD = 100_000
private const val SHORTCUT_COUNT_THOUSAND = 1_000
private const val SHORTCUT_COUNT_HUNDRED = 100
private const val SHORTCUT_COUNT_TEN = 10

internal fun formatShortcutMatchCount(count: Int): String =
    when {
        count >= SHORTCUT_COUNT_LARGE_THRESHOLD -> "${count / SHORTCUT_COUNT_THOUSAND}k"
        count >= SHORTCUT_COUNT_THOUSAND -> {
            val tenths = (count / SHORTCUT_COUNT_HUNDRED) % SHORTCUT_COUNT_TEN
            if (tenths == 0) {
                "${count / SHORTCUT_COUNT_THOUSAND}k"
            } else {
                "${count / SHORTCUT_COUNT_THOUSAND}.${tenths}k"
            }
        }
        else -> count.toString()
    }
