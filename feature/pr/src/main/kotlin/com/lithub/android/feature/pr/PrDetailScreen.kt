package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubCodeBlock
import com.lithub.android.core.designsystem.component.LitHubFloatingDock
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.TimelineComment

private val QuickReactionOptions = listOf("👍", "🚀", "🎉", "👀", "❤️")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrDetailScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
    onOpenDiff: (repoFullName: String, prNumber: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: PrDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber) {
        viewModel.bind(repoFullName, prNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    val pr = uiState.pr
    val effectiveRepo = pr?.repoFullName ?: repoFullName
    val effectiveNumber = pr?.number ?: prNumber

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            PrDetailTopBar(
                repoFullName = effectiveRepo,
                prNumber = effectiveNumber,
                onBack = onBack,
                onOpenDiff = { onOpenDiff(effectiveRepo, effectiveNumber) },
                onToggleChecks = viewModel::toggleChecksExpanded,
            )

            if (pr == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (uiState.isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Loading pull request…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "Pull request unavailable",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.errorMessage ?: "Could not load #$effectiveNumber from GitHub.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = viewModel::refresh,
                                contentPadding = PaddingValues(horizontal = 0.dp),
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            } else {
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
                            top = 4.dp,
                            bottom = 112.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.errorMessage != null) {
                            item(key = "pr-error-banner") {
                                LitHubGroupedCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = uiState.errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LitHubTheme.extendedColors.coral,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = viewModel::refresh) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "pr-header") {
                            PrHeaderBlock(
                                pr = pr,
                                effectiveState = uiState.effectivePrState,
                                reviewDecision = uiState.reviewDecision,
                            )
                        }

                        item(key = "ci-checks") {
                            PrChecksCard(
                                summary = pr.checks,
                                checkRuns = uiState.checkRuns,
                                expanded = uiState.checksExpanded,
                                onToggleExpand = viewModel::toggleChecksExpanded,
                            )
                        }

                        item(key = "pr-description") {
                            PrDescriptionCard(
                                pr = pr,
                                reactions = uiState.descriptionReactions,
                                isReactedByUser = { emoji ->
                                    uiState.isReactedByUser(
                                        PrDetailViewModel.DESCRIPTION_REACTION_ID,
                                        emoji,
                                    )
                                },
                                onToggleReaction = { emoji ->
                                    viewModel.toggleReaction(
                                        targetId = PrDetailViewModel.DESCRIPTION_REACTION_ID,
                                        emoji = emoji,
                                        baseReactions = uiState.descriptionReactions,
                                    )
                                },
                            )
                        }

                        items(
                            items = pr.comments,
                            key = { it.id },
                        ) { comment ->
                            val reactions = uiState.reactionsFor(comment.id, comment.reactions)
                            TimelineCommentCard(
                                comment = comment,
                                reactions = reactions,
                                isReactedByUser = { emoji ->
                                    uiState.isReactedByUser(comment.id, emoji)
                                },
                                onToggleReaction = { emoji ->
                                    viewModel.toggleReaction(
                                        targetId = comment.id,
                                        emoji = emoji,
                                        baseReactions = comment.reactions,
                                    )
                                },
                                onReply = { viewModel.openCommentSheet(replyTo = comment.authorLogin) },
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 80.dp, start = 16.dp, end = 16.dp),
        )

        if (pr != null) {
            PrActionFloatingDock(
                additions = pr.additions,
                deletions = pr.deletions,
                effectiveState = uiState.effectivePrState,
                reviewDecision = uiState.reviewDecision,
                onCommentClick = { viewModel.openCommentSheet() },
                onFilesClick = { onOpenDiff(effectiveRepo, effectiveNumber) },
                onReviewAction = viewModel::performReviewAction,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (uiState.isCommentSheetOpen) {
        QuickCommentBottomSheet(
            draft = uiState.commentDraft,
            replyToAuthor = uiState.replyToAuthor,
            onDraftChange = viewModel::updateCommentDraft,
            onDismiss = viewModel::dismissCommentSheet,
            onSubmit = viewModel::submitComment,
        )
    }
}

@Composable
private fun PrDetailTopBar(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit,
    onOpenDiff: () -> Unit,
    onToggleChecks: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }

        Surface(
            shape = CircleShape,
            color = extended.subtlePill,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                        append(repoFullName)
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.outline)) {
                        append(" #$prNumber")
                    }
                },
                style = LitHubMonoMetaTextStyle.copy(fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = extended.cardSurface,
            ) {
                DropdownMenuItem(
                    text = { Text("Open diff review") },
                    onClick = {
                        menuExpanded = false
                        onOpenDiff()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Toggle CI checks") },
                    onClick = {
                        menuExpanded = false
                        onToggleChecks()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrHeaderBlock(
    pr: PullRequestDetail,
    effectiveState: PrState,
    reviewDecision: PrReviewAction?,
) {
    val extended = LitHubTheme.extendedColors
    val (statusLabel, statusTone, dotColor) = when (effectiveState) {
        PrState.OPEN -> Triple("Open", LitHubStatusTone.OPEN, extended.emerald)
        PrState.MERGED -> Triple("Merged", LitHubStatusTone.MERGED, extended.purple)
        PrState.CLOSED -> Triple("Closed", LitHubStatusTone.CLOSED, extended.coral)
        PrState.DRAFT -> Triple("Draft", LitHubStatusTone.DRAFT, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = pr.title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubStatusPill(
                label = statusLabel,
                tone = statusTone,
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                },
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = extended.subtlePill,
            ) {
                Text(
                    text = "${pr.sourceBranch} → ${pr.targetBranch}",
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            if (reviewDecision == PrReviewAction.APPROVE && effectiveState != PrState.MERGED) {
                LitHubStatusPill(
                    label = "Approved",
                    tone = LitHubStatusTone.OPEN,
                )
            } else if (reviewDecision == PrReviewAction.REQUEST_CHANGES) {
                LitHubStatusPill(
                    label = "Changes requested",
                    tone = LitHubStatusTone.WARNING,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AuthorAvatar(login = pr.authorLogin, size = 22.dp)
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        append(pr.authorLogin)
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.outline)) {
                        append(" opened ${pr.createdAtRelative}")
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PrChecksCard(
    summary: PrCheckSummary,
    checkRuns: List<PrCheckRunItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    if (summary.total == 0) {
        LitHubGroupedCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline),
                )
                Text(
                    text = "No CI checks",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    val density = LocalDensity.current
    val strokePx = with(density) { 2.dp.toPx() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "checks_chevron",
    )

    val (dotColor, trailingStatusText, progressColor) = when (summary.status) {
        CheckStatus.RUNNING -> Triple(
            MaterialTheme.colorScheme.primary,
            "${(summary.total - summary.passed).coerceAtLeast(1)} running",
            MaterialTheme.colorScheme.primary,
        )
        CheckStatus.PASSING -> Triple(
            extended.emerald,
            "All passed",
            extended.emerald,
        )
        CheckStatus.FAILING -> Triple(
            extended.coral,
            "1 failed",
            extended.coral,
        )
        CheckStatus.PENDING -> Triple(
            extended.amber,
            "Pending",
            extended.amber,
        )
    }

    val progressFraction = (summary.passed.toFloat() / summary.total.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    LitHubGroupedCard(
        onClick = onToggleExpand,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = "${summary.passed}/${summary.total} checks passing",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = trailingStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = if (expanded) "Collapse checks" else "Expand checks",
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }
            }

            LinearWavyProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = progressColor,
                trackColor = extended.subtlePill,
                stroke = Stroke(width = strokePx, cap = StrokeCap.Round),
                trackStroke = Stroke(width = strokePx, cap = StrokeCap.Round),
                amplitude = { if (summary.status == CheckStatus.RUNNING) 0.75f else 0f },
                wavelength = 18.dp,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(4.dp))
                checkRuns.forEachIndexed { index, check ->
                    CheckRunRow(item = check)
                    if (index < checkRuns.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRunRow(item: PrCheckRunItem) {
    val extended = LitHubTheme.extendedColors
    val (icon, tint) = when (item.status) {
        CheckStatus.PASSING -> Icons.Rounded.CheckCircle to extended.emerald
        CheckStatus.RUNNING -> Icons.Rounded.Sync to MaterialTheme.colorScheme.primary
        CheckStatus.FAILING -> Icons.Rounded.ErrorOutline to extended.coral
        CheckStatus.PENDING -> Icons.Rounded.Schedule to extended.amber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.status.name,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.duration,
            style = LitHubMonoMetaTextStyle.copy(fontSize = 11.5.sp),
            color = if (item.status == CheckStatus.RUNNING) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrDescriptionCard(
    pr: PullRequestDetail,
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val annotatedBody = remember(pr.body, extended.subtlePill, onSurface) {
        parseInlineMarkdown(
            text = pr.body,
            codeBackground = extended.subtlePill,
            codeInk = onSurface,
            boldInk = onSurface,
        )
    }

    LitHubGroupedCard(
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AuthorAvatar(login = pr.authorLogin, size = 26.dp)
                Text(
                    text = pr.authorLogin,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Author · ${pr.createdAtRelative}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = annotatedBody,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (pr.labels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pr.labels.forEach { label ->
                    LitHubStatusPill(
                        label = label,
                        tone = LitHubStatusTone.INFO,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        ReactionBar(
            reactions = reactions,
            isReactedByUser = isReactedByUser,
            onToggleReaction = onToggleReaction,
            onReply = null,
        )
    }
}

@Composable
private fun TimelineCommentCard(
    comment: TimelineComment,
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
    onReply: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val onSurface = MaterialTheme.colorScheme.onSurface
    val annotatedBody = remember(comment.body, extended.subtlePill, onSurface) {
        parseInlineMarkdown(
            text = comment.body,
            codeBackground = extended.subtlePill,
            codeInk = onSurface,
            boldInk = onSurface,
        )
    }

    LitHubGroupedCard(
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                AuthorAvatar(login = comment.authorLogin, size = 26.dp)
                Text(
                    text = comment.authorLogin,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (comment.isPendingSync) {
                    LitHubStatusPill(
                        label = "Queued",
                        tone = LitHubStatusTone.NEUTRAL,
                    )
                }
            }
            val metaText = if (comment.authorRole.isNotBlank()) {
                "${comment.authorRole} · ${comment.createdAtRelative}"
            } else {
                comment.createdAtRelative
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = annotatedBody,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (!comment.codeSnippet.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            HighlightedCodeSnippetBlock(code = comment.codeSnippet!!)
        }

        Spacer(modifier = Modifier.height(6.dp))

        ReactionBar(
            reactions = reactions,
            isReactedByUser = isReactedByUser,
            onToggleReaction = onToggleReaction,
            onReply = onReply,
        )
    }
}

@Composable
private fun HighlightedCodeSnippetBlock(code: String) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(10.dp)
    val highlighted = highlightKotlinCode(
        code = code,
        keywordColor = MaterialTheme.colorScheme.primary,
        stringColor = extended.emerald,
        commentColor = MaterialTheme.colorScheme.outline,
        numberColor = extended.amber,
        defaultColor = MaterialTheme.colorScheme.onSurface,
    )

    // Uses LitHubCodeBlock styling & horizontalScroll with syntax-highlighted AnnotatedString
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.codeWell)
            .border(0.5.dp, extended.hairline, shape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = highlighted,
            style = LitHubCodeTextStyle,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReactionBar(
    reactions: Map<String, Int>,
    isReactedByUser: (String) -> Boolean,
    onToggleReaction: (String) -> Unit,
    onReply: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    var pickerExpanded by remember { mutableStateOf(false) }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        reactions.forEach { (emoji, count) ->
            val selected = isReactedByUser(emoji)
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Toggle $emoji reaction",
                    ) { onToggleReaction(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        extended.subtlePill
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = count.toString(),
                            style = LitHubMonoMetaTextStyle,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Add reaction",
                ) { pickerExpanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = extended.subtlePill,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddReaction,
                    contentDescription = "Add reaction",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(16.dp),
                )
            }
            DropdownMenu(
                expanded = pickerExpanded,
                onDismissRequest = { pickerExpanded = false },
                containerColor = extended.cardSurface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuickReactionOptions.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    pickerExpanded = false
                                    onToggleReaction(emoji)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 18.sp)
                        }
                    }
                }
            }
        }

        if (onReply != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(role = Role.Button, onClick = onReply)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PrActionFloatingDock(
    additions: Int,
    deletions: Int,
    effectiveState: PrState,
    reviewDecision: PrReviewAction?,
    onCommentClick: () -> Unit,
    onFilesClick: () -> Unit,
    onReviewAction: (PrReviewAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var splitMenuExpanded by remember { mutableStateOf(false) }

    val primaryActionLabel = when {
        effectiveState == PrState.MERGED -> "Merged"
        reviewDecision == PrReviewAction.APPROVE -> "Approved"
        else -> "Approve"
    }
    val primaryContainerColor = when {
        effectiveState == PrState.MERGED -> extended.purple
        reviewDecision == PrReviewAction.APPROVE -> extended.emerald
        else -> MaterialTheme.colorScheme.primary
    }

    LitHubFloatingDock(modifier = modifier) {
        // Comment button
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onCommentClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Chat,
                contentDescription = "Comment",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Comment",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }

        // Files (+148 -42) button
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onFilesClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "Files",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "+$additions",
                style = LitHubMonoMetaTextStyle,
                color = extended.emerald,
            )
            Text(
                text = "-$deletions",
                style = LitHubMonoMetaTextStyle,
                color = extended.coral,
            )
        }

        // MD3E SplitButton: Leading primary pill + 1dp gap + 48dp trailing chevron
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
                Surface(
                    onClick = { onReviewAction(PrReviewAction.APPROVE) },
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 8.dp,
                        bottomEnd = 8.dp,
                    ),
                    color = primaryContainerColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = primaryActionLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    onClick = { splitMenuExpanded = true },
                    shape = RoundedCornerShape(
                        topStart = 8.dp,
                        bottomStart = 8.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp,
                    ),
                    color = primaryContainerColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Box(
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "More review actions",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = splitMenuExpanded,
                onDismissRequest = { splitMenuExpanded = false },
                containerColor = extended.cardSurface,
            ) {
                DropdownMenuItem(
                    text = { Text("Approve") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        splitMenuExpanded = false
                        onReviewAction(PrReviewAction.APPROVE)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Request Changes") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = extended.amber,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        splitMenuExpanded = false
                        onReviewAction(PrReviewAction.REQUEST_CHANGES)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Squash & Merge") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Merge,
                            contentDescription = null,
                            tint = extended.purple,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        splitMenuExpanded = false
                        onReviewAction(PrReviewAction.SQUASH_AND_MERGE)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickCommentBottomSheet(
    draft: String,
    replyToAuthor: String?,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (replyToAuthor != null) "Reply to @$replyToAuthor" else "Add comment",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = {
                    Text(
                        text = "Leave a calm, constructive review comment…",
                        color = MaterialTheme.colorScheme.outline,
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.hairline,
                    focusedContainerColor = extended.codeWell,
                    unfocusedContainerColor = extended.codeWell,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { onDraftChange(if (draft.isBlank()) "LGTM! " else "$draft LGTM!") },
                        shape = CircleShape,
                        color = extended.subtlePill,
                    ) {
                        Text(
                            text = "LGTM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        onClick = { onDraftChange("$draft`code`") },
                        shape = CircleShape,
                        color = extended.subtlePill,
                    ) {
                        Text(
                            text = "`code`",
                            style = LitHubMonoMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onSubmit,
                        enabled = draft.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text("Post")
                    }
                }
            }
        }
    }
}
