package com.lithub.android.feature.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.pendingUndoItem?.id) {
        val candidate = uiState.pendingUndoItem ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Marked as done",
            actionLabel = "Undo",
            withDismissAction = false,
            duration = SnackbarDuration.Short,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> viewModel.undoMarkDone(candidate.id)
            SnackbarResult.Dismissed -> viewModel.commitDone(candidate.id)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val openNotification: (NotificationItem) -> Unit = { item ->
        if (item.isUnread) {
            viewModel.markRead(item.id)
        }
        val number = item.subjectNumber
        val parts = item.repoFullName.split("/")
        when {
            item.subjectType.equals("PullRequest", ignoreCase = true) && number != null -> {
                onOpenPr(item.repoFullName, number)
            }
            item.subjectType.equals("Issue", ignoreCase = true) && number != null && parts.size == 2 -> {
                onIssueClick(parts[0], parts[1], number)
            }
            parts.size == 2 -> {
                onOpenRepo(parts[0], parts[1])
            }
        }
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
                    bottom = 48.dp,
                ),
            ) {
                item(key = "inbox-header", contentType = "header") {
                    InboxHeader(
                        unreadCount = uiState.unreadCount,
                        onMarkAllRead = viewModel::markAllRead,
                    )
                }

                item(key = "inbox-filter-bar", contentType = "filter-bar") {
                    InboxFilterSegmentedBar(
                        selectedFilter = uiState.selectedFilter,
                        onSelectFilter = viewModel::selectFilter,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }

                if (uiState.errorMessage != null) {
                    item(key = "inbox-error-banner", contentType = "banner") {
                        LitHubGroupedCard(
                            modifier = Modifier
                                .padding(top = 16.dp)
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
                                        text = "Could not sync inbox",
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
                    item(key = "inbox-loading-state", contentType = "loading") {
                        LitHubListSkeleton(
                            itemCount = 5,
                            modifier = Modifier
                                .padding(top = 16.dp)
                                .animateItem(),
                        )
                    }
                } else if (uiState.isEmpty) {
                    item(key = "inbox-empty-state", contentType = "empty") {
                        InboxAllClearState(
                            selectedFilter = uiState.selectedFilter,
                            hasOtherNotifications = uiState.totalActiveCount > 0,
                            onShowAll = { viewModel.selectFilter(InboxFilter.ALL) },
                            modifier = Modifier
                                .padding(top = 16.dp)
                                .animateItem(),
                        )
                    }
                } else {
                    if (uiState.newNotifications.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-new",
                            title = "NEW",
                            notifications = uiState.newNotifications,
                            onClick = openNotification,
                            onSwipeDone = viewModel::requestMarkDone,
                            onSwipeMute = viewModel::muteThread,
                        )
                    }

                    if (uiState.earlierNotifications.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-earlier",
                            title = "EARLIER",
                            notifications = uiState.earlierNotifications,
                            onClick = openNotification,
                            onSwipeDone = viewModel::requestMarkDone,
                            onSwipeMute = viewModel::muteThread,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }
}

@Composable
private fun InboxHeader(
    unreadCount: Int,
    onMarkAllRead: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val hasUnread = unreadCount > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Inbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Column {
                Text(
                    text = "Inbox",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (hasUnread) "$unreadCount unread" else "All caught up",
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = if (hasUnread) MaterialTheme.colorScheme.primary else extended.textTertiary,
                )
            }
        }

        TextButton(
            onClick = onMarkAllRead,
            enabled = hasUnread,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = "Mark all read",
                style = MaterialTheme.typography.labelLarge,
                color = if (hasUnread) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.textTertiary
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InboxFilterSegmentedBar(
    selectedFilter: InboxFilter,
    onSelectFilter: (InboxFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(extended.surfaceInset)
            .border(0.5.dp, extended.cardBorder, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InboxFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val containerColor by animateColorAsState(
                targetValue = if (selected) extended.cardSurface else Color.Transparent,
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "filterBgColor",
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "filterTextColor",
            )

            Surface(
                onClick = { onSelectFilter(filter) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = CircleShape,
                color = containerColor,
                border = if (selected) BorderStroke(0.5.dp, extended.cardBorder) else null,
                shadowElevation = if (selected) 1.dp else 0.dp,
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.notificationGroupSection(
    sectionKey: String,
    title: String,
    notifications: ImmutableList<NotificationItem>,
    onClick: (NotificationItem) -> Unit,
    onSwipeDone: (NotificationItem) -> Unit,
    onSwipeMute: (NotificationItem) -> Unit,
) {
    val sectionUnread = notifications.count { it.isUnread }

    item(key = "$sectionKey-header", contentType = "section-header") {
        LitHubSectionHeader(
            title = title,
            modifier = Modifier
                .padding(top = 18.dp, bottom = 6.dp)
                .animateItem(),
            trailing = if (sectionUnread > 0) {
                {
                    Text(
                        text = "$sectionUnread unread",
                        style = LitHubMonoMetaTextStyle.tabularNumbers(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
        )
    }

    item(key = "$sectionKey-card", contentType = "notification-card") {
        LitHubGroupedCard(
            modifier = Modifier.animateItem(),
        ) {
            notifications.forEachIndexed { index, item ->
                SwipeableNotificationRow(
                    item = item,
                    onClick = { onClick(item) },
                    onSwipeDone = { onSwipeDone(item) },
                    onSwipeMute = { onSwipeMute(item) },
                )
                if (index < notifications.lastIndex) {
                    LitHubHairlineDivider(startIndent = 48.dp, endIndent = 14.dp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNotificationRow(
    item: NotificationItem,
    onClick: () -> Unit,
    onSwipeDone: () -> Unit,
    onSwipeMute: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.EndToStart -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeDone()
            }
            SwipeToDismissBoxValue.StartToEnd -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeMute()
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isMuting = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            if (isMuting) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(extended.amberContainer)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = LitHubIcons.NotificationsOff,
                        contentDescription = "Mute thread",
                        tint = extended.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Mute",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = extended.amber,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(extended.emeraldContainer)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Check,
                        contentDescription = "Mark as done",
                        tint = extended.emerald,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = extended.emerald,
                    )
                }
            }
        },
    ) {
        NotificationRowContent(
            item = item,
            onClick = onClick,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationRowContent(
    item: NotificationItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    val isRelease = item.subjectType.equals("Release", ignoreCase = true)
    val isDiscussion = item.subjectType.equals("Discussion", ignoreCase = true)

    val (statusIcon, iconTint) = when {
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.STATE_CHANGE ->
            LitHubIcons.Merge to extended.purple
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.REVIEW_REQUESTED ->
            LitHubIcons.CallSplit to MaterialTheme.colorScheme.primary
        item.subjectType.equals("PullRequest", ignoreCase = true) ->
            LitHubIcons.CallSplit to extended.emerald
        item.subjectType.equals("Issue", ignoreCase = true) ->
            LitHubIcons.Adjust to extended.emerald
        isRelease ->
            LitHubIcons.LocalOffer to MaterialTheme.colorScheme.primary
        isDiscussion ->
            LitHubIcons.ChatBubbleOutline to extended.purple
        item.subjectType.equals("CheckSuite", ignoreCase = true) ->
            LitHubIcons.CheckCircleOutline to extended.emerald
        else ->
            LitHubIcons.NotificationsNone to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val compactTime = remember(item.updatedAtRelative) {
        formatRelativeTime(item.updatedAtRelative).removeSuffix(" ago")
    }

    val subtitle = remember(item.repoFullName, item.subjectType, item.subjectNumber, item.reason) {
        val numberPart = if (!isRelease && item.subjectNumber != null) "#${item.subjectNumber}" else null
        listOfNotNull(
            item.repoFullName.takeIf { it.isNotBlank() },
            numberPart,
            reasonDisplayLabel(item.reason, item.subjectType),
        ).joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.cardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = item.subjectType,
            tint = if (item.isUnread) iconTint else iconTint.copy(alpha = 0.65f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isRelease) {
                    LitHubStatusPill(
                        label = "Release",
                        tone = LitHubStatusTone.INFO,
                    )
                } else if (isDiscussion) {
                    LitHubStatusPill(
                        label = "Discussion",
                        tone = LitHubStatusTone.MERGED,
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (item.isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (item.isUnread) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.isUnread) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    extended.textTertiary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Dedicated non-ellipsizing right-aligned timestamp + unread indicator column
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 2.dp),
        ) {
            if (compactTime.isNotBlank()) {
                Text(
                    text = compactTime,
                    style = LitHubMonoMetaTextStyle.tabularNumbers(),
                    color = if (item.isUnread) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        extended.textTertiary
                    },
                    maxLines = 1,
                )
            }

            AnimatedVisibility(
                visible = item.isUnread,
                enter = fadeIn(motionScheme.fastEffectsSpec()) + scaleIn(animationSpec = motionScheme.fastSpatialSpec()),
                exit = fadeOut(motionScheme.fastEffectsSpec()) + scaleOut(animationSpec = motionScheme.fastSpatialSpec()),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun InboxAllClearState(
    selectedFilter: InboxFilter,
    hasOtherNotifications: Boolean,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val (headline, subtitle) = when (selectedFilter) {
        InboxFilter.ALL -> "All clear" to "You're caught up on your GitHub notifications."
        InboxFilter.REVIEW -> "All clear" to "No pull request reviews waiting for you right now."
        InboxFilter.MENTIONS -> "All clear" to "No unread mentions or thread replies."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(extended.emeraldContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LitHubIcons.DoneAll,
                contentDescription = null,
                tint = extended.emerald,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (selectedFilter != InboxFilter.ALL && hasOtherNotifications) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onShowAll) {
                Text(
                    text = "Show all notifications",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun reasonDisplayLabel(reason: NotificationReason, subjectType: String): String = when {
    subjectType.equals("Release", ignoreCase = true) -> "New release"
    else -> when (reason) {
        NotificationReason.REVIEW_REQUESTED -> "Review requested"
        NotificationReason.MENTION -> "Mentioned you"
        NotificationReason.ASSIGN -> "Assigned"
        NotificationReason.COMMENT -> "Commented"
        NotificationReason.CI_ACTIVITY -> "CI activity"
        NotificationReason.STATE_CHANGE -> "State updated"
    }
}
