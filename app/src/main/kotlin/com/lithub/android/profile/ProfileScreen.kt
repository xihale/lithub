package com.lithub.android.profile

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.lithub.android.core.designsystem.component.LitHubContributionHeatmap
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UserProfileDetail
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

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    BackHandler(enabled = showSettings) {
        showSettings = false
    }

    val defaultSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        PullToRefreshBox(
            isRefreshing = uiState.isSyncing,
            onRefresh = viewModel::syncNow,
            modifier = Modifier.fillMaxSize(),
        ) {
            val detail = uiState.profileDetail
            val publicRepos = detail?.publicRepos ?: signedInUser?.publicRepos ?: 0
            val followers = detail?.followers ?: signedInUser?.followers ?: 0
            val following = detail?.following ?: 0
            val publicGists = detail?.publicGists ?: 0

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
            ) {
                item(key = "profile-header", contentType = "header") {
                    LitHubScreenHeader(
                        title = "Profile",
                        trailing = {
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
                        },
                    )
                }

                if (signedInUser != null) {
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

                    if (!uiState.contributionCalendar.isEmpty || uiState.recentEvents.isNotEmpty()) {
                        item(key = "activity-section", contentType = "activity") {
                            Spacer(modifier = Modifier.height(18.dp))
                            LitHubSectionHeader(title = "Contributions")
                            ProfileActivityBand(
                                calendar = uiState.contributionCalendar,
                                recentEvents = uiState.recentEvents,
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
                                            .clip(RoundedCornerShape(4.dp))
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

        LaunchedEffect(showSettings) {
            if (showSettings) {
                viewModel.refreshCacheStats()
            }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } + fadeIn(LitHubMotion.FastFloatEffectsSpec),
            exit = slideOutHorizontally(LitHubMotion.DefaultOffsetSpatialSpec) { it / 5 } + fadeOut(LitHubMotion.ExitFloatEffectsSpec),
            modifier = Modifier.fillMaxSize(),
        ) {
            LitHubPredictiveBackContainer(
                enabled = showSettings && !showAccountSwitcher && !showSavedRepliesSheet,
                onBack = { showSettings = false },
            ) {
                ProfileSettingsScreen(
                    themeMode = uiState.themeMode,
                    codeTheme = uiState.codeTheme,
                    dynamicColor = uiState.dynamicColor,
                    cacheStorageStats = uiState.cacheStorageStats,
                    isSyncing = uiState.isSyncing,
                    isReplayingPending = uiState.isReplayingPending,
                    cachedRepoCount = uiState.cachedRepoCount,
                    cachedPrCount = uiState.cachedPrCount,
                    unreadNotificationCount = uiState.unreadNotificationCount,
                    activeAccountLogin = uiState.activeAccountLogin ?: signedInUser?.login,
                    accountCount = uiState.accounts.size.coerceAtLeast(if (signedInUser != null) 1 else 0),
                    biometricLockEnabled = uiState.biometricLockEnabled,
                    biometricLockTimeoutSeconds = uiState.biometricLockTimeoutSeconds,
                    privacyScreenEnabled = uiState.privacyScreenEnabled,
                    backgroundSyncEnabled = uiState.backgroundSyncEnabled,
                    backgroundSyncIntervalMinutes = uiState.backgroundSyncIntervalMinutes,
                    pendingActionsCount = uiState.pendingActionsCount,
                    appLanguageTag = uiState.appLanguageTag,
                    codeFontSizeSp = uiState.codeFontSizeSp,
                    codeWordWrapDefault = uiState.codeWordWrapDefault,
                    savedRepliesCount = uiState.savedReplies.size,
                    dohEnabled = uiState.dohEnabled,
                    sniDisguiseEnabled = uiState.sniDisguiseEnabled,
                    onBack = { showSettings = false },
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectCodeTheme = viewModel::selectCodeTheme,
                    onToggleDynamicColor = viewModel::setDynamicColor,
                    onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                    onSelectBiometricTimeout = viewModel::setBiometricLockTimeoutSeconds,
                    onTogglePrivacyScreen = viewModel::setPrivacyScreenEnabled,
                    onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                    onSelectBackgroundSyncInterval = viewModel::setBackgroundSyncIntervalMinutes,
                    onReplayPendingActions = viewModel::replayPendingActions,
                    onSelectAppLanguage = viewModel::setAppLanguageTag,
                    onChangeCodeFontSizeSp = viewModel::setCodeFontSizeSp,
                    onToggleCodeWordWrapDefault = viewModel::setCodeWordWrapDefault,
                    onToggleDoh = viewModel::setDohEnabled,
                    onToggleSniDisguise = viewModel::setSniDisguiseEnabled,
                    onOpenSavedReplies = { showSavedRepliesSheet = true },
                    onSyncNow = viewModel::syncNow,
                    onClearCache = viewModel::clearLocalCache,
                    onOpenAccountSwitcher = { showAccountSwitcher = true },
                    onSignOut = {
                        showSettings = false
                        viewModel.signOut()
                    },
                )
            }
        }

        if (showSavedRepliesSheet) {
            SavedRepliesBottomSheet(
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
                onSelectAccount = { login ->
                    showSettings = false
                    viewModel.switchAccount(login)
                },
                onRemoveAccount = { login ->
                    viewModel.removeAccount(login)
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubAvatar(
                        avatarUrl = detail?.avatarUrl?.takeIf { it.isNotBlank() } ?: user.avatarUrl,
                        fallbackName = displayName,
                        size = 56.dp,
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
                        .clip(RoundedCornerShape(6.dp))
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
                        .clip(RoundedCornerShape(4.dp))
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
                                    .clip(RoundedCornerShape(4.dp))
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

        // Clean 4-column stats strip directly on the uniform surface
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
            .clip(RoundedCornerShape(6.dp))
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
private fun ProfileActivityBand(
    calendar: ContributionCalendar,
    recentEvents: List<GitHubEventItem>,
    onOpenRepo: (owner: String, name: String) -> Unit,
) {
    CleanSurfaceBand {
        if (!calendar.isEmpty) {
            LitHubContributionHeatmap(
                calendar = calendar,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        val previewEvents = remember(recentEvents) { recentEvents.take(3) }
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
                Text(
                    text = formatCompactCount(unreadNotificationCount),
                    style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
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

// ---------------------------------------------------------------------------
// 5. Flat Settings Screen (Edge-to-Edge Bands)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileSettingsScreen(
    themeMode: ThemeMode,
    codeTheme: CodeTheme,
    dynamicColor: Boolean,
    cacheStorageStats: CacheStorageStats,
    isSyncing: Boolean,
    isReplayingPending: Boolean,
    cachedRepoCount: Int,
    cachedPrCount: Int,
    unreadNotificationCount: Int,
    activeAccountLogin: String?,
    accountCount: Int,
    biometricLockEnabled: Boolean,
    biometricLockTimeoutSeconds: Int,
    privacyScreenEnabled: Boolean,
    backgroundSyncEnabled: Boolean,
    backgroundSyncIntervalMinutes: Int,
    pendingActionsCount: Int,
    appLanguageTag: String,
    codeFontSizeSp: Int,
    codeWordWrapDefault: Boolean,
    savedRepliesCount: Int,
    dohEnabled: Boolean,
    sniDisguiseEnabled: Boolean,
    onBack: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectCodeTheme: (CodeTheme) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSelectBiometricTimeout: (Int) -> Unit,
    onTogglePrivacyScreen: (Boolean) -> Unit,
    onToggleBackgroundSync: (Boolean) -> Unit,
    onSelectBackgroundSyncInterval: (Int) -> Unit,
    onReplayPendingActions: () -> Unit,
    onSelectAppLanguage: (String) -> Unit,
    onChangeCodeFontSizeSp: (Int) -> Unit,
    onToggleCodeWordWrapDefault: (Boolean) -> Unit,
    onToggleDoh: (Boolean) -> Unit,
    onToggleSniDisguise: (Boolean) -> Unit,
    onOpenSavedReplies: () -> Unit,
    onSyncNow: () -> Unit,
    onClearCache: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    onSignOut: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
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
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
        ) {
            item(key = "settings-appearance") {
                LitHubSectionHeader(title = "Appearance")
                CleanSurfaceBand {
                    ThemeSegmentedRow(
                        selected = themeMode,
                        onSelect = { mode ->
                            haptics.segmentTick()
                            onSelectTheme(mode)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !dynamicColor
                                    if (next) haptics.toggleOn() else haptics.toggleOff()
                                    onToggleDynamicColor(next)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Dynamic Color",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Match wallpaper palette (Material You)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = dynamicColor,
                                onCheckedChange = { checked ->
                                    if (checked) haptics.toggleOn() else haptics.toggleOff()
                                    onToggleDynamicColor(checked)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "settings-code-theme") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Code Theme")
                CleanSurfaceBand {
                    CodeTheme.entries.forEach { theme ->
                        CodeThemeRow(
                            theme = theme,
                            selected = codeTheme == theme,
                            isDark = extended.isDark,
                            onClick = {
                                haptics.segmentTick()
                                onSelectCodeTheme(theme)
                            },
                        )
                    }
                }
            }

            item(key = "settings-security") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Security")
                CleanSurfaceBand {
                    SettingsToggleRow(
                        icon = LitHubIcons.Key,
                        title = "Biometric App Lock",
                        subtitle = "Require fingerprint, face, or device PIN after leaving the app",
                        checked = biometricLockEnabled,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onToggleBiometricLock(checked)
                        },
                    )
                    AnimatedVisibility(
                        visible = biometricLockEnabled,
                        enter = LitHubMotion.expandEnter(),
                        exit = LitHubMotion.collapseExit(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Lock timeout",
                                style = LitHubMetaTextStyle,
                                color = extended.textTertiary,
                            )
                            SettingsSegmentedRow(
                                options = listOf(
                                    0 to "Immediate",
                                    60 to "1 min",
                                    300 to "5 min",
                                ),
                                selected = when (biometricLockTimeoutSeconds) {
                                    0 -> 0
                                    300 -> 300
                                    else -> 60
                                },
                                onSelect = { seconds ->
                                    haptics.segmentTick()
                                    onSelectBiometricTimeout(seconds)
                                },
                            )
                        }
                    }
                    SettingsToggleRow(
                        icon = LitHubIcons.VisibilityOff,
                        title = "Privacy screen",
                        subtitle = "Hide app content in recents and block screenshots",
                        checked = privacyScreenEnabled,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onTogglePrivacyScreen(checked)
                        },
                    )
                }
            }

            item(key = "settings-reading-language") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Reading & Language")
                CleanSurfaceBand {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "App language",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        SettingsSegmentedRow(
                            options = listOf(
                                "" to "System",
                                "en" to "English",
                                "zh" to "中文",
                            ),
                            selected = when {
                                appLanguageTag.startsWith("zh", ignoreCase = true) -> "zh"
                                appLanguageTag.startsWith("en", ignoreCase = true) -> "en"
                                else -> ""
                            },
                            onSelect = { tag ->
                                haptics.segmentTick()
                                onSelectAppLanguage(tag)
                            },
                        )
                    }

                    LitHubHairlineDivider(startIndent = 16.dp)

                    val clampedFontSize = codeFontSizeSp.coerceIn(11, 18)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Code font size",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${clampedFontSize}sp",
                                style = LitHubMetaTextStyle.tabularNumbers(),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = clampedFontSize.toFloat(),
                            onValueChange = { value ->
                                val rounded = value.toInt().coerceIn(11, 18)
                                if (rounded != clampedFontSize) {
                                    haptics.segmentTick()
                                    onChangeCodeFontSizeSp(rounded)
                                }
                            },
                            valueRange = 11f..18f,
                            steps = 6,
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                            color = extended.segmentedTrack,
                        ) {
                            Text(
                                text = "val review = pullRequest.approve()",
                                fontFamily = LitHubMonoFamily,
                                fontSize = clampedFontSize.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    LitHubHairlineDivider(startIndent = 16.dp)

                    SettingsToggleRow(
                        icon = LitHubIcons.WrapText,
                        title = "Default code word wrap",
                        subtitle = "Wrap long lines by default in code viewer and diffs",
                        checked = codeWordWrapDefault,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onToggleCodeWordWrapDefault(checked)
                        },
                    )
                }
            }

            item(key = "settings-saved-replies") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Saved Replies")
                CleanSurfaceBand {
                    val replySubtitle = if (savedRepliesCount == 0) {
                        "Saved on this device · None yet"
                    } else if (savedRepliesCount == 1) {
                        "Saved on this device · 1 reply"
                    } else {
                        "Saved on this device · $savedRepliesCount replies"
                    }
                    SettingsActionRow(
                        icon = LitHubIcons.ChatBubbleOutline,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Local saved replies",
                        subtitle = replySubtitle,
                        onClick = onOpenSavedReplies,
                        trailing = {
                            Icon(
                                imageVector = LitHubIcons.ChevronRight,
                                contentDescription = null,
                                tint = extended.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }

            item(key = "settings-network-acceleration") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Network Acceleration")
                CleanSurfaceBand {
                    SettingsToggleRow(
                        icon = LitHubIcons.Language,
                        title = "DNS over HTTPS (DoH)",
                        subtitle = "Resolve GitHub domains via AliDNS & DNSPod DoH to bypass DNS timeouts",
                        checked = dohEnabled,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onToggleDoh(checked)
                        },
                    )
                    LitHubHairlineDivider(startIndent = 16.dp)
                    SettingsToggleRow(
                        icon = LitHubIcons.Key,
                        title = "SNI Optimization",
                        subtitle = "Omit TLS SNI for GitHub & Fastly domains while keeping strict certificate checks",
                        checked = sniDisguiseEnabled,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onToggleSniDisguise(checked)
                        },
                    )
                }
            }

            item(key = "settings-sync-storage") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Background Sync & Offline Queue")
                CleanSurfaceBand {
                    SettingsToggleRow(
                        icon = LitHubIcons.Schedule,
                        title = "Background sync",
                        subtitle = "Periodically refresh notifications and PRs in the background",
                        checked = backgroundSyncEnabled,
                        onCheckedChange = { checked ->
                            if (checked) haptics.toggleOn() else haptics.toggleOff()
                            onToggleBackgroundSync(checked)
                        },
                    )
                    AnimatedVisibility(
                        visible = backgroundSyncEnabled,
                        enter = LitHubMotion.expandEnter(),
                        exit = LitHubMotion.collapseExit(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Sync interval",
                                style = LitHubMetaTextStyle,
                                color = extended.textTertiary,
                            )
                            SettingsSegmentedRow(
                                options = listOf(
                                    15 to "15m",
                                    30 to "30m",
                                    60 to "60m",
                                ),
                                selected = when {
                                    backgroundSyncIntervalMinutes <= 15 -> 15
                                    backgroundSyncIntervalMinutes >= 60 -> 60
                                    else -> 30
                                },
                                onSelect = { minutes ->
                                    haptics.segmentTick()
                                    onSelectBackgroundSyncInterval(minutes)
                                },
                            )
                        }
                    }

                    LitHubHairlineDivider(startIndent = 16.dp)

                    val pendingSubtitle = when {
                        isReplayingPending -> "Replaying queued offline actions…"
                        pendingActionsCount == 0 -> "No pending offline actions"
                        pendingActionsCount == 1 -> "1 action waiting to sync"
                        else -> "$pendingActionsCount actions waiting to sync"
                    }
                    SettingsActionRow(
                        icon = LitHubIcons.History,
                        iconTint = if (pendingActionsCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        title = "Sync pending now",
                        subtitle = pendingSubtitle,
                        enabled = pendingActionsCount > 0 && !isReplayingPending,
                        onClick = onReplayPendingActions,
                        trailing = when {
                            isReplayingPending -> {
                                {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 1.8.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            pendingActionsCount > 0 -> {
                                {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = "$pendingActionsCount",
                                            style = LitHubMetaTextStyle.tabularNumbers().copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            else -> null
                        },
                    )

                    LitHubHairlineDivider(startIndent = 16.dp)

                    val syncSubtitle = "$cachedRepoCount repos · $cachedPrCount PRs · $unreadNotificationCount unread"
                    SettingsActionRow(
                        icon = LitHubIcons.Sync,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = if (isSyncing) "Syncing…" else "Sync now",
                        subtitle = syncSubtitle,
                        enabled = !isSyncing,
                        onClick = onSyncNow,
                        trailing = if (isSyncing) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 1.8.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                    )

                    SettingsActionRow(
                        icon = LitHubIcons.DeleteOutline,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Clear cache",
                        subtitle = buildString {
                            append(formatCacheBytes(cacheStorageStats.totalDiskBytes))
                            if (cacheStorageStats.memoryEntryCount > 0) {
                                append(" · ${cacheStorageStats.memoryEntryCount} in memory")
                            }
                            append(" · Images, HTTP & offline data")
                        },
                        onClick = onClearCache,
                    )
                }
            }

            item(key = "settings-account") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Accounts")
                CleanSurfaceBand {
                    val accountSubtitle = buildString {
                        if (!activeAccountLogin.isNullOrBlank()) {
                            append("@$activeAccountLogin")
                        }
                        if (accountCount > 1) {
                            if (isNotEmpty()) append(" · ")
                            append("$accountCount accounts")
                        }
                    }.ifBlank { "Manage signed-in accounts" }

                    SettingsActionRow(
                        icon = LitHubIcons.Person,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Switch account",
                        subtitle = accountSubtitle,
                        onClick = onOpenAccountSwitcher,
                        trailing = {
                            Icon(
                                imageVector = LitHubIcons.ChevronRight,
                                contentDescription = null,
                                tint = extended.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )

                    SettingsActionRow(
                        icon = LitHubIcons.Logout,
                        iconTint = extended.coral,
                        title = "Sign out",
                        titleColor = extended.coral,
                        onClick = onSignOut,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeSegmentedRow(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val options = remember {
        listOf(
            ThemeMode.SYSTEM to "System",
            ThemeMode.LIGHT to "Light",
            ThemeMode.DARK to "Dark",
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(extended.segmentedTrack)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (mode, label) ->
            val isSelected = selected == mode
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) extended.segmentedActive else Color.Transparent,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "themeSegmentBg_${mode.name}",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "themeSegmentText_${mode.name}",
            )
            Surface(
                onClick = { onSelect(mode) },
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                shape = RoundedCornerShape(6.dp),
                color = bgColor,
                border = if (isSelected) BorderStroke(0.5.dp, extended.hairline) else null,
                shadowElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun formatCacheBytes(bytes: Long): String = when {
    bytes < 1024L -> "${bytes.coerceAtLeast(0L)} B"
    bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
private fun CodeThemeRow(
    theme: CodeTheme,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val swatches = remember(theme, isDark) { codeThemeSwatches(theme, isDark) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            swatches.forEach { color ->
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(color = color)
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = theme.label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun codeThemeSwatches(theme: CodeTheme, isDark: Boolean): List<Color> = when (theme) {
    CodeTheme.VITESSE -> if (isDark) {
        listOf(Color(0xFF4D9375), Color(0xFF80A665), Color(0xFFC98A7D))
    } else {
        listOf(Color(0xFF1E754F), Color(0xFF59873A), Color(0xFFB56959))
    }
    CodeTheme.TOKYO_NIGHT -> if (isDark) {
        listOf(Color(0xFFBB9AF7), Color(0xFF7AA2F7), Color(0xFF9ECE6A))
    } else {
        listOf(Color(0xFF7847BD), Color(0xFF2E7DE9), Color(0xFF587539))
    }
    CodeTheme.FLEXOKI -> if (isDark) {
        listOf(Color(0xFF879A39), Color(0xFF4385BE), Color(0xFFDA702C))
    } else {
        listOf(Color(0xFF66800B), Color(0xFF205EA6), Color(0xFFBC5215))
    }
    CodeTheme.ATOM_ONE -> if (isDark) {
        listOf(Color(0xFFC678DD), Color(0xFF61AFEF), Color(0xFF98C379))
    } else {
        listOf(Color(0xFFA626A4), Color(0xFF4078F2), Color(0xFF50A14F))
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (subtitle.isNullOrBlank()) 48.dp else 56.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> SettingsSegmentedRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(extended.segmentedTrack)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = selected == value
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) extended.segmentedActive else Color.Transparent,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "settingsSegmentBg_$label",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "settingsSegmentText_$label",
            )
            Surface(
                onClick = { onSelect(value) },
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                shape = RoundedCornerShape(6.dp),
                color = bgColor,
                border = if (isSelected) BorderStroke(0.5.dp, extended.hairline) else null,
                shadowElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedRepliesBottomSheet(
    savedReplies: List<SavedReply>,
    onSaveReply: (title: String, body: String) -> Unit,
    onDeleteReply: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = LitHubTheme.extendedColors
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Saved Replies",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Saved on this device",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }
                Text(
                    text = if (savedReplies.size == 1) "1 reply" else "${savedReplies.size} replies",
                    style = LitHubMetaTextStyle.tabularNumbers(),
                    color = extended.textTertiary,
                )
            }

            if (savedReplies.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        count = savedReplies.size,
                        key = { index -> savedReplies[index].id },
                    ) { index ->
                        val reply = savedReplies[index]
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(0.5.dp, extended.cardBorder),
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

            LitHubHairlineDivider()

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Reply title") },
                placeholder = { Text("e.g. LGTM / Request logs") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Reply body") },
                placeholder = { Text("Markdown comment template…") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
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
                shape = RoundedCornerShape(8.dp),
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
            Spacer(modifier = Modifier.height(6.dp))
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
