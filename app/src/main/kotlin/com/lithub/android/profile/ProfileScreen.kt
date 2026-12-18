package com.lithub.android.profile

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.CodeTheme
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
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val signedInUser = (uiState.authState as? AuthState.SignedIn)?.user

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
        Column(modifier = Modifier.fillMaxSize()) {
            ProfileTopBar(
                login = signedInUser?.login,
                onShare = {
                    val login = signedInUser?.login ?: return@ProfileTopBar
                    shareGitHubProfile(context, login)
                },
                onOpenSettings = { showSettings = true },
            )

            PullToRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = viewModel::syncNow,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val detail = uiState.profileDetail
                val publicRepos = detail?.publicRepos ?: signedInUser?.publicRepos ?: 0
                val followers = detail?.followers ?: signedInUser?.followers ?: 0
                val following = detail?.following ?: 0
                val publicGists = detail?.publicGists ?: 0

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    if (signedInUser != null) {
                        item(key = "identity-header") {
                            EditorialIdentityHeader(
                                user = signedInUser,
                                detail = detail,
                                publicRepos = publicRepos,
                                followers = followers,
                                following = following,
                                publicGists = publicGists,
                                onOpenProfileTab = { tab, socialSegment ->
                                    onOpenUserProfile(signedInUser.login, tab, socialSegment)
                                },
                                onOpenUrl = onOpenUrl,
                            )
                        }

                        item(key = "work-directory") {
                            Spacer(modifier = Modifier.height(12.dp))
                            QuickWorkDirectory(
                                publicRepos = publicRepos,
                                publicGists = publicGists,
                                followers = followers,
                                following = following,
                                onOpenRepositories = {
                                    onOpenUserProfile(
                                        signedInUser.login,
                                        UserProfileTab.REPOSITORIES,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                                onOpenStarred = {
                                    onOpenUserProfile(
                                        signedInUser.login,
                                        UserProfileTab.STARRED,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                                onOpenGists = {
                                    onOpenUserProfile(
                                        signedInUser.login,
                                        UserProfileTab.GISTS,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                                onOpenSocial = {
                                    onOpenUserProfile(
                                        signedInUser.login,
                                        UserProfileTab.SOCIAL,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                            )
                        }
                    }

                    if (uiState.recentRepos.isNotEmpty()) {
                        item(key = "recent-repos-section") {
                            Spacer(modifier = Modifier.height(16.dp))
                            LitHubSectionHeader(title = "Recent Repositories")
                            RecentRepositoriesSection(
                                ownerLogin = signedInUser?.login,
                                repos = uiState.recentRepos,
                                showViewAll = signedInUser != null &&
                                    (publicRepos > uiState.recentRepos.size || uiState.cachedRepoCount > uiState.recentRepos.size),
                                onOpenRepo = onOpenRepo,
                                onOpenOwner = { owner ->
                                    onOpenUserProfile(
                                        owner,
                                        UserProfileTab.OVERVIEW,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                                onViewAllRepos = {
                                    val login = signedInUser?.login ?: return@RecentRepositoriesSection
                                    onOpenUserProfile(
                                        login,
                                        UserProfileTab.REPOSITORIES,
                                        UserSocialSegment.FOLLOWERS,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(defaultSpatialSpec) { it / 5 } + fadeIn(fastEffectsSpec),
            exit = slideOutHorizontally(defaultSpatialSpec) { it / 5 } + fadeOut(fastEffectsSpec),
            modifier = Modifier.fillMaxSize(),
        ) {
            ProfileSettingsScreen(
                themeMode = uiState.themeMode,
                codeTheme = uiState.codeTheme,
                isSyncing = uiState.isSyncing,
                cachedRepoCount = uiState.cachedRepoCount,
                cachedPrCount = uiState.cachedPrCount,
                unreadNotificationCount = uiState.unreadNotificationCount,
                onBack = { showSettings = false },
                onSelectTheme = viewModel::setThemeMode,
                onSelectCodeTheme = viewModel::selectCodeTheme,
                onSyncNow = viewModel::syncNow,
                onClearCache = viewModel::clearLocalCache,
                onSignOut = {
                    showSettings = false
                    viewModel.signOut()
                },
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

@Composable
private fun ProfileTopBar(
    login: String?,
    onShare: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!login.isNullOrBlank()) {
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = LitHubIcons.Share,
                            contentDescription = "Share profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = LitHubIcons.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialIdentityHeader(
    user: GitHubUser,
    detail: UserProfileDetail?,
    publicRepos: Int,
    followers: Int,
    following: Int,
    publicGists: Int,
    onOpenProfileTab: (UserProfileTab, UserSocialSegment) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val rawName = (detail?.name?.takeIf { it.isNotBlank() } ?: user.name).trim()
    val hasDistinctName = rawName.isNotEmpty() && !rawName.equals(user.login, ignoreCase = true)
    val displayName = if (hasDistinctName) rawName else user.login
    val bio = (detail?.bio?.takeIf { it.isNotBlank() } ?: user.bio).trim()
    val company = detail?.company?.trim().orEmpty()
    val location = detail?.location?.trim().orEmpty()
    val blog = detail?.blog?.trim().orEmpty()
    val extended = LitHubTheme.extendedColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LitHubAvatar(
                    avatarUrl = detail?.avatarUrl?.takeIf { it.isNotBlank() } ?: user.avatarUrl,
                    fallbackName = displayName,
                    size = 60.dp,
                    onClick = {
                        onOpenProfileTab(UserProfileTab.OVERVIEW, UserSocialSegment.FOLLOWERS)
                    },
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hasDistinctName) {
                        Text(
                            text = "@${user.login}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (bio.isNotBlank()) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (company.isNotBlank() || location.isNotBlank() || blog.isNotBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (company.isNotBlank()) {
                        IdentityMetaItem(
                            icon = LitHubIcons.Business,
                            text = company,
                        )
                    }
                    if (location.isNotBlank()) {
                        IdentityMetaItem(
                            icon = LitHubIcons.LocationOn,
                            text = location,
                        )
                    }
                    if (blog.isNotBlank()) {
                        IdentityMetaItem(
                            icon = LitHubIcons.Language,
                            text = blog.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { onOpenUrl(blog) },
                        )
                    }
                }
            }

            // Inline tabular metrics strip — individually tappable to jump straight into the target tab
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InlineMetricItem(
                    count = formatCompactCount(followers),
                    label = "followers",
                    onClick = {
                        onOpenProfileTab(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWERS)
                    },
                )
                MetricDot()
                InlineMetricItem(
                    count = formatCompactCount(following),
                    label = "following",
                    onClick = {
                        onOpenProfileTab(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWING)
                    },
                )
                MetricDot()
                InlineMetricItem(
                    count = formatCompactCount(publicRepos),
                    label = "repos",
                    onClick = {
                        onOpenProfileTab(UserProfileTab.REPOSITORIES, UserSocialSegment.FOLLOWERS)
                    },
                )
                MetricDot()
                InlineMetricItem(
                    count = formatCompactCount(publicGists),
                    label = "gists",
                    onClick = {
                        onOpenProfileTab(UserProfileTab.GISTS, UserSocialSegment.FOLLOWERS)
                    },
                )
            }
        }

        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

@Composable
private fun IdentityMetaItem(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = if (onClick != null) {
            Modifier.clickable(onClick = onClick)
        } else {
            Modifier
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InlineMetricItem(
    count: String,
    label: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.bodySmall.tabularNumbers().copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = extended.textTertiary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricDot() {
    Text(
        text = "·",
        style = MaterialTheme.typography.bodySmall,
        color = LitHubTheme.extendedColors.textTertiary,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

@Composable
private fun QuickWorkDirectory(
    publicRepos: Int,
    publicGists: Int,
    followers: Int,
    following: Int,
    onOpenRepositories: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenGists: () -> Unit,
    onOpenSocial: () -> Unit,
) {
    FlatSectionBand {
        DirectoryRow(
            icon = LitHubIcons.FolderOpen,
            title = "Repositories",
            trailingCount = formatCompactCount(publicRepos),
            onClick = onOpenRepositories,
        )
        LitHubHairlineDivider(startIndent = 50.dp, endIndent = 0.dp)
        DirectoryRow(
            icon = LitHubIcons.StarOutline,
            title = "Starred",
            trailingCount = null,
            onClick = onOpenStarred,
        )
        LitHubHairlineDivider(startIndent = 50.dp, endIndent = 0.dp)
        DirectoryRow(
            icon = LitHubIcons.Code,
            title = "Gists",
            trailingCount = formatCompactCount(publicGists),
            onClick = onOpenGists,
        )
        LitHubHairlineDivider(startIndent = 50.dp, endIndent = 0.dp)
        DirectoryRow(
            icon = LitHubIcons.Group,
            title = "Followers & Following",
            trailingCount = "${formatCompactCount(followers)} · ${formatCompactCount(following)}",
            onClick = onOpenSocial,
        )
    }
}

@Composable
private fun DirectoryRow(
    icon: ImageVector,
    title: String,
    trailingCount: String?,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailingCount.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingCount,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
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

@Composable
private fun RecentRepositoriesSection(
    ownerLogin: String?,
    repos: List<RepoSummary>,
    showViewAll: Boolean,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenOwner: (owner: String) -> Unit,
    onViewAllRepos: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    FlatSectionBand {
        repos.forEachIndexed { index, repo ->
            if (index > 0) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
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

        if (showViewAll) {
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onViewAllRepos)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "View all repositories",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSettingsScreen(
    themeMode: ThemeMode,
    codeTheme: CodeTheme,
    isSyncing: Boolean,
    cachedRepoCount: Int,
    cachedPrCount: Int,
    unreadNotificationCount: Int,
    onBack: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectCodeTheme: (CodeTheme) -> Unit,
    onSyncNow: () -> Unit,
    onClearCache: () -> Unit,
    onSignOut: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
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
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    },
                )
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        ) {
            item(key = "settings-appearance") {
                LitHubSectionHeader(title = "Appearance")
                FlatSectionBand {
                    val themeOptions = listOf(
                        ThemeMode.SYSTEM to "System default",
                        ThemeMode.LIGHT to "Light",
                        ThemeMode.DARK to "Dark",
                    )
                    themeOptions.forEachIndexed { index, (mode, label) ->
                        if (index > 0) {
                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
                        }
                        SettingsRadioRow(
                            label = label,
                            selected = themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                        )
                    }
                }
            }

            item(key = "settings-code-theme") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Code theme")
                FlatSectionBand {
                    CodeTheme.entries.forEachIndexed { index, theme ->
                        if (index > 0) {
                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
                        }
                        SettingsRadioRow(
                            label = theme.label,
                            selected = codeTheme == theme,
                            onClick = { onSelectCodeTheme(theme) },
                        )
                    }
                }
            }

            item(key = "settings-sync-storage") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Sync & Storage")
                FlatSectionBand {
                    val syncSubtitle = "$cachedRepoCount repos · $cachedPrCount PRs · $unreadNotificationCount notifications"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(enabled = !isSyncing, onClick = onSyncNow)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (isSyncing) "Syncing…" else "Sync now",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = syncSubtitle,
                                style = LitHubMetaTextStyle,
                                color = extended.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isSyncing) {
                            Spacer(modifier = Modifier.width(12.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    LitHubHairlineDivider(startIndent = 50.dp, endIndent = 0.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(onClick = onClearCache)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Clear local cache",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = "Remove cached repositories, PRs, and notifications",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item(key = "settings-account") {
                Spacer(modifier = Modifier.height(16.dp))
                LitHubSectionHeader(title = "Account")
                FlatSectionBand {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(onClick = onSignOut)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Logout,
                            contentDescription = null,
                            tint = extended.coral,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Sign out",
                            style = MaterialTheme.typography.titleMedium,
                            color = extended.coral,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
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

@Composable
private fun FlatSectionBand(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val hairlineColor = extended.hairline
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(extended.cardSurface)
            .drawBehind {
                val strokePx = 0.5.dp.toPx()
                val halfStroke = strokePx / 2f
                drawLine(
                    color = hairlineColor,
                    start = Offset(0f, halfStroke),
                    end = Offset(size.width, halfStroke),
                    strokeWidth = strokePx,
                )
                drawLine(
                    color = hairlineColor,
                    start = Offset(0f, size.height - halfStroke),
                    end = Offset(size.width, size.height - halfStroke),
                    strokeWidth = strokePx,
                )
            },
        content = content,
    )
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
