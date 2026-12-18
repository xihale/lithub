package com.lithub.android.feature.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenSearch: () -> Unit = {},
    onToggleTheme: (() -> Unit)? = null,
    onUserClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val followingFeedState by viewModel.followingFeedState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.quickFeedbackMessage) {
        val message = uiState.quickFeedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearQuickFeedback()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val extended = LitHubTheme.extendedColors
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = 24.dp,
                ),
            ) {
                item(key = "today-header", contentType = "header") {
                    LitHubScreenHeader(
                        title = "Today",
                        trailing = {
                            IconButton(onClick = onOpenSearch) {
                                Icon(
                                    imageVector = LitHubIcons.Search,
                                    contentDescription = "Quick search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = viewModel::openQuickActions) {
                                Icon(
                                    imageVector = LitHubIcons.Add,
                                    contentDescription = "Quick actions",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        },
                    )
                }

                if (uiState.errorMessage != null) {
                    item(key = "today-error-banner", contentType = "banner") {
                        LitHubGroupedCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sync failed",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = extended.coral,
                                    )
                                    Text(
                                        text = uiState.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = viewModel::refresh) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                val displayRepos = uiState.displayRepos
                if (uiState.isLoading) {
                    item(key = "today-loading-state", contentType = "loading") {
                        LitHubListSkeleton(
                            itemCount = 5,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                        )
                    }
                } else if (
                    uiState.activePullRequests.isEmpty() &&
                    displayRepos.isEmpty() &&
                    uiState.followingEvents.isEmpty() &&
                    uiState.recentActivity.isEmpty()
                ) {
                    item(key = "today-empty-state", contentType = "empty") {
                        LitHubEmptyState(
                            title = "All clear",
                            subtitle = "No open pull requests, repositories, or recent activity yet.",
                            icon = LitHubIcons.WbSunny,
                            actionLabel = "Refresh from GitHub",
                            onAction = viewModel::refresh,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                        )
                    }
                } else if (uiState.visiblePullRequests.isNotEmpty()) {
                    val visiblePrs = uiState.visiblePullRequests
                    item(key = "active-prs-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "ACTIVE PRS",
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 2.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            trailing = {
                                Text(
                                    text = "${uiState.openPrCount} open",
                                    style = LitHubMetaTextStyle,
                                    color = extended.textTertiary,
                                )
                            },
                        )
                    }
                    itemsIndexed(
                        items = visiblePrs,
                        key = { _, pr -> "pr-${pr.id}" },
                        contentType = { _, _ -> "pr-row" },
                    ) { index, pr ->
                        val onPrClick = remember(pr.repoFullName, pr.number, onOpenPr) {
                            { onOpenPr(pr.repoFullName, pr.number) }
                        }
                        Column(
                            modifier = Modifier.animateItem(
                                fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                            ),
                        ) {
                            ActivePrRow(
                                pr = pr,
                                onClick = onPrClick,
                            )
                            if (index < visiblePrs.lastIndex || uiState.openPrCount > 4) {
                                LitHubHairlineDivider(startIndent = 46.dp)
                            }
                        }
                    }
                    if (uiState.openPrCount > 4) {
                        item(key = "active-prs-toggle", contentType = "pr-toggle") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                    )
                                    .clickable(onClick = viewModel::toggleShowAllPrs)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (uiState.showAllPrs) {
                                        "Show fewer"
                                    } else {
                                        "View all ${uiState.openPrCount} open"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "active-prs-empty", contentType = "empty-section") {
                        Column(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LitHubSectionHeader(
                                title = "ACTIVE PRS",
                            )
                            LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = "No open pull requests",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (displayRepos.isNotEmpty()) {
                    item(key = "pinned-repos-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = if (uiState.isUsingPinnedRepos) "PINNED REPOSITORIES" else "RECENT REPOSITORIES",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 2.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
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
                        val onRepoClick = remember(repo.owner, repo.name, onOpenRepo) {
                            { onOpenRepo(repo.owner, repo.name) }
                        }
                        val onRepoOwnerClick = remember(repo.owner, onUserClick) {
                            { onUserClick(repo.owner) }
                        }
                        Column(
                            modifier = Modifier.animateItem(
                                fadeInSpec = LitHubMotion.ListItemFadeSpec,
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
                                LitHubHairlineDivider(startIndent = 16.dp)
                            }
                        }
                    }
                }

                if (uiState.followingEvents.isNotEmpty()) {
                    item(key = "following-activity-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "FOLLOWING ACTIVITY",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 2.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            trailing = {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = viewModel::openFollowingFeed)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "See all",
                                        style = MaterialTheme.typography.labelMedium.copy(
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
                            },
                        )
                    }
                    itemsIndexed(
                        items = uiState.followingEvents,
                        key = { _, event -> "following-${event.id}" },
                        contentType = { _, _ -> "following-row" },
                    ) { index, event ->
                        val onActorClick = remember(event.actorLogin, onUserClick) {
                            { onUserClick(event.actorLogin) }
                        }
                        val onRepoClick = remember(event.repoFullName, onOpenRepo) {
                            {
                                val parts = event.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.animateItem(
                                fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                            ),
                        ) {
                            FollowingEventRow(
                                event = event,
                                onActorClick = onActorClick,
                                onRepoClick = onRepoClick,
                            )
                            if (index < uiState.followingEvents.lastIndex) {
                                LitHubHairlineDivider(startIndent = 56.dp)
                            }
                        }
                    }
                } else if (uiState.recentActivity.isNotEmpty()) {
                    item(key = "recent-activity-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "RECENT ACTIVITY",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 2.dp)
                                .animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                        )
                    }
                    itemsIndexed(
                        items = uiState.recentActivity,
                        key = { _, event -> "activity-${event.id}" },
                        contentType = { _, _ -> "activity-row" },
                    ) { index, event ->
                        val onActorClick = remember(event.actorLogin, onUserClick) {
                            { onUserClick(event.actorLogin) }
                        }
                        val onActivityClick = remember(event.targetRef, event.repoFullName, onOpenPr, onOpenRepo) {
                            {
                                val prNum = event.targetRef
                                    .removePrefix("#")
                                    .toIntOrNull()
                                if (prNum != null) {
                                    onOpenPr(event.repoFullName, prNum)
                                } else {
                                    val parts = event.repoFullName.split("/")
                                    if (parts.size == 2) {
                                        onOpenRepo(parts[0], parts[1])
                                    }
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.animateItem(
                                fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                            ),
                        ) {
                            ActivityEventRow(
                                event = event,
                                onActorClick = onActorClick,
                                onClick = onActivityClick,
                            )
                            if (index < uiState.recentActivity.lastIndex) {
                                LitHubHairlineDivider(startIndent = 56.dp)
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }

        LitHubPredictiveBackContainer(
            enabled = followingFeedState.isOpen,
            onBack = viewModel::closeFollowingFeed,
        ) {
            AnimatedContent(
                targetState = followingFeedState.isOpen,
                transitionSpec = {
                    if (targetState) {
                        LitHubMotion.screenPushTransform(fromTabsHost = true)
                    } else {
                        LitHubMotion.screenPopTransform(toTabsHost = true)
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
                        onOpenRepo = onOpenRepo,
                        onUserClick = onUserClick,
                    )
                }
            }
        }
    }

    TodaySheetsHost(
        viewModel = viewModel,
        topRepo = uiState.pinnedRepos.firstOrNull() ?: uiState.allRepos.firstOrNull(),
        allRepos = uiState.allRepos,
        onOpenRepo = onOpenRepo,
        onOpenSearch = onOpenSearch,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FollowingActivitySubpage(
    state: FollowingFeedState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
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
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= (state.events.size - 4).coerceAtLeast(0)
        }
            .distinctUntilChanged()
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
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = "Following Activity",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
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
                state.errorMessage != null && state.events.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            title = "Couldn't load activity",
                            message = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }
                state.events.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubEmptyState(
                            title = "No following activity",
                            subtitle = "Events from people and repositories you follow will appear here.",
                            icon = LitHubIcons.WbSunny,
                            actionLabel = "Refresh",
                            onAction = onRefresh,
                        )
                    }
                }
                else -> {
                    val extended = LitHubTheme.extendedColors
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        itemsIndexed(
                            items = state.events,
                            key = { _, event -> "following-feed-${event.id}" },
                            contentType = { _, _ -> "following-row" },
                        ) { index, event ->
                            val onActorClick = remember(event.actorLogin, onUserClick) {
                                { onUserClick(event.actorLogin) }
                            }
                            val onRepoClick = remember(event.repoFullName, onOpenRepo) {
                                {
                                    val parts = event.repoFullName.split("/")
                                    if (parts.size == 2) {
                                        onOpenRepo(parts[0], parts[1])
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = LitHubMotion.ListItemFadeSpec,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            ) {
                                FollowingEventRow(
                                    event = event,
                                    onActorClick = onActorClick,
                                    onRepoClick = onRepoClick,
                                )
                                if (index < state.events.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 56.dp)
                                }
                            }
                        }
                        item(key = "following-feed-footer", contentType = "pagination-footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    state.isLoadingMore -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = "Loading more…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = extended.textTertiary,
                                            )
                                        }
                                    }
                                    state.loadMoreError != null -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = state.loadMoreError,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Surface(
                                                onClick = onLoadMore,
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.height(28.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Retry",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    state.hasNextPage -> {
                                        Surface(
                                            onClick = onLoadMore,
                                            shape = RoundedCornerShape(4.dp),
                                            color = extended.surfaceInset,
                                            modifier = Modifier.height(32.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "Load more",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        Text(
                                            text = "You're all caught up",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodaySheetsHost(
    viewModel: TodayViewModel,
    topRepo: RepoSummary?,
    allRepos: List<RepoSummary>,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()

    if (sheetState.isQuickActionSheetOpen) {
        val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissCreateRepoSheet,
            sheetState = modalState,
        ) {
            CreateRepoSheetContent(
                name = sheetState.repoNameDraft,
                description = sheetState.repoDescriptionDraft,
                isPrivate = sheetState.repoIsPrivate,
                autoInit = sheetState.repoAutoInit,
                isCreating = sheetState.isCreatingRepo,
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
    }

    if (sheetState.isNewIssueSheetOpen) {
        val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val resolvedSelectedRepo = remember(sheetState.selectedIssueRepoFullName, allRepos) {
            sheetState.selectedIssueRepoFullName
                ?.takeIf { sel -> allRepos.any { it.fullName.equals(sel, ignoreCase = true) } }
                ?: allRepos.firstOrNull()?.fullName.orEmpty()
        }
        LitHubModalBottomSheet(
            onDismissRequest = viewModel::dismissNewIssueSheet,
            sheetState = modalState,
        ) {
            NewIssueSheetContent(
                repos = allRepos,
                selectedRepoFullName = resolvedSelectedRepo,
                title = sheetState.issueTitleDraft,
                body = sheetState.issueBodyDraft,
                isSubmitting = sheetState.isSubmittingIssue,
                onSelectRepo = viewModel::selectIssueRepo,
                onTitleChange = viewModel::updateIssueTitle,
                onBodyChange = viewModel::updateIssueBody,
                onCancel = viewModel::dismissNewIssueSheet,
                onSubmit = viewModel::submitNewIssue,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivePrRow(
    pr: PullRequestDetail,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val density = LocalDensity.current
    val iconTint = when (pr.state) {
        PrState.OPEN -> extended.emerald
        PrState.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
        PrState.MERGED -> extended.purple
        PrState.CLOSED -> extended.coral
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = if (pr.state == PrState.MERGED) {
                LitHubIcons.GitMerge
            } else {
                LitHubIcons.GitPullRequest
            },
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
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
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                )
                val compactCreatedAt = remember(pr.createdAtRelative) {
                    formatRelativeTime(pr.createdAtRelative).removeSuffix(" ago")
                }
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
                val metaSubtitle = remember(pr.repoFullName, pr.number, pr.sourceBranch) {
                    buildAnnotatedString {
                        val base = listOfNotNull(
                            pr.repoFullName.takeIf { it.isNotBlank() },
                            "#${pr.number}",
                        ).joinToString(" · ")
                        append(base)
                        if (pr.sourceBranch.isNotBlank()) {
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
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )

                when {
                    pr.state == PrState.DRAFT -> LitHubStatusPill(
                        label = "Draft",
                        tone = LitHubStatusTone.DRAFT,
                    )
                    pr.checks.total > 0 -> {
                        val (ciLabel, ciTone) = when (pr.checks.status) {
                            CheckStatus.PASSING -> "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.OPEN
                            CheckStatus.FAILING -> "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.CLOSED
                            CheckStatus.RUNNING, CheckStatus.PENDING -> "${pr.checks.passed}/${pr.checks.total}" to LitHubStatusTone.INFO
                        }
                        LitHubStatusPill(label = ciLabel, tone = ciTone)
                    }
                    else -> Unit
                }
            }

            if (pr.checks.total > 0 && (pr.checks.status == CheckStatus.RUNNING || pr.checks.status == CheckStatus.PENDING)) {
                val progressFraction = (pr.checks.passed.toFloat() / pr.checks.total.toFloat()).coerceIn(0f, 1f)
                val strokePx = with(density) { 2.dp.toPx() }
                val progressStroke = remember(strokePx) {
                    Stroke(width = strokePx, cap = StrokeCap.Round)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LinearWavyProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.subtlePill,
                        stroke = progressStroke,
                        trackStroke = progressStroke,
                        amplitude = { 0.35f },
                        wavelength = 18.dp,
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
    event: GitHubEventItem,
    onActorClick: () -> Unit,
    onRepoClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val avatarUrl = remember(event.actorLogin, event.actorAvatarUrl) {
        event.actorAvatarUrl.ifBlank { "https://github.com/${event.actorLogin}.png?size=64" }
    }
    val relativeTime = remember(event.createdAt) {
        formatRelativeTime(event.createdAt).removeSuffix(" ago")
    }
    val formattedEvent = remember(event.actorLogin, event.summary, onSurface, onSurfaceVariant) {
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
                append(event.summary)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRepoClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
            modifier = Modifier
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
            Text(
                text = event.repoFullName,
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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

@Composable
private fun ActivityEventRow(
    event: ActivityEvent,
    onActorClick: () -> Unit,
    onClick: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val formattedSummary = remember(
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
    val avatarUrl = remember(event.actorLogin) {
        "https://github.com/${event.actorLogin}.png?size=64"
    }
    val compactTimestamp = remember(event.timestampRelative) {
        event.timestampRelative.removeSuffix(" ago")
    }

    Row(
        modifier = Modifier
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
            modifier = Modifier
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
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LitHubGroupedCard {
            QuickActionRow(
                icon = LitHubIcons.AddCircleOutline,
                iconTint = extended.emerald,
                title = "New Issue",
                subtitle = topRepo?.fullName?.let { "Create a GitHub issue in $it or another repo" }
                    ?: "Pick a repository to create a GitHub issue",
                onClick = onNewIssue,
            )
            LitHubHairlineDivider(startIndent = 48.dp)
            QuickActionRow(
                icon = LitHubIcons.Add,
                iconTint = extended.purple,
                title = "New Repository",
                subtitle = "Create a new public or private GitHub repository",
                onClick = onCreateRepo,
            )
            if (topRepo != null) {
                LitHubHairlineDivider(startIndent = 48.dp)
                QuickActionRow(
                    icon = LitHubIcons.FolderOpen,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Jump to Repo",
                    subtitle = topRepo.fullName,
                    onClick = { onJumpToRepo(topRepo) },
                )
            }
            LitHubHairlineDivider(startIndent = 48.dp)
            QuickActionRow(
                icon = LitHubIcons.Search,
                iconTint = extended.amber,
                title = "Quick Search",
                subtitle = "Search repositories, pull requests & code",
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
        modifier = Modifier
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
    onSelectRepo: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "New GitHub Issue",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "REPOSITORY",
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
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    extended.surfaceInset
                                },
                            )
                            .clickable { onSelectRepo(repo.fullName) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = repo.fullName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) {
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

        LitHubOutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            placeholder = { Text("Brief summary of the issue") },
            singleLine = true,
            enabled = !isSubmitting,
        )

        LitHubOutlinedTextField(
            value = body,
            onValueChange = onBodyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Description (optional)") },
            placeholder = { Text("Steps to reproduce, context, or markdown notes…") },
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
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && title.isNotBlank() && selectedRepoFullName.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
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
                Text(if (isSubmitting) "Creating…" else "Create Issue")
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
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPrivateChange: (Boolean) -> Unit,
    onAutoInitChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Create Repository",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        LitHubOutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Repository name") },
            placeholder = { Text("e.g. awesome-kotlin-app") },
            singleLine = true,
            enabled = !isCreating,
        )

        LitHubOutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Description (optional)") },
            placeholder = { Text("Short summary of your repository…") },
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
                    text = "Private repository",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Only you and invited collaborators can see it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isPrivate,
                onCheckedChange = onPrivateChange,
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
                    text = "Initialize with README",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Creates an initial commit so you can clone immediately",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = autoInit,
                onCheckedChange = onAutoInitChange,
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
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSubmit,
                enabled = !isCreating && name.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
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
                Text(if (isCreating) "Creating…" else "Create Repository")
            }
        }
    }
}
