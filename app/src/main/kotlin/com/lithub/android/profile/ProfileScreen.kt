package com.lithub.android.profile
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.R
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubContributionHeatmap
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineAction
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.LitHubShimmerGroup
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.dispatchTarget
import com.lithub.android.feature.user.ProfileHeroHeader
import com.lithub.android.feature.user.UserProfileHeroSkeleton
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import com.lithub.android.core.designsystem.R as DesignSystemR

@Composable
fun ProfileScreen(
    onOpenUserProfile: (
        username: String,
        initialTab: UserProfileTab,
        initialSocialSegment: UserSocialSegment,
    ) -> Unit = { _, _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenPrComment: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)? = null,
    onOpenIssue: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)? = null,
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
    var showStatusSheet by rememberSaveable { mutableStateOf(false) }
    var showEditProfileSheet by rememberSaveable { mutableStateOf(false) }

    val onOpenEvent =
        remember(
            onOpenRepo,
            onOpenPr,
            onOpenPrComment,
            onOpenPrReviewComment,
            onOpenIssue,
            onOpenRelease,
            onOpenCommit,
            onOpenDiscussions,
            onOpenCodeBrowser,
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
                    onOpenPrReviewComment = onOpenPrReviewComment,
                    onOpenIssue = onOpenIssue,
                    onOpenRelease = onOpenRelease,
                    onOpenCommit = onOpenCommit,
                    onOpenDiscussions = onOpenDiscussions,
                    onOpenCodeBrowser = onOpenCodeBrowser,
                )
            }
        }

    val signedInUser = uiState.signedInUser
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val externalUrlOpener = LocalExternalUrlOpener.current
    val uriHandler = LocalUriHandler.current
    val zenMode = LitHubTheme.zenMode
    val listState = rememberLazyListState()
    val chromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isMinimalistUiActive,
        )
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)

    LaunchedEffect(uiState.statusMessage, uiState.statusActionLabel, uiState.statusEventId) {
        val message = uiState.statusMessage?.resolve(context) ?: return@LaunchedEffect
        val actionLabel = uiState.statusActionLabel
        try {
            val result =
                snackbarHostState.showSnackbar(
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
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(chromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(state = chromeState) {
                LitHubScreenHeader(
                    title = stringResource(R.string.nav_profile),
                    trailing = {
                        val login = signedInUser?.login?.takeIf { it.isNotBlank() }
                        if (login != null) {
                            val webBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
                            val profileUrl =
                                com.lithub.android.core.model.GitHubUrlBuilder
                                    .userUrl(login, webBaseUrl)
                            val shareProfileTitle =
                                stringResource(
                                    DesignSystemR.string.designsystem_share_chooser_title,
                                    "@$login",
                                )
                            val copiedValueFormat =
                                stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
                            val copyFailedMessage =
                                stringResource(
                                    DesignSystemR.string.designsystem_clipboard_copy_failed,
                                )
                            val profileUrlLabel = stringResource(R.string.profile_clipboard_url)
                            var overflowExpanded by remember(login) { mutableStateOf(false) }
                            IconButton(
                                onClick = {
                                    shareTextUrl(
                                        context = context,
                                        url = profileUrl,
                                        title = shareProfileTitle,
                                        subject = "@$login",
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Share,
                                    contentDescription = stringResource(R.string.profile_share_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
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
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                LitHubDropdownMenu(
                                    expanded = overflowExpanded,
                                    onDismissRequest = { overflowExpanded = false },
                                    offset = DpOffset((-12).dp, 4.dp),
                                ) {
                                    LitHubDropdownMenuItem(
                                        text = stringResource(DesignSystemR.string.designsystem_action_copy_url),
                                        leadingIcon = LitHubIcons.ContentCopy,
                                        onClick = {
                                            overflowExpanded = false
                                            copyTextWithFeedback(
                                                context = context,
                                                request =
                                                    ClipboardCopyRequest(
                                                        label = profileUrlLabel,
                                                        text = profileUrl,
                                                    ),
                                                messages =
                                                    ClipboardFeedbackMessages(
                                                        copied = String.format(copiedValueFormat, profileUrl),
                                                        failed = copyFailedMessage,
                                                    ),
                                                feedbackHost =
                                                    ClipboardFeedbackHost(coroutineScope, snackbarHostState, haptics),
                                            )
                                        },
                                    )
                                    LitHubDropdownMenuItem(
                                        text = stringResource(DesignSystemR.string.designsystem_action_open_in_browser),
                                        leadingIcon = LitHubIcons.OpenInNew,
                                        onClick = {
                                            overflowExpanded = false
                                            externalUrlOpener?.invoke(profileUrl)
                                                ?: runCatching { uriHandler.openUri(profileUrl) }.getOrElse { }
                                        },
                                    )
                                }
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
                modifier =
                    Modifier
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
                val authErrorMessage =
                    (uiState.authState as? AuthState.Error)?.let { state ->
                        state.error?.asString() ?: state.message
                    }
                val profileDetailError =
                    (uiState.profileDetailLoadState as? LoadState.Error)?.let { state ->
                        state.githubErrorOrNull?.asString() ?: state.message
                    }
                val combinedProfileError = profileDetailError ?: authErrorMessage

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                ) {
                    when {
                        !hasProfile &&
                            (
                                uiState.authState is AuthState.Restoring ||
                                    uiState.profileDetailLoadState is LoadState.Loading
                            ) -> {
                            item(key = "hero-skeleton", contentType = "skeleton") {
                                UserProfileHeroSkeleton()
                            }
                            item(key = "list-skeleton", contentType = "skeleton") {
                                LitHubListSkeleton(itemCount = 5, showDividers = false)
                            }
                        }

                        !hasProfile && combinedProfileError != null -> {
                            item(key = "profile-error", contentType = "error") {
                                LitHubErrorState(
                                    title = stringResource(R.string.profile_error_load_title),
                                    message = combinedProfileError,
                                    onRetry = viewModel::retryProfile,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                                )
                            }
                        }

                        !hasProfile -> {
                            item(key = "profile-empty", contentType = "empty") {
                                LitHubEmptyState(
                                    title = stringResource(R.string.profile_empty_title),
                                    subtitle = stringResource(R.string.profile_empty_subtitle),
                                    icon = LitHubIcons.Person,
                                    actionLabel = stringResource(R.string.common_retry),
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
                                    avatarUrl =
                                        detail?.avatarUrl?.takeIf { it.isNotBlank() }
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
                                    status = detail?.status,
                                    onStatusClick =
                                        if (signedInUser != null) {
                                            {
                                                viewModel.clearStatusMutationError()
                                                showStatusSheet = true
                                            }
                                        } else {
                                            null
                                        },
                                    onEditProfileClick =
                                        if (signedInUser != null) {
                                            {
                                                viewModel.clearProfileEditError()
                                                showEditProfileSheet = true
                                            }
                                        } else {
                                            null
                                        },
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

                            val hasBodyContent =
                                !uiState.contributionCalendar.isEmpty ||
                                    uiState.recentEvents.isNotEmpty() ||
                                    uiState.activePullRequests.isNotEmpty() ||
                                    uiState.unreadNotificationCount > 0 ||
                                    uiState.recentRepos.isNotEmpty()

                            when {
                                uiState.profileDetailLoadState is LoadState.Loading &&
                                    detail == null &&
                                    !hasBodyContent -> {
                                    item(key = "profile-body-skeleton", contentType = "skeleton") {
                                        LitHubListSkeleton(itemCount = 4, showDividers = false)
                                    }
                                }

                                uiState.profileDetailLoadState is LoadState.Error && detail == null -> {
                                    item(key = "profile-detail-error", contentType = "error") {
                                        LitHubErrorState(
                                            title = stringResource(R.string.profile_error_load_title),
                                            message = profileDetailError.orEmpty(),
                                            onRetry = viewModel::retryProfile,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                                        )
                                    }
                                }

                                else -> {
                                    val calendarState = uiState.contributionCalendarLoadState
                                    val eventsState = uiState.recentEventsLoadState
                                    val showContributionsSection =
                                        calendarState !is LoadState.Empty || eventsState !is LoadState.Empty
                                    if (showContributionsSection) {
                                        item(key = "activity-section", contentType = "activity") {
                                            Spacer(modifier = Modifier.height(18.dp))
                                            LitHubSectionHeader(
                                                title = stringResource(R.string.profile_section_contributions),
                                            )
                                            ProfileActivityBand(
                                                calendarState = calendarState,
                                                recentEventsState = eventsState,
                                                onRetryCalendar = viewModel::retryContributionCalendar,
                                                onRetryEvents = viewModel::retryRecentEvents,
                                                onOpenEvent = onOpenEvent,
                                            )
                                        }
                                    }

                                    if (uiState.activePullRequests.isNotEmpty() ||
                                        uiState.unreadNotificationCount > 0
                                    ) {
                                        item(key = "radar-section", contentType = "radar") {
                                            Spacer(modifier = Modifier.height(18.dp))
                                            LitHubSectionHeader(
                                                title = stringResource(R.string.profile_section_on_your_radar),
                                            )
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
                                            title = stringResource(R.string.profile_section_repositories),
                                            trailing = {
                                                ProfileRepositoriesSeeAllAction(
                                                    publicRepos = publicRepos,
                                                    onClick = {
                                                        onOpenUserProfile(
                                                            profileLogin,
                                                            UserProfileTab.REPOSITORIES,
                                                            UserSocialSegment.FOLLOWERS,
                                                        )
                                                    },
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
                                        } else if (uiState.pinnedReposLoadState !is LoadState.Loading &&
                                            !uiState.isLoadingActivity
                                        ) {
                                            LitHubEmptyState(
                                                title = stringResource(R.string.profile_repos_empty_title),
                                                subtitle = stringResource(R.string.profile_repos_empty_subtitle),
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
            val effectiveAccounts =
                uiState.accounts.ifEmpty {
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

        if (showStatusSheet) {
            UserStatusSheet(
                currentStatus = uiState.profileDetail?.status,
                isSaving = uiState.isSavingStatus,
                isClearing = uiState.isClearingStatus,
                errorMessage = uiState.statusMutationError,
                onSave = { emoji, message, limitedAvailability, expiresAt ->
                    viewModel.saveUserStatus(
                        emoji = emoji,
                        message = message,
                        limitedAvailability = limitedAvailability,
                        expiresAt = expiresAt,
                        onSuccess = { showStatusSheet = false },
                    )
                },
                onClear = {
                    viewModel.clearUserStatus(
                        onSuccess = { showStatusSheet = false },
                    )
                },
                onDismiss = {
                    viewModel.clearStatusMutationError()
                    showStatusSheet = false
                },
            )
        }

        if (showEditProfileSheet) {
            val detail = uiState.profileDetail
            EditProfileSheet(
                initialDraft =
                    EditProfileDraft(
                        name = detail?.name?.takeIf { it.isNotBlank() } ?: signedInUser?.name.orEmpty(),
                        bio = detail?.bio?.takeIf { it.isNotBlank() } ?: signedInUser?.bio.orEmpty(),
                        company = detail?.company.orEmpty(),
                        location = detail?.location.orEmpty(),
                        blog = detail?.blog.orEmpty(),
                        twitterUsername = detail?.twitterUsername.orEmpty(),
                    ),
                isSaving = uiState.isSavingProfile,
                errorMessage = uiState.profileEditError,
                onSave = { draft ->
                    viewModel.updateProfile(
                        draft = draft,
                        onSuccess = { showEditProfileSheet = false },
                    )
                },
                onDismiss = {
                    viewModel.clearProfileEditError()
                    showEditProfileSheet = false
                },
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
                text = if (accountCount > 1) "$accountCount" else stringResource(R.string.profile_action_switch),
                style =
                    MaterialTheme.typography.labelMedium.tabularNumbers().copy(
                        fontWeight = FontWeight.Medium,
                    ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                imageVector = LitHubIcons.KeyboardArrowDown,
                contentDescription = stringResource(R.string.settings_switch_account_cd),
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
internal fun ProfileRepositoriesSeeAllAction(
    publicRepos: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LitHubTouchTarget(
        onClick = onClick,
        role = Role.Button,
        modifier = modifier,
    ) {
        Text(
            text =
                if (publicRepos > 0) {
                    stringResource(R.string.profile_repos_all_count, formatCompactCount(publicRepos))
                } else {
                    stringResource(R.string.profile_repos_see_all)
                },
            style =
                MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun StarredReposRow(onClick: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .litHubMinTouchTarget()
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
            text = stringResource(R.string.profile_starred_repositories),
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
private fun ProfileHeatmapSkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubShimmerBox(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                shape = RoundedCornerShape(0.dp),
            )
        }
    }
}

@Composable
private fun ProfileEventsSkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(2) { index ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LitHubShimmerBox(
                        modifier =
                            Modifier
                                .fillMaxWidth(if (index == 0) 0.72f else 0.58f)
                                .height(13.dp),
                        shape = RoundedCornerShape(0.dp),
                    )
                    LitHubShimmerBox(
                        modifier =
                            Modifier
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
    onOpenEvent: (GitHubEventItem) -> Unit,
) {
    CleanSurfaceBand {
        when (calendarState) {
            LoadState.Loading -> ProfileHeatmapSkeleton()
            is LoadState.Error -> {
                LitHubSectionErrorRow(
                    title = stringResource(R.string.profile_error_contributions_title),
                    message = calendarState.githubErrorOrNull?.asString() ?: calendarState.message,
                    onRetry = onRetryCalendar,
                )
            }
            is LoadState.StaleContent -> {
                val errorText =
                    calendarState.githubErrorOrNull?.asString()
                        ?: calendarState.errorMessage
                LitHubInlineStatusPill(
                    message = stringResource(R.string.profile_cached_contributions, errorText),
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
                    title = stringResource(R.string.profile_error_activity_title),
                    message = recentEventsState.githubErrorOrNull?.asString() ?: recentEventsState.message,
                    onRetry = onRetryEvents,
                )
            }
            is LoadState.StaleContent -> {
                val errorText =
                    recentEventsState.githubErrorOrNull?.asString()
                        ?: recentEventsState.errorMessage
                LitHubInlineStatusPill(
                    message = stringResource(R.string.profile_cached_activity, errorText),
                    onRetry = onRetryEvents,
                )
                val previewEvents = remember(recentEventsState.data) { recentEventsState.data.take(3) }
                if (previewEvents.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    previewEvents.forEach { event ->
                        CompactActivityRow(
                            event = event,
                            onClick = { onOpenEvent(event) },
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
                            onClick = { onOpenEvent(event) },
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
    val dotColor =
        when (event.type) {
            "PushEvent" -> extended.emerald
            "PullRequestEvent", "PullRequestReviewEvent" -> extended.purple
            "WatchEvent" -> extended.amber
            "IssuesEvent", "IssueCommentEvent" -> MaterialTheme.colorScheme.primary
            else -> extended.textTertiary
        }
    val relativeTime = rememberFormattedRelativeTime(event.createdAt)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier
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
                modifier =
                    Modifier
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
                    text = stringResource(R.string.profile_unread_notifications),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (zenMode.isHideSocialMetricsActive) {
                    Box(
                        modifier =
                            Modifier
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
            val prTone =
                when {
                    pr.isDraft || pr.state == PrState.DRAFT -> extended.amber
                    pr.state == PrState.MERGED -> extended.purple
                    pr.state == PrState.CLOSED -> extended.coral
                    else -> extended.emerald
                }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPr(pr.repoFullName, pr.number) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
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
                    val relativeCreatedAt = rememberFormattedRelativeTime(pr.createdAtRelative)
                    Text(
                        text = "${pr.repoFullName} #${pr.number} · $relativeCreatedAt",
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
