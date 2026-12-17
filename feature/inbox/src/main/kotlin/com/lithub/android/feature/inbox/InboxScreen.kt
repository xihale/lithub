package com.lithub.android.feature.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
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
import androidx.compose.runtime.key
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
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
        if (item.subjectType.equals("PullRequest", ignoreCase = true) && number != null) {
            onOpenPr(item.repoFullName, number)
        } else {
            val parts = item.repoFullName.split("/")
            if (parts.size == 2) {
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
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "inbox-header") {
                    InboxHeader(
                        hasUnread = uiState.unreadCount > 0,
                        onMarkAllRead = viewModel::markAllRead,
                    )
                }

                item(key = "inbox-filter-bar") {
                    InboxFilterSegmentedBar(
                        selectedFilter = uiState.selectedFilter,
                        onSelectFilter = viewModel::selectFilter,
                    )
                }

                if (uiState.errorMessage != null) {
                    item(key = "inbox-error-banner") {
                        LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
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
                    item(key = "inbox-loading-state") {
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
                                    text = "Loading notifications…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (uiState.isEmpty) {
                    item(key = "inbox-empty-state") {
                        InboxAllClearState(
                            selectedFilter = uiState.selectedFilter,
                            hasOtherNotifications = uiState.totalActiveCount > 0,
                            onShowAll = { viewModel.selectFilter(InboxFilter.ALL) },
                        )
                    }
                } else {
                    if (uiState.newNotifications.isNotEmpty()) {
                        item(key = "inbox-new-section") {
                            NotificationGroupSection(
                                title = "NEW",
                                unreadBadgeCount = uiState.newNotifications.count { it.isUnread },
                                notifications = uiState.newNotifications,
                                onClick = openNotification,
                                onSwipeDone = viewModel::requestMarkDone,
                            )
                        }
                    }

                    if (uiState.earlierNotifications.isNotEmpty()) {
                        item(key = "inbox-earlier-section") {
                            NotificationGroupSection(
                                title = "EARLIER",
                                unreadBadgeCount = 0,
                                notifications = uiState.earlierNotifications,
                                onClick = openNotification,
                                onSwipeDone = viewModel::requestMarkDone,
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(12.dp),
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = LitHubTheme.extendedColors.cardSurface,
                actionColor = MaterialTheme.colorScheme.primaryContainer,
            )
        }
    }
}

@Composable
private fun InboxHeader(
    hasUnread: Boolean,
    onMarkAllRead: () -> Unit,
) {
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
                imageVector = Icons.Outlined.Inbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = "Inbox",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
                    MaterialTheme.colorScheme.outline
                },
            )
        }
    }
}

@Composable
private fun InboxFilterSegmentedBar(
    selectedFilter: InboxFilter,
    onSelectFilter: (InboxFilter) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(extended.subtlePill)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InboxFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val textColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "filterTextColor",
            )

            Surface(
                onClick = { onSelectFilter(filter) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = CircleShape,
                color = if (selected) extended.cardSurface else Color.Transparent,
                shadowElevation = if (selected) 1.dp else 0.dp,
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationGroupSection(
    title: String,
    unreadBadgeCount: Int,
    notifications: ImmutableList<NotificationItem>,
    onClick: (NotificationItem) -> Unit,
    onSwipeDone: (NotificationItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LitHubSectionHeader(
            title = title,
            trailing = if (unreadBadgeCount > 0) {
                {
                    Text(
                        text = "$unreadBadgeCount unread",
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
        )

        LitHubGroupedCard {
            notifications.forEachIndexed { index, item ->
                key(item.id) {
                    SwipeableNotificationRow(
                        item = item,
                        onClick = { onClick(item) },
                        onSwipeDone = { onSwipeDone(item) },
                    )
                }
                if (index < notifications.lastIndex) {
                    LitHubHairlineDivider(startIndent = 46.dp)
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
) {
    val extended = LitHubTheme.extendedColors
    val haptics = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onSwipeDone()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extended.emeraldContainer)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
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
        },
    ) {
        NotificationRowContent(
            item = item,
            onClick = onClick,
        )
    }
}

@Composable
private fun NotificationRowContent(
    item: NotificationItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusIcon, iconTint) = when {
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.STATE_CHANGE ->
            Icons.Outlined.Merge to extended.purple
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.REVIEW_REQUESTED ->
            Icons.AutoMirrored.Outlined.CallSplit to MaterialTheme.colorScheme.primary
        item.subjectType.equals("PullRequest", ignoreCase = true) ->
            Icons.AutoMirrored.Outlined.CallSplit to extended.emerald
        item.subjectType.equals("Issue", ignoreCase = true) ->
            Icons.Outlined.Adjust to extended.coral
        item.subjectType.equals("CheckSuite", ignoreCase = true) ->
            Icons.Outlined.CheckCircleOutline to extended.emerald
        else ->
            Icons.Outlined.NotificationsNone to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val subtitle = buildString {
        append(item.repoFullName)
        if (item.subjectNumber != null) {
            append(" · #")
            append(item.subjectNumber)
        }
        append(" · ")
        append(reasonDisplayLabel(item.reason))
        append(" · ")
        append(item.updatedAtRelative)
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
            tint = iconTint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (item.isUnread) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (item.isUnread) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedVisibility(
            visible = item.isUnread,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.padding(top = 6.dp),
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

@Composable
private fun InboxAllClearState(
    selectedFilter: InboxFilter,
    hasOtherNotifications: Boolean,
    onShowAll: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (headline, subtitle) = when (selectedFilter) {
        InboxFilter.ALL -> "All clear" to "You're caught up on your GitHub notifications."
        InboxFilter.REVIEW -> "All clear" to "No pull request reviews waiting for you right now."
        InboxFilter.MENTIONS -> "All clear" to "No unread mentions or thread replies."
    }

    Column(
        modifier = Modifier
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
                imageVector = Icons.Outlined.DoneAll,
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

private fun reasonDisplayLabel(reason: NotificationReason): String = when (reason) {
    NotificationReason.REVIEW_REQUESTED -> "Review requested"
    NotificationReason.MENTION -> "Mentioned you"
    NotificationReason.ASSIGN -> "Assigned"
    NotificationReason.COMMENT -> "Commented"
    NotificationReason.CI_ACTIVITY -> "CI activity"
    NotificationReason.STATE_CHANGE -> "Merged"
}
