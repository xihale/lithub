package com.lithub.android.feature.user

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubShimmerBox
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
import java.util.Locale

// ---------------------------------------------------------------------------
// Hero Card & Skeleton
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UserProfileHeroCard(
    profile: UserProfileDetail,
    selectedTab: UserProfileTab,
    socialSegment: UserSocialSegment,
    isFollowPending: Boolean,
    onToggleFollow: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onStatClick: (UserProfileTab, UserSocialSegment?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var bioExpanded by remember(profile.login) { mutableStateOf(false) }

    val displayName = profile.name.trim().ifEmpty { profile.login }
    val isOrganization = profile.type.equals("Organization", ignoreCase = true)
    val joinedRelative = remember(profile.createdAt) {
        if (profile.createdAt.isNotBlank()) formatRelativeTime(profile.createdAt) else ""
    }
    val hasMetadata = profile.company.isNotBlank() ||
        profile.location.isNotBlank() ||
        profile.blog.isNotBlank() ||
        profile.twitterUsername.isNotBlank() ||
        joinedRelative.isNotBlank()

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(top = 18.dp, start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        // Identity Row: 64dp Avatar + Display Name / @login / Org pill + Follow Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LitHubAvatar(
                avatarUrl = profile.avatarUrl,
                fallbackName = displayName,
                size = 64.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isOrganization) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(extended.surfaceInset)
                                .border(0.5.dp, extended.cardBorder, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "Organization",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(
                    text = "@${profile.login}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!profile.isCurrentUser) {
                FollowExpressivePill(
                    isFollowing = profile.isFollowing,
                    isPending = isFollowPending,
                    onClick = onToggleFollow,
                )
            }
        }

        // Bio
        if (profile.bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = profile.bio.trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { bioExpanded = !bioExpanded },
            )
        }

        // Compact Metadata Rows (only non-blank fields)
        if (hasMetadata) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (profile.company.isNotBlank()) {
                    ProfileMetaChip(
                        icon = LitHubIcons.Business,
                        text = profile.company.trim(),
                    )
                }
                if (profile.location.isNotBlank()) {
                    ProfileMetaChip(
                        icon = LitHubIcons.LocationOn,
                        text = profile.location.trim(),
                    )
                }
                if (profile.blog.isNotBlank()) {
                    val rawBlog = profile.blog.trim()
                    val displayUrl = rawBlog
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .trimEnd('/')
                    val normalizedUrl = if (
                        rawBlog.startsWith("http://", ignoreCase = true) ||
                        rawBlog.startsWith("https://", ignoreCase = true)
                    ) {
                        rawBlog
                    } else {
                        "https://$rawBlog"
                    }
                    ProfileMetaChip(
                        icon = LitHubIcons.Language,
                        text = displayUrl,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onOpenUrl(normalizedUrl) },
                    )
                }
                if (profile.twitterUsername.isNotBlank()) {
                    val cleanHandle = profile.twitterUsername.trim().removePrefix("@")
                    ProfileMetaChip(
                        leadingGlyph = "@",
                        text = cleanHandle,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onOpenUrl("https://x.com/$cleanHandle") },
                    )
                }
                if (joinedRelative.isNotBlank()) {
                    ProfileMetaChip(
                        icon = LitHubIcons.Schedule,
                        text = "Joined $joinedRelative",
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        Spacer(modifier = Modifier.height(8.dp))

        // Tappable 4-Column Stats Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatStripCell(
                count = profile.publicRepos,
                label = "Repos",
                isActive = selectedTab == UserProfileTab.REPOSITORIES,
                onClick = { onStatClick(UserProfileTab.REPOSITORIES, null) },
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            StatStripCell(
                count = profile.followers,
                label = "Followers",
                isActive = selectedTab == UserProfileTab.SOCIAL &&
                    socialSegment == UserSocialSegment.FOLLOWERS,
                onClick = { onStatClick(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWERS) },
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            StatStripCell(
                count = profile.following,
                label = "Following",
                isActive = selectedTab == UserProfileTab.SOCIAL &&
                    socialSegment == UserSocialSegment.FOLLOWING,
                onClick = { onStatClick(UserProfileTab.SOCIAL, UserSocialSegment.FOLLOWING) },
                modifier = Modifier.weight(1f),
            )
            VerticalStatHairline()
            StatStripCell(
                count = profile.publicGists,
                label = "Gists",
                isActive = selectedTab == UserProfileTab.GISTS,
                onClick = { onStatClick(UserProfileTab.GISTS, null) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FollowExpressivePill(
    isFollowing: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor by animateColorAsState(
        targetValue = if (isFollowing) {
            extended.surfaceInset
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "followContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFollowing) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "followContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFollowing) extended.cardBorder else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "followBorder",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "followScale",
    )

    Surface(
        onClick = onClick,
        enabled = !isPending,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isFollowing) LitHubIcons.Check else LitHubIcons.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = if (isFollowing) "Following" else "Follow",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProfileMetaChip(
    text: String,
    icon: ImageVector? = null,
    leadingGlyph: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
) {
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp)
    } else {
        Modifier
    }

    Row(
        modifier = clickModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        } else if (leadingGlyph != null) {
            Text(
                text = leadingGlyph,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = tint,
            )
        }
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
private fun StatStripCell(
    count: Int,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val valueColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val labelColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        extended.textTertiary
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = formatCompactCount(count),
            style = LitHubNumericTextStyle.copy(fontSize = 15.sp, lineHeight = 19.sp),
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalStatHairline() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(26.dp)
            .background(LitHubTheme.extendedColors.hairline),
    )
}

@Composable
internal fun UserProfileHeroSkeleton(
    modifier: Modifier = Modifier,
) {
    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LitHubShimmerBox(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(18.dp),
                    shape = RoundedCornerShape(6.dp),
                )
                LitHubShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(13.dp),
                    shape = RoundedCornerShape(6.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        LitHubShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        LitHubShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .height(12.dp),
            shape = RoundedCornerShape(6.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            repeat(4) {
                LitHubShimmerBox(
                    modifier = Modifier
                        .width(56.dp)
                        .height(30.dp),
                    shape = RoundedCornerShape(8.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Recessed Pill Tab Strip
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UserProfileTabStrip(
    selectedTab: UserProfileTab,
    onSelectTab: (UserProfileTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(extended.surfaceInset)
            .border(0.5.dp, extended.cardBorder, CircleShape)
            .horizontalScroll(scrollState)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserProfileTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) extended.cardSurface else Color.Transparent,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tabBg_${tab.name}",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tabText_${tab.name}",
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) extended.cardBorder else Color.Transparent,
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "tabBorder_${tab.name}",
            )

            Surface(
                onClick = { onSelectTab(tab) },
                shape = CircleShape,
                color = bgColor,
                border = BorderStroke(0.5.dp, borderColor),
                shadowElevation = if (isSelected) 1.dp else 0.dp,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = textColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 1: Overview (Popular Repos + Recent Public Activity)
// ---------------------------------------------------------------------------

@Composable
internal fun OverviewTabContent(
    popularRepos: ImmutableList<RepoSummary>,
    isLoadingRepos: Boolean,
    events: ImmutableList<GitHubEventItem>,
    isLoadingEvents: Boolean,
    eventsError: String?,
    onRetryEvents: () -> Unit,
    onViewAllRepos: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = tabListContentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Popular Repositories section
        if (isLoadingRepos && popularRepos.isEmpty()) {
            item(key = "popular_header_loading", contentType = "header") {
                LitHubSectionHeader(title = "Popular Repositories")
            }
            item(key = "popular_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 3)
            }
        } else if (popularRepos.isNotEmpty()) {
            item(key = "popular_header", contentType = "header") {
                LitHubSectionHeader(
                    title = "Popular Repositories",
                    trailing = {
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onViewAllRepos)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    },
                )
            }
            items(
                items = popularRepos,
                key = { "popular_${it.id}" },
                contentType = { "popular_repo" },
            ) { repo ->
                RepoListCard(
                    repo = repo,
                    showOwnerPrefix = false,
                    showOwnerAvatar = false,
                    onClick = { onRepoClick(repo.owner, repo.name) },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        // Recent Public Activity section
        item(key = "activity_header", contentType = "header") {
            Spacer(modifier = Modifier.height(4.dp))
            LitHubSectionHeader(title = "Recent Public Activity")
        }

        when {
            isLoadingEvents && events.isEmpty() -> {
                item(key = "events_skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(itemCount = 4)
                }
            }
            eventsError != null && events.isEmpty() -> {
                item(key = "events_error", contentType = "error") {
                    LitHubErrorState(
                        message = eventsError,
                        onRetry = onRetryEvents,
                    )
                }
            }
            events.isEmpty() -> {
                item(key = "events_empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = "No recent public activity",
                        subtitle = "Public pushes, pull requests, and stars will appear here.",
                        icon = LitHubIcons.History,
                    )
                }
            }
            else -> {
                item(key = "events_card", contentType = "events_group") {
                    LitHubGroupedCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        events.forEachIndexed { index, event ->
                            ActivityEventRow(
                                event = event,
                                onRepoClick = onRepoClick,
                            )
                            if (index < events.lastIndex) {
                                LitHubHairlineDivider(startIndent = 60.dp, endIndent = 16.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityEventRow(
    event: GitHubEventItem,
    onRepoClick: (owner: String, repo: String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val repoParts = remember(event.repoFullName) {
        val slash = event.repoFullName.indexOf('/')
        if (slash > 0 && slash < event.repoFullName.lastIndex) {
            event.repoFullName.substring(0, slash) to event.repoFullName.substring(slash + 1)
        } else {
            null
        }
    }
    val relativeTime = remember(event.createdAt) { formatRelativeTime(event.createdAt) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (repoParts != null) {
                    Modifier.clickable { onRepoClick(repoParts.first, repoParts.second) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        text = "• $relativeTime",
                        style = MaterialTheme.typography.bodySmall,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RepositoriesTabContent(
    repos: ImmutableList<RepoSummary>,
    selectedSort: UserRepoSort,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectSort: (UserRepoSort) -> Unit,
    onRetry: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = tabListContentPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "repo_sort_bar", contentType = "sort_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Sort,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                UserRepoSort.entries.forEach { sort ->
                    val isSelected = sort == selectedSort
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            extended.cardSurface
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "sortBg_${sort.name}",
                    )
                    val chipFg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "sortFg_${sort.name}",
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        } else {
                            extended.cardBorder
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "sortBorder_${sort.name}",
                    )

                    Surface(
                        onClick = { onSelectSort(sort) },
                        shape = CircleShape,
                        color = chipBg,
                        border = BorderStroke(0.5.dp, chipBorder),
                    ) {
                        Text(
                            text = sort.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = chipFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        when {
            isLoading && repos.isEmpty() -> {
                item(key = "repos_skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(itemCount = 5)
                }
            }
            errorMessage != null && repos.isEmpty() -> {
                item(key = "repos_error", contentType = "error") {
                    LitHubErrorState(
                        message = errorMessage,
                        onRetry = onRetry,
                    )
                }
            }
            repos.isEmpty() -> {
                item(key = "repos_empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = "No public repositories",
                        subtitle = "This account hasn't published any public repositories yet.",
                        icon = LitHubIcons.Folder,
                    )
                }
            }
            else -> {
                items(
                    items = repos,
                    key = { it.id },
                    contentType = { "repo_card" },
                ) { repo ->
                    RepoListCard(
                        repo = repo,
                        showOwnerPrefix = false,
                        showOwnerAvatar = false,
                        onClick = { onRepoClick(repo.owner, repo.name) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 3: Starred Repositories
// ---------------------------------------------------------------------------

@Composable
internal fun StarredTabContent(
    starredRepos: ImmutableList<RepoSummary>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = tabListContentPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            isLoading && starredRepos.isEmpty() -> {
                item(key = "starred_skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(itemCount = 5)
                }
            }
            errorMessage != null && starredRepos.isEmpty() -> {
                item(key = "starred_error", contentType = "error") {
                    LitHubErrorState(
                        message = errorMessage,
                        onRetry = onRetry,
                    )
                }
            }
            starredRepos.isEmpty() -> {
                item(key = "starred_empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = "No starred repositories",
                        subtitle = "Repositories starred by this user will appear here.",
                        icon = LitHubIcons.StarOutline,
                    )
                }
            }
            else -> {
                items(
                    items = starredRepos,
                    key = { "starred_${it.id}" },
                    contentType = { "starred_repo_card" },
                ) { repo ->
                    RepoListCard(
                        repo = repo,
                        showOwnerPrefix = true,
                        showOwnerAvatar = true,
                        onClick = { onRepoClick(repo.owner, repo.name) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RepoListCard(
    repo: RepoSummary,
    showOwnerPrefix: Boolean,
    showOwnerAvatar: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeUpdated = remember(repo.updatedAtRelative) {
        formatRelativeTime(repo.updatedAtRelative)
    }

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showOwnerAvatar) {
                LitHubAvatar(
                    avatarUrl = repo.ownerAvatarUrl,
                    fallbackName = repo.owner,
                    size = 24.dp,
                )
            }
            if (showOwnerPrefix) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Normal,
                            ),
                        ) {
                            append("${repo.owner} / ")
                        }
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            append(repo.name)
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = repo.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (repo.isPrivate) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.surfaceInset)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "Private",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (repo.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = repo.description.trim(),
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
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (repo.primaryLanguage.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LitHubLanguageDot(language = repo.primaryLanguage, size = 9.dp)
                    Text(
                        text = repo.primaryLanguage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Star,
                    contentDescription = null,
                    tint = extended.amber,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = formatCompactCount(repo.starsCount),
                    style = LitHubNumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (repo.forksCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.CallSplit,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = formatCompactCount(repo.forksCount),
                        style = LitHubNumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

// ---------------------------------------------------------------------------
// Tab 4: Social (Followers / Following Inner Toggle)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SocialTabContent(
    segment: UserSocialSegment,
    followers: ImmutableList<UserSummary>,
    isLoadingFollowers: Boolean,
    followersError: String?,
    following: ImmutableList<UserSummary>,
    isLoadingFollowing: Boolean,
    followingError: String?,
    onSelectSegment: (UserSocialSegment) -> Unit,
    onRetry: () -> Unit,
    onUserClick: (username: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val users = if (segment == UserSocialSegment.FOLLOWERS) followers else following
    val isLoading = if (segment == UserSocialSegment.FOLLOWERS) isLoadingFollowers else isLoadingFollowing
    val error = if (segment == UserSocialSegment.FOLLOWERS) followersError else followingError

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = tabListContentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "social_segment_toggle", contentType = "segment_toggle") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(extended.surfaceInset)
                    .border(0.5.dp, extended.cardBorder, CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                UserSocialSegment.entries.forEach { option ->
                    val isSelected = option == segment
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) extended.cardSurface else Color.Transparent,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "socialBg_${option.name}",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "socialFg_${option.name}",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) extended.cardBorder else Color.Transparent,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "socialBorder_${option.name}",
                    )

                    Surface(
                        onClick = { onSelectSegment(option) },
                        shape = CircleShape,
                        color = bg,
                        border = BorderStroke(0.5.dp, borderColor),
                        shadowElevation = if (isSelected) 1.dp else 0.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        when {
            isLoading && users.isEmpty() -> {
                item(key = "social_skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(itemCount = 6)
                }
            }
            error != null && users.isEmpty() -> {
                item(key = "social_error", contentType = "error") {
                    LitHubErrorState(
                        message = error,
                        onRetry = onRetry,
                    )
                }
            }
            users.isEmpty() -> {
                item(key = "social_empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = if (segment == UserSocialSegment.FOLLOWERS) {
                            "No followers yet"
                        } else {
                            "Not following anyone yet"
                        },
                        subtitle = if (segment == UserSocialSegment.FOLLOWERS) {
                            "People who follow this account will appear here."
                        } else {
                            "Accounts followed by this user will appear here."
                        },
                        icon = LitHubIcons.Group,
                    )
                }
            }
            else -> {
                itemsIndexed(
                    items = users,
                    key = { _, user -> "${segment.name}_${user.login}" },
                    contentType = { _, _ -> "user_row" },
                ) { _, user ->
                    UserSummaryCard(
                        user = user,
                        onClick = { onUserClick(user.login) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserSummaryCard(
    user: UserSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val displayName = user.name.trim().ifEmpty { user.login }

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(extended.surfaceInset)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "Org",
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
}

// ---------------------------------------------------------------------------
// Tab 5: Gists + Detail ModalBottomSheet
// ---------------------------------------------------------------------------

@Composable
internal fun GistsTabContent(
    gists: ImmutableList<GistSummary>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onGistClick: (GistSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = tabListContentPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            isLoading && gists.isEmpty() -> {
                item(key = "gists_skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(itemCount = 5)
                }
            }
            errorMessage != null && gists.isEmpty() -> {
                item(key = "gists_error", contentType = "error") {
                    LitHubErrorState(
                        message = errorMessage,
                        onRetry = onRetry,
                    )
                }
            }
            gists.isEmpty() -> {
                item(key = "gists_empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = "No public gists",
                        subtitle = "Code snippets shared as public gists will appear here.",
                        icon = LitHubIcons.DataObject,
                    )
                }
            }
            else -> {
                items(
                    items = gists,
                    key = { it.id },
                    contentType = { "gist_card" },
                ) { gist ->
                    GistListCard(
                        gist = gist,
                        onClick = { onGistClick(gist) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun GistListCard(
    gist: GistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val primaryFile = gist.files.firstOrNull()
    val title = primaryFile?.filename?.ifBlank { null } ?: "gist:${gist.id.take(8)}"
    val fileCount = gist.files.size
    val relativeUpdated = remember(gist.updatedAt) { formatRelativeTime(gist.updatedAt) }

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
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
                    text = if (fileCount == 1) "1 file" else "$fileCount files",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GistDetailBottomSheet(
    gist: GistSummary,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = LitHubTheme.extendedColors
    val primaryTitle = gist.files.firstOrNull()?.filename?.ifBlank { null } ?: "Gist"
    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (gist.description.isNotBlank()) {
                        Text(
                            text = gist.description.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (gist.htmlUrl.isNotBlank()) {
                    IconButton(onClick = { onOpenUrl(gist.htmlUrl) }) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = "Open gist in browser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when {
                    isLoading -> {
                        LitHubListSkeleton(itemCount = 3)
                    }
                    errorMessage != null -> {
                        LitHubErrorState(
                            message = errorMessage,
                            onRetry = onRetry,
                        )
                    }
                    gist.files.isEmpty() -> {
                        LitHubEmptyState(
                            title = "No files in this gist",
                            icon = LitHubIcons.Description,
                        )
                    }
                    else -> {
                        gist.files.forEach { file ->
                            GistFileCodeCard(
                                file = file,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GistFileCodeCard(
    file: GistFileItem,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val markdownBlock = remember(file.filename, file.language, file.content) {
        buildFencedCodeMarkdown(
            language = file.language.ifBlank { inferCodeLanguageFromFilename(file.filename) },
            content = file.content.orEmpty(),
        )
    }

    LitHubGroupedCard(
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = file.filename,
                style = LitHubMonoMetaTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (file.size > 0L) {
                Text(
                    text = formatByteSize(file.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (file.content != null) {
            LitHubMarkdown(
                markdown = markdownBlock,
                onLinkClick = onOpenUrl,
            )
        } else {
            Text(
                text = "File preview unavailable.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
            )
        }
    }
}

private fun buildFencedCodeMarkdown(language: String, content: String): String {
    val cleanLang = language.trim().lowercase().replace(Regex("[^a-z0-9_+#.-]"), "")
    val fence = if (content.contains("```")) "~~~" else "```"
    return "$fence$cleanLang\n$content\n$fence"
}

private fun inferCodeLanguageFromFilename(filename: String): String {
    return when (filename.substringAfterLast('.', "").lowercase()) {
        "kt", "kts" -> "kotlin"
        "java" -> "java"
        "js", "mjs", "cjs" -> "javascript"
        "ts", "tsx" -> "typescript"
        "py" -> "python"
        "rs" -> "rust"
        "go" -> "go"
        "sh", "bash", "zsh" -> "shell"
        "json" -> "json"
        "yml", "yaml" -> "yaml"
        "xml" -> "xml"
        "md" -> "markdown"
        else -> ""
    }
}

private fun formatByteSize(bytes: Long): String {
    return when {
        bytes < 1_024L -> "$bytes B"
        bytes < 1_048_576L -> "${bytes / 1_024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    }
}

@Composable
private fun tabListContentPadding(): PaddingValues = PaddingValues(
    start = 16.dp,
    end = 16.dp,
    top = 12.dp,
    bottom = 24.dp,
)
