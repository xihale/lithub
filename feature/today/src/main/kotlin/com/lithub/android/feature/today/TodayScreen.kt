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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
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

            if (uiState.activePullRequests.isNotEmpty()) {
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
                                    LitHubHairlineDivider(startIndent = 56.dp)
                                }
                            }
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
                                    LitHubHairlineDivider(startIndent = 38.dp)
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
                                    LitHubHairlineDivider(startIndent = 56.dp)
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
                topRepo = uiState.pinnedRepos.firstOrNull(),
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
                imageVector = Icons.Outlined.WbSunny,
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
                    imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Outlined.Search,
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
                imageVector = Icons.AutoMirrored.Outlined.CallSplit,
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
            }

            if (pr.checks.status == CheckStatus.RUNNING || pr.checks.status == CheckStatus.PENDING) {
                val progressFraction = if (pr.checks.total > 0) {
                    (pr.checks.passed.toFloat() / pr.checks.total.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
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
                imageVector = if (repo.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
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
            Icons.Outlined.Merge,
            extended.purpleContainer,
            extended.purple,
        )
        summaryLower.contains("comment") || summaryLower.contains("review") -> Triple(
            Icons.Outlined.ChatBubbleOutline,
            extended.subtlePill,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Triple(
            Icons.Outlined.Commit,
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
                icon = Icons.Outlined.AddCircleOutline,
                iconContainer = extended.emeraldContainer,
                iconTint = extended.emerald,
                title = "New Issue",
                subtitle = "Create a draft issue in ${topRepo?.fullName ?: "lithub/core"}",
                onClick = onNewIssue,
            )
            if (topRepo != null) {
                LitHubHairlineDivider(startIndent = 56.dp)
                QuickActionRow(
                    icon = Icons.Outlined.FolderOpen,
                    iconContainer = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Jump to Repo",
                    subtitle = topRepo.fullName,
                    onClick = { onJumpToRepo(topRepo) },
                )
            }
            LitHubHairlineDivider(startIndent = 56.dp)
            QuickActionRow(
                icon = Icons.Outlined.Search,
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

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fm", count / 1_000_000f)
    count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1_000f)
    else -> count.toString()
}
