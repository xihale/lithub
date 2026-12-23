package com.lithub.android.profile

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.upgradeAvatarUrlForPreview
import com.lithub.android.core.designsystem.component.LitHubContributionHeatmap
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.LitHubShimmerGroup
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import com.lithub.android.profile.settings.SettingsCallbacks
import com.lithub.android.profile.settings.SettingsDisplayState
import com.lithub.android.profile.settings.SettingsNavigationHost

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
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAccountSwitcher by rememberSaveable { mutableStateOf(false) }
    var showSavedRepliesSheet by rememberSaveable { mutableStateOf(false) }

    val signedInUser = uiState.signedInUser
    val zenMode = LitHubTheme.zenMode
    val listState = rememberLazyListState()
    val chromeState = rememberZenScrollChromeState(
        enabled = zenMode.isMinimalistUiActive || zenMode.isImmersiveReadingActive,
    )
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    val defaultSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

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
                    title = "Profile",
                    trailing = {
                        Row(
                            modifier = Modifier.offset(x = 13.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!signedInUser?.login.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        shareGitHubProfile(context, signedInUser.login)
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Share,
                                        contentDescription = "Share profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    imageVector = LitHubIcons.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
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

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                ) {

                if (signedInUser == null && uiState.profileDetailLoadState is LoadState.Loading) {
                    item(key = "profile-hero-skeleton", contentType = "skeleton") {
                        ProfileHeroSkeleton()
                    }
                    item(key = "profile-list-skeleton", contentType = "skeleton") {
                        LitHubListSkeleton(itemCount = 4)
                    }
                } else if (signedInUser == null && uiState.profileDetailLoadState is LoadState.Error) {
                    item(key = "profile-full-error", contentType = "error") {
                        LitHubErrorState(
                            title = "Could not load profile",
                            message = (uiState.profileDetailLoadState as LoadState.Error).message,
                            retryLabel = "Retry",
                            onRetry = viewModel::retryAllProfileSections,
                        )
                    }
                } else if (signedInUser != null) {
                    item(key = "identity-header", contentType = "identity") {
                        EditorialIdentityHeader(
                            user = signedInUser,
                            detail = detail,
                            publicRepos = publicRepos,
                            followers = followers,
                            following = following,
                            publicGists = publicGists,
                            accountCount = uiState.accounts.size,
                            onOpenAccountSwitcher = { showAccountSwitcher = true },
                            onOpenProfileTab = { tab, socialSegment ->
                                onOpenUserProfile(signedInUser.login, tab, socialSegment)
                            },
                            onOpenUrl = onOpenUrl,
                        )
                    }

                    val profileDetailError = uiState.profileDetailLoadState.errorMessageOrNull
                    if (profileDetailError != null) {
                        item(key = "profile-detail-status", contentType = "status-pill") {
                            LitHubInlineStatusPill(
                                message = "Could not refresh profile details · $profileDetailError",
                                onRetry = viewModel::retryProfileDetail,
                            )
                        }
                    }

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

                if (signedInUser != null || uiState.recentRepos.isNotEmpty()) {
                    item(key = "recent-repos-section", contentType = "repos") {
                        Spacer(modifier = Modifier.height(18.dp))
                        LitHubSectionHeader(
                            title = "Repositories",
                            trailing = if (signedInUser != null) {
                                {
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
                                                    signedInUser.login,
                                                    UserProfileTab.REPOSITORIES,
                                                    UserSocialSegment.FOLLOWERS,
                                                )
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        )
                        if (signedInUser != null) {
                            StarredReposRow(
                                onClick = {
                                    onOpenUserProfile(
                                        signedInUser.login,
                                        UserProfileTab.STARRED,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                            )
                        }
                        when (val pinnedState = uiState.pinnedReposLoadState) {
                            LoadState.Loading -> {
                                if (uiState.recentRepos.isEmpty()) {
                                    LitHubListSkeleton(itemCount = 3)
                                }
                            }
                            is LoadState.Error -> {
                                if (uiState.recentRepos.isNotEmpty()) {
                                    LitHubInlineStatusPill(
                                        message = "Could not load pinned repos · ${pinnedState.message}",
                                        onRetry = viewModel::retryPinnedRepos,
                                    )
                                } else {
                                    LitHubSectionErrorRow(
                                        title = "Could not load pinned repositories",
                                        message = pinnedState.message,
                                        onRetry = viewModel::retryPinnedRepos,
                                    )
                                }
                            }
                            is LoadState.StaleContent -> {
                                LitHubInlineStatusPill(
                                    message = "Showing cached pinned repos · ${pinnedState.errorMessage}",
                                    onRetry = viewModel::retryPinnedRepos,
                                )
                            }
                            LoadState.Empty,
                            is LoadState.Content,
                            -> Unit
                        }
                        if (uiState.recentRepos.isNotEmpty()) {
                            RecentRepositoriesBand(
                                ownerLogin = signedInUser?.login,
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
                        }
                    }
                }
            }
        }
        }

        LaunchedEffect(showSettings) {
            if (showSettings) {
                viewModel.refreshCacheStats()
            }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = LitHubMotion.containerEnter(),
            exit = LitHubMotion.containerExit(),
            modifier = Modifier.fillMaxSize(),
        ) {
            LitHubPredictiveBackContainer(
                enabled = showSettings && !showAccountSwitcher && !showSavedRepliesSheet,
                dismissHandlesExit = true,
                onBack = { showSettings = false },
            ) {
                SettingsNavigationHost(
                    state = SettingsDisplayState(
                        zenMode = uiState.zenMode,
                        themeMode = uiState.themeMode,
                        pureBlackDarkMode = uiState.pureBlackDarkMode,
                        hideStatusBar = uiState.hideStatusBar,
                        dynamicColor = uiState.dynamicColor,
                        themeContrast = uiState.themeContrast,
                        reducedMotionEnabled = uiState.reducedMotionEnabled,
                        hapticFeedbackEnabled = uiState.hapticFeedbackEnabled,
                        defaultStartTab = uiState.defaultStartTab,
                        appLanguageTag = uiState.appLanguageTag,
                        svgDarkModeAdaptation = uiState.svgDarkModeAdaptation,
                        codeTheme = uiState.codeTheme,
                        codeFontSizeSp = uiState.codeFontSizeSp,
                        codeWordWrapDefault = uiState.codeWordWrapDefault,
                        openLinksInCustomTabs = uiState.openLinksInCustomTabs,
                        backgroundSyncEnabled = uiState.backgroundSyncEnabled,
                        backgroundSyncIntervalMinutes = uiState.backgroundSyncIntervalMinutes,
                        isSyncing = uiState.isSyncing,
                        isReplayingPending = uiState.isReplayingPending,
                        pendingActionsCount = uiState.pendingActionsCount,
                        cachedRepoCount = uiState.cachedRepoCount,
                        cachedPrCount = uiState.cachedPrCount,
                        unreadNotificationCount = uiState.unreadNotificationCount,
                        dohEnabled = uiState.dohEnabled,
                        sniDisguiseEnabled = uiState.sniDisguiseEnabled,
                        dnsOnlyMode = uiState.dnsOnlyMode,
                        dnsAutoRefreshEnabled = uiState.dnsAutoRefreshEnabled,
                        dnsAutoRefreshIntervalMinutes = uiState.dnsAutoRefreshIntervalMinutes,
                        dnsSnapshot = uiState.dnsSnapshot,
                        activeHost = uiState.activeHost,
                        activeApiBaseUrl = uiState.activeApiBaseUrl,
                        biometricLockEnabled = uiState.biometricLockEnabled,
                        biometricLockTimeoutSeconds = uiState.biometricLockTimeoutSeconds,
                        privacyScreenEnabled = uiState.privacyScreenEnabled,
                        cacheStorageStats = uiState.cacheStorageStats,
                        activeAccountLogin = uiState.activeAccountLogin ?: signedInUser?.login,
                        activeAccountDisplayName = uiState.profileDetail?.name ?: signedInUser?.name,
                        activeAccountAvatarUrl = uiState.profileDetail?.avatarUrl ?: signedInUser?.avatarUrl,
                        accountCount = uiState.accounts.size.coerceAtLeast(if (signedInUser != null) 1 else 0),
                        savedRepliesCount = uiState.savedReplies.size,
                    ),
                    callbacks = SettingsCallbacks(
                        onBack = { showSettings = false },
                        onSelectTheme = viewModel::setThemeMode,
                        onTogglePureBlackDarkMode = viewModel::setPureBlackDarkMode,
                        onToggleHideStatusBar = viewModel::setHideStatusBar,
                        onToggleDynamicColor = viewModel::setDynamicColor,
                        onSelectThemeContrast = viewModel::setThemeContrast,
                        onToggleReducedMotion = viewModel::setReducedMotionEnabled,
                        onToggleHapticFeedback = viewModel::setHapticFeedbackEnabled,
                        onSelectDefaultStartTab = viewModel::setDefaultStartTab,
                        onSelectAppLanguage = viewModel::setAppLanguageTag,
                        onSelectSvgDarkModeAdaptation = viewModel::setSvgDarkModeAdaptation,
                        onSelectCodeTheme = viewModel::selectCodeTheme,
                        onChangeCodeFontSizeSp = viewModel::setCodeFontSizeSp,
                        onToggleCodeWordWrapDefault = viewModel::setCodeWordWrapDefault,
                        onToggleOpenLinksInCustomTabs = viewModel::setOpenLinksInCustomTabs,
                        onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                        onSelectBackgroundSyncInterval = viewModel::setBackgroundSyncIntervalMinutes,
                        onReplayPendingActions = viewModel::replayPendingActions,
                        onSyncNow = viewModel::syncNow,
                        onToggleDoh = viewModel::setDohEnabled,
                        onToggleSniDisguise = viewModel::setSniDisguiseEnabled,
                        onRefreshDnsNodes = viewModel::refreshDnsNodes,
                        onToggleDnsOnlyMode = viewModel::setDnsOnlyMode,
                        onToggleDnsAutoRefresh = viewModel::setDnsAutoRefreshEnabled,
                        onSelectDnsAutoRefreshInterval = viewModel::setDnsAutoRefreshIntervalMinutes,
                        onCopyDnsNodeIps = viewModel::copyDnsNodeIps,
                        onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                        onSelectBiometricTimeout = viewModel::setBiometricLockTimeoutSeconds,
                        onTogglePrivacyScreen = viewModel::setPrivacyScreenEnabled,
                        onRefreshCacheStats = viewModel::refreshCacheStats,
                        onClearCache = viewModel::clearLocalCache,
                        onOpenSavedReplies = { showSavedRepliesSheet = true },
                        onOpenAccountSwitcher = { showAccountSwitcher = true },
                        onSignOut = {
                            showSettings = false
                            viewModel.signOut()
                        },
                        onOpenUrl = onOpenUrl,
                        onToggleZenMode = viewModel::setZenModeEnabled,
                        onToggleZenHideSocialMetrics = viewModel::setZenHideSocialMetrics,
                        onToggleZenMinimalistUi = viewModel::setZenMinimalistUi,
                        onToggleZenImmersiveReading = viewModel::setZenImmersiveReading,
                        onToggleZenFocusFiltering = viewModel::setZenFocusFiltering,
                        onApplyZenPreset = viewModel::applyZenPreset,
                    ),
                )
            }
        }

        if (showSavedRepliesSheet) {
            SavedRepliesScreen(
                savedReplies = uiState.savedReplies,
                onSaveReply = { title, body ->
                    viewModel.saveSavedReply(title = title, body = body)
                },
                onDeleteReply = viewModel::deleteSavedReply,
                onDismiss = { showSavedRepliesSheet = false },
            )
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
                    showSettings = false
                    viewModel.switchAccount(login = login, host = host)
                },
                onRemoveAccount = { login, host ->
                    viewModel.removeAccount(login = login, host = host)
                },
                onAddAccount = {
                    showSettings = false
                    onAddAccount()
                },
                onDismiss = { showAccountSwitcher = false },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }
}

// ---------------------------------------------------------------------------
// 1. Flat Editorial Identity Header + Integrated Metrics & Quick Strip
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialIdentityHeader(
    user: GitHubUser,
    detail: UserProfileDetail?,
    publicRepos: Int,
    followers: Int,
    following: Int,
    publicGists: Int,
    accountCount: Int,
    onOpenAccountSwitcher: () -> Unit,
    onOpenProfileTab: (UserProfileTab, UserSocialSegment) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var bioExpanded by remember(user.login) { mutableStateOf(false) }

    val rawName = (detail?.name?.takeIf { it.isNotBlank() } ?: user.name).trim()
    val hasDistinctName = rawName.isNotEmpty() && !rawName.equals(user.login, ignoreCase = true)
    val displayName = if (hasDistinctName) rawName else user.login
    val bio = (detail?.bio?.takeIf { it.isNotBlank() } ?: user.bio).trim()
    val company = detail?.company?.trim().orEmpty()
    val location = detail?.location?.trim().orEmpty()
    val rawBlog = detail?.blog?.trim().orEmpty()
    val joinedYear = remember(detail?.createdAt) {
        detail?.createdAt?.trim()?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
    }
    val displayBlog = remember(rawBlog) {
        rawBlog.removePrefix("https://").removePrefix("http://").trimEnd('/')
    }
    val normalizedBlogUrl = remember(rawBlog) {
        when {
            rawBlog.isBlank() -> ""
            rawBlog.startsWith("http://", ignoreCase = true) ||
                rawBlog.startsWith("https://", ignoreCase = true) -> rawBlog
            else -> "https://$rawBlog"
        }
    }

    val metaEntries = remember(company, location, displayBlog, normalizedBlogUrl, joinedYear) {
        buildList {
            if (company.isNotBlank()) add(ProfileMetaEntry(text = company))
            if (location.isNotBlank()) add(ProfileMetaEntry(text = location))
            if (displayBlog.isNotBlank()) add(ProfileMetaEntry(text = displayBlog, url = normalizedBlogUrl))
            if (joinedYear != null) add(ProfileMetaEntry(text = "Joined $joinedYear"))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Identity Row: Avatar + Name + Quiet Account Switcher Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val imagePreviewer = LocalImagePreviewer.current
                val rawAvatarUrl = detail?.avatarUrl?.takeIf { it.isNotBlank() } ?: user.avatarUrl
                val previewableAvatarUrl = remember(rawAvatarUrl, user.login) {
                    val resolved = rawAvatarUrl.takeIf { it.isNotBlank() }
                        ?: user.login.takeIf { it.isNotBlank() }?.let { "https://github.com/$it.png?size=512" }
                    resolved?.let(::upgradeAvatarUrlForPreview)
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubAvatar(
                        avatarUrl = rawAvatarUrl,
                        fallbackName = displayName,
                        size = 56.dp,
                        onClick = if (imagePreviewer != null && previewableAvatarUrl != null) {
                            {
                                imagePreviewer(
                                    MediaPreviewRequest(
                                        imageUrl = previewableAvatarUrl,
                                        title = displayName,
                                        sourceUrl = previewableAvatarUrl,
                                        applySvgDarkModeAdaptation = false,
                                    ),
                                )
                            }
                        } else {
                            null
                        },
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 26.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "@${user.login}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Quiet borderless account switcher trigger
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(0.dp))
                        .clickable(role = Role.Button, onClick = onOpenAccountSwitcher)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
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

            if (bio.isNotBlank()) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                    maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(0.dp))
                        .clickable { bioExpanded = !bioExpanded },
                )
            }

            if (metaEntries.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    metaEntries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                        if (entry.url != null) {
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(0.dp))
                                    .clickable(role = Role.Button) { onOpenUrl(entry.url) }
                                    .padding(vertical = 1.dp),
                            )
                        } else {
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Clean stats strip directly on the uniform surface
        val zenMode = LitHubTheme.zenMode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IdentityStatCell(
                count = formatCompactCount(publicRepos),
                label = "Repos",
                onClick = { onOpenProfileTab(UserProfileTab.REPOSITORIES, UserSocialSegment.FOLLOWERS) },
                modifier = Modifier.weight(1f),
            )
            if (!zenMode.isHideSocialMetricsActive) {
                IdentityStatCell(
                    count = formatCompactCount(followers),
                    label = "Followers",
                    onClick = { onOpenProfileTab(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWERS) },
                    modifier = Modifier.weight(1f),
                )
                IdentityStatCell(
                    count = formatCompactCount(following),
                    label = "Following",
                    onClick = { onOpenProfileTab(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWING) },
                    modifier = Modifier.weight(1f),
                )
            }
            IdentityStatCell(
                count = formatCompactCount(publicGists),
                label = "Gists",
                onClick = { onOpenProfileTab(UserProfileTab.GISTS, UserSocialSegment.FOLLOWERS) },
                modifier = Modifier.weight(1f),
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

private data class ProfileMetaEntry(
    val text: String,
    val url: String? = null,
)

@Composable
private fun IdentityStatCell(
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium.tabularNumbers().copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extended.textTertiary,
            maxLines = 1,
        )
    }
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
                    message = calendarState.message,
                    onRetry = onRetryCalendar,
                )
            }
            is LoadState.StaleContent -> {
                LitHubInlineStatusPill(
                    message = "Showing cached contributions · ${calendarState.errorMessage}",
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
                    message = recentEventsState.message,
                    onRetry = onRetryEvents,
                )
            }
            is LoadState.StaleContent -> {
                LitHubInlineStatusPill(
                    message = "Showing cached activity · ${recentEventsState.errorMessage}",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedRepliesScreen(
    savedReplies: List<SavedReply>,
    onSaveReply: (title: String, body: String) -> Unit,
    onDeleteReply: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                LitHubTopAppBar(
                    title = "Saved Replies",
                    subtitle = "Saved on this device",
                    onBack = onDismiss,
                    actions = {
                        Text(
                            text = if (savedReplies.size == 1) "1 reply" else "${savedReplies.size} replies",
                            style = LitHubMetaTextStyle.tabularNumbers(),
                            color = extended.textTertiary,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (savedReplies.isEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            shape = RoundedCornerShape(0.dp),
                            color = extended.segmentedTrack,
                        ) {
                            Text(
                                text = "No saved replies yet. Create reusable snippets below for quick issue and PR comments.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                count = savedReplies.size,
                                key = { index -> savedReplies[index].id },
                                contentType = { "saved_reply" },
                            ) { index ->
                                val reply = savedReplies[index]
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(0.dp),
                                    color = extended.cardSurface,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = reply.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = reply.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteReply(reply.id) }) {
                                            Icon(
                                                imageVector = LitHubIcons.DeleteOutline,
                                                contentDescription = "Delete ${reply.title}",
                                                tint = extended.textTertiary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extended.cardSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LitHubOutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reply title") },
                        placeholder = { Text("e.g. LGTM / Request logs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LitHubOutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Reply body") },
                        placeholder = { Text("Markdown comment template…") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            onSaveReply(title.trim(), body.trim())
                            title = ""
                            body = ""
                        },
                        enabled = title.isNotBlank() && body.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = "Add saved reply",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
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
