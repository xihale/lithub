package com.lithub.android.feature.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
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
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import java.util.Locale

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
    val systemDark = isSystemInDarkTheme()
    val isDark = when (uiState.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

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
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp,
                ),
            ) {
                item(key = "today-header", contentType = "header") {
                    TodayHeader(
                        onOpenSearch = onOpenSearch,
                    )
                }

                if (uiState.errorMessage != null) {
                    item(key = "today-error-banner", contentType = "banner") {
                        LitHubGroupedCard(
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .animateItem(),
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
                                        color = LitHubTheme.extendedColors.coral,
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

                val displayRepos = uiState.pinnedRepos.ifEmpty { uiState.allRepos.take(5) }
                if (uiState.isLoading) {
                    item(key = "today-loading-state", contentType = "loading") {
                        LitHubListSkeleton(
                            itemCount = 5,
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .animateItem(),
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
                                .padding(top = 18.dp)
                                .animateItem(),
                        )
                    }
                } else if (uiState.activePullRequests.isNotEmpty()) {
                    val visiblePrs = if (uiState.showAllPrs) {
                        uiState.activePullRequests
                    } else {
                        uiState.activePullRequests.take(4)
                    }
                    item(key = "active-prs-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "ACTIVE PRS",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 6.dp)
                                .animateItem(),
                            trailing = {
                                Text(
                                    text = "${uiState.openPrCount} open",
                                    style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                    color = extended.textTertiary,
                                )
                            },
                        )
                    }
                    item(key = "active-prs-card", contentType = "pr-card") {
                        LitHubGroupedCard(
                            modifier = Modifier.animateItem(),
                        ) {
                            visiblePrs.forEachIndexed { index, pr ->
                                ActivePrRow(
                                    pr = pr,
                                    onClick = { onOpenPr(pr.repoFullName, pr.number) },
                                )
                                if (index < visiblePrs.lastIndex || uiState.openPrCount > 4) {
                                    LitHubHairlineDivider(startIndent = 54.dp, endIndent = 14.dp)
                                }
                            }
                            if (uiState.openPrCount > 4) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = viewModel::toggleShowAllPrs)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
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
                                    Icon(
                                        imageVector = LitHubIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                } else if (!uiState.isLoading) {
                    item(key = "active-prs-empty", contentType = "empty-section") {
                        Column(
                            modifier = Modifier
                                .padding(top = 18.dp)
                                .animateItem(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LitHubSectionHeader(title = "ACTIVE PRS")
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
                            title = if (uiState.pinnedRepos.isNotEmpty()) "PINNED REPOSITORIES" else "RECENT REPOSITORIES",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 6.dp)
                                .animateItem(),
                        )
                    }
                    item(key = "pinned-repos-card", contentType = "repo-card") {
                        LitHubGroupedCard(
                            modifier = Modifier.animateItem(),
                        ) {
                            displayRepos.forEachIndexed { index, repo ->
                                PinnedRepoRow(
                                    repo = repo,
                                    onClick = { onOpenRepo(repo.owner, repo.name) },
                                    onOwnerClick = { onUserClick(repo.owner) },
                                )
                                if (index < displayRepos.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 48.dp, endIndent = 14.dp)
                                }
                            }
                        }
                    }
                }

                if (uiState.followingEvents.isNotEmpty()) {
                    item(key = "following-activity-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "FOLLOWING ACTIVITY",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 6.dp)
                                .animateItem(),
                        )
                    }
                    item(key = "following-activity-card", contentType = "following-card") {
                        LitHubGroupedCard(
                            modifier = Modifier.animateItem(),
                        ) {
                            uiState.followingEvents.forEachIndexed { index, event ->
                                FollowingEventRow(
                                    event = event,
                                    onActorClick = { onUserClick(event.actorLogin) },
                                    onRepoClick = {
                                        val parts = event.repoFullName.split("/")
                                        if (parts.size == 2) {
                                            onOpenRepo(parts[0], parts[1])
                                        }
                                    },
                                )
                                if (index < uiState.followingEvents.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 54.dp, endIndent = 14.dp)
                                }
                            }
                        }
                    }
                } else if (uiState.recentActivity.isNotEmpty()) {
                    item(key = "recent-activity-header", contentType = "section-header") {
                        LitHubSectionHeader(
                            title = "RECENT ACTIVITY",
                            modifier = Modifier
                                .padding(top = 18.dp, bottom = 6.dp)
                                .animateItem(),
                        )
                    }
                    item(key = "recent-activity-card", contentType = "activity-card") {
                        LitHubGroupedCard(
                            modifier = Modifier.animateItem(),
                        ) {
                            uiState.recentActivity.forEachIndexed { index, event ->
                                ActivityEventRow(
                                    event = event,
                                    onActorClick = { onUserClick(event.actorLogin) },
                                    onClick = {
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
                                    },
                                )
                                if (index < uiState.recentActivity.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 54.dp, endIndent = 14.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = viewModel::openQuickActions,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 3.dp,
                pressedElevation = 6.dp,
            ),
        ) {
            Icon(
                imageVector = LitHubIcons.Add,
                contentDescription = "Quick actions",
                modifier = Modifier.size(26.dp),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }

    if (uiState.isQuickActionSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissQuickActions,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            TodayQuickActionSheetContent(
                topRepo = uiState.pinnedRepos.firstOrNull() ?: uiState.allRepos.firstOrNull(),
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

    if (uiState.isCreateRepoSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissCreateRepoSheet,
            sheetState = sheetState,
            containerColor = LitHubTheme.extendedColors.cardSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            CreateRepoSheetContent(
                name = uiState.repoNameDraft,
                description = uiState.repoDescriptionDraft,
                isPrivate = uiState.repoIsPrivate,
                autoInit = uiState.repoAutoInit,
                isCreating = uiState.isCreatingRepo,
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

    if (uiState.isNewIssueSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissNewIssueSheet,
            sheetState = sheetState,
            containerColor = LitHubTheme.extendedColors.cardSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            NewIssueSheetContent(
                repos = uiState.allRepos,
                selectedRepoFullName = uiState.selectedIssueRepoFullName,
                title = uiState.issueTitleDraft,
                body = uiState.issueBodyDraft,
                isSubmitting = uiState.isSubmittingIssue,
                onSelectRepo = viewModel::selectIssueRepo,
                onTitleChange = viewModel::updateIssueTitle,
                onBodyChange = viewModel::updateIssueBody,
                onCancel = viewModel::dismissNewIssueSheet,
                onSubmit = viewModel::submitNewIssue,
            )
        }
    }
}

@Composable
private fun TodayHeader(
    onOpenSearch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.WbSunny,
                contentDescription = null,
                tint = extended.amber,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = "Today",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        IconButton(onClick = onOpenSearch) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = "Quick search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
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
    val (iconBg, iconTint) = when (pr.state) {
        PrState.OPEN -> extended.emeraldContainer to extended.emerald
        PrState.DRAFT -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
        PrState.MERGED -> extended.purpleContainer to extended.purple
        PrState.CLOSED -> extended.coralContainer to extended.coral
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LitHubIcons.CallSplit,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }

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
                Text(
                    text = formatRelativeTime(pr.createdAtRelative).removeSuffix(" ago"),
                    style = LitHubMonoMetaTextStyle.tabularNumbers(),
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
                    listOfNotNull(
                        pr.repoFullName.takeIf { it.isNotBlank() },
                        "#${pr.number}",
                        pr.sourceBranch.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                }
                Text(
                    text = metaSubtitle,
                    style = LitHubMonoMetaTextStyle,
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
                    else -> Icon(
                        imageVector = LitHubIcons.ChevronRight,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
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
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedRepoRow(
    repo: RepoSummary,
    onClick: () -> Unit,
    onOwnerClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val avatarUrl = remember(repo.owner, repo.ownerAvatarUrl) {
        repo.ownerAvatarUrl.ifBlank { "https://github.com/${repo.owner}.png?size=64" }
    }
    val repoTitle = buildAnnotatedString {
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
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
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LitHubAvatar(
            avatarUrl = avatarUrl,
            fallbackName = repo.owner,
            size = 22.dp,
            modifier = Modifier.padding(top = 2.dp),
            onClick = onOwnerClick,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = repoTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (repo.description.isNotBlank()) {
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (repo.primaryLanguage.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LitHubLanguageDot(language = repo.primaryLanguage, size = 8.dp)
                    Text(
                        text = repo.primaryLanguage,
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (repo.isStarred) LitHubIcons.Star else LitHubIcons.StarBorder,
                contentDescription = null,
                tint = extended.amber,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = formatCompactCount(repo.starsCount),
                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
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
    val avatarUrl = remember(event.actorLogin, event.actorAvatarUrl) {
        event.actorAvatarUrl.ifBlank { "https://github.com/${event.actorLogin}.png?size=64" }
    }
    val relativeTime = remember(event.createdAt) {
        formatRelativeTime(event.createdAt).removeSuffix(" ago")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRepoClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    ) {
                        append(event.actorLogin)
                    }
                    append(" ")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(event.summary)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = event.repoFullName,
                style = LitHubMonoMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (relativeTime.isNotBlank()) {
            Text(
                text = relativeTime,
                style = LitHubMonoMetaTextStyle.tabularNumbers(),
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
    val extended = LitHubTheme.extendedColors
    val summaryLower = event.actionSummary.lowercase(Locale.US)
    val (icon, iconBg, iconTint) = when {
        summaryLower.contains("merge") -> Triple(
            LitHubIcons.Merge,
            extended.purpleContainer,
            extended.purple,
        )
        summaryLower.contains("comment") || summaryLower.contains("review") -> Triple(
            LitHubIcons.ChatBubbleOutline,
            extended.subtlePill,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Triple(
            LitHubIcons.Commit,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
        )
    }

    val formattedSummary = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            ),
        ) {
            append(event.actorLogin)
        }
        append(" ")
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
            append(event.actionSummary)
        }
        if (event.targetRef.isNotBlank() && !event.actionSummary.contains(event.targetRef)) {
            append(" ")
            withStyle(
                SpanStyle(
                    fontFamily = LitHubMonoFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                append(event.targetRef)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubAvatar(
            avatarUrl = "https://github.com/${event.actorLogin}.png?size=64",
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
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = event.timestampRelative.removeSuffix(" ago"),
            style = LitHubMonoMetaTextStyle,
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
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        LitHubGroupedCard {
            QuickActionRow(
                icon = LitHubIcons.AddCircleOutline,
                iconContainer = extended.emeraldContainer,
                iconTint = extended.emerald,
                title = "New Issue",
                subtitle = topRepo?.fullName?.let { "Create a GitHub issue in $it or another repo" }
                    ?: "Pick a repository to create a GitHub issue",
                onClick = onNewIssue,
            )
            LitHubHairlineDivider(startIndent = 58.dp, endIndent = 14.dp)
            QuickActionRow(
                icon = LitHubIcons.Add,
                iconContainer = extended.purpleContainer,
                iconTint = extended.purple,
                title = "New Repository",
                subtitle = "Create a new public or private GitHub repository",
                onClick = onCreateRepo,
            )
            if (topRepo != null) {
                LitHubHairlineDivider(startIndent = 58.dp, endIndent = 14.dp)
                QuickActionRow(
                    icon = LitHubIcons.FolderOpen,
                    iconContainer = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Jump to Repo",
                    subtitle = topRepo.fullName,
                    onClick = { onJumpToRepo(topRepo) },
                )
            }
            LitHubHairlineDivider(startIndent = 58.dp, endIndent = 14.dp)
            QuickActionRow(
                icon = LitHubIcons.Search,
                iconContainer = extended.amberContainer,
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
    iconContainer: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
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
            .navigationBarsPadding()
            .imePadding()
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
                items(items = repos, key = { it.id }) { repo ->
                    val selected = repo.fullName.equals(selectedRepoFullName, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRepo(repo.fullName) },
                        label = {
                            Text(
                                text = repo.fullName,
                                style = LitHubMonoMetaTextStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            placeholder = { Text("Brief summary of the issue") },
            singleLine = true,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.hairline,
            ),
        )

        OutlinedTextField(
            value = body,
            onValueChange = onBodyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Description (optional)") },
            placeholder = { Text("Steps to reproduce, context, or markdown notes…") },
            minLines = 3,
            maxLines = 6,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.hairline,
            ),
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
                shape = RoundedCornerShape(10.dp),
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
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Create Repository",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Repository name") },
            placeholder = { Text("e.g. awesome-kotlin-app") },
            singleLine = true,
            enabled = !isCreating,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.hairline,
            ),
        )

        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Description (optional)") },
            placeholder = { Text("Short summary of your repository…") },
            minLines = 2,
            maxLines = 4,
            enabled = !isCreating,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.hairline,
            ),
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
                shape = RoundedCornerShape(10.dp),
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

private fun groupedItemShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(12.dp)
    index == 0 -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    index == count - 1 -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
    else -> RectangleShape
}
