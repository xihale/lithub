package com.lithub.android.feature.user
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentErrorCard
import com.lithub.android.core.designsystem.component.LitHubCommentLoadingCard
import com.lithub.android.core.designsystem.component.LitHubContributionHeatmap
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineAction
import com.lithub.android.core.designsystem.component.LitHubInlineCodeBlock
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.LitHubShimmerGroup
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.litHubMinTouchTarget
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.component.upgradeAvatarUrlForPreview
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.litHubAnimateItem
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import com.lithub.android.core.designsystem.R as DesignSystemR

// ---------------------------------------------------------------------------
// Hero Card & Skeleton
// ---------------------------------------------------------------------------

@Composable
fun ProfileHeroHeader(
    login: String,
    name: String,
    avatarUrl: String,
    bio: String,
    company: String,
    location: String,
    blog: String,
    createdAt: String,
    followers: Int,
    following: Int,
    onOpenUrl: (String) -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
    modifier: Modifier = Modifier,
    isOrganization: Boolean = false,
    publicRepos: Int? = null,
    publicGists: Int? = null,
    onOpenRepos: (() -> Unit)? = null,
    onOpenGists: (() -> Unit)? = null,
    status: UserStatus? = null,
    onStatusClick: (() -> Unit)? = null,
    onEditProfileClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val zenMode = LitHubTheme.zenMode
    val rawName = name.trim()
    val hasDistinctName = rawName.isNotEmpty() && !rawName.equals(login, ignoreCase = true)
    val displayName = if (hasDistinctName) rawName else login
    val metaEntries = rememberHeroMetaEntries(company, location, blog, createdAt)
    val showSocialLinks = !isOrganization || followers > 0 || following > 0
    val hasQuickStrip = onOpenRepos != null || onOpenGists != null

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (hasQuickStrip) 6.dp else 14.dp),
        ) {
            ProfileHeroIdentityRow(
                login = login,
                displayName = displayName,
                hasDistinctName = hasDistinctName,
                avatarUrl = avatarUrl,
                isOrganization = isOrganization,
                trailingAction = trailingAction,
            )
            ProfileHeroStatusSection(isOrganization, status, onStatusClick, onEditProfileClick)
            ProfileHeroDetailsSection(
                login = login,
                trimmedBio = bio.trim(),
                metaEntries = metaEntries,
                onOpenUrl = onOpenUrl,
                showInlineSocial = !hasQuickStrip && showSocialLinks,
                hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                followers = followers,
                following = following,
                onOpenFollowers = onOpenFollowers,
                onOpenFollowing = onOpenFollowing,
            )
        }

        if (hasQuickStrip) {
            ProfileHeroQuickStrip(
                hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                showSocialLinks = showSocialLinks,
                publicRepos = publicRepos,
                publicGists = publicGists,
                followers = followers,
                following = following,
                onOpenRepos = onOpenRepos,
                onOpenFollowers = onOpenFollowers,
                onOpenFollowing = onOpenFollowing,
                onOpenGists = onOpenGists,
            )
        }
    }
}

@Composable
private fun ProfileHeroStatusSection(
    isOrganization: Boolean,
    status: UserStatus?,
    onStatusClick: (() -> Unit)?,
    onEditProfileClick: (() -> Unit)?,
) {
    val activeStatus = status?.takeUnless { it.isEmpty }
    val hasStatusOrActions = activeStatus != null || onStatusClick != null || onEditProfileClick != null
    if (!isOrganization && hasStatusOrActions) {
        Spacer(modifier = Modifier.height(6.dp))
        ProfileStatusAndActionRow(
            status = activeStatus,
            onStatusClick = onStatusClick,
            onEditProfileClick = onEditProfileClick,
        )
    }
}

@Composable
private fun ProfileHeroDetailsSection(
    login: String,
    trimmedBio: String,
    metaEntries: List<HeroMetaEntry>,
    onOpenUrl: (String) -> Unit,
    showInlineSocial: Boolean,
    hideSocialMetrics: Boolean,
    followers: Int,
    following: Int,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
) {
    var bioExpanded by remember(login) { mutableStateOf(false) }

    if (trimmedBio.isNotBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        ProfileHeroBioText(
            bio = trimmedBio,
            expanded = bioExpanded,
            onToggleExpand = { bioExpanded = !bioExpanded },
        )
    }

    if (metaEntries.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        ProfileHeroMetaLine(metaEntries = metaEntries, onOpenUrl = onOpenUrl)
    }

    if (showInlineSocial) {
        Spacer(modifier = Modifier.height(4.dp))
        ProfileHeroInlineSocialRow(
            hideSocialMetrics = hideSocialMetrics,
            followers = followers,
            following = following,
            onOpenFollowers = onOpenFollowers,
            onOpenFollowing = onOpenFollowing,
        )
    }
}

@Composable
private fun rememberHeroMetaEntries(
    company: String,
    location: String,
    blog: String,
    createdAt: String,
): List<HeroMetaEntry> {
    val trimmedCompany = company.trim()
    val trimmedLocation = location.trim()
    val rawBlog = blog.trim()
    val displayBlog =
        remember(rawBlog) {
            rawBlog
                .removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
        }
    val normalizedBlogUrl = remember(rawBlog) { normalizeProfileBlogUrl(rawBlog) }
    val joinedYear =
        remember(createdAt) {
            createdAt.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
        }
    return remember(trimmedCompany, trimmedLocation, displayBlog, normalizedBlogUrl, joinedYear) {
        buildList {
            if (trimmedCompany.isNotBlank()) add(HeroMetaEntry(text = trimmedCompany))
            if (trimmedLocation.isNotBlank()) add(HeroMetaEntry(text = trimmedLocation))
            if (displayBlog.isNotBlank()) add(HeroMetaEntry(text = displayBlog, url = normalizedBlogUrl))
            if (joinedYear != null) add(HeroMetaEntry(text = "Joined $joinedYear"))
        }
    }
}

private fun normalizeProfileBlogUrl(rawBlog: String): String =
    when {
        rawBlog.isBlank() -> ""
        rawBlog.startsWith("http://", ignoreCase = true) ||
            rawBlog.startsWith("https://", ignoreCase = true) -> rawBlog
        else -> "https://$rawBlog"
    }

@Composable
private fun ProfileHeroIdentityRow(
    login: String,
    displayName: String,
    hasDistinctName: Boolean,
    avatarUrl: String,
    isOrganization: Boolean,
    trailingAction: (@Composable () -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProfileHeroAvatar(
            avatarUrl = avatarUrl,
            login = login,
            displayName = displayName,
        )
        ProfileHeroNameColumn(
            displayName = displayName,
            login = login,
            hasDistinctName = hasDistinctName,
            isOrganization = isOrganization,
            modifier = Modifier.weight(1f),
        )
        trailingAction?.invoke()
    }
}

@Composable
private fun ProfileHeroAvatar(
    avatarUrl: String,
    login: String,
    displayName: String,
) {
    val imagePreviewer = LocalImagePreviewer.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val previewableAvatarUrl =
        remember(avatarUrl, login, webBaseUrl) {
            val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
            val raw =
                avatarUrl.takeIf { it.isNotBlank() }
                    ?: login.takeIf { it.isNotBlank() }?.let { "$normalizedBase/$it.png?size=512" }
            raw?.let(::upgradeAvatarUrlForPreview)
        }
    LitHubAvatar(
        avatarUrl = avatarUrl,
        fallbackName = displayName,
        size = 56.dp,
        onClick =
            if (imagePreviewer != null && previewableAvatarUrl != null) {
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
}

@Composable
private fun ProfileHeroNameColumn(
    displayName: String,
    login: String,
    hasDistinctName: Boolean,
    isOrganization: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = displayName,
                style =
                    MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 28.sp,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isOrganization) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(0.dp))
                            .background(extended.surfaceInset)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.user_badge_org),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        if (hasDistinctName) {
            Text(
                text = "@$login",
                style = MaterialTheme.typography.bodyMedium,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProfileHeroBioText(
    bio: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    Text(
        text = bio,
        style =
            MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 21.sp,
            ),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
        maxLines = if (expanded) Int.MAX_VALUE else 3,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(0.dp))
                .clickable(onClick = onToggleExpand),
    )
}

@Composable
private fun ProfileHeroMetaLine(
    metaEntries: List<HeroMetaEntry>,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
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
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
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

@Composable
private fun ProfileHeroInlineSocialRow(
    hideSocialMetrics: Boolean,
    followers: Int,
    following: Int,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hideSocialMetrics) {
            InlineZenSocialLink(
                label = stringResource(R.string.user_quick_strip_followers),
                onClick = onOpenFollowers,
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
            )
            InlineZenSocialLink(
                label = stringResource(R.string.user_quick_strip_following),
                onClick = onOpenFollowing,
            )
        } else {
            InlineEditorialStat(
                count = formatCompactCount(followers),
                label = stringResource(R.string.user_followers_label),
                onClick = onOpenFollowers,
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
            )
            InlineEditorialStat(
                count = formatCompactCount(following),
                label = stringResource(R.string.user_following_label),
                onClick = onOpenFollowing,
            )
        }
    }
}

@Composable
private fun ProfileHeroQuickStrip(
    hideSocialMetrics: Boolean,
    showSocialLinks: Boolean,
    publicRepos: Int?,
    publicGists: Int?,
    followers: Int,
    following: Int,
    onOpenRepos: (() -> Unit)?,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenGists: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (hideSocialMetrics) 0.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onOpenRepos != null) {
            ProfileQuickStripEntry(
                hideSocialMetrics = hideSocialMetrics,
                count = publicRepos ?: 0,
                label = stringResource(R.string.user_quick_strip_repos),
                accent = false,
                onClick = onOpenRepos,
                modifier = Modifier.weight(1f),
            )
        }
        if (showSocialLinks) {
            ProfileQuickStripEntry(
                hideSocialMetrics = hideSocialMetrics,
                count = followers,
                label = stringResource(R.string.user_quick_strip_followers),
                accent = true,
                onClick = onOpenFollowers,
                modifier = Modifier.weight(1f),
            )
            ProfileQuickStripEntry(
                hideSocialMetrics = hideSocialMetrics,
                count = following,
                label = stringResource(R.string.user_quick_strip_following),
                accent = true,
                onClick = onOpenFollowing,
                modifier = Modifier.weight(1f),
            )
        }
        if (onOpenGists != null) {
            ProfileQuickStripEntry(
                hideSocialMetrics = hideSocialMetrics,
                count = publicGists ?: 0,
                label = stringResource(R.string.user_quick_strip_gists),
                accent = false,
                onClick = onOpenGists,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (hideSocialMetrics) {
        LitHubHairlineDivider()
    }
}

@Composable
private fun ProfileQuickStripEntry(
    hideSocialMetrics: Boolean,
    count: Int,
    label: String,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hideSocialMetrics) {
        ProfileQuickStripZenLink(
            label = label,
            accent = accent,
            onClick = onClick,
            modifier = modifier,
        )
    } else {
        ProfileQuickStripStatCell(
            count = formatCompactCount(count),
            label = label,
            onClick = onClick,
            modifier = modifier,
        )
    }
}

@Composable
internal fun UserProfileHeroCard(
    profile: UserProfileDetail,
    isFollowPending: Boolean,
    onToggleFollow: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSocial: (UserSocialSegment) -> Unit,
    modifier: Modifier = Modifier,
) {
    ProfileHeroHeader(
        login = profile.login,
        name = profile.name,
        avatarUrl = profile.avatarUrl,
        bio = profile.bio,
        company = profile.company,
        location = profile.location,
        blog = profile.blog,
        createdAt = profile.createdAt,
        isOrganization = profile.type.equals("Organization", ignoreCase = true),
        followers = profile.followers,
        following = profile.following,
        status = profile.status,
        onOpenUrl = onOpenUrl,
        onOpenFollowers = { onOpenSocial(UserSocialSegment.FOLLOWERS) },
        onOpenFollowing = { onOpenSocial(UserSocialSegment.FOLLOWING) },
        trailingAction =
            if (!profile.isCurrentUser && !profile.type.equals("Organization", ignoreCase = true)) {
                {
                    FollowActionButton(
                        isFollowing = profile.isFollowing,
                        isPending = isFollowPending,
                        onClick = onToggleFollow,
                    )
                }
            } else {
                null
            },
        modifier = modifier,
    )
}

private data class HeroMetaEntry(
    val text: String,
    val url: String? = null,
)

@Composable
private fun ProfileStatusAndActionRow(
    status: UserStatus?,
    onStatusClick: (() -> Unit)?,
    onEditProfileClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (status != null || onStatusClick != null) {
            ProfileStatusPill(
                status = status,
                onStatusClick = onStatusClick,
                fillAvailableWidth = onEditProfileClick != null,
                modifier = if (onEditProfileClick != null) Modifier.weight(1f) else Modifier,
            )
        }
        if (onEditProfileClick != null) {
            ProfileEditActionButton(onClick = onEditProfileClick)
        }
    }
}

@Composable
private fun ProfileStatusPill(
    status: UserStatus?,
    onStatusClick: (() -> Unit)?,
    fillAvailableWidth: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val clickableModifier =
        if (onStatusClick != null) {
            Modifier
                .clip(CircleShape)
                .litHubMinTouchTarget()
                .clickable(role = Role.Button, onClick = onStatusClick)
        } else {
            Modifier
        }
    Box(
        modifier = modifier.then(clickableModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier =
                Modifier
                    .then(if (fillAvailableWidth) Modifier.fillMaxWidth() else Modifier)
                    .clip(CircleShape)
                    .background(extended.surfaceInset)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (status != null) {
                ProfileStatusContent(status = status)
            } else {
                Icon(
                    imageVector = LitHubIcons.AddReaction,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.user_status_set_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RowScope.ProfileStatusContent(status: UserStatus) {
    val extended = LitHubTheme.extendedColors
    if (status.emoji.isNotBlank()) {
        Text(
            text = status.emoji,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp),
            maxLines = 1,
        )
    }
    if (status.message.isNotBlank()) {
        Text(
            text = status.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
    if (status.indicatesLimitedAvailability) {
        Box(
            modifier =
                Modifier
                    .clip(CircleShape)
                    .background(extended.amberContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.user_status_busy_badge),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = extended.amber,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProfileEditActionButton(onClick: () -> Unit) {
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            Modifier
                .clip(CircleShape)
                .litHubMinTouchTarget()
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.cardBorder),
        ) {
            Text(
                text = stringResource(R.string.user_action_edit_profile),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun InlineZenSocialLink(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(0.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style =
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileQuickStripZenLink(
    label: String,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(0.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style =
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                ),
            color =
                if (accent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileQuickStripStatCell(
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(0.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = count,
            style =
                MaterialTheme.typography.titleMedium.tabularNumbers().copy(
                    fontWeight = FontWeight.SemiBold,
                ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = extended.textTertiary,
            maxLines = 1,
        )
    }
}

@Composable
private fun InlineEditorialStat(
    count: String,
    label: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(0.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = count,
            style =
                MaterialTheme.typography.bodyMedium
                    .copy(
                        fontWeight = FontWeight.SemiBold,
                    ).tabularNumbers(),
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
internal fun FollowActionButton(
    isFollowing: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val followColorSpec = LitHubMotion.colorSpec()
    val containerColor by animateColorAsState(
        targetValue =
            if (isFollowing) {
                extended.surfaceInset
            } else {
                MaterialTheme.colorScheme.primary
            },
        animationSpec = followColorSpec,
        label = "followContainer",
    )
    val contentColor by animateColorAsState(
        targetValue =
            if (isFollowing) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onPrimary
            },
        animationSpec = followColorSpec,
        label = "followContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFollowing) extended.hairline else Color.Transparent,
        animationSpec = followColorSpec,
        label = "followBorder",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = LitHubMotion.spatialSpec(fast = true),
        label = "followScale",
    )

    LitHubInlineAction(
        onClick = onClick,
        enabled = !isPending,
        interactionSource = interactionSource,
        role = Role.Button,
    ) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(0.5.dp, borderColor),
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (isFollowing) LitHubIcons.Check else LitHubIcons.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text =
                        stringResource(
                            if (isFollowing) R.string.user_action_following else R.string.user_action_follow,
                        ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun UserProfileHeroSkeleton(modifier: Modifier = Modifier) {
    LitHubShimmerGroup {
        Column(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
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
                            modifier =
                                Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(20.dp),
                            shape = RoundedCornerShape(0.dp),
                        )
                        LitHubShimmerBox(
                            modifier =
                                Modifier
                                    .fillMaxWidth(0.3f)
                                    .height(13.dp),
                            shape = RoundedCornerShape(0.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                LitHubShimmerBox(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.88f)
                            .height(12.dp),
                    shape = RoundedCornerShape(0.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LitHubShimmerBox(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.55f)
                            .height(12.dp),
                    shape = RoundedCornerShape(0.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                LitHubShimmerBox(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.42f)
                            .height(13.dp),
                    shape = RoundedCornerShape(0.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Underline Tab Strip
// ---------------------------------------------------------------------------

private val PrimaryProfileTabs =
    listOf(
        UserProfileTab.OVERVIEW,
        UserProfileTab.REPOSITORIES,
        UserProfileTab.STARRED,
        UserProfileTab.GISTS,
    )

private val OrganizationProfileTabs =
    listOf(
        UserProfileTab.OVERVIEW,
        UserProfileTab.REPOSITORIES,
        UserProfileTab.MEMBERS,
        UserProfileTab.TEAMS,
    )

private const val TAB_INDICATOR_WIDTH_FRACTION = 0.54f

private data class ProfileUnderlineTabItem<T>(
    val value: T,
    val key: String,
    val label: String,
    val count: Int? = null,
)

@Composable
private fun <T> ProfileUnderlineTabStrip(
    items: List<ProfileUnderlineTabItem<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    animationLabelPrefix: String = "tab",
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                ProfileUnderlineTabCell(
                    item = item,
                    isSelected = item.value == selectedValue,
                    onClick = { onSelect(item.value) },
                    animationLabelPrefix = animationLabelPrefix,
                )
            }
        }
    }
}

@Composable
private fun <T> RowScope.ProfileUnderlineTabCell(
    item: ProfileUnderlineTabItem<T>,
    isSelected: Boolean,
    onClick: () -> Unit,
    animationLabelPrefix: String,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textColor by animateColorAsState(
        targetValue = if (isSelected) onSurface else onSurfaceVariant,
        animationSpec = LitHubMotion.colorSpec(),
        label = "${animationLabelPrefix}text_${item.key}",
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = LitHubMotion.effectsSpec(fast = true),
        label = "${animationLabelPrefix}indicator_${item.key}",
    )

    Box(
        modifier =
            Modifier
                .weight(1f)
                .litHubMinTouchTarget(minWidth = 0.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                ).drawBehind {
                    if (indicatorAlpha > 0f) {
                        val barHeight = 2.dp.toPx()
                        val barWidth = (size.width * TAB_INDICATOR_WIDTH_FRACTION).coerceAtLeast(32.dp.toPx())
                        val startX = (size.width - barWidth) / 2f
                        drawRoundRect(
                            color = primaryColor.copy(alpha = indicatorAlpha),
                            topLeft = Offset(startX, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
                        )
                    }
                }.padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        ProfileUnderlineTabLabel(
            label = item.label,
            count = item.count,
            isSelected = isSelected,
            textColor = textColor,
        )
    }
}

@Composable
private fun ProfileUnderlineTabLabel(
    label: String,
    count: Int?,
    isSelected: Boolean,
    textColor: Color,
) {
    val extended = LitHubTheme.extendedColors
    val labelStyle = MaterialTheme.typography.labelLarge.tabularNumbers()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style =
                labelStyle.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null && count > 0) {
            Text(
                text = formatCompactCount(count),
                style =
                    labelStyle.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                color = extended.textTertiary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
internal fun UserProfileTabStrip(
    selectedTab: UserProfileTab,
    publicRepos: Int,
    onSelectTab: (UserProfileTab) -> Unit,
    modifier: Modifier = Modifier,
    isOrganization: Boolean = false,
) {
    val visibleTabs = if (isOrganization) OrganizationProfileTabs else PrimaryProfileTabs
    ProfileUnderlineTabStrip(
        items =
            visibleTabs.map { tab ->
                ProfileUnderlineTabItem(
                    value = tab,
                    key = tab.name,
                    label = tab.label,
                    count = if (tab == UserProfileTab.REPOSITORIES) publicRepos else null,
                )
            },
        selectedValue = selectedTab,
        onSelect = onSelectTab,
        modifier = modifier,
        animationLabelPrefix = "tab",
    )
}

// ---------------------------------------------------------------------------
// Tab 1: Overview (Popular Repos + Recent Public Activity)
// ---------------------------------------------------------------------------

internal fun LazyListScope.overviewTabItems(
    ownerLogin: String,
    pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    popularRepos: ImmutableList<RepoSummary>,
    isLoadingRepos: Boolean,
    contributionCalendar: ContributionCalendar = ContributionCalendar(),
    events: ImmutableList<GitHubEventItem>,
    isLoadingEvents: Boolean,
    eventsError: GitHubError?,
    onRetryEvents: () -> Unit,
    onViewAllRepos: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onEventClick: ((GitHubEventItem) -> Unit)? = null,
) {
    val isShowingPinned = pinnedRepos.isNotEmpty()
    val showcaseRepos = if (isShowingPinned) pinnedRepos else popularRepos
    val showcaseTitle = if (isShowingPinned) "Pinned Repositories" else "Popular Repositories"

    // Pinned (real GitHub GraphQL) or Popular Repositories section
    if (isLoadingRepos && showcaseRepos.isEmpty()) {
        item(key = "popular_header_loading", contentType = "header") {
            LitHubSectionHeader(
                title = showcaseTitle,
                modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
            )
        }
        item(key = "popular_skeleton", contentType = "skeleton") {
            LitHubListSkeleton(itemCount = 3, showDividers = false)
        }
    } else if (showcaseRepos.isNotEmpty()) {
        item(key = "popular_header", contentType = "header") {
            LitHubSectionHeader(
                title = showcaseTitle,
                modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                trailing = {
                    Text(
                        text = stringResource(R.string.user_see_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .clickable(onClick = onViewAllRepos)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
        }
        itemsIndexed(
            items = showcaseRepos,
            key = { _, repo -> "popular_${repo.id}" },
            contentType = { _, _ -> "popular_repo" },
        ) { index, repo ->
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubRepoRow(
                    owner = repo.owner,
                    name = repo.name,
                    ownerAvatarUrl = repo.ownerAvatarUrl,
                    description = repo.description,
                    language = repo.primaryLanguage,
                    starsCount = repo.starsCount,
                    forksCount = repo.forksCount,
                    updatedAt = repo.updatedAtRelative,
                    showOwner = !repo.owner.equals(ownerLogin, ignoreCase = true),
                    onClick = { onRepoClick(repo.owner, repo.name) },
                )
                if (index < showcaseRepos.lastIndex) {
                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                }
            }
        }
    }

    // Contributions Calendar (real GitHub GraphQL calendar)
    if (!contributionCalendar.isEmpty) {
        item(key = "contributions_section", contentType = "contributions") {
            LitHubSectionHeader(
                title = stringResource(R.string.user_section_contributions),
                modifier = Modifier.padding(top = 16.dp, bottom = 2.dp),
            )
            LitHubContributionHeatmap(
                calendar = contributionCalendar,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }

    // Recent Public Activity section
    item(key = "activity_header", contentType = "header") {
        LitHubSectionHeader(
            title = stringResource(R.string.user_section_recent_activity),
            modifier = Modifier.padding(top = 16.dp, bottom = 2.dp),
        )
    }

    val eventsSectionState =
        resolveLoadableSectionState(
            isLoading = isLoadingEvents,
            isEmpty = events.isEmpty(),
            errorMessage = if (eventsError != null) "error" else null,
        )

    if (eventsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && eventsError != null) {
        item(key = "events_refresh_error", contentType = "status_pill") {
            LitHubInlineStatusPill(
                message = eventsError.asString(),
                onRetry = onRetryEvents,
            )
        }
    }

    when (eventsSectionState) {
        LitHubLoadableSectionState.LOADING -> {
            item(key = "events_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 4, showDividers = false)
            }
        }
        LitHubLoadableSectionState.ERROR_EMPTY -> {
            item(key = "events_error", contentType = "error") {
                LitHubErrorState(
                    message = (eventsError ?: GitHubError.Unknown).asString(),
                    onRetry = onRetryEvents,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        LitHubLoadableSectionState.EMPTY -> {
            item(key = "events_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_empty_activity_title),
                    subtitle = stringResource(R.string.user_empty_activity_subtitle),
                    icon = LitHubIcons.History,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        -> {
            itemsIndexed(
                items = events,
                key = { index, event ->
                    if (event.id.isNotBlank()) {
                        "event_${event.id}"
                    } else {
                        "event_${index}_${event.createdAt}_${event.repoFullName}"
                    }
                },
                contentType = { _, _ -> "activity_event" },
            ) { index, event ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileActivityRow(
                        event = event,
                        onRepoClick = onRepoClick,
                        onEventClick = onEventClick,
                    )
                    if (index < events.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileActivityRow(
    event: GitHubEventItem,
    onRepoClick: (owner: String, repo: String) -> Unit,
    modifier: Modifier = Modifier,
    onEventClick: ((GitHubEventItem) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val repoParts =
        remember(event.repoFullName) {
            val slash = event.repoFullName.indexOf('/')
            if (slash > 0 && slash < event.repoFullName.lastIndex) {
                event.repoFullName.substring(0, slash) to event.repoFullName.substring(slash + 1)
            } else {
                null
            }
        }
    val relativeTime = rememberFormattedRelativeTime(event.createdAt)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (repoParts != null) {
                        Modifier.clickable {
                            onEventClick?.invoke(event) ?: onRepoClick(repoParts.first, repoParts.second)
                        }
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LitHubAvatar(
            avatarUrl = event.actorAvatarUrl,
            fallbackName = event.actorLogin,
            size = 32.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = event.summary.ifBlank { event.type },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (event.repoFullName.isNotBlank()) {
                    Text(
                        text = event.repoFullName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = "· $relativeTime",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 2: Repositories (Sort chips + full LazyColumn)
// ---------------------------------------------------------------------------

internal fun LazyListScope.repositoriesTabItems(
    ownerLogin: String,
    repos: ImmutableList<RepoSummary>,
    selectedSort: UserRepoSort,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onSelectSort: (UserRepoSort) -> Unit,
    onRetry: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    loadMoreError: GitHubError? = null,
    onLoadMore: () -> Unit = {},
) {
    item(key = "repo_sort_bar", contentType = "sort_bar") {
        val extended = LitHubTheme.extendedColors
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Sort,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                UserRepoSort.entries.forEach { sort ->
                    val isSelected = sort == selectedSort
                    LitHubFilterChip(
                        selected = isSelected,
                        onClick = { onSelectSort(sort) },
                        label = {
                            Text(
                                text = sort.label,
                                style =
                                    MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                            )
                        },
                    )
                }
            }
        }
    }

    loadableRepoListItems(
        data =
            LoadableRepoListData(
                repos = repos,
                isLoading = isLoading,
                errorMessage = errorMessage,
                paginationState =
                    LitHubPaginationState(
                        hasMore = hasMore,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        loadMoreError = loadMoreError,
                    ),
            ),
        spec =
            LoadableRepoListSpec(
                keyPrefix = "repos",
                itemKey = { repo -> repo.id },
                rowContentType = "repo_row",
                emptySpec =
                    LoadableRepoListEmptySpec(
                        titleRes = R.string.user_empty_repos_title,
                        subtitleRes = R.string.user_empty_repos_subtitle,
                        icon = LitHubIcons.Folder,
                    ),
                showOwner = { repo -> !repo.owner.equals(ownerLogin, ignoreCase = true) },
            ),
        onRetry = onRetry,
        onRepoClick = onRepoClick,
        onLoadMore = onLoadMore,
    )
}

// ---------------------------------------------------------------------------
// Tab 3: Starred Repositories
// ---------------------------------------------------------------------------

internal fun LazyListScope.starredTabItems(
    starredRepos: ImmutableList<RepoSummary>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onRetry: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    loadMoreError: GitHubError? = null,
    onLoadMore: () -> Unit = {},
) {
    loadableRepoListItems(
        data =
            LoadableRepoListData(
                repos = starredRepos,
                isLoading = isLoading,
                errorMessage = errorMessage,
                paginationState =
                    LitHubPaginationState(
                        hasMore = hasMore,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        loadMoreError = loadMoreError,
                    ),
            ),
        spec =
            LoadableRepoListSpec(
                keyPrefix = "starred",
                itemKey = { repo -> "starred_${repo.id}" },
                rowContentType = "starred_repo_row",
                emptySpec =
                    LoadableRepoListEmptySpec(
                        titleRes = R.string.user_empty_starred_title,
                        subtitleRes = R.string.user_empty_starred_subtitle,
                        icon = LitHubIcons.StarOutline,
                    ),
                showOwner = { true },
            ),
        onRetry = onRetry,
        onRepoClick = onRepoClick,
        onLoadMore = onLoadMore,
    )
}

private data class LoadableRepoListData(
    val repos: ImmutableList<RepoSummary>,
    val isLoading: Boolean,
    val errorMessage: GitHubError?,
    val paginationState: LitHubPaginationState,
)

private data class LoadableRepoListEmptySpec(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
)

private data class LoadableRepoListSpec(
    val keyPrefix: String,
    val itemKey: (RepoSummary) -> Any,
    val rowContentType: String,
    val emptySpec: LoadableRepoListEmptySpec,
    val showOwner: (RepoSummary) -> Boolean,
)

private fun LazyListScope.loadableRepoListItems(
    data: LoadableRepoListData,
    spec: LoadableRepoListSpec,
    onRetry: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val sectionState =
        resolveLoadableSectionState(
            isLoading = data.isLoading,
            isEmpty = data.repos.isEmpty(),
            errorMessage = if (data.errorMessage != null) "error" else null,
        )

    if (sectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && data.errorMessage != null) {
        item(key = "${spec.keyPrefix}_refresh_error", contentType = "status_pill") {
            LitHubInlineStatusPill(
                message = data.errorMessage.asString(),
                onRetry = onRetry,
            )
        }
    }

    when (sectionState) {
        LitHubLoadableSectionState.LOADING -> {
            item(key = "${spec.keyPrefix}_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 5, showDividers = false)
            }
        }
        LitHubLoadableSectionState.ERROR_EMPTY -> {
            item(key = "${spec.keyPrefix}_error", contentType = "error") {
                LitHubErrorState(
                    message = (data.errorMessage ?: GitHubError.Unknown).asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        LitHubLoadableSectionState.EMPTY -> {
            item(key = "${spec.keyPrefix}_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(spec.emptySpec.titleRes),
                    subtitle = stringResource(spec.emptySpec.subtitleRes),
                    icon = spec.emptySpec.icon,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        -> {
            loadableRepoListContentItems(
                data = data,
                spec = spec,
                onRepoClick = onRepoClick,
                onLoadMore = onLoadMore,
            )
        }
    }
}

private fun LazyListScope.loadableRepoListContentItems(
    data: LoadableRepoListData,
    spec: LoadableRepoListSpec,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onLoadMore: () -> Unit,
) {
    itemsIndexed(
        items = data.repos,
        key = { _, repo -> spec.itemKey(repo) },
        contentType = { _, _ -> spec.rowContentType },
    ) { index, repo ->
        LoadableRepoListRow(
            repo = repo,
            showOwner = spec.showOwner(repo),
            showDivider = index < data.repos.lastIndex,
            onClick = { onRepoClick(repo.owner, repo.name) },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(litHubAnimateItem()),
        )
    }
    litHubPaginationFooter(
        state = data.paginationState,
        onRetry = onLoadMore,
        key = "${spec.keyPrefix}_load_more",
        contentType = "load_more",
    )
}

@Composable
private fun LoadableRepoListRow(
    repo: RepoSummary,
    showOwner: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LitHubRepoRow(
            owner = repo.owner,
            name = repo.name,
            ownerAvatarUrl = repo.ownerAvatarUrl,
            description = repo.description,
            language = repo.primaryLanguage,
            starsCount = repo.starsCount,
            forksCount = repo.forksCount,
            updatedAt = repo.updatedAtRelative,
            showOwner = showOwner,
            onClick = onClick,
        )
        if (showDivider) {
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 4: Social (Followers / Following Underline Sub-Tab Bar)
// ---------------------------------------------------------------------------

@Composable
internal fun SocialTabContent(
    segment: UserSocialSegment,
    followersCount: Int,
    followingCount: Int,
    followers: ImmutableList<UserSummary>,
    isLoadingFollowers: Boolean,
    followersError: GitHubError?,
    following: ImmutableList<UserSummary>,
    isLoadingFollowing: Boolean,
    followingError: GitHubError?,
    onSelectSegment: (UserSocialSegment) -> Unit,
    onRetry: () -> Unit,
    onUserClick: (username: String) -> Unit,
    modifier: Modifier = Modifier,
    hasMoreFollowers: Boolean = false,
    isLoadingMoreFollowers: Boolean = false,
    followersLoadMoreError: GitHubError? = null,
    hasMoreFollowing: Boolean = false,
    isLoadingMoreFollowing: Boolean = false,
    followingLoadMoreError: GitHubError? = null,
    onLoadMore: () -> Unit = {},
) {
    val hideSocialMetrics = LitHubTheme.zenMode.isHideSocialMetricsActive
    val users = if (segment == UserSocialSegment.FOLLOWERS) followers else following
    val isLoading = if (segment == UserSocialSegment.FOLLOWERS) isLoadingFollowers else isLoadingFollowing
    val error = if (segment == UserSocialSegment.FOLLOWERS) followersError else followingError
    val hasMore = if (segment == UserSocialSegment.FOLLOWERS) hasMoreFollowers else hasMoreFollowing
    val isLoadingMore = if (segment == UserSocialSegment.FOLLOWERS) isLoadingMoreFollowers else isLoadingMoreFollowing
    val loadMoreError = if (segment == UserSocialSegment.FOLLOWERS) followersLoadMoreError else followingLoadMoreError
    val paginationState =
        LitHubPaginationState(
            hasMore = hasMore,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            loadMoreError = loadMoreError,
        )

    Column(modifier = modifier.fillMaxSize()) {
        ProfileUnderlineTabStrip(
            items =
                UserSocialSegment.entries.map { option ->
                    val count = if (option == UserSocialSegment.FOLLOWERS) followersCount else followingCount
                    ProfileUnderlineTabItem(
                        value = option,
                        key = option.name,
                        label = option.label,
                        count = if (hideSocialMetrics) null else count,
                    )
                },
            selectedValue = segment,
            onSelect = onSelectSegment,
            modifier = Modifier.testTag("social_segment_toggle"),
            animationLabelPrefix = "social",
        )

        val socialListState = rememberLazyListState()
        LitHubPaginationEffect(
            listState = socialListState,
            itemCount = users.size,
            state = paginationState,
            onLoadMore = onLoadMore,
        )
        LazyColumn(
            state = socialListState,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            contentPadding = tabListContentPadding(),
        ) {
            val socialSectionState =
                resolveLoadableSectionState(
                    isLoading = isLoading,
                    isEmpty = users.isEmpty(),
                    errorMessage = if (error != null) "error" else null,
                )
            if (socialSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && error != null) {
                item(key = "social_${segment.name}_refresh_error", contentType = "status_pill") {
                    LitHubInlineStatusPill(
                        message = error.asString(),
                        onRetry = onRetry,
                    )
                }
            }
            when (socialSectionState) {
                LitHubLoadableSectionState.LOADING -> {
                    item(key = "social_skeleton", contentType = "skeleton") {
                        LitHubListSkeleton(itemCount = 6, showDividers = false)
                    }
                }
                LitHubLoadableSectionState.ERROR_EMPTY -> {
                    item(key = "social_error", contentType = "error") {
                        LitHubErrorState(
                            error = error ?: GitHubError.Unknown,
                            onRetry = onRetry,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
                LitHubLoadableSectionState.EMPTY -> {
                    item(key = "social_empty", contentType = "empty") {
                        LitHubEmptyState(
                            title =
                                if (segment == UserSocialSegment.FOLLOWERS) {
                                    "No followers yet"
                                } else {
                                    "Not following anyone yet"
                                },
                            subtitle =
                                if (segment == UserSocialSegment.FOLLOWERS) {
                                    "People who follow this account will appear here."
                                } else {
                                    "Accounts followed by this user will appear here."
                                },
                            icon = LitHubIcons.Group,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
                LitHubLoadableSectionState.CONTENT,
                LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                -> {
                    itemsIndexed(
                        items = users,
                        key = { _, user -> "${segment.name}_${user.login}" },
                        contentType = { _, _ -> "user_row" },
                    ) { index, user ->
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(litHubAnimateItem()),
                        ) {
                            UserSummaryRow(
                                user = user,
                                onClick = { onUserClick(user.login) },
                            )
                            if (index < users.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                    }
                    litHubPaginationFooter(
                        state = paginationState,
                        onRetry = onLoadMore,
                        key = "social_${segment.name}_load_more",
                        contentType = "load_more",
                    )
                }
            }
        }
    }
}

@Composable
internal fun UserSummaryRow(
    user: UserSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val displayName = user.name.trim().ifEmpty { user.login }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = user.avatarUrl,
            fallbackName = displayName,
            size = 40.dp,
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
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (user.type.equals("Organization", ignoreCase = true)) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .background(extended.surfaceInset)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.user_badge_org),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(
                text = "@${user.login}",
                style = MaterialTheme.typography.bodySmall,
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

// ---------------------------------------------------------------------------
// Tab 5: Gists + Detail ModalBottomSheet
// ---------------------------------------------------------------------------

internal data class GistsTabState(
    val gists: ImmutableList<GistSummary>,
    val isLoading: Boolean,
    val errorMessage: GitHubError?,
    val pagination: LitHubPaginationState = LitHubPaginationState(hasMore = false),
)

internal fun LazyListScope.gistsTabItems(
    state: GistsTabState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onGistClick: (GistSummary) -> Unit,
) {
    val gists = state.gists
    val errorMessage = state.errorMessage
    if (gists.isNotEmpty()) {
        item(key = "gists_count_header", contentType = "gists_header") {
            GistCountHeader(count = gists.size)
        }
    }

    val gistsSectionState =
        resolveLoadableSectionState(
            isLoading = state.isLoading,
            isEmpty = gists.isEmpty(),
            errorMessage = if (errorMessage != null) "error" else null,
        )

    if (gistsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && errorMessage != null) {
        item(key = "gists_refresh_error", contentType = "status_pill") {
            LitHubInlineStatusPill(message = errorMessage.asString(), onRetry = onRetry)
        }
    }

    when (gistsSectionState) {
        LitHubLoadableSectionState.LOADING ->
            item(key = "gists_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 5, showDividers = false)
            }
        LitHubLoadableSectionState.ERROR_EMPTY ->
            item(key = "gists_error", contentType = "error") {
                LitHubErrorState(
                    message = (errorMessage ?: GitHubError.Unknown).asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        LitHubLoadableSectionState.EMPTY ->
            item(key = "gists_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_empty_gists_title),
                    subtitle = stringResource(R.string.user_empty_gists_subtitle),
                    icon = LitHubIcons.DataObject,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        ->
            gistListRowsAndFooter(
                gists = gists,
                onGistClick = onGistClick,
                pagination = state.pagination,
                onLoadMore = onLoadMore,
            )
    }
}

@Composable
private fun GistCountHeader(count: Int) {
    Text(
        text =
            stringResource(
                if (count == 1) R.string.user_gist_count_one else R.string.user_gist_count_many,
                count,
            ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

private fun LazyListScope.gistListRowsAndFooter(
    gists: ImmutableList<GistSummary>,
    onGistClick: (GistSummary) -> Unit,
    pagination: LitHubPaginationState,
    onLoadMore: () -> Unit,
) {
    itemsIndexed(
        items = gists,
        key = { _, gist -> gist.id },
        contentType = { _, _ -> "gist_row" },
    ) { index, gist ->
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(litHubAnimateItem()),
        ) {
            GistListRow(
                gist = gist,
                onClick = { onGistClick(gist) },
            )
            if (index < gists.lastIndex) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }
        }
    }
    litHubPaginationFooter(
        state = pagination,
        onRetry = onLoadMore,
        key = "gists_load_more",
        contentType = "load_more",
    )
}

@Composable
private fun GistListRow(
    gist: GistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val primaryFile = gist.files.firstOrNull()
    val title = primaryFile?.filename?.ifBlank { null } ?: "gist:${gist.id.take(8)}"
    val fileCount = gist.files.size
    val relativeUpdated = rememberFormattedRelativeTime(gist.updatedAt)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!gist.isPublic) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(0.dp))
                            .background(extended.surfaceInset)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.user_badge_secret),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }

        if (gist.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = gist.description.trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!primaryFile?.language.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LitHubLanguageDot(language = primaryFile.language, size = 9.dp)
                    Text(
                        text = primaryFile.language,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Description,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text =
                        if (fileCount == 1) {
                            stringResource(R.string.user_file_count_one)
                        } else {
                            stringResource(R.string.user_file_count_many, fileCount)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (relativeUpdated.isNotBlank()) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = relativeUpdated,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

internal data class GistLineQuote(
    val fileIndex: Int,
    val filename: String,
    val language: String,
    val startLine: Int,
    val endLine: Int,
    val snippet: String,
) {
    val lineRangeLabel: String
        get() = if (startLine == endLine) "L$startLine" else "L$startLine–L$endLine"

    val firstLinePreview: String
        get() =
            snippet
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()

    fun toMarkdownPrefix(): String {
        val lang = language.trim().lowercase()
        val fence = if (snippet.contains("```")) "````" else "```"
        return buildString {
            append("**`")
                .append(filename)
                .append("` (")
                .append(lineRangeLabel)
                .append(")**\n")
            append(fence).append(lang).append('\n')
            append(snippet.trimEnd()).append('\n')
            append(fence).append("\n\n")
        }
    }
}

private val GistLineQuoteSaver =
    listSaver<GistLineQuote?, Any>(
        save = { quote ->
            if (quote == null) {
                emptyList()
            } else {
                listOf(
                    quote.fileIndex,
                    quote.filename,
                    quote.language,
                    quote.startLine,
                    quote.endLine,
                    quote.snippet,
                )
            }
        },
        restore = { list ->
            if (list.size == 6) {
                GistLineQuote(
                    fileIndex = list[0] as Int,
                    filename = list[1] as String,
                    language = list[2] as String,
                    startLine = list[3] as Int,
                    endLine = list[4] as Int,
                    snippet = list[5] as String,
                )
            } else {
                null
            }
        },
    )

private const val GIST_INITIAL_VISIBLE_LINES = 250

@Composable
internal fun GistDetailScreen(
    gist: GistSummary,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = onRetry,
    isOwnProfile: Boolean = false,
    comments: ImmutableList<GistCommentItem> = persistentListOf(),
    isLoadingComments: Boolean = false,
    commentsError: GitHubError? = null,
    hasMoreComments: Boolean = false,
    isLoadingMoreComments: Boolean = false,
    commentsLoadMoreError: GitHubError? = null,
    hasLoadedAdditionalCommentsPage: Boolean = false,
    isPostingComment: Boolean = false,
    onRetryComments: () -> Unit = {},
    onLoadMoreComments: () -> Unit = {},
    onPostComment: (String, () -> Unit) -> Unit = { _, _ -> },
    onEditGist: () -> Unit = {},
    onDeleteGist: () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val effectiveSnackbarHostState = snackbarHostState ?: remember { SnackbarHostState() }
    val clipboardFeedbackHost =
        remember(coroutineScope, effectiveSnackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = effectiveSnackbarHostState,
                haptics = haptics,
            )
        }
    val extended = LitHubTheme.extendedColors
    val primaryFile = gist.files.firstOrNull()
    val primaryTitle = primaryFile?.filename?.ifBlank { null } ?: "Gist"
    val shareGistTitle =
        stringResource(
            DesignSystemR.string.designsystem_share_chooser_title,
            primaryTitle,
        )
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val isSingleFile = gist.files.size == 1
    val relativeUpdated = rememberFormattedRelativeTime(gist.updatedAt)
    var menuExpanded by remember { mutableStateOf(false) }

    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var singleFileWrapOverride by remember(gist.id) { mutableStateOf<Boolean?>(null) }
    val singleFileWrap = singleFileWrapOverride ?: defaultWordWrap
    var singleFileCopied by remember(gist.id) { mutableStateOf(false) }
    var draft by rememberSaveable(gist.id) { mutableStateOf("") }
    var pendingQuote by rememberSaveable(gist.id, stateSaver = GistLineQuoteSaver) {
        mutableStateOf<GistLineQuote?>(null)
    }
    val composerFocusRequester = remember(gist.id) { FocusRequester() }
    val commentDraftGuard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = draft.isNotBlank() || pendingQuote != null,
            isSubmitting = isPostingComment,
            onConfirmExit = {
                draft = ""
                pendingQuote = null
                onBack()
            },
        )

    LaunchedEffect(singleFileCopied) {
        if (singleFileCopied) {
            delay(1600)
            singleFileCopied = false
        }
    }

    val topSubtitle =
        remember(gist.isPublic, gist.files.size, primaryFile?.size, relativeUpdated, context) {
            buildList {
                if (!gist.isPublic) add("Secret")
                if (gist.files.size > 1) {
                    add("${gist.files.size} files")
                } else if ((primaryFile?.size ?: 0L) > 0L) {
                    add(Formatter.formatShortFileSize(context, primaryFile!!.size))
                }
                if (relativeUpdated.isNotBlank()) add(relativeUpdated)
            }.joinToString(" · ")
        }

    val zenMode = LitHubTheme.zenMode
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenMode.isImmersiveReadingActive)
    val listState = rememberLazyListState()
    val hasLoadedContent = gist.files.any { it.content != null }
    val gistErrorText = errorMessage?.asString()
    val gistSectionState =
        resolveLoadableSectionState(
            isLoading = isLoading,
            isEmpty = !hasLoadedContent && (isLoading || errorMessage != null || gist.files.isEmpty()),
            errorMessage = gistErrorText,
        )
    val hasScrollableGistContent =
        gistSectionState == LitHubLoadableSectionState.CONTENT ||
            gistSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR
    if (hasScrollableGistContent) {
        SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)
    } else {
        LaunchedEffect(scrollChromeState, gistSectionState) {
            scrollChromeState.canScroll = false
            scrollChromeState.show()
        }
    }
    LaunchedEffect(zenMode.isImmersiveReadingActive, gist.id) {
        scrollChromeState.show()
    }
    val hideTopChrome = zenMode.isImmersiveReadingActive && !scrollChromeState.isChromeVisible

    Scaffold(
        modifier =
            Modifier
                .fillMaxSize()
                .nestedScroll(scrollChromeState.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            LitHubSnackbarHost(hostState = effectiveSnackbarHostState)
        },
        topBar = {
            ZenAutoHideHeader(state = scrollChromeState) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = commentDraftGuard::requestExit,
                                enabled = !isPostingComment,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.user_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = primaryTitle,
                                    style =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (topSubtitle.isNotBlank()) {
                                    Text(
                                        text = topSubtitle,
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        color = extended.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            val hasLoadedFiles = gist.files.any { it.content != null }
                            if (isSingleFile &&
                                primaryFile?.content != null &&
                                !isLoading &&
                                (errorMessage == null || hasLoadedFiles)
                            ) {
                                IconButton(
                                    onClick = {
                                        val copiedMessage = String.format(copiedValueFormat, primaryTitle)
                                        val copyResult =
                                            copyTextWithFeedback(
                                                context = context,
                                                request =
                                                    ClipboardCopyRequest(
                                                        label = primaryTitle,
                                                        text = primaryFile.content.orEmpty(),
                                                        sensitive = true,
                                                    ),
                                                messages =
                                                    ClipboardFeedbackMessages(
                                                        copied = copiedMessage,
                                                        failed = copyFailedMessage,
                                                        truncated = "$copiedMessage (truncated to 256 KB)",
                                                    ),
                                                feedbackHost = clipboardFeedbackHost,
                                            )
                                        if (copyResult.copied) {
                                            singleFileCopied = true
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector =
                                            if (singleFileCopied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                                        contentDescription = stringResource(R.string.user_copy_file_cd),
                                        tint =
                                            if (singleFileCopied) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                LitHubLineWrapToggleButton(
                                    wrapped = singleFileWrap,
                                    onToggle = { singleFileWrapOverride = !singleFileWrap },
                                    iconSize = 19.dp,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        imageVector = LitHubIcons.MoreVert,
                                        contentDescription = stringResource(R.string.user_more_actions_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                LitHubDropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    if (gist.htmlUrl.isNotBlank()) {
                                        LitHubDropdownMenuItem(
                                            text = stringResource(DesignSystemR.string.designsystem_action_share),
                                            leadingIcon = LitHubIcons.Share,
                                            onClick = {
                                                menuExpanded = false
                                                shareTextUrl(
                                                    context = context,
                                                    url = gist.htmlUrl,
                                                    title = shareGistTitle,
                                                    subject = primaryTitle,
                                                )
                                            },
                                        )
                                        val gistUrlLabel = stringResource(R.string.user_gist_url_label)
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.user_copy_link),
                                            leadingIcon = LitHubIcons.ContentCopy,
                                            onClick = {
                                                menuExpanded = false
                                                copyTextWithFeedback(
                                                    context = context,
                                                    request =
                                                        ClipboardCopyRequest(
                                                            label = gistUrlLabel,
                                                            text = gist.htmlUrl,
                                                        ),
                                                    messages =
                                                        ClipboardFeedbackMessages(
                                                            copied = String.format(copiedValueFormat, gist.htmlUrl),
                                                            failed = copyFailedMessage,
                                                        ),
                                                    feedbackHost =
                                                        ClipboardFeedbackHost(
                                                            coroutineScope,
                                                            effectiveSnackbarHostState,
                                                            haptics,
                                                        ),
                                                )
                                            },
                                        )
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.user_open_in_browser),
                                            leadingIcon = LitHubIcons.OpenInNew,
                                            onClick = {
                                                menuExpanded = false
                                                externalUrlOpener?.invoke(gist.htmlUrl)
                                                    ?: onOpenUrl(gist.htmlUrl)
                                            },
                                        )
                                    }
                                    if (isOwnProfile && !isLoading && (errorMessage == null || hasLoadedFiles)) {
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.user_edit_gist),
                                            leadingIcon = LitHubIcons.Edit,
                                            onClick = {
                                                menuExpanded = false
                                                onEditGist()
                                            },
                                        )
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.user_delete_gist),
                                            leadingIcon = LitHubIcons.DeleteOutline,
                                            destructive = true,
                                            onClick = {
                                                menuExpanded = false
                                                onDeleteGist()
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        val webBaseUrl = LocalGitHubWebBaseUrl.current
        val gistPageWebUrl =
            remember(gist.htmlUrl, gist.ownerLogin, gist.id, webBaseUrl) {
                gist.htmlUrl.trim().takeIf { it.isNotEmpty() }
                    ?: GitHubUrlBuilder.gistUrl(
                        gistId = gist.id,
                        ownerLogin = gist.ownerLogin,
                        webBaseUrl = webBaseUrl,
                    )
            }

        LitHubPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(
                        if (hideTopChrome) {
                            Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                        } else {
                            Modifier
                        },
                    ),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (gistSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
                    LitHubInlineStatusPill(
                        message = gistErrorText.orEmpty(),
                        onRetry = onRetry,
                    )
                }

                when (gistSectionState) {
                    LitHubLoadableSectionState.LOADING -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LitHubListSkeleton(itemCount = 4, showDividers = false)
                        }
                    }
                    LitHubLoadableSectionState.ERROR_EMPTY -> {
                        LitHubErrorState(
                            message = (errorMessage ?: GitHubError.Unknown).asString(),
                            onRetry = onRetry,
                            secondaryActionLabel =
                                if (gistPageWebUrl != null) {
                                    stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                } else {
                                    null
                                },
                            onSecondaryAction =
                                gistPageWebUrl?.let { url ->
                                    { externalUrlOpener?.invoke(url) ?: onOpenUrl(url) }
                                },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                    LitHubLoadableSectionState.EMPTY -> {
                        LitHubEmptyState(
                            title = stringResource(R.string.user_empty_gist_files),
                            icon = LitHubIcons.Description,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                    LitHubLoadableSectionState.CONTENT,
                    LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                    -> {
                        val commentsPaginationState =
                            LitHubPaginationState(
                                hasMore = hasMoreComments,
                                isLoading = isLoadingComments || isRefreshing,
                                isLoadingMore = isLoadingMoreComments,
                                loadMoreError = commentsLoadMoreError,
                                hasLoadedAdditionalPage = hasLoadedAdditionalCommentsPage,
                            )
                        LitHubPaginationEffect(
                            listState = listState,
                            itemCount = comments.size,
                            state = commentsPaginationState,
                            onLoadMore = onLoadMoreComments,
                        )
                        LazyColumn(
                            state = listState,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .navigationBarsPadding()
                                    .imePadding(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            val ownerLogin = gist.ownerLogin.trim()
                            if (ownerLogin.isNotEmpty()) {
                                item(key = "gist_owner") {
                                    GistOwnerAttributionRow(
                                        ownerLogin = ownerLogin,
                                        onUserClick = onUserClick,
                                    )
                                }
                            }
                            if (gist.description.isNotBlank()) {
                                item(key = "gist_description") {
                                    Text(
                                        text = gist.description.trim(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                }
                            }

                            gist.files.forEachIndexed { fileIndex, file ->
                                item(key = "gist_file_${fileIndex}_${file.filename}") {
                                    val fileSelectedRange =
                                        pendingQuote
                                            ?.takeIf { it.fileIndex == fileIndex }
                                            ?.let { (it.startLine - 1)..(it.endLine - 1) }

                                    GistInlineCodeBlock(
                                        file = file,
                                        showHeader = !isSingleFile,
                                        wrapLinesOverride = if (isSingleFile) singleFileWrap else null,
                                        selectedLineRange = fileSelectedRange,
                                        clipboardFeedbackHost = clipboardFeedbackHost,
                                        onSelectLine = { clickedIdx, normalizedLines ->
                                            val current = pendingQuote?.takeIf { it.fileIndex == fileIndex }
                                            val isSameSingleLine =
                                                current != null &&
                                                    current.startLine == current.endLine &&
                                                    current.startLine - 1 == clickedIdx
                                            val nextRange: IntRange? =
                                                when {
                                                    current == null -> clickedIdx..clickedIdx
                                                    isSameSingleLine -> null
                                                    clickedIdx < current.startLine - 1 ->
                                                        clickedIdx..(current.endLine - 1)
                                                    else -> (current.startLine - 1)..clickedIdx
                                                }
                                            pendingQuote =
                                                nextRange?.let { range ->
                                                    val startIdx =
                                                        range.first.coerceIn(0, normalizedLines.lastIndex)
                                                    val endIdx =
                                                        range.last.coerceIn(startIdx, normalizedLines.lastIndex)
                                                    GistLineQuote(
                                                        fileIndex = fileIndex,
                                                        filename = file.filename,
                                                        language =
                                                            file.language.ifBlank {
                                                                file.filename.substringAfterLast('.', "")
                                                            },
                                                        startLine = startIdx + 1,
                                                        endLine = endIdx + 1,
                                                        snippet =
                                                            normalizedLines
                                                                .subList(startIdx, endIdx + 1)
                                                                .joinToString("\n"),
                                                    )
                                                }
                                        },
                                    )
                                }
                            }

                            item(key = "gist_comments_header") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text =
                                            if (comments.isNotEmpty()) {
                                                "Comments · ${comments.size}"
                                            } else {
                                                "Comments"
                                            },
                                        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }

                            val commentsSectionState =
                                resolveLoadableSectionState(
                                    isLoading = isLoadingComments,
                                    isEmpty = comments.isEmpty(),
                                    errorMessage = if (commentsError != null) "error" else null,
                                )

                            if (commentsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR &&
                                commentsError != null
                            ) {
                                item(key = "gist_comments_refresh_error", contentType = "status_pill") {
                                    LitHubInlineStatusPill(
                                        message = commentsError.asString(),
                                        onRetry = onRetryComments,
                                    )
                                }
                            }

                            when (commentsSectionState) {
                                LitHubLoadableSectionState.LOADING -> {
                                    item(key = "gist_comments_loading") {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        ) {
                                            LitHubCommentLoadingCard()
                                        }
                                    }
                                }
                                LitHubLoadableSectionState.ERROR_EMPTY -> {
                                    item(key = "gist_comments_error") {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        ) {
                                            LitHubCommentErrorCard(
                                                message = (commentsError ?: GitHubError.Unknown).asString(),
                                                onRetry = onRetryComments,
                                            )
                                        }
                                    }
                                }
                                LitHubLoadableSectionState.EMPTY -> {
                                    item(key = "gist_comments_empty") {
                                        Text(
                                            text = stringResource(R.string.user_empty_gist_comments_inline),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extended.textTertiary,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                                LitHubLoadableSectionState.CONTENT,
                                LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                                -> {
                                    itemsIndexed(
                                        items = comments,
                                        key = { index, item -> "gist_comment_${item.id}_$index" },
                                    ) { index, comment ->
                                        GistCommentTimelineRow(
                                            comment = comment,
                                            pageWebUrl = gistPageWebUrl,
                                            onLinkClick = onOpenUrl,
                                            onUserClick = onUserClick,
                                        )
                                        if (index < comments.lastIndex) {
                                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                        }
                                    }
                                    litHubPaginationFooter(
                                        state = commentsPaginationState,
                                        onRetry = onLoadMoreComments,
                                        key = "gist_comments_load_more",
                                        contentType = "load_more",
                                    )
                                }
                            }
                            item(key = "gist_comment_composer") {
                                val quote = pendingQuote
                                LitHubCommentComposerBar(
                                    draft = draft,
                                    onDraftChange = { draft = it },
                                    onSubmit = {
                                        val trimmed = draft.trim()
                                        if (trimmed.isNotEmpty() && !isPostingComment) {
                                            val finalBody =
                                                if (quote != null) {
                                                    quote.toMarkdownPrefix() + trimmed
                                                } else {
                                                    trimmed
                                                }
                                            onPostComment(finalBody) {
                                                draft = ""
                                                pendingQuote = null
                                            }
                                        }
                                    },
                                    placeholder =
                                        if (quote != null) {
                                            "Comment on ${quote.lineRangeLabel}…"
                                        } else {
                                            "Add a comment…"
                                        },
                                    isPosting = isPostingComment,
                                    focusRequester = composerFocusRequester,
                                    docked = false,
                                    applyBottomInsets = false,
                                    onLinkClick = onOpenUrl,
                                    onUserClick = onUserClick,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contextBanner =
                                        if (quote != null) {
                                            {
                                                GistQuoteContextBanner(
                                                    quote = quote,
                                                    onDismiss = { pendingQuote = null },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GistOwnerAttributionRow(
    ownerLogin: String,
    onUserClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val canOpenOwner = onUserClick != null && !ownerLogin.equals("ghost", ignoreCase = true)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (canOpenOwner) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = { onUserClick(ownerLogin) },
                        )
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LitHubAvatar(
            avatarUrl = "",
            fallbackName = ownerLogin,
            size = 24.dp,
        )
        Text(
            text = "@$ownerLogin",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color =
                if (canOpenOwner) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GistCommentTimelineRow(
    comment: GistCommentItem,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    pageWebUrl: String? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val relativeTime = rememberFormattedRelativeTime(comment.createdAt)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GistCommentAuthorHeader(
            authorLogin = comment.authorLogin.trim(),
            authorAvatarUrl = comment.authorAvatarUrl,
            relativeTime = relativeTime,
            onUserClick = onUserClick,
        )
        Box(modifier = Modifier.padding(start = 34.dp)) {
            LitHubMarkdown(
                markdown = comment.body.trim(),
                pageWebUrl = pageWebUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

@Composable
private fun GistCommentAuthorHeader(
    authorLogin: String,
    authorAvatarUrl: String,
    relativeTime: String,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val author = authorLogin.ifEmpty { "ghost" }
    val canOpenAuthor =
        onUserClick != null &&
            authorLogin.isNotEmpty() &&
            !authorLogin.equals("ghost", ignoreCase = true)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (canOpenAuthor) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = { onUserClick(authorLogin) },
                        )
                    } else {
                        Modifier
                    },
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LitHubAvatar(
            avatarUrl = authorAvatarUrl,
            fallbackName = author,
            size = 24.dp,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = author,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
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
    }
}

@Composable
private fun GistInlineCodeBlock(
    file: GistFileItem,
    showHeader: Boolean,
    wrapLinesOverride: Boolean?,
    selectedLineRange: IntRange?,
    clipboardFeedbackHost: ClipboardFeedbackHost,
    onSelectLine: (Int, List<String>) -> Unit,
) {
    val context = LocalContext.current
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark

    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var localWrapOverride by remember(file.filename) { mutableStateOf<Boolean?>(null) }
    val localWrap = localWrapOverride ?: defaultWordWrap
    val wrapLines = wrapLinesOverride ?: localWrap
    var copied by remember(file.filename) { mutableStateOf(false) }
    var showAllLines by remember(file.filename) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    val content = file.content
    val languageHint = file.filename.ifBlank { file.language }
    val normalizedLines =
        remember(content) {
            if (content.isNullOrEmpty()) {
                emptyList()
            } else {
                content
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .split('\n')
            }
        }
    val visibleLines =
        remember(normalizedLines, showAllLines) {
            if (showAllLines || normalizedLines.size <= GIST_INITIAL_VISIBLE_LINES) {
                normalizedLines
            } else {
                normalizedLines.take(GIST_INITIAL_VISIBLE_LINES)
            }
        }
    val hasMoreLines = !showAllLines && normalizedLines.size > GIST_INITIAL_VISIBLE_LINES
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = visibleLines,
            languageOrFileName = languageHint,
            isDark = isDark,
        )

    Column(modifier = Modifier.fillMaxWidth()) {
        if (showHeader) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.cardSurface)
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (file.language.isNotBlank()) {
                    LitHubLanguageDot(language = file.language, size = 8.dp)
                }
                Text(
                    text = file.filename,
                    style = LitHubMonoMetaTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (file.size > 0L) {
                    Text(
                        text = Formatter.formatShortFileSize(context, file.size),
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                    )
                }
                if (content != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                    ) {
                        LitHubIconButton(
                            onClick = {
                                val fileLabel = file.filename.ifBlank { "Gist file" }
                                val copiedMessage = String.format(copiedValueFormat, fileLabel)
                                val copyResult =
                                    copyTextWithFeedback(
                                        context = context,
                                        request =
                                            ClipboardCopyRequest(
                                                label = fileLabel,
                                                text = content,
                                                sensitive = true,
                                            ),
                                        messages =
                                            ClipboardFeedbackMessages(
                                                copied = copiedMessage,
                                                failed = copyFailedMessage,
                                                truncated = "$copiedMessage (truncated to 256 KB)",
                                            ),
                                        feedbackHost = clipboardFeedbackHost,
                                    )
                                if (copyResult.copied) {
                                    copied = true
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (copied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                                contentDescription = stringResource(R.string.user_copy_file_cd),
                                tint =
                                    if (copied) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LitHubLineWrapToggleButton(
                            wrapped = localWrap,
                            onToggle = { localWrapOverride = !localWrap },
                            iconSize = 17.dp,
                        )
                    }
                }
            }
        }

        if (content == null) {
            Text(
                text = stringResource(R.string.user_file_preview_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
            return@Column
        }

        LitHubInlineCodeBlock(
            lines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selectedLineRange,
            onLineClick = { index -> onSelectLine(index, normalizedLines) },
        )

        if (hasMoreLines) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.codeWell)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                TextButton(onClick = { showAllLines = true }) {
                    Text(
                        text = stringResource(R.string.user_show_all_lines, normalizedLines.size),
                        style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                    )
                }
            }
        }
    }
}

@Composable
private fun GistQuoteContextBanner(
    quote: GistLineQuote,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        color = extended.surfaceInset,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .width(2.dp)
                        .height(26.dp)
                        // Decorative 2dp quote accent bar uses a 1dp capsule end-cap.
                        .clip(
                            @Suppress("NonZeroStructuralCornerRadius")
                            RoundedCornerShape(1.dp),
                        ).background(MaterialTheme.colorScheme.primary),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "${quote.filename} · ${quote.lineRangeLabel}",
                    style =
                        LitHubMonoMetaTextStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (quote.firstLinePreview.isNotBlank()) {
                    Text(
                        text = quote.firstLinePreview,
                        style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            LitHubIconButton(
                onClick = onDismiss,
            ) {
                Icon(
                    imageVector = LitHubIcons.Close,
                    contentDescription = stringResource(R.string.user_remove_quoted_lines_cd),
                    tint = extended.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun tabListContentPadding(): PaddingValues =
    PaddingValues(
        top = 0.dp,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
    )
