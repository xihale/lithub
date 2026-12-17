package com.lithub.android.feature.today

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Commit
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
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
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "today-header") {
                    TodayHeader(
                        isDark = isDark,
                        onToggleTheme = {
                            if (onToggleTheme != null) {
                                onToggleTheme()
                            } else {
                                viewModel.toggleTheme(isDark)
                            }
                        },
                        onOpenSearch = onOpenSearch,
                    )
                }

                if (uiState.errorMessage != null) {
                    item(key = "today-error-banner") {
                        LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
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

                if (uiState.isLoading) {
                    item(key = "today-loading-state") {
                        LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Loading workspace…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (
                    uiState.activePullRequests.isEmpty() &&
                    uiState.pinnedRepos.isEmpty() &&
                    uiState.recentActivity.isEmpty()
                ) {
                    item(key = "today-empty-state") {
                        LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "All clear",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No open pull requests or recent activity yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = viewModel::refresh,
                                contentPadding = PaddingValues(horizontal = 0.dp),
                            ) {
                                Text("Refresh from GitHub")
                            }
                        }
                    }
                } else if (uiState.activePullRequests.isNotEmpty()) {
                item(key = "active-prs-section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LitHubSectionHeader(
                            title = "ACTIVE PRS",
                            trailing = {
                                Text(
                                    text = "${uiState.openPrCount} open",
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            },
                        )
                        LitHubGroupedCard {
                            uiState.activePullRequests.forEachIndexed { index, pr ->
                                ActivePrRow(
                                    pr = pr,
                                    onClick = { onOpenPr(pr.repoFullName, pr.number) },
                                )
                                if (index < uiState.activePullRequests.lastIndex) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }
            } else if (!uiState.isLoading) {
                item(key = "active-prs-empty") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

            if (uiState.pinnedRepos.isNotEmpty()) {
                item(key = "pinned-repos-section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LitHubSectionHeader(title = "PINNED REPOSITORIES")
                        LitHubGroupedCard {
                            uiState.pinnedRepos.forEachIndexed { index, repo ->
                                PinnedRepoRow(
                                    repo = repo,
                                    onClick = { onOpenRepo(repo.owner, repo.name) },
                                )
                                if (index < uiState.pinnedRepos.lastIndex) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.recentActivity.isNotEmpty()) {
                item(key = "recent-activity-section") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LitHubSectionHeader(title = "RECENT ACTIVITY")
                        LitHubGroupedCard {
                            uiState.recentActivity.forEachIndexed { index, event ->
                                ActivityEventRow(
                                    event = event,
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
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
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
                imageVector = Icons.Rounded.Add,
                contentDescription = "Quick actions",
                modifier = Modifier.size(26.dp),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = LitHubTheme.extendedColors.cardSurface,
            )
        }
    }

    if (uiState.isQuickActionSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissQuickActions,
            sheetState = sheetState,
            containerColor = LitHubTheme.extendedColors.cardSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            TodayQuickActionSheetContent(
                topRepo = uiState.pinnedRepos.firstOrNull() ?: uiState.allRepos.firstOrNull(),
                onNewIssue = viewModel::onNewIssueSelected,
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
    isDark: Boolean,
    onToggleTheme: () -> Unit,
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
                imageVector = Icons.Rounded.WbSunny,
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Quick search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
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
                imageVector = Icons.AutoMirrored.Rounded.CallSplit,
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
                    text = pr.createdAtRelative.removeSuffix(" ago"),
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${pr.number} · ${pr.sourceBranch}",
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )

                if (pr.checks.total > 0) {
                    when (pr.checks.status) {
                        CheckStatus.PASSING -> LitHubStatusPill(
                            label = "Passing",
                            tone = LitHubStatusTone.OPEN,
                        )
                        CheckStatus.FAILING -> LitHubStatusPill(
                            label = "Failing",
                            tone = LitHubStatusTone.CLOSED,
                        )
                        CheckStatus.RUNNING, CheckStatus.PENDING -> Unit
                    }
                } else {
                    when (pr.state) {
                        PrState.OPEN -> LitHubStatusPill(
                            label = "Open",
                            tone = LitHubStatusTone.OPEN,
                        )
                        PrState.DRAFT -> LitHubStatusPill(
                            label = "Draft",
                            tone = LitHubStatusTone.NEUTRAL,
                        )
                        PrState.MERGED -> LitHubStatusPill(
                            label = "Merged",
                            tone = LitHubStatusTone.MERGED,
                        )
                        PrState.CLOSED -> LitHubStatusPill(
                            label = "Closed",
                            tone = LitHubStatusTone.CLOSED,
                        )
                    }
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
) {
    val extended = LitHubTheme.extendedColors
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
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(repo.languageColorHex)),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
        }

        Row(
            modifier = Modifier.padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (repo.isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = extended.amber,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = formatCompactCount(repo.starsCount),
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActivityEventRow(
    event: ActivityEvent,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val summaryLower = event.actionSummary.lowercase(Locale.US)
    val (icon, iconBg, iconTint) = when {
        summaryLower.contains("merge") -> Triple(
            Icons.Rounded.Merge,
            extended.purpleContainer,
            extended.purple,
        )
        summaryLower.contains("comment") || summaryLower.contains("review") -> Triple(
            Icons.Rounded.ChatBubbleOutline,
            extended.subtlePill,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Triple(
            Icons.Rounded.Commit,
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
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
        }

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
                icon = Icons.Rounded.AddCircleOutline,
                iconContainer = extended.emeraldContainer,
                iconTint = extended.emerald,
                title = "New Issue",
                subtitle = topRepo?.fullName?.let { "Create a GitHub issue in $it or another repo" }
                    ?: "Pick a repository to create a GitHub issue",
                onClick = onNewIssue,
            )
            if (topRepo != null) {
                Spacer(modifier = Modifier.height(2.dp))
                QuickActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    iconContainer = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Jump to Repo",
                    subtitle = topRepo.fullName,
                    onClick = { onJumpToRepo(topRepo) },
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            QuickActionRow(
                icon = Icons.Rounded.Search,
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

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fm", count / 1_000_000f)
    count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1_000f)
    else -> count.toString()
}
