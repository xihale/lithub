package com.lithub.android.profile

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.R
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.LitHubContributionHeatmap
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.LitHubInlineAction
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.LitHubShimmerGroup
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.feature.user.ProfileActivityRow
import com.lithub.android.feature.user.ProfileHeroHeader
import com.lithub.android.feature.user.UserProfileHeroSkeleton
import com.lithub.android.feature.user.UserProfileListSkeleton
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileScreen(
    onOpenUserProfile: (
        username: String,
        initialTab: UserProfileTab,
        initialSocialSegment: UserSocialSegment,
    ) -> Unit = { _, _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenInbox: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showAccountSwitcher by rememberSaveable { mutableStateOf(false) }

    val signedInUser = uiState.signedInUser
    val zenMode = LitHubTheme.zenMode
    val listState = rememberLazyListState()
    val chromeState = rememberZenScrollChromeState(
        enabled = zenMode.isMinimalistUiActive,
    )
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)

    LaunchedEffect(uiState.statusMessage, uiState.statusActionLabel, uiState.statusEventId) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        val actionLabel = uiState.statusActionLabel
        try {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
            )
            if (result == SnackbarResult.ActionPerformed && actionLabel != null) {
                viewModel.onStatusSnackbarAction()
            }
        } finally {
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(chromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(state = chromeState) {
                LitHubScreenHeader(
                    title = stringResource(R.string.nav_profile),
                    trailing = {
                        if (!signedInUser?.login.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    shareGitHubProfile(context, signedInUser.login)
                                },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Share,
                                    contentDescription = stringResource(R.string.profile_share_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = LitHubIcons.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    },
                )
            }

            LitHubPullToRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = viewModel::syncNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val detail = uiState.profileDetail
                val publicRepos = detail?.publicRepos ?: signedInUser?.publicRepos ?: 0
                val followers = detail?.followers ?: signedInUser?.followers ?: 0
                val following = detail?.following ?: 0
                val publicGists = detail?.totalGists ?: 0
                val profileLogin = detail?.login?.takeIf { it.isNotBlank() } ?: signedInUser?.login.orEmpty()
                val hasProfile = signedInUser != null || detail != null
                val authErrorMessage = (uiState.authState as? AuthState.Error)?.let { state ->
                    state.error?.asString() ?: state.message
                }
                val profileDetailError = (uiState.profileDetailLoadState as? LoadState.Error)?.let { state ->
                    state.githubErrorOrNull?.asString() ?: state.message
                }
                val combinedProfileError = profileDetailError ?: authErrorMessage

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                ) {
                    when {
                        !hasProfile && (uiState.authState is AuthState.Restoring || uiState.profileDetailLoadState is LoadState.Loading) -> {
                            item(key = "hero-skeleton", contentType = "skeleton") {
                                UserProfileHeroSkeleton()
                            }
                            item(key = "list-skeleton", contentType = "skeleton") {
                                UserProfileListSkeleton(itemCount = 5)
                            }
                        }

                        !hasProfile && combinedProfileError != null -> {
                            item(key = "profile-error", contentType = "error") {
                                LitHubErrorState(
                                    title = "Couldn't load profile",
                                    message = combinedProfileError,
                                    onRetry = viewModel::retryProfile,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                                )
                            }
                        }

                        !hasProfile -> {
                            item(key = "profile-empty", contentType = "empty") {
                                LitHubEmptyState(
                                    title = "No profile loaded",
                                    subtitle = "Sign in or retry to view your GitHub profile.",
                                    icon = LitHubIcons.Person,
                                    actionLabel = "Retry",
                                    onAction = viewModel::retryProfile,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                                )
                            }
                        }

                        else -> {
                            item(key = "identity-header", contentType = "identity") {
                                ProfileHeroHeader(
                                    login = profileLogin,
                                    name = detail?.name?.takeIf { it.isNotBlank() } ?: signedInUser?.name.orEmpty(),
                                    avatarUrl = detail?.avatarUrl?.takeIf { it.isNotBlank() }
                                        ?: signedInUser?.avatarUrl.orEmpty(),
                                    bio = detail?.bio?.takeIf { it.isNotBlank() } ?: signedInUser?.bio.orEmpty(),
                                    company = detail?.company.orEmpty(),
                                    location = detail?.location.orEmpty(),
                                    blog = detail?.blog.orEmpty(),
                                    createdAt = detail?.createdAt.orEmpty(),
                                    isOrganization = detail?.type.equals("Organization", ignoreCase = true),
                                    followers = followers,
                                    following = following,
                                    publicRepos = publicRepos,
                                    publicGists = publicGists,
                                    onOpenUrl = onOpenUrl,
                                    onOpenRepos = {
                                        onOpenUserProfile(
                                            profileLogin,
                                            UserProfileTab.REPOSITORIES,
                                            UserSocialSegment.FOLLOWERS,
                                        )
                                    },
                                    onOpenFollowers = {
                                        onOpenUserProfile(
                                            profileLogin,
                                            UserProfileTab.SOCIAL,
                                            UserSocialSegment.FOLLOWERS,
                                        )
                                    },
                                    onOpenFollowing = {
                                        onOpenUserProfile(
                                            profileLogin,
                                            UserProfileTab.SOCIAL,
                                            UserSocialSegment.FOLLOWING,
                                        )
                                    },
                                    onOpenGists = {
                                        onOpenUserProfile(
                                            profileLogin,
                                            UserProfileTab.GISTS,
                                            UserSocialSegment.FOLLOWERS,
                                        )
                                    },
                                    trailingAction = {
                                        AccountSwitcherTrigger(
                                            accountCount = uiState.accounts.size,
                                            onClick = { showAccountSwitcher = true },
                                        )
                                    },
                                )
                            }

                            val hasBodyContent = !uiState.contributionCalendar.isEmpty ||
                                uiState.recentEvents.isNotEmpty() ||
                                uiState.activePullRequests.isNotEmpty() ||
                                uiState.unreadNotificationCount > 0 ||
                                uiState.recentRepos.isNotEmpty()

                            when {
                                uiState.profileDetailLoadState is LoadState.Loading && detail == null && !hasBodyContent -> {
                                    item(key = "profile-body-skeleton", contentType = "skeleton") {
                                        UserProfileListSkeleton(itemCount = 4)
                                    }
                                }

                                uiState.profileDetailLoadState is LoadState.Error && detail == null -> {
                                    item(key = "profile-detail-error", contentType = "error") {
                                        LitHubErrorState(
                                            title = "Couldn't load profile",
                                            message = profileDetailError.orEmpty(),
                                            onRetry = viewModel::retryProfile,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                                        )
                                    }
                                }

                                else -> {
                                    val calendarState = uiState.contributionCalendarLoadState
                                    val eventsState = uiState.recentEventsLoadState
                                    val showContributionsSection = calendarState !is LoadState.Empty || eventsState !is LoadState.Empty
                                    if (showContributionsSection) {
                                        item(key = "activity-section", contentType = "activity") {
                                            Spacer(modifier = Modifier.height(18.dp))
                                            LitHubSectionHeader(title = "Contributions")
                                            ProfileActivityBand(
                                                calendarState = calendarState,
                                                recentEventsState = eventsState,
                                                onRetryCalendar = viewModel::retryContributionCalendar,
                                                onRetryEvents = viewModel::retryRecentEvents,
                                                onOpenRepo = onOpenRepo,
                                            )
                                        }
                                    }

                                    if (uiState.activePullRequests.isNotEmpty() || uiState.unreadNotificationCount > 0) {
                                        item(key = "radar-section", contentType = "radar") {
                                            Spacer(modifier = Modifier.height(18.dp))
                                            LitHubSectionHeader(title = "On Your Radar")
                                            ProfileWorkRadarBand(
                                                unreadNotificationCount = uiState.unreadNotificationCount,
                                                activePullRequests = uiState.activePullRequests,
                                                onOpenInbox = onOpenInbox,
                                                onOpenPr = onOpenPr,
                                            )
                                        }
                                    }

                                    item(key = "recent-repos-section", contentType = "repos") {
                                        Spacer(modifier = Modifier.height(18.dp))
                                        LitHubSectionHeader(
                                            title = "Repositories",
                                            trailing = {
                                                Text(
                                                    text = if (publicRepos > 0) {
                                                        "All ${formatCompactCount(publicRepos)}"
                                                    } else {
                                                        "See all"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(0.dp))
                                                        .clickable(role = Role.Button) {
                                                            onOpenUserProfile(
                                                                profileLogin,
                                                                UserProfileTab.REPOSITORIES,
                                                                UserSocialSegment.FOLLOWERS,
                                                            )
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                                )
                                            },
                                        )
                                        StarredReposRow(
                                            onClick = {
                                                onOpenUserProfile(
                                                    profileLogin,
                                                    UserProfileTab.STARRED,
                                                    UserSocialSegment.FOLLOWERS,
                                                )
                                            },
                                        )
                                        if (uiState.recentRepos.isNotEmpty()) {
                                            RecentRepositoriesBand(
                                                ownerLogin = profileLogin,
                                                repos = uiState.recentRepos,
                                                onOpenRepo = onOpenRepo,
                                                onOpenOwner = { owner ->
                                                    onOpenUserProfile(
                                                        owner,
                                                        UserProfileTab.OVERVIEW,
                                                        UserSocialSegment.FOLLOWERS,
                                                    )
                                                },
                                            )
                                        } else if (uiState.pinnedReposLoadState !is LoadState.Loading && !uiState.isLoadingActivity) {
                                            LitHubEmptyState(
                                                title = "No repositories yet",
                                                subtitle = "Your recent and pinned repositories will appear here.",
                                                icon = LitHubIcons.Folder,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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

        if (showAccountSwitcher) {
            val effectiveAccounts = uiState.accounts.ifEmpty {
                listOfNotNull(
                    signedInUser?.let { user ->
                        StoredAccount(
                            login = user.login,
                            displayName = user.name.takeIf { it.isNotBlank() },
                            avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                            accessToken = "",
                            authMethod = "token",
                        )
                    },
                )
            }
            AccountSwitcherSheet(
                accounts = effectiveAccounts,
                activeAccountLogin = uiState.activeAccountLogin ?: signedInUser?.login,
                activeAccountKey = uiState.activeAccountKey,
                onSelectAccount = { login, host ->
                    viewModel.switchAccount(login = login, host = host)
                },
                onRemoveAccount = { login, host ->
                    viewModel.removeAccount(login = login, host = host)
                },
                onAddAccount = onAddAccount,
                onDismiss = { showAccountSwitcher = false },
            )
        }

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Account Switcher Trigger & Surface Band
// ---------------------------------------------------------------------------

@Composable
internal fun AccountSwitcherTrigger(
    accountCount: Int,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LitHubInlineAction(
        onClick = onClick,
        role = Role.Button,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (accountCount > 1) "$accountCount" else "Switch",
                style = MaterialTheme.typography.labelMedium.tabularNumbers().copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                imageVector = LitHubIcons.KeyboardArrowDown,
                contentDescription = "Switch account",
                tint = extended.textTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CleanSurfaceBand(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun StarredReposRow(
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = LitHubIcons.StarOutline,
            contentDescription = null,
            tint = extended.amber,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Starred repositories",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// 2. Contributions Heatmap + Latest Activity
// ---------------------------------------------------------------------------

@Composable
private fun ProfileHeroSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LitHubShimmerBox(
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(18.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.30f)
                            .height(12.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                }
            }
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(12.dp),
                shape = RoundedCornerShape(0.dp),
            )
        }
    }
}

@Composable
private fun ProfileHeatmapSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                shape = RoundedCornerShape(0.dp),
            )
        }
    }
}

@Composable
private fun ProfileEventsSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubShimmerGroup {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(2) { index ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(if (index == 0) 0.72f else 0.58f)
                            .height(13.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                    LitHubShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.40f)
                            .height(10.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileActivityBand(
    calendarState: LoadState<ContributionCalendar>,
    recentEventsState: LoadState<List<GitHubEventItem>>,
    onRetryCalendar: () -> Unit,
    onRetryEvents: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
) {
    CleanSurfaceBand {
        when (calendarState) {
            LoadState.Loading -> ProfileHeatmapSkeleton()
            is LoadState.Error -> {
                LitHubSectionErrorRow(
                    title = "Could not load contributions",
                    message = calendarState.githubErrorOrNull?.asString() ?: calendarState.message,
                    onRetry = onRetryCalendar,
                )
            }
            is LoadState.StaleContent -> {
                LitHubInlineStatusPill(
                    message = "Showing cached contributions · ${calendarState.githubErrorOrNull?.asString() ?: calendarState.errorMessage}",
                    onRetry = onRetryCalendar,
                )
                LitHubContributionHeatmap(
                    calendar = calendarState.data,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            is LoadState.Content -> {
                if (!calendarState.data.isEmpty) {
                    LitHubContributionHeatmap(
                        calendar = calendarState.data,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }
            LoadState.Empty -> Unit
        }

        when (recentEventsState) {
            LoadState.Loading -> ProfileEventsSkeleton()
            is LoadState.Error -> {
                LitHubSectionErrorRow(
                    title = "Could not load recent activity",
                    message = recentEventsState.githubErrorOrNull?.asString() ?: recentEventsState.message,
                    onRetry = onRetryEvents,
                )
            }
            is LoadState.StaleContent -> {
                LitHubInlineStatusPill(
                    message = "Showing cached activity · ${recentEventsState.githubErrorOrNull?.asString() ?: recentEventsState.errorMessage}",
                    onRetry = onRetryEvents,
                )
                val previewEvents = remember(recentEventsState.data) { recentEventsState.data.take(3) }
                if (previewEvents.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    previewEvents.forEach { event ->
                        CompactActivityRow(
                            event = event,
                            onClick = {
                                val parts = event.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                }
                            },
                        )
                    }
                }
            }
            is LoadState.Content -> {
                val previewEvents = remember(recentEventsState.data) { recentEventsState.data.take(3) }
                if (previewEvents.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    previewEvents.forEach { event ->
                        CompactActivityRow(
                            event = event,
                            onClick = {
                                val parts = event.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                }
                            },
                        )
                    }
                }
            }
            LoadState.Empty -> Unit
        }
    }
}

@Composable
private fun CompactActivityRow(
    event: GitHubEventItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val dotColor = when (event.type) {
        "PushEvent" -> extended.emerald
        "PullRequestEvent", "PullRequestReviewEvent" -> extended.purple
        "WatchEvent" -> extended.amber
        "IssuesEvent", "IssueCommentEvent" -> MaterialTheme.colorScheme.primary
        else -> extended.textTertiary
    }
    val relativeTime = remember(event.createdAt) { formatRelativeTime(event.createdAt) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = event.summary.ifBlank { event.repoFullName },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (event.repoFullName.isNotBlank()) {
                Text(
                    text = event.repoFullName,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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

// ---------------------------------------------------------------------------
// 3. Flat On Your Radar Band (Unread Inbox + Active PRs)
// ---------------------------------------------------------------------------

@Composable
private fun ProfileWorkRadarBand(
    unreadNotificationCount: Int,
    activePullRequests: List<PullRequestDetail>,
    onOpenInbox: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val zenMode = LitHubTheme.zenMode
    CleanSurfaceBand {
        if (unreadNotificationCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onOpenInbox)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LitHubIcons.Inbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Unread notifications",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (zenMode.isHideSocialMetricsActive) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Text(
                        text = formatCompactCount(unreadNotificationCount),
                        style = LitHubMetaTextStyle.tabularNumbers().copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = LitHubIcons.ChevronRight,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        activePullRequests.forEach { pr ->
            val prTone = when {
                pr.isDraft || pr.state == PrState.DRAFT -> extended.amber
                pr.state == PrState.MERGED -> extended.purple
                pr.state == PrState.CLOSED -> extended.coral
                else -> extended.emerald
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPr(pr.repoFullName, pr.number) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(prTone),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pr.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${pr.repoFullName} #${pr.number} · ${pr.createdAtRelative}",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = LitHubIcons.ChevronRight,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Flat Recent Repositories Band
// ---------------------------------------------------------------------------

@Composable
private fun RecentRepositoriesBand(
    ownerLogin: String?,
    repos: List<RepoSummary>,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenOwner: (owner: String) -> Unit,
) {
    CleanSurfaceBand {
        repos.forEachIndexed { index, repo ->
            if (index > 0) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }
            LitHubRepoRow(
                owner = repo.owner,
                name = repo.name,
                ownerAvatarUrl = repo.ownerAvatarUrl,
                description = repo.description,
                language = repo.primaryLanguage,
                starsCount = repo.starsCount,
                forksCount = repo.forksCount,
                updatedAt = repo.updatedAtRelative,
                showOwner = ownerLogin.isNullOrBlank() || !repo.owner.equals(ownerLogin, ignoreCase = true),
                onClick = { onOpenRepo(repo.owner, repo.name) },
                onOwnerClick = { onOpenOwner(repo.owner) },
            )
        }
    }
}

private fun shareGitHubProfile(context: Context, login: String) {
    val url = "https://github.com/$login"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    val chooser = Intent.createChooser(sendIntent, "Share @$login")
    runCatching { context.startActivity(chooser) }
}
