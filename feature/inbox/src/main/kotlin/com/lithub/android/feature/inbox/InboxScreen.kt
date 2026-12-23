package com.lithub.android.feature.inbox

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.RelativeTimeStyle
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.component.litHubFloatingBarContainerColor
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenPrComment: (repoFullName: String, number: Int, targetCommentId: Long?) -> Unit = { repo, num, _ ->
        onOpenPr(repo, num)
    },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenRelease: (owner: String, repo: String, releaseId: Long?) -> Unit = { owner, repo, _ ->
        onOpenRepo(owner, repo)
    },
    onOpenCommit: (owner: String, repo: String, sha: String) -> Unit = { owner, repo, _ ->
        onOpenRepo(owner, repo)
    },
    onOpenActions: (owner: String, repo: String) -> Unit = { owner, repo ->
        onOpenRepo(owner, repo)
    },
    onOpenUrl: (url: String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onIssueCommentClick: (owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit = { owner, repo, num, _ ->
        onIssueClick(owner, repo, num)
    },
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    var otherUpdatesExpanded by rememberSaveable { mutableStateOf(false) }
    var showSecondaryFilters by rememberSaveable { mutableStateOf(false) }
    val isFocusPartitionActive = zenMode.isFocusFilteringActive &&
        uiState.selectedFilter == InboxFilter.ALL &&
        uiState.selectedReason == null
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberLitHubHaptics()
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var displayedPendingBatch by remember { mutableStateOf<PendingInboxBatch?>(null) }
    if (uiState.pendingBatch != null) {
        displayedPendingBatch = uiState.pendingBatch
    }

    DisposableEffect(viewModel, context, lifecycleOwner) {
        viewModel.onScreenResumed()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onScreenResumed()
                Lifecycle.Event.ON_STOP -> {
                    if (context.findActivity()?.isChangingConfigurations != true) {
                        viewModel.onScreenDisposed()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (context.findActivity()?.isChangingConfigurations != true) {
                viewModel.onScreenDisposed()
            }
        }
    }

    LaunchedEffect(uiState.pendingBatch != null) {
        if (uiState.pendingBatch != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    LaunchedEffect(uiState.snackbarMessage, uiState.snackbarError) {
        val message = uiState.snackbarError?.resolve(context) ?: uiState.snackbarMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearSnackbar()
        }
    }

    LitHubBackHandler(
        enabled = uiState.isSelectionMode,
        onBack = viewModel::clearSelection,
    )

    val openNotification: (NotificationItem) -> Unit = { item ->
        if (uiState.isSelectionMode) {
            viewModel.toggleSelection(item.id)
        } else {
            viewModel.commitPendingBatch()
            if (item.isUnread) {
                viewModel.markRead(item.id)
            }
            when (val destination = resolveNotificationDestination(item)) {
                is NotificationDestination.PullRequest -> {
                    onOpenPrComment(destination.repoFullName, destination.number, destination.targetCommentId)
                }
                is NotificationDestination.Issue -> {
                    onIssueCommentClick(
                        destination.owner,
                        destination.repo,
                        destination.number,
                        destination.targetCommentId,
                    )
                }
                is NotificationDestination.Release -> {
                    onOpenRelease(destination.owner, destination.repo, destination.releaseId)
                }
                is NotificationDestination.Commit -> {
                    onOpenCommit(destination.owner, destination.repo, destination.sha)
                }
                is NotificationDestination.Actions -> {
                    onOpenActions(destination.owner, destination.repo)
                }
                is NotificationDestination.ExternalUrl -> {
                    onOpenUrl(destination.url)
                }
                is NotificationDestination.Repository -> {
                    onOpenRepo(destination.owner, destination.repo)
                }
                null -> Unit
            }
        }
    }

    val listBottomPadding by animateDpAsState(
        targetValue = when {
            uiState.isSelectionMode -> 96.dp
            uiState.pendingBatch != null || uiState.snackbarMessage != null || uiState.snackbarError != null -> 84.dp
            else -> 24.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "inboxListBottomPadding",
    )

    val baseHeaderSubtitle = when (uiState.selectedFilter) {
        InboxFilter.SAVED -> if (zenMode.isHideSocialMetricsActive) {
            stringResource(R.string.inbox_subtitle_saved_device)
        } else {
            stringResource(R.string.inbox_subtitle_saved_count_device, uiState.savedCount)
        }
        InboxFilter.DONE -> if (zenMode.isHideSocialMetricsActive) {
            stringResource(R.string.inbox_subtitle_done)
        } else {
            stringResource(R.string.inbox_subtitle_done_count, uiState.doneCount)
        }
        else -> when {
            uiState.unreadCount > 0 && zenMode.isHideSocialMetricsActive -> stringResource(R.string.inbox_subtitle_new_items)
            uiState.unreadCount > 0 -> stringResource(R.string.inbox_subtitle_unread_count, uiState.unreadCount)
            else -> stringResource(R.string.inbox_subtitle_all_caught_up)
        }
    }
    val headerSubtitle = if (isFocusPartitionActive) {
        stringResource(R.string.inbox_subtitle_focus_suffix, baseHeaderSubtitle)
    } else {
        baseHeaderSubtitle
    }

    val focusPartition = remember(
        isFocusPartitionActive,
        uiState.newNotifications,
        uiState.earlierNotifications,
    ) {
        if (isFocusPartitionActive) {
            val allVisible = uiState.newNotifications + uiState.earlierNotifications
            val (directItems, otherItems) = partitionFocusNotifications(allVisible)
            directItems.toImmutableList() to otherItems.toImmutableList()
        } else {
            null
        }
    }

    val listState = rememberLazyListState()
    val zenChromeState = rememberZenScrollChromeState(enabled = zenMode.isMinimalistUiActive)
    SyncZenChromeAtTop(listState = listState, chromeState = zenChromeState)

    val showFilterToggleInBar = zenMode.isMinimalistUiActive
    val showSecondaryFilterRow = !zenMode.isMinimalistUiActive ||
        uiState.hasSecondaryFilters ||
        showSecondaryFilters

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(zenChromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(
                state = zenChromeState,
                forceVisible = uiState.isSelectionMode || uiState.hasSecondaryFilters,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.padding(top = 4.dp)) {
                        if (uiState.isSelectionMode) {
                            InboxSelectionHeader(
                                selectedCount = uiState.selectedCount,
                                visibleCount = uiState.visibleCount,
                                onSelectAll = viewModel::selectAllVisible,
                                onClearSelection = viewModel::clearSelection,
                            )
                        } else {
                            LitHubScreenHeader(
                                title = stringResource(R.string.inbox_title),
                                subtitle = headerSubtitle,
                                trailing = if (uiState.visibleCount > 0 || uiState.unreadCount > 0) {
                                    {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            if (uiState.visibleCount > 0) {
                                                TextButton(
                                                    onClick = { viewModel.enterSelectionMode() },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.inbox_action_select),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            if (uiState.unreadCount > 0) {
                                                TextButton(
                                                    onClick = viewModel::markAllRead,
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.inbox_action_mark_all_read),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }

                    InboxFilterSegmentedBar(
                        selectedFilter = uiState.selectedFilter,
                        onSelectFilter = { filter ->
                            if (filter != uiState.selectedFilter && hapticFeedbackEnabled) {
                                haptics.segmentTick()
                            }
                            viewModel.selectFilter(filter)
                        },
                        showFilterToggle = showFilterToggleInBar,
                        isFilterExpanded = showSecondaryFilterRow,
                        hasActiveSecondaryFilters = uiState.hasSecondaryFilters,
                        onToggleFilter = { showSecondaryFilters = !showSecondaryFilters },
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    if (showSecondaryFilterRow) {
                        InboxSecondaryFilterRow(
                            availableRepos = uiState.availableRepos,
                            selectedRepo = uiState.selectedRepo,
                            selectedReason = uiState.selectedReason,
                            onSelectRepo = viewModel::selectRepoFilter,
                            onSelectReason = viewModel::selectReasonFilter,
                            onClearFilters = viewModel::clearSecondaryFilters,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }

            LitHubPullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val directSectionTitle = stringResource(R.string.inbox_section_direct)
                val otherUpdatesSectionTitle = stringResource(R.string.inbox_section_other_updates)
                val newSectionTitle = stringResource(
                    if (uiState.selectedFilter == InboxFilter.SAVED) R.string.inbox_section_saved_unread else R.string.inbox_section_new,
                )
                val earlierSectionTitle = when (uiState.selectedFilter) {
                    InboxFilter.DONE -> stringResource(R.string.inbox_section_done)
                    InboxFilter.SAVED -> stringResource(R.string.inbox_section_saved_device)
                    else -> stringResource(R.string.inbox_section_earlier)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = listBottomPadding,
                    ),
                ) {

                if (uiState.selectedFilter == InboxFilter.SAVED) {
                    item(key = "inbox-local-saved-notice", contentType = "notice") {
                        LocalSavedNoticeBanner(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp),
                        )
                    }
                }

                val inboxError = uiState.error
                if (inboxError != null) {
                    item(key = "inbox-error-banner", contentType = "banner") {
                        LitHubGroupedCard(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.inbox_sync_error_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = LitHubTheme.extendedColors.coral,
                                    )
                                    Text(
                                        text = inboxError.asString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = viewModel::refresh) {
                                    Text(stringResource(R.string.inbox_action_retry))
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
                                .padding(top = 12.dp)
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                        )
                    }
                } else if (uiState.isEmpty) {
                    item(key = "inbox-empty-state", contentType = "empty") {
                        InboxAllClearState(
                            selectedFilter = uiState.selectedFilter,
                            hasSecondaryFilters = uiState.hasSecondaryFilters,
                            hasOtherNotifications = uiState.totalActiveCount > 0,
                            onClearSecondaryFilters = viewModel::clearSecondaryFilters,
                            onShowAll = viewModel::clearAllFilters,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 16.dp)
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                ),
                        )
                    }
                } else if (isFocusPartitionActive && focusPartition != null) {
                    val (directImmutable, otherImmutable) = focusPartition

                    if (directImmutable.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-direct",
                            title = directSectionTitle,
                            notifications = directImmutable,
                            hideUnreadCount = zenMode.isHideSocialMetricsActive,
                            isMinimalistUi = zenMode.isMinimalistUiActive,
                            isSelectionMode = uiState.isSelectionMode,
                            selectedIds = uiState.selectedIds,
                            onClick = openNotification,
                            onLongClick = { item ->
                                if (hapticFeedbackEnabled) {
                                    haptics.gestureActivate()
                                }
                                viewModel.enterSelectionMode(item.id)
                            },
                            onMarkRead = { viewModel.markRead(it.id) },
                            onMarkUnread = { viewModel.markUnread(it.id) },
                            onMarkDone = viewModel::requestMarkDone,
                            onMute = viewModel::muteThread,
                            onUnsubscribe = viewModel::requestUnsubscribe,
                            onToggleSaved = { item ->
                                if (hapticFeedbackEnabled) {
                                    if (item.isSaved) haptics.toggleOff() else haptics.toggleOn()
                                }
                                viewModel.toggleSaved(item.id)
                            },
                            onEnterSelection = { viewModel.enterSelectionMode(it.id) },
                        )
                    } else if (otherImmutable.isNotEmpty()) {
                        item(key = "inbox-direct-all-clear", contentType = "focus-all-clear") {
                            LitHubGroupedCard(
                                modifier = Modifier
                                    .padding(top = 14.dp)
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                    ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.inbox_direct_all_clear),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (otherImmutable.isNotEmpty()) {
                        item(key = "inbox-other-updates-disclosure", contentType = "zen-disclosure") {
                            LitHubZenDisclosureRow(
                                label = stringResource(R.string.inbox_other_updates),
                                expanded = otherUpdatesExpanded,
                                onToggle = { otherUpdatesExpanded = !otherUpdatesExpanded },
                                countText = "${otherImmutable.size}",
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                                    ),
                            )
                        }
                        if (otherUpdatesExpanded) {
                            notificationGroupSection(
                                sectionKey = "inbox-other",
                                title = otherUpdatesSectionTitle,
                                notifications = otherImmutable,
                                hideUnreadCount = zenMode.isHideSocialMetricsActive,
                                isMinimalistUi = zenMode.isMinimalistUiActive,
                                isSelectionMode = uiState.isSelectionMode,
                                selectedIds = uiState.selectedIds,
                                onClick = openNotification,
                                onLongClick = { item ->
                                    if (hapticFeedbackEnabled) {
                                        haptics.gestureActivate()
                                    }
                                    viewModel.enterSelectionMode(item.id)
                                },
                                onMarkRead = { viewModel.markRead(it.id) },
                                onMarkUnread = { viewModel.markUnread(it.id) },
                                onMarkDone = viewModel::requestMarkDone,
                                onMute = viewModel::muteThread,
                                onUnsubscribe = viewModel::requestUnsubscribe,
                                onToggleSaved = { item ->
                                    if (hapticFeedbackEnabled) {
                                        if (item.isSaved) haptics.toggleOff() else haptics.toggleOn()
                                    }
                                    viewModel.toggleSaved(item.id)
                                },
                                onEnterSelection = { viewModel.enterSelectionMode(it.id) },
                            )
                        }
                    }
                } else {
                    if (uiState.newNotifications.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-new",
                            title = newSectionTitle,
                            notifications = uiState.newNotifications,
                            hideUnreadCount = zenMode.isHideSocialMetricsActive,
                            isMinimalistUi = zenMode.isMinimalistUiActive,
                            isSelectionMode = uiState.isSelectionMode,
                            selectedIds = uiState.selectedIds,
                            onClick = openNotification,
                            onLongClick = { item ->
                                if (hapticFeedbackEnabled) {
                                    haptics.gestureActivate()
                                }
                                viewModel.enterSelectionMode(item.id)
                            },
                            onMarkRead = { viewModel.markRead(it.id) },
                            onMarkUnread = { viewModel.markUnread(it.id) },
                            onMarkDone = viewModel::requestMarkDone,
                            onMute = viewModel::muteThread,
                            onUnsubscribe = viewModel::requestUnsubscribe,
                            onToggleSaved = { item ->
                                if (hapticFeedbackEnabled) {
                                    if (item.isSaved) haptics.toggleOff() else haptics.toggleOn()
                                }
                                viewModel.toggleSaved(item.id)
                            },
                            onEnterSelection = { viewModel.enterSelectionMode(it.id) },
                        )
                    }

                    if (uiState.earlierNotifications.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-earlier",
                            title = earlierSectionTitle,
                            notifications = uiState.earlierNotifications,
                            hideUnreadCount = zenMode.isHideSocialMetricsActive,
                            isMinimalistUi = zenMode.isMinimalistUiActive,
                            isSelectionMode = uiState.isSelectionMode,
                            selectedIds = uiState.selectedIds,
                            onClick = openNotification,
                            onLongClick = { item ->
                                if (hapticFeedbackEnabled) {
                                    haptics.gestureActivate()
                                }
                                viewModel.enterSelectionMode(item.id)
                            },
                            onMarkRead = { viewModel.markRead(it.id) },
                            onMarkUnread = { viewModel.markUnread(it.id) },
                            onMarkDone = viewModel::requestMarkDone,
                            onMute = viewModel::muteThread,
                            onUnsubscribe = viewModel::requestUnsubscribe,
                            onToggleSaved = { item ->
                                if (hapticFeedbackEnabled) {
                                    if (item.isSaved) haptics.toggleOff() else haptics.toggleOn()
                                }
                                viewModel.toggleSaved(item.id)
                            },
                            onEnterSelection = { viewModel.enterSelectionMode(it.id) },
                        )
                    }
                }
            }
        }
        }

        AnimatedVisibility(
            visible = uiState.isSelectionMode,
            enter = LitHubMotion.bottomBarEnter(),
            exit = LitHubMotion.bottomBarExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            InboxBatchActionBar(
                selectedCount = uiState.selectedCount,
                isBusy = uiState.isBatchActionInProgress,
                allSelectedRead = uiState.allSelectedRead,
                onMarkRead = viewModel::batchMarkRead,
                onMarkUnread = viewModel::batchMarkUnread,
                onMarkDone = viewModel::batchMarkDone,
                onToggleSaved = viewModel::batchToggleSaved,
                onUnsubscribe = viewModel::batchUnsubscribe,
            )
        }

        AnimatedVisibility(
            visible = uiState.pendingBatch != null,
            enter = LitHubMotion.bottomBarEnter(),
            exit = LitHubMotion.bottomBarExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (uiState.isSelectionMode) 88.dp else 14.dp,
                ),
        ) {
            displayedPendingBatch?.let { batch ->
                key(batch.batchId) {
                    InboxUndoBar(
                        batch = batch,
                        currentClockMs = viewModel::currentClockMs,
                        onUndo = {
                            if (hapticFeedbackEnabled) haptics.confirm()
                            viewModel.undoPendingBatch()
                        },
                        onDismiss = {
                            if (hapticFeedbackEnabled) haptics.segmentTick()
                            viewModel.commitPendingBatch()
                        },
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (uiState.isSelectionMode) 88.dp else 14.dp,
                ),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxUndoBar(
    batch: PendingInboxBatch,
    currentClockMs: () -> Long,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LitHubTheme.extendedColors
    val containerColor = litHubFloatingBarContainerColor()
    val borderColor = extended.cardBorder
    val contentColor = colorScheme.onSurface
    val undoAccentColor = colorScheme.primary

    val (icon, accentColor, message) = when (batch.type) {
        PendingInboxActionType.DONE -> Triple(
            LitHubIcons.Check,
            extended.emerald,
            if (batch.count == 1) stringResource(R.string.inbox_undo_marked_done_one) else stringResource(R.string.inbox_undo_marked_done_many, batch.count),
        )
        PendingInboxActionType.MUTE -> Triple(
            LitHubIcons.NotificationsOff,
            extended.amber,
            if (batch.count == 1) stringResource(R.string.inbox_undo_muted_one) else stringResource(R.string.inbox_undo_muted_many, batch.count),
        )
        PendingInboxActionType.UNSUBSCRIBE -> Triple(
            LitHubIcons.VisibilityOff,
            extended.coral,
            if (batch.count == 1) {
                stringResource(R.string.inbox_undo_unsubscribed_one)
            } else {
                stringResource(R.string.inbox_undo_unsubscribed_many, batch.count)
            },
        )
    }

    val progress = remember(batch.batchId) { Animatable(1f) }
    LaunchedEffect(batch.batchId, batch.deadlineMs) {
        val totalMs = batch.totalDurationMs.coerceAtLeast(1L)
        val remainingMs = (batch.deadlineMs - currentClockMs()).coerceAtLeast(0L)
        val startFraction = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        progress.snapTo(startFraction)
        if (remainingMs > 0L) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = remainingMs.toInt(),
                    easing = LinearEasing,
                ),
            )
        }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.3f },
    )

    SwipeToDismissBox(
        state = dismissState,
        onDismiss = { direction ->
            if (direction != SwipeToDismissBoxValue.Settled) {
                onDismiss()
            }
        },
        backgroundContent = { Box(modifier = Modifier.fillMaxSize()) },
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = LitHubCodeShape,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(0.5.dp, borderColor),
            shadowElevation = if (extended.isDark) 0.dp else 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val trackColor = contentColor.copy(alpha = 0.12f)
                    val arcColor = accentColor.copy(alpha = 0.85f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 1.5.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcTopLeft = Offset(inset, inset)
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = stroke,
                        )
                        drawArc(
                            color = arcColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress.value.coerceIn(0f, 1f),
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = stroke,
                        )
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp),
                    )
                }

                AnimatedContent(
                    targetState = message,
                    transitionSpec = {
                        fadeIn(LitHubMotion.FastFloatEffectsSpec) togetherWith
                            fadeOut(LitHubMotion.ExitFloatEffectsSpec)
                    },
                    modifier = Modifier.weight(1f),
                    label = "undoBatchMessage",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = onUndo,
                    shape = LitHubControlShape,
                    color = Color.Transparent,
                    contentColor = undoAccentColor,
                ) {
                    Text(
                        text = stringResource(R.string.inbox_action_undo),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = undoAccentColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun InboxSelectionHeader(
    selectedCount: Int,
    visibleCount: Int,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
) {
    val allSelected = visibleCount > 0 && selectedCount >= visibleCount
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClearSelection) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = stringResource(R.string.inbox_exit_selection_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (selectedCount == 0) stringResource(R.string.inbox_select_notifications) else stringResource(R.string.inbox_selected_count, selectedCount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (visibleCount > 0) {
                TextButton(
                    onClick = if (allSelected) onClearSelection else onSelectAll,
                ) {
                    Text(
                        text = stringResource(if (allSelected) R.string.inbox_action_clear else R.string.inbox_action_select_all),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxFilterSegmentedBar(
    selectedFilter: InboxFilter,
    onSelectFilter: (InboxFilter) -> Unit,
    showFilterToggle: Boolean = false,
    isFilterExpanded: Boolean = false,
    hasActiveSecondaryFilters: Boolean = false,
    onToggleFilter: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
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
                        animationSpec = LitHubMotion.ColorSpec,
                        label = "filterTextColor",
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = if (selected) primaryColor else Color.Transparent,
                        animationSpec = LitHubMotion.ColorSpec,
                        label = "filterIndicatorColor",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(IntrinsicSize.Max)
                            .clickable { onSelectFilter(filter) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.localizedLabel(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = textColor,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(indicatorColor, RoundedCornerShape(0.dp)),
                        )
                    }
                }
            }
            if (showFilterToggle) {
                val active = isFilterExpanded || hasActiveSecondaryFilters
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(
                            if (active) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .clickable(onClick = onToggleFilter)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.inbox_filter_label),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (active) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxSecondaryFilterRow(
    availableRepos: ImmutableList<String>,
    selectedRepo: String?,
    selectedReason: NotificationReason?,
    onSelectRepo: (String?) -> Unit,
    onSelectReason: (NotificationReason?) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var repoMenuExpanded by remember { mutableStateOf(false) }
    var reasonMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (availableRepos.isNotEmpty() || selectedRepo != null) {
            Box {
                LitHubFilterChip(
                    selected = selectedRepo != null,
                    onClick = { repoMenuExpanded = true },
                    label = {
                        Text(
                            text = selectedRepo?.substringAfter('/') ?: stringResource(R.string.inbox_filter_repository),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 160.dp),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = LitHubIcons.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
                LitHubDropdownMenu(
                    expanded = repoMenuExpanded,
                    onDismissRequest = { repoMenuExpanded = false },
                ) {
                    LitHubDropdownMenuItem(
                        text = stringResource(R.string.inbox_filter_all_repositories),
                        onClick = {
                            repoMenuExpanded = false
                            onSelectRepo(null)
                        },
                        trailingIcon = if (selectedRepo == null) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                    availableRepos.forEach { repo ->
                        LitHubDropdownMenuItem(
                            text = repo,
                            onClick = {
                                repoMenuExpanded = false
                                onSelectRepo(repo)
                            },
                            trailingIcon = if (selectedRepo == repo) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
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

        Box {
            LitHubFilterChip(
                selected = selectedReason != null,
                onClick = { reasonMenuExpanded = true },
                label = {
                    Text(
                        text = selectedReason?.localizedFilterLabel() ?: stringResource(R.string.inbox_filter_reason),
                        maxLines = 1,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            LitHubDropdownMenu(
                expanded = reasonMenuExpanded,
                onDismissRequest = { reasonMenuExpanded = false },
            ) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.inbox_filter_all_reasons),
                    onClick = {
                        reasonMenuExpanded = false
                        onSelectReason(null)
                    },
                    trailingIcon = if (selectedReason == null) {
                        {
                            Icon(
                                imageVector = LitHubIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
                NotificationReason.entries.forEach { reason ->
                    LitHubDropdownMenuItem(
                        text = reason.localizedFilterLabel(),
                        onClick = {
                            reasonMenuExpanded = false
                            onSelectReason(reason)
                        },
                        trailingIcon = if (selectedReason == reason) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        if (selectedRepo != null || selectedReason != null) {
            LitHubFilterChip(
                selected = false,
                onClick = onClearFilters,
                label = { Text(stringResource(R.string.inbox_action_clear)) },
                leadingIcon = {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun LocalSavedNoticeBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(0.dp),
        color = LitHubTheme.extendedColors.codeWell,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = InboxBookmarkFilledIcon,
                contentDescription = null,
                tint = LitHubTheme.extendedColors.amber,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.inbox_saved_local_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun LazyListScope.notificationGroupSection(
    sectionKey: String,
    title: String,
    notifications: ImmutableList<NotificationItem>,
    hideUnreadCount: Boolean = false,
    isMinimalistUi: Boolean = false,
    isSelectionMode: Boolean,
    selectedIds: ImmutableSet<String>,
    onClick: (NotificationItem) -> Unit,
    onLongClick: (NotificationItem) -> Unit,
    onMarkRead: (NotificationItem) -> Unit,
    onMarkUnread: (NotificationItem) -> Unit,
    onMarkDone: (NotificationItem) -> Unit,
    onMute: (NotificationItem) -> Unit,
    onUnsubscribe: (NotificationItem) -> Unit,
    onToggleSaved: (NotificationItem) -> Unit,
    onEnterSelection: (NotificationItem) -> Unit,
) {
    val sectionUnread = notifications.count { it.isUnread }

    item(key = "$sectionKey-header", contentType = "section-header") {
        LitHubSectionHeader(
            title = title,
            modifier = Modifier
                .padding(top = 14.dp, bottom = 2.dp)
                .animateItem(
                    fadeInSpec = null,
                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                ),
            trailing = if (sectionUnread > 0 && !hideUnreadCount) {
                {
                    Text(
                        text = stringResource(R.string.inbox_subtitle_unread_count, sectionUnread),
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                null
            },
        )
    }

    itemsIndexed(
        items = notifications,
        key = { _, item -> "$sectionKey-${item.id}" },
        contentType = { _, _ -> "notification-row" },
    ) { index, item ->
        val onItemClick = remember(item, onClick) { { onClick(item) } }
        val onItemLongClick = remember(item, onLongClick) { { onLongClick(item) } }
        val onItemMarkRead = remember(item, onMarkRead) { { onMarkRead(item) } }
        val onItemMarkUnread = remember(item, onMarkUnread) { { onMarkUnread(item) } }
        val onItemSwipeDone = remember(item, onMarkDone) { { onMarkDone(item) } }
        val onItemSwipeMute = remember(item, onMute) { { onMute(item) } }
        val onItemUnsubscribe = remember(item, onUnsubscribe) { { onUnsubscribe(item) } }
        val onItemToggleSaved = remember(item, onToggleSaved) { { onToggleSaved(item) } }
        val onItemEnterSelection = remember(item, onEnterSelection) { { onEnterSelection(item) } }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateItem(
                    fadeInSpec = null,
                    placementSpec = LitHubMotion.ListItemPlacementSpec,
                    fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                ),
        ) {
            SwipeableNotificationRow(
                item = item,
                isMinimalistUi = isMinimalistUi,
                isSelectionMode = isSelectionMode,
                isSelected = item.id in selectedIds,
                onClick = onItemClick,
                onLongClick = onItemLongClick,
                onMarkRead = onItemMarkRead,
                onMarkUnread = onItemMarkUnread,
                onSwipeDone = onItemSwipeDone,
                onSwipeMute = onItemSwipeMute,
                onUnsubscribe = onItemUnsubscribe,
                onToggleSaved = onItemToggleSaved,
                onEnterSelection = onItemEnterSelection,
            )
            if (index < notifications.lastIndex) {
                LitHubHairlineDivider(startIndent = 50.dp, endIndent = 16.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNotificationRow(
    item: NotificationItem,
    isMinimalistUi: Boolean = false,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMarkRead: () -> Unit,
    onMarkUnread: () -> Unit,
    onSwipeDone: () -> Unit,
    onSwipeMute: () -> Unit,
    onUnsubscribe: () -> Unit,
    onToggleSaved: () -> Unit,
    onEnterSelection: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val swipeEnabled = !isSelectionMode && !item.isDone
    var hasTriggeredDismiss by remember(item.id) { mutableStateOf(false) }
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.35f },
    )

    LaunchedEffect(item.id) {
        hasTriggeredDismiss = false
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }

    val isThresholdReached = swipeEnabled && dismissState.targetValue != SwipeToDismissBoxValue.Settled
    LaunchedEffect(isThresholdReached) {
        if (isThresholdReached && !hasTriggeredDismiss && hapticFeedbackEnabled) {
            haptics.gestureActivate()
        }
    }

    val actionScale by animateFloatAsState(
        targetValue = if (isThresholdReached) 1.15f else 0.94f,
        animationSpec = LitHubMotion.FastFloatSpatialSpec,
        label = "swipeActionScale",
    )
    val actionAlpha by animateFloatAsState(
        targetValue = if (isThresholdReached) 1f else 0.65f,
        animationSpec = LitHubMotion.FastFloatEffectsSpec,
        label = "swipeActionAlpha",
    )
    val neutralSwipeBg = MaterialTheme.colorScheme.surfaceContainerHigh

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = swipeEnabled,
        enableDismissFromEndToStart = swipeEnabled,
        onDismiss = { direction ->
            if (!swipeEnabled || hasTriggeredDismiss) return@SwipeToDismissBox
            when (direction) {
                SwipeToDismissBoxValue.EndToStart -> {
                    hasTriggeredDismiss = true
                    onSwipeDone()
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    hasTriggeredDismiss = true
                    onSwipeMute()
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
        backgroundContent = {
            val muteBg by animateColorAsState(
                targetValue = if (isThresholdReached) extended.amberContainer else neutralSwipeBg,
                animationSpec = LitHubMotion.ColorSpec,
                label = "swipeMuteBg",
            )
            val doneBg by animateColorAsState(
                targetValue = if (isThresholdReached) extended.emeraldContainer else neutralSwipeBg,
                animationSpec = LitHubMotion.ColorSpec,
                label = "swipeDoneBg",
            )
            when (dismissState.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(muteBg)
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.NotificationsOff,
                            contentDescription = stringResource(R.string.inbox_mute_thread_cd),
                            tint = extended.amber,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    scaleX = actionScale
                                    scaleY = actionScale
                                }
                                .alpha(actionAlpha),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.inbox_action_mute),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = extended.amber,
                            modifier = Modifier.alpha(actionAlpha),
                        )
                    }
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(doneBg)
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.inbox_action_done),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = extended.emerald,
                            modifier = Modifier.alpha(actionAlpha),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = LitHubIcons.Check,
                            contentDescription = stringResource(R.string.inbox_mark_done_cd),
                            tint = extended.emerald,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    scaleX = actionScale
                                    scaleY = actionScale
                                }
                                .alpha(actionAlpha),
                        )
                    }
                }
                SwipeToDismissBoxValue.Settled -> {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        },
    ) {
        NotificationRowContent(
            item = item,
            isMinimalistUi = isMinimalistUi,
            isSelectionMode = isSelectionMode,
            isSelected = isSelected,
            onClick = onClick,
            onLongClick = onLongClick,
            onMarkRead = onMarkRead,
            onMarkUnread = onMarkUnread,
            onMarkDone = onSwipeDone,
            onMute = onSwipeMute,
            onUnsubscribe = onUnsubscribe,
            onToggleSaved = onToggleSaved,
            onEnterSelection = onEnterSelection,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationRowContent(
    item: NotificationItem,
    isMinimalistUi: Boolean = false,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMarkRead: () -> Unit,
    onMarkUnread: () -> Unit,
    onMarkDone: () -> Unit,
    onMute: () -> Unit,
    onUnsubscribe: () -> Unit,
    onToggleSaved: () -> Unit,
    onEnterSelection: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isRelease = item.subjectType.equals("Release", ignoreCase = true)
    val isDiscussion = item.subjectType.equals("Discussion", ignoreCase = true)
    var menuExpanded by remember { mutableStateOf(false) }

    val (statusIcon, iconTint) = when {
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.STATE_CHANGE ->
            LitHubIcons.GitMerge to extended.purple
        item.subjectType.equals("PullRequest", ignoreCase = true) &&
            item.reason == NotificationReason.REVIEW_REQUESTED ->
            LitHubIcons.GitPullRequest to MaterialTheme.colorScheme.primary
        item.subjectType.equals("PullRequest", ignoreCase = true) ->
            LitHubIcons.GitPullRequest to extended.emerald
        item.subjectType.equals("Issue", ignoreCase = true) ->
            LitHubIcons.IssueOpened to extended.emerald
        isRelease ->
            LitHubIcons.LocalOffer to MaterialTheme.colorScheme.primary
        isDiscussion ->
            LitHubIcons.ChatBubbleOutline to extended.purple
        item.subjectType.equals("CheckSuite", ignoreCase = true) ->
            LitHubIcons.CheckCircleOutline to extended.emerald
        else ->
            LitHubIcons.NotificationsNone to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val compactTime = rememberFormattedRelativeTime(
        raw = item.updatedAtRelative,
        style = RelativeTimeStyle.COMPACT,
    )

    val reasonLabel = reasonDisplayLabel(item.reason, item.subjectType)
    val subtitle = remember(item.repoFullName, item.subjectType, item.subjectNumber, reasonLabel, isMinimalistUi) {
        val numberPart = if (!isMinimalistUi && !isRelease && item.subjectNumber != null) "#${item.subjectNumber}" else null
        listOfNotNull(
            item.repoFullName.takeIf { it.isNotBlank() },
            numberPart,
            reasonLabel,
        ).joinToString(" · ")
    }

    val rowBackground = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        extended.cardSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (isSelectionMode) {
            Icon(
                imageVector = if (isSelected) LitHubIcons.CheckBox else LitHubIcons.CheckBoxOutlineBlank,
                contentDescription = stringResource(if (isSelected) R.string.inbox_selected_cd else R.string.inbox_not_selected_cd),
                tint = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
        } else {
            Icon(
                imageVector = statusIcon,
                contentDescription = item.subjectType,
                tint = if (item.isUnread) iconTint else iconTint.copy(alpha = 0.65f),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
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
            )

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

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 8.dp),
            ) {
                if (compactTime.isNotBlank()) {
                    Text(
                        text = compactTime,
                        style = LitHubMetaTextStyle,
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
                    enter = fadeIn(LitHubMotion.FastFloatEffectsSpec) + scaleIn(animationSpec = LitHubMotion.FastFloatSpatialSpec),
                    exit = fadeOut(LitHubMotion.ExitFloatEffectsSpec) + scaleOut(animationSpec = LitHubMotion.FastFloatSpatialSpec),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }

            if (!isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onToggleSaved,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (item.isSaved) InboxBookmarkFilledIcon else InboxBookmarkOutlineIcon,
                            contentDescription = if (item.isSaved) {
                                stringResource(R.string.inbox_remove_local_save_cd)
                            } else {
                                stringResource(R.string.inbox_save_device_cd)
                            },
                            tint = if (item.isSaved) {
                                extended.amber
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.MoreVert,
                                contentDescription = stringResource(R.string.inbox_more_actions_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        LitHubDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            if (item.isUnread) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_menu_mark_read),
                                    leadingIcon = LitHubIcons.DoneAll,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkRead()
                                    },
                                )
                            } else {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_menu_mark_unread),
                                    leadingIcon = LitHubIcons.NotificationsNone,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkUnread()
                                    },
                                )
                            }
                            if (!item.isDone) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_menu_mark_done),
                                    leadingIcon = LitHubIcons.Check,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkDone()
                                    },
                                )
                            }
                            LitHubDropdownMenuItem(
                                text = stringResource(if (item.isSaved) R.string.inbox_menu_remove_save else R.string.inbox_menu_save),
                                leadingIcon = if (item.isSaved) {
                                    InboxBookmarkFilledIcon
                                } else {
                                    InboxBookmarkOutlineIcon
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleSaved()
                                },
                            )
                            if (!item.isDone) {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_menu_mute_thread),
                                    leadingIcon = LitHubIcons.NotificationsOff,
                                    onClick = {
                                        menuExpanded = false
                                        onMute()
                                    },
                                )
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_menu_unsubscribe),
                                    leadingIcon = LitHubIcons.VisibilityOff,
                                    onClick = {
                                        menuExpanded = false
                                        onUnsubscribe()
                                    },
                                )
                            }
                            LitHubDropdownMenuItem(
                                text = stringResource(R.string.inbox_action_select),
                                leadingIcon = LitHubIcons.CheckBoxOutlineBlank,
                                onClick = {
                                    menuExpanded = false
                                    onEnterSelection()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxBatchActionBar(
    selectedCount: Int,
    isBusy: Boolean,
    allSelectedRead: Boolean,
    onMarkRead: () -> Unit,
    onMarkUnread: () -> Unit,
    onMarkDone: () -> Unit,
    onToggleSaved: () -> Unit,
    onUnsubscribe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionsEnabled = selectedCount > 0 && !isBusy
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = litHubOverlayContainerColor(),
        border = if (extended.isDark) BorderStroke(0.5.dp, extended.hairline) else null,
        tonalElevation = 0.dp,
        shadowElevation = if (extended.isDark) 0.dp else 4.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BatchActionItem(
                    icon = if (allSelectedRead) LitHubIcons.NotificationsNone else LitHubIcons.DoneAll,
                    label = stringResource(if (allSelectedRead) R.string.inbox_batch_unread else R.string.inbox_batch_read),
                    enabled = actionsEnabled,
                    onClick = if (allSelectedRead) onMarkUnread else onMarkRead,
                )
                BatchActionItem(
                    icon = LitHubIcons.Check,
                    label = stringResource(R.string.inbox_action_done),
                    enabled = actionsEnabled,
                    onClick = onMarkDone,
                )
                BatchActionItem(
                    icon = InboxBookmarkFilledIcon,
                    label = stringResource(R.string.inbox_batch_save),
                    enabled = actionsEnabled,
                    onClick = onToggleSaved,
                )
                BatchActionItem(
                    icon = LitHubIcons.VisibilityOff,
                    label = stringResource(R.string.inbox_batch_unsubscribe),
                    enabled = actionsEnabled,
                    onClick = onUnsubscribe,
                )
            }
        }
    }
}

@Composable
private fun BatchActionItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(0.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun InboxAllClearState(
    selectedFilter: InboxFilter,
    hasSecondaryFilters: Boolean,
    hasOtherNotifications: Boolean,
    onClearSecondaryFilters: () -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val (headline, subtitle) = when {
        hasSecondaryFilters -> stringResource(R.string.inbox_empty_matching_title) to
            stringResource(R.string.inbox_empty_matching_subtitle)
        selectedFilter == InboxFilter.ALL -> stringResource(R.string.inbox_empty_all_clear_title) to
            stringResource(R.string.inbox_empty_all_subtitle)
        selectedFilter == InboxFilter.REVIEW -> stringResource(R.string.inbox_empty_all_clear_title) to
            stringResource(R.string.inbox_empty_review_subtitle)
        selectedFilter == InboxFilter.MENTIONS -> stringResource(R.string.inbox_empty_all_clear_title) to
            stringResource(R.string.inbox_empty_mentions_subtitle)
        selectedFilter == InboxFilter.ASSIGNED -> stringResource(R.string.inbox_empty_all_clear_title) to
            stringResource(R.string.inbox_empty_assigned_subtitle)
        selectedFilter == InboxFilter.SAVED -> stringResource(R.string.inbox_empty_saved_title) to
            stringResource(R.string.inbox_empty_saved_subtitle)
        else -> stringResource(R.string.inbox_empty_done_title) to
            stringResource(R.string.inbox_empty_done_subtitle)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (selectedFilter == InboxFilter.SAVED) {
                InboxBookmarkOutlineIcon
            } else {
                LitHubIcons.DoneAll
            },
            contentDescription = null,
            tint = if (selectedFilter == InboxFilter.SAVED) {
                extended.amber.copy(alpha = 0.85f)
            } else {
                extended.emerald.copy(alpha = 0.85f)
            },
            modifier = Modifier.size(28.dp),
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = headline,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (hasSecondaryFilters) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onClearSecondaryFilters) {
                Text(
                    text = stringResource(R.string.inbox_action_clear_filters),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (selectedFilter != InboxFilter.ALL && hasOtherNotifications) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onShowAll) {
                Text(
                    text = stringResource(R.string.inbox_action_show_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun InboxFilter.localizedLabel(): String = when (this) {
    InboxFilter.ALL -> stringResource(R.string.inbox_filter_all)
    InboxFilter.REVIEW -> stringResource(R.string.inbox_filter_review)
    InboxFilter.MENTIONS -> stringResource(R.string.inbox_filter_mentions)
    InboxFilter.ASSIGNED -> stringResource(R.string.inbox_filter_assigned)
    InboxFilter.SAVED -> stringResource(R.string.inbox_filter_saved)
    InboxFilter.DONE -> stringResource(R.string.inbox_filter_done)
}

@Composable
private fun reasonDisplayLabel(reason: NotificationReason, subjectType: String): String = when {
    subjectType.equals("Release", ignoreCase = true) -> stringResource(R.string.inbox_reason_new_release)
    else -> reason.localizedFilterLabel()
}

@Composable
private fun NotificationReason.localizedFilterLabel(): String = when (this) {
    NotificationReason.REVIEW_REQUESTED -> stringResource(R.string.inbox_reason_review_requested)
    NotificationReason.MENTION -> stringResource(R.string.inbox_reason_mentioned)
    NotificationReason.ASSIGN -> stringResource(R.string.inbox_reason_assigned)
    NotificationReason.COMMENT -> stringResource(R.string.inbox_reason_commented)
    NotificationReason.CI_ACTIVITY -> stringResource(R.string.inbox_reason_ci_activity)
    NotificationReason.STATE_CHANGE -> stringResource(R.string.inbox_reason_state_updated)
}

private val InboxBookmarkFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Inbox.BookmarkFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black)) {
        moveTo(17f, 3f)
        horizontalLineTo(7f)
        curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
        verticalLineToRelative(16f)
        lineToRelative(7f, -3f)
        lineToRelative(7f, 3f)
        verticalLineTo(5f)
        curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
        close()
    }.build()
}

private val InboxBookmarkOutlineIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Inbox.BookmarkOutline",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(fill = SolidColor(Color.Black)) {
        moveTo(17f, 3f)
        horizontalLineTo(7f)
        curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
        verticalLineToRelative(16f)
        lineToRelative(7f, -3f)
        lineToRelative(7f, 3f)
        verticalLineTo(5f)
        curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
        close()
        moveTo(17f, 18f)
        lineToRelative(-5f, -2.18f)
        lineTo(7f, 18f)
        verticalLineTo(5f)
        horizontalLineToRelative(10f)
        verticalLineToRelative(13f)
        close()
    }.build()
}
