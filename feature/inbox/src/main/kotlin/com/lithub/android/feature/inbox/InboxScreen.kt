package com.lithub.android.feature.inbox

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubSyncErrorBanner
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubFloatingBarContainerColor
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.LoadState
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
    var showMarkAllReadConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val showSearchBar = !uiState.isSelectionMode && (isSearchExpanded || uiState.hasSearchQuery)
    val isFocusPartitionActive = zenMode.isFocusFilteringActive &&
        uiState.selectedFilter == InboxFilter.ALL &&
        uiState.selectedReason == null &&
        !uiState.hasSearchQuery
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberLitHubHaptics()
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var displayedPendingBatch by remember { mutableStateOf<PendingInboxBatch?>(null) }
    if (uiState.pendingBatch != null) {
        displayedPendingBatch = uiState.pendingBatch
    }
    var hasNotificationPermission by remember(context) {
        mutableStateOf(areInboxNotificationsEnabled(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = areInboxNotificationsEnabled(context)
        if (granted) {
            if (hapticFeedbackEnabled) haptics.confirm()
            if (!hasNotificationPermission) {
                openInboxNotificationSettings(context)
            }
        } else {
            if (hapticFeedbackEnabled) haptics.reject()
        }
    }

    val onEnableNotifications: () -> Unit = {
        if (hapticFeedbackEnabled) haptics.confirm()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasRuntime = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasRuntime) {
                val activity = context.findActivity()
                val shouldShowRationale = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        activity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                if (hasRequestedNotificationOnce && !shouldShowRationale) {
                    openInboxNotificationSettings(context)
                } else {
                    hasRequestedNotificationOnce = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else if (!hasNotificationPermission) {
                openInboxNotificationSettings(context)
            }
        } else if (!hasNotificationPermission) {
            openInboxNotificationSettings(context)
        }
    }

    DisposableEffect(viewModel, context, lifecycleOwner) {
        viewModel.onScreenResumed()
        hasNotificationPermission = areInboxNotificationsEnabled(context)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onScreenResumed()
                    hasNotificationPermission = areInboxNotificationsEnabled(context)
                }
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

    LaunchedEffect(uiState.unreadCount) {
        if (uiState.unreadCount == 0) {
            showMarkAllReadConfirmDialog = false
        }
    }

    LaunchedEffect(uiState.pendingBatch != null) {
        if (uiState.pendingBatch != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    LaunchedEffect(uiState.snackbarMessage, uiState.snackbarActionLabel, uiState.snackbarEventId) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        val actionLabel = uiState.snackbarActionLabel
        try {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
            )
            if (result == SnackbarResult.ActionPerformed && actionLabel != null) {
                viewModel.onSnackbarAction()
            }
        } finally {
            viewModel.clearSnackbar()
        }
    }

    LitHubBackHandler(
        enabled = uiState.isSelectionMode,
        onBack = viewModel::clearSelection,
    )

    LitHubBackHandler(
        enabled = !uiState.isSelectionMode && showSearchBar,
        onBack = {
            viewModel.clearSearchQuery()
            isSearchExpanded = false
        },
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
            uiState.pendingBatch != null || uiState.snackbarMessage != null -> 84.dp
            else -> 24.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "inboxListBottomPadding",
    )

    val baseHeaderSubtitle = when (uiState.selectedFilter) {
        InboxFilter.SAVED -> if (zenMode.isHideSocialMetricsActive) {
            "Saved · This device"
        } else {
            "${uiState.savedCount} saved · This device"
        }
        InboxFilter.DONE -> if (zenMode.isHideSocialMetricsActive) {
            "Done"
        } else {
            "${uiState.doneCount} done"
        }
        else -> when {
            uiState.unreadCount > 0 && zenMode.isHideSocialMetricsActive -> "New items"
            uiState.unreadCount > 0 -> "${uiState.unreadCount} unread"
            else -> "All caught up"
        }
    }
    val headerSubtitle = if (isFocusPartitionActive) {
        "$baseHeaderSubtitle · Focus"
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

    InboxAutoPaginateEffect(
        listState = listState,
        visibleCount = uiState.visibleCount,
        hasMorePages = uiState.hasMorePages,
        isLoadingMore = uiState.isLoadingMore,
        isRefreshing = uiState.isRefreshing,
        loadMoreError = uiState.loadMoreError,
        onLoadMore = viewModel::loadMoreNotifications,
    )

    val showFilterToggleInBar = zenMode.isMinimalistUiActive
    val showSecondaryFilterRow = !zenMode.isMinimalistUiActive ||
        uiState.hasSecondaryFilters ||
        uiState.hasActiveFilters ||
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
                forceVisible = uiState.isSelectionMode || uiState.hasSecondaryFilters || showSearchBar,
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
                                title = "Inbox",
                                subtitle = headerSubtitle,
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        LitHubIconButton(
                                            onClick = {
                                                if (showSearchBar) {
                                                    viewModel.clearSearchQuery()
                                                    isSearchExpanded = false
                                                } else {
                                                    isSearchExpanded = true
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (showSearchBar) LitHubIcons.Close else LitHubIcons.Search,
                                                contentDescription = if (showSearchBar) "Close search" else "Search notifications",
                                                tint = if (showSearchBar || uiState.hasSearchQuery) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        if (uiState.visibleCount > 0) {
                                            TextButton(
                                                onClick = { viewModel.enterSelectionMode() },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    text = "Select",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (uiState.unreadCount > 0) {
                                                TextButton(
                                                    onClick = { showMarkAllReadConfirmDialog = true },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                ) {
                                                    Text(
                                                        text = "Mark all read",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        InboxSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::updateSearchQuery,
                            onClear = viewModel::clearSearchQuery,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 6.dp, bottom = 2.dp),
                        )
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
                            hasActiveFilters = uiState.hasActiveFilters,
                            onSelectRepo = viewModel::selectRepoFilter,
                            onSelectReason = viewModel::selectReasonFilter,
                            onClearAllFilters = {
                                viewModel.clearAllFilters()
                                isSearchExpanded = false
                            },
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = listBottomPadding,
                    ),
                ) {

                if (!hasNotificationPermission &&
                    !uiState.notificationPromptDismissed &&
                    !uiState.isSelectionMode
                ) {
                    item(key = "inbox-notification-prompt", contentType = "notification-prompt") {
                        InboxNotificationPromptBanner(
                            onEnable = onEnableNotifications,
                            onDismiss = {
                                if (hapticFeedbackEnabled) haptics.toggleOff()
                                viewModel.dismissNotificationPrompt()
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = null,
                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                            ),
                        )
                    }
                }

                if (uiState.selectedFilter == InboxFilter.SAVED) {
                    item(key = "inbox-local-saved-notice", contentType = "notice") {
                        LocalSavedNoticeBanner(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp),
                        )
                    }
                }

                val inboxSectionState = when (uiState.loadState) {
                    is LoadState.Loading -> LitHubLoadableSectionState.LOADING
                    is LoadState.Error -> LitHubLoadableSectionState.ERROR_EMPTY
                    LoadState.Empty -> LitHubLoadableSectionState.EMPTY
                    is LoadState.StaleContent -> LitHubLoadableSectionState.CONTENT_WITH_ERROR
                    is LoadState.Content -> LitHubLoadableSectionState.CONTENT
                }
                val inboxFullError = uiState.loadState as? LoadState.Error

                if (uiState.errorMessage != null && inboxFullError == null) {
                    item(key = "inbox-error-banner", contentType = "banner") {
                        LitHubInlineStatusPill(
                            message = "Could not refresh inbox · ${uiState.errorMessage}",
                            onRetry = viewModel::refresh,
                            modifier = Modifier.animateItem(
                                fadeInSpec = null,
                                placementSpec = LitHubMotion.ListItemPlacementSpec,
                                fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                            ),
                        )
                    }
                }

                when (inboxSectionState) {
                    LitHubLoadableSectionState.LOADING -> {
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
                    }
                    LitHubLoadableSectionState.ERROR_EMPTY -> {
                        item(key = "inbox-error-state", contentType = "error") {
                            LitHubErrorState(
                                title = "Could not load inbox",
                                message = inboxFullError?.message ?: uiState.errorMessage.orEmpty(),
                                retryLabel = "Retry",
                                onRetry = viewModel::refresh,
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
                    }

                    LitHubLoadableSectionState.EMPTY -> {
                        item(key = "inbox-empty-state", contentType = "empty") {
                            InboxAllClearState(
                                selectedFilter = uiState.selectedFilter,
                                searchQuery = uiState.searchQuery,
                                hasSecondaryFilters = uiState.hasSecondaryFilters,
                                hasActiveFilters = uiState.hasActiveFilters,
                                hasOtherNotifications = uiState.totalActiveCount > 0,
                                hasMorePages = uiState.hasMorePages,
                                isLoadingMore = uiState.isLoadingMore,
                                onClearAllFilters = {
                                    viewModel.clearAllFilters()
                                    isSearchExpanded = false
                                },
                                onLoadMore = viewModel::loadMoreNotifications,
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
                    }

                    LitHubLoadableSectionState.CONTENT,
                    LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                    -> {
                    if (isFocusPartitionActive && focusPartition != null) {
                    val (directImmutable, otherImmutable) = focusPartition

                    if (directImmutable.isNotEmpty()) {
                        notificationGroupSection(
                            sectionKey = "inbox-direct",
                            title = "DIRECT",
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
                            onMoveToInbox = { viewModel.moveToInbox(it.id) },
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
                                    text = "All clear on direct items",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (otherImmutable.isNotEmpty()) {
                        item(key = "inbox-other-updates-disclosure", contentType = "zen-disclosure") {
                            LitHubZenDisclosureRow(
                                label = "Other updates",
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
                                title = "OTHER UPDATES",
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
                                onMoveToInbox = { viewModel.moveToInbox(it.id) },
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
                            title = if (uiState.selectedFilter == InboxFilter.SAVED) "SAVED · UNREAD" else "NEW",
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
                            onMoveToInbox = { viewModel.moveToInbox(it.id) },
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
                        val earlierTitle = when (uiState.selectedFilter) {
                            InboxFilter.DONE -> "DONE"
                            InboxFilter.SAVED -> "SAVED (THIS DEVICE)"
                            else -> "EARLIER"
                        }
                        notificationGroupSection(
                            sectionKey = "inbox-earlier",
                            title = earlierTitle,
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
                            onMoveToInbox = { viewModel.moveToInbox(it.id) },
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

                if (!uiState.isLoading) {
                    inboxPaginationFooter(
                        isLoadingMore = uiState.isLoadingMore,
                        hasMorePages = uiState.hasMorePages,
                        hasLoadedAdditionalPage = uiState.hasLoadedAdditionalPage,
                        hasVisibleItems = uiState.visibleCount > 0,
                        loadMoreError = uiState.loadMoreError,
                        onRetry = viewModel::retryLoadMore,
                    )
                }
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

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            bottomClearance = if (uiState.isSelectionMode) 76.dp else 0.dp,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (showMarkAllReadConfirmDialog && uiState.unreadCount > 0) {
            val unreadCount = uiState.unreadCount
            val unreadLabel = if (unreadCount == 1) {
                "1 unread notification"
            } else {
                "$unreadCount unread notifications"
            }
            LitHubAlertDialog(
                onDismissRequest = { showMarkAllReadConfirmDialog = false },
                title = { Text("Mark all notifications read?") },
                text = {
                    Text(
                        "Mark $unreadLabel as read across your GitHub account? This action cannot be undone.",
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showMarkAllReadConfirmDialog = false
                            viewModel.markAllRead()
                        },
                    ) {
                        Text("Mark all read")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showMarkAllReadConfirmDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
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
            if (batch.count == 1) "Marked as done" else "Marked ${batch.count} done",
        )
        PendingInboxActionType.MUTE -> Triple(
            LitHubIcons.NotificationsOff,
            extended.amber,
            if (batch.count == 1) "Muted thread" else "Muted ${batch.count} threads",
        )
        PendingInboxActionType.UNSUBSCRIBE -> Triple(
            LitHubIcons.VisibilityOff,
            extended.coral,
            if (batch.count == 1) {
                "Unsubscribed from thread"
            } else {
                "Unsubscribed from ${batch.count} threads"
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
                        text = "Undo",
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
                        contentDescription = "Exit selection mode",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (selectedCount == 0) "Select notifications" else "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (visibleCount > 0) {
                TextButton(
                    onClick = if (allSelected) onClearSelection else onSelectAll,
                ) {
                    Text(
                        text = if (allSelected) "Clear" else "Select all",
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
                            text = filter.label,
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
                        text = "Filter",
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
    hasActiveFilters: Boolean,
    onSelectRepo: (String?) -> Unit,
    onSelectReason: (NotificationReason?) -> Unit,
    onClearAllFilters: () -> Unit,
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
                            text = selectedRepo?.substringAfter('/') ?: "Repository",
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
                        text = "All repositories",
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
                        text = selectedReason?.let(::reasonFilterLabel) ?: "Reason",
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
                    text = "All reasons",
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
                        text = reasonFilterLabel(reason),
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

        if (hasActiveFilters) {
            LitHubFilterChip(
                selected = false,
                onClick = onClearAllFilters,
                label = { Text("Clear all") },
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
private fun InboxSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (query.isEmpty()) {
            focusRequester.requestFocus()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubControlShape,
        color = extended.codeWell,
        border = BorderStroke(0.5.dp, extended.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search title, repo, author, or #number",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { keyboardController?.hide() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                LitHubIconButton(
                    onClick = onClear,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxAutoPaginateEffect(
    listState: LazyListState,
    visibleCount: Int,
    hasMorePages: Boolean,
    isLoadingMore: Boolean,
    isRefreshing: Boolean,
    loadMoreError: String?,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(
        listState,
        visibleCount,
        hasMorePages,
        isLoadingMore,
        isRefreshing,
        loadMoreError,
    ) {
        if (!hasMorePages || isLoadingMore || isRefreshing || loadMoreError != null || visibleCount == 0) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            totalItems > 0 && lastVisible >= (totalItems - 4).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }
}

private fun LazyListScope.inboxPaginationFooter(
    isLoadingMore: Boolean,
    hasMorePages: Boolean,
    hasLoadedAdditionalPage: Boolean,
    hasVisibleItems: Boolean,
    loadMoreError: String?,
    onRetry: () -> Unit,
) {
    val showEndOfList = !hasMorePages && hasLoadedAdditionalPage && hasVisibleItems
    if (!isLoadingMore && loadMoreError == null && !showEndOfList) {
        return
    }
    item(key = "inbox-pagination-footer", contentType = "pagination-footer") {
        val extended = LitHubTheme.extendedColors
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isLoadingMore -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Loading more notifications…",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.textTertiary,
                        )
                    }
                }
                loadMoreError != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = loadMoreError,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.coral,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            onClick = onRetry,
                            shape = LitHubControlShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.height(30.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                showEndOfList -> {
                    Text(
                        text = "You've reached the end of your inbox",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.textTertiary,
                    )
                }
            }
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
                text = "Saved (This device) — stored locally and not synced with GitHub.",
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
    onMoveToInbox: (NotificationItem) -> Unit,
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
                        text = "$sectionUnread unread",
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
        val onItemMoveToInbox = remember(item, onMoveToInbox) { { onMoveToInbox(item) } }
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
                onMoveToInbox = onItemMoveToInbox,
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
    onMoveToInbox: () -> Unit,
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
                            contentDescription = "Mute thread",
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
                            text = "Mute",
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
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = extended.emerald,
                            modifier = Modifier.alpha(actionAlpha),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = LitHubIcons.Check,
                            contentDescription = "Mark as done",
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
            onMoveToInbox = onMoveToInbox,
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
    onMoveToInbox: () -> Unit,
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

    val compactTime = remember(item.updatedAtRelative) {
        formatRelativeTime(item.updatedAtRelative).removeSuffix(" ago")
    }

    val subtitle = remember(item.repoFullName, item.subjectType, item.subjectNumber, item.reason, isMinimalistUi) {
        val numberPart = if (!isMinimalistUi && !isRelease && item.subjectNumber != null) "#${item.subjectNumber}" else null
        listOfNotNull(
            item.repoFullName.takeIf { it.isNotBlank() },
            numberPart,
            reasonDisplayLabel(item.reason, item.subjectType),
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
                contentDescription = if (isSelected) "Selected" else "Not selected",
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
                    horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                ) {
                    LitHubIconButton(
                        onClick = onToggleSaved,
                    ) {
                        Icon(
                            imageVector = if (item.isSaved) InboxBookmarkFilledIcon else InboxBookmarkOutlineIcon,
                            contentDescription = if (item.isSaved) {
                                "Remove local save"
                            } else {
                                "Save on this device"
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
                        LitHubIconButton(
                            onClick = { menuExpanded = true },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.MoreVert,
                                contentDescription = "More notification actions",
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
                                    text = "Mark as read",
                                    leadingIcon = LitHubIcons.DoneAll,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkRead()
                                    },
                                )
                            } else {
                                LitHubDropdownMenuItem(
                                    text = "Mark as unread",
                                    leadingIcon = LitHubIcons.NotificationsNone,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkUnread()
                                    },
                                )
                            }
                            if (!item.isDone) {
                                LitHubDropdownMenuItem(
                                    text = "Mark as done",
                                    leadingIcon = LitHubIcons.Check,
                                    onClick = {
                                        menuExpanded = false
                                        onMarkDone()
                                    },
                                )
                            } else {
                                LitHubDropdownMenuItem(
                                    text = "Move to inbox",
                                    leadingIcon = LitHubIcons.Inbox,
                                    onClick = {
                                        menuExpanded = false
                                        onMoveToInbox()
                                    },
                                )
                            }
                            LitHubDropdownMenuItem(
                                text = if (item.isSaved) "Remove save (This device)" else "Save (This device)",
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
                                    text = "Mute thread",
                                    leadingIcon = LitHubIcons.NotificationsOff,
                                    onClick = {
                                        menuExpanded = false
                                        onMute()
                                    },
                                )
                                LitHubDropdownMenuItem(
                                    text = "Unsubscribe from thread",
                                    leadingIcon = LitHubIcons.VisibilityOff,
                                    onClick = {
                                        menuExpanded = false
                                        onUnsubscribe()
                                    },
                                )
                            }
                            LitHubDropdownMenuItem(
                                text = "Select",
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
                    label = if (allSelectedRead) "Unread" else "Read",
                    enabled = actionsEnabled,
                    onClick = if (allSelectedRead) onMarkUnread else onMarkRead,
                )
                BatchActionItem(
                    icon = LitHubIcons.Check,
                    label = "Done",
                    enabled = actionsEnabled,
                    onClick = onMarkDone,
                )
                BatchActionItem(
                    icon = InboxBookmarkFilledIcon,
                    label = "Save",
                    enabled = actionsEnabled,
                    onClick = onToggleSaved,
                )
                BatchActionItem(
                    icon = LitHubIcons.VisibilityOff,
                    label = "Unsubscribe",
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
    searchQuery: String,
    hasSecondaryFilters: Boolean,
    hasActiveFilters: Boolean,
    hasOtherNotifications: Boolean,
    hasMorePages: Boolean,
    isLoadingMore: Boolean,
    onClearAllFilters: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val trimmedQuery = searchQuery.trim()
    val hasSearch = trimmedQuery.isNotEmpty()
    val (headline, subtitle) = when {
        hasSearch -> "No matching notifications" to
            "No loaded notifications match \"$trimmedQuery\"."
        hasSecondaryFilters -> "No matching notifications" to
            "No notifications match the active repository or reason filters."
        selectedFilter == InboxFilter.ALL -> "All clear" to
            "You're caught up on your GitHub notifications."
        selectedFilter == InboxFilter.UNREAD -> "All caught up" to
            "No unread notifications right now."
        selectedFilter == InboxFilter.REVIEW -> "All clear" to
            "No pull request reviews waiting for you right now."
        selectedFilter == InboxFilter.MENTIONS -> "All clear" to
            "No unread mentions or thread replies."
        selectedFilter == InboxFilter.ASSIGNED -> "All clear" to
            "No assigned issues or pull requests right now."
        selectedFilter == InboxFilter.SAVED -> "No saved notifications (This device)" to
            "Bookmark notifications to keep them here on this device. Saved items stay local and are not synced with GitHub."
        else -> "No completed notifications" to
            "Notifications you mark as done or unsubscribe from will appear here."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = when {
                hasSearch -> LitHubIcons.Search
                selectedFilter == InboxFilter.SAVED -> InboxBookmarkOutlineIcon
                else -> LitHubIcons.DoneAll
            },
            contentDescription = null,
            tint = when {
                hasSearch -> MaterialTheme.colorScheme.onSurfaceVariant
                selectedFilter == InboxFilter.SAVED -> extended.amber.copy(alpha = 0.85f)
                else -> extended.emerald.copy(alpha = 0.85f)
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

        if (hasSearch || hasSecondaryFilters) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onClearAllFilters) {
                Text(
                    text = if (hasSearch) "Clear search & filters" else "Clear filters",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (hasActiveFilters && hasOtherNotifications) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onClearAllFilters) {
                Text(
                    text = "Show all notifications",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (hasMorePages && !isLoadingMore && hasOtherNotifications && (hasActiveFilters || selectedFilter != InboxFilter.ALL)) {
            TextButton(onClick = onLoadMore) {
                Text(
                    text = "Load older notifications",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun reasonDisplayLabel(reason: NotificationReason, subjectType: String): String = when {
    subjectType.equals("Release", ignoreCase = true) -> "New release"
    else -> reasonFilterLabel(reason)
}

private fun reasonFilterLabel(reason: NotificationReason): String = when (reason) {
    NotificationReason.REVIEW_REQUESTED -> "Review requested"
    NotificationReason.MENTION -> "Mentioned you"
    NotificationReason.TEAM_MENTION -> "Team mentioned"
    NotificationReason.ASSIGN -> "Assigned"
    NotificationReason.APPROVAL_REQUESTED -> "Approval requested"
    NotificationReason.SECURITY_ALERT -> "Security alert"
    NotificationReason.COMMENT -> "Commented"
    NotificationReason.AUTHOR -> "Authored"
    NotificationReason.SUBSCRIBED -> "Subscribed"
    NotificationReason.CI_ACTIVITY -> "CI activity"
    NotificationReason.STATE_CHANGE -> "State updated"
    NotificationReason.MANUAL -> "Manual"
    NotificationReason.INVITATION -> "Invitation"
    NotificationReason.OTHER -> "Other"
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

@Composable
private fun InboxNotificationPromptBanner(
    onEnable: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = LitHubIcons.NotificationsNone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Turn on notifications",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Get alerts for mentions, PR reviews, and downloads",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = onEnable,
                        shape = RectangleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        shape = RectangleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Not now",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp)
    }
}

private fun areInboxNotificationsEnabled(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return false
    return nm.areNotificationsEnabled()
}

private fun openInboxNotificationSettings(context: Context): Boolean {
    val appNotificationIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    if (launchInboxSettingsIntent(context, appNotificationIntent)) return true
    val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    return launchInboxSettingsIntent(context, detailsIntent)
}

private fun launchInboxSettingsIntent(context: Context, intent: Intent): Boolean {
    return try {
        val targetIntent = if (context is Activity) {
            intent
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(targetIntent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

