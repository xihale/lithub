package com.lithub.android.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UserProfileDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onOpenUserProfile: (username: String) -> Unit = {},
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LitHubScreenHeader(
                title = "Profile",
                modifier = Modifier.padding(top = 4.dp),
            )

            PullToRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = viewModel::syncNow,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Tier 1 — Elevated Identity Hero Card
                    item(key = "identity-card") {
                        when (val authState = uiState.authState) {
                            is AuthState.SignedIn -> IdentityHeroCard(
                                user = authState.user,
                                detail = uiState.profileDetail,
                                onOpenUserProfile = { onOpenUserProfile(authState.user.login) },
                                onOpenUrl = onOpenUrl,
                            )
                            AuthState.Restoring,
                            AuthState.SignedOut,
                            AuthState.RequestingCode,
                            is AuthState.AwaitingDeviceApproval,
                            AuthState.SigningIn,
                            is AuthState.Error,
                            -> Unit
                        }
                    }

                    // Tier 2 — Recent Repositories
                    if (uiState.recentRepos.isNotEmpty()) {
                        item(key = "recent-repos-section") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ProfileSectionLabel(title = "RECENT REPOSITORIES")
                                RecentReposCard(
                                    repos = uiState.recentRepos,
                                    onOpenRepo = onOpenRepo,
                                    onOpenUserProfile = onOpenUserProfile,
                                )
                            }
                        }
                    }

                    // Tier 3 — Preferences
                    item(key = "preferences-section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileSectionLabel(title = "PREFERENCES")
                            PreferencesCard(
                                themeMode = uiState.themeMode,
                                onSelectTheme = viewModel::setThemeMode,
                            )
                        }
                    }

                    // Tier 4 — Sync & Cache
                    item(key = "sync-cache-section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileSectionLabel(title = "SYNC & CACHE")
                            SyncAndCacheCard(
                                isSyncing = uiState.isSyncing,
                                cachedRepoCount = uiState.cachedRepoCount,
                                unreadNotificationCount = uiState.unreadNotificationCount,
                                onSyncNow = viewModel::syncNow,
                            )
                        }
                    }

                    // Tier 5 — Destructive Account Action
                    item(key = "sign-out-action") {
                        SignOutCard(onSignOut = viewModel::signOut)
                    }
                }
            }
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
private fun ProfileSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        ),
        color = LitHubTheme.extendedColors.textTertiary,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdentityHeroCard(
    user: GitHubUser,
    detail: UserProfileDetail?,
    onOpenUserProfile: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val displayName = (detail?.name?.takeIf { it.isNotBlank() } ?: user.name).ifBlank { user.login }
    val bio = (detail?.bio?.takeIf { it.isNotBlank() } ?: user.bio).trim()
    val company = detail?.company?.trim().orEmpty()
    val location = detail?.location?.trim().orEmpty()
    val blog = detail?.blog?.trim().orEmpty()
    val publicRepos = detail?.publicRepos ?: user.publicRepos
    val followers = detail?.followers ?: user.followers
    val following = detail?.following ?: 0
    val publicGists = detail?.publicGists ?: 0

    LitHubGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LitHubAvatar(
                    avatarUrl = detail?.avatarUrl?.takeIf { it.isNotBlank() } ?: user.avatarUrl,
                    fallbackName = displayName,
                    size = 64.dp,
                    onClick = onOpenUserProfile,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "@${user.login}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LitHubTheme.extendedColors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (bio.isNotBlank()) {
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (company.isNotBlank() || location.isNotBlank() || blog.isNotBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (company.isNotBlank()) {
                        ProfileMetaChip(
                            icon = LitHubIcons.Business,
                            text = company,
                        )
                    }
                    if (location.isNotBlank()) {
                        ProfileMetaChip(
                            icon = LitHubIcons.LocationOn,
                            text = location,
                        )
                    }
                    if (blog.isNotBlank()) {
                        ProfileMetaChip(
                            icon = LitHubIcons.Language,
                            text = blog.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { onOpenUrl(blog) },
                        )
                    }
                }
            }
        }

        LitHubHairlineDivider()

        // Tappable 4-column Stats Strip — opens full profile to browse repos, followers, following & gists
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenUserProfile)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroStatColumn(
                value = formatCompactCount(publicRepos),
                label = "Repos",
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            HeroStatColumn(
                value = formatCompactCount(followers),
                label = "Followers",
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            HeroStatColumn(
                value = formatCompactCount(following),
                label = "Following",
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            HeroStatColumn(
                value = formatCompactCount(publicGists),
                label = "Gists",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProfileMetaChip(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = if (onClick != null) {
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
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
private fun HeroStatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabularNumbers().copy(
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = LitHubTheme.extendedColors.textTertiary,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalStatHairline() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(20.dp)
            .background(LitHubTheme.extendedColors.hairline),
    )
}

@Composable
private fun RecentReposCard(
    repos: List<RepoSummary>,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenUserProfile: (username: String) -> Unit,
) {
    LitHubGroupedCard {
        repos.forEachIndexed { index, repo ->
            if (index > 0) {
                LitHubHairlineDivider(startIndent = 16.dp)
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
                onClick = { onOpenRepo(repo.owner, repo.name) },
                onOwnerClick = { onOpenUserProfile(repo.owner) },
            )
        }
    }
}

@Composable
private fun PreferencesCard(
    themeMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    LitHubGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            ThemeSegmentedControl(
                selected = themeMode,
                onSelect = onSelectTheme,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SyncAndCacheCard(
    isSyncing: Boolean,
    cachedRepoCount: Int,
    unreadNotificationCount: Int,
    onSyncNow: () -> Unit,
) {
    val fastEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LitHubGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isSyncing, onClick = onSyncNow)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Sync",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            AnimatedContent(
                targetState = isSyncing,
                transitionSpec = {
                    fadeIn(fastEffectsSpec) togetherWith fadeOut(fastEffectsSpec)
                },
                label = "sync-row-state",
            ) { syncing ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (syncing) "Syncing…" else "Sync now",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (syncing) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        LitHubHairlineDivider(startIndent = 16.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Local Cache",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "$cachedRepoCount repos · $unreadNotificationCount unread",
                style = LitHubMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeSegmentedControl(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val colorAnimSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val options = listOf(
        ThemeMode.SYSTEM to "System",
        ThemeMode.LIGHT to "Light",
        ThemeMode.DARK to "Dark",
    )

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(extended.segmentedTrack)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (mode, label) ->
            val isSelected = selected == mode
            val segmentShape = RoundedCornerShape(8.dp)
            val pillBackground by animateColorAsState(
                targetValue = if (isSelected) {
                    extended.segmentedActive
                } else {
                    Color.Transparent
                },
                animationSpec = colorAnimSpec,
                label = "theme-segment-bg",
            )
            val pillBorder by animateColorAsState(
                targetValue = if (isSelected && extended.isDark) {
                    extended.cardBorder
                } else {
                    Color.Transparent
                },
                animationSpec = colorAnimSpec,
                label = "theme-segment-border",
            )
            val pillElevation by animateDpAsState(
                targetValue = if (isSelected && !extended.isDark) 1.5.dp else 0.dp,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "theme-segment-elevation",
            )
            val labelColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = colorAnimSpec,
                label = "theme-segment-text",
            )
            Surface(
                shape = segmentShape,
                color = pillBackground,
                shadowElevation = pillElevation,
                border = if (extended.isDark) BorderStroke(0.5.dp, pillBorder) else null,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clickable(role = Role.RadioButton) { onSelect(mode) }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = labelColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SignOutCard(onSignOut: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    Surface(
        onClick = onSignOut,
        shape = RoundedCornerShape(14.dp),
        color = extended.coralContainer.copy(alpha = if (extended.isDark) 0.55f else 0.72f),
        border = BorderStroke(0.5.dp, extended.coral.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Sign Out",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = extended.coral,
                maxLines = 1,
            )
        }
    }
}
