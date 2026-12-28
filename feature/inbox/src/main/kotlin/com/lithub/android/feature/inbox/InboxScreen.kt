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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconActionButton
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubOfflineSyncBanner
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.RelativeTimeStyle
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubFloatingBarContainerColor
import com.lithub.android.core.designsystem.component.litHubOverlayContainerColor
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationCommentKind
import com.lithub.android.core.model.NotificationDestination
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import com.lithub.android.core.model.resolveNotificationDestination
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal fun dispatchPullRequestNotification(
    destination: NotificationDestination.PullRequest,
    onOpenPrComment: (repoFullName: String, number: Int, targetCommentId: Long?) -> Unit,
    onOpenPrReviewComment: (repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit,
) {
    val reviewCommentId = destination.targetCommentId?.takeIf { it > 0L }
    if (destination.commentKind == NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT && reviewCommentId != null) {
        onOpenPrReviewComment(destination.repoFullName, destination.number, reviewCommentId)
    } else {
        onOpenPrComment(destination.repoFullName, destination.number, destination.targetCommentId)
    }
}

@Composable
fun InboxScreen(
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenPrComment: (repoFullName: String, number: Int, targetCommentId: Long?) -> Unit = { repo, num, _ ->
        onOpenPr(repo, num)
    },
    onOpenPrReviewComment: (repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit =
        { repo, num, targetId ->
            onOpenPrComment(repo, num, targetId)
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
    onOpenWorkflowRun: (owner: String, repo: String, runId: Long) -> Unit = { owner, repo, _ ->
        onOpenActions(owner, repo)
    },
    onOpenDiscussion: (owner: String, repo: String, number: Int) -> Unit = { owner, repo, _ ->
        onOpenRepo(owner, repo)
    },
    onOpenUrl: (url: String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onIssueCommentClick: (owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit =
        { owner, repo, num, _ ->
            onIssueClick(owner, repo, num)
        },
    onOpenSyncSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    var otherUpdatesExpanded by rememberSaveable { mutableStateOf(false) }
    var showSecondaryFilters by rememberSaveable { mutableStateOf(false) }
    var showMarkAllReadConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showManageFiltersSheet by rememberSaveable { mutableStateOf(false) }
    var filterEditorDraft by remember { mutableStateOf<InboxFilterEditorDraft?>(null) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val showSearchBar = !uiState.isSelectionMode && (isSearchExpanded || uiState.hasSearchQuery)
    val isFocusPartitionActive =
        zenMode.isFocusFilteringActive &&
            uiState.selectedFilter == InboxFilter.ALL &&
            uiState.selectedReason == null &&
            !uiState.hasSearchQuery
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberLitHubHaptics()
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var displayedPendingBatch by remember { mutableStateOf<PendingInboxBatch?>(null) }
    if (uiState.pendingBatch != null) {
        displayedPendingBatch = uiState.pendingBatch
    }
    var hasNotificationPermission by remember(context) {
        mutableStateOf(areInboxNotificationsEnabled(context))
    }
    var hasRequestedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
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
            val hasRuntime =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!hasRuntime) {
                val activity = context.findActivity()
                val shouldShowRationale =
                    activity != null &&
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
        val observer =
            LifecycleEventObserver { _, event ->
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

    LaunchedEffect(
        uiState.snackbarMessage,
        uiState.snackbarMessageRes,
        uiState.snackbarError,
        uiState.snackbarActionLabel,
        uiState.snackbarEventId,
    ) {
        val message =
            uiState.snackbarError?.resolve(context)
                ?: uiState.snackbarMessageRes?.let(resources::getString)
                ?: uiState.snackbarMessage
                ?: return@LaunchedEffect
        val actionLabel = uiState.snackbarActionLabel
        try {
            val result =
                snackbarHostState.showSnackbar(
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

    val activeWebBaseUrl = com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl.current
    val openNotification: (NotificationItem) -> Unit = { item ->
        if (uiState.isSelectionMode) {
            viewModel.toggleSelection(item.id)
        } else {
            viewModel.commitPendingBatch()
            if (item.isUnread) {
                viewModel.markRead(item.id)
            }
            when (val destination = resolveNotificationDestination(item, webBaseUrl = activeWebBaseUrl)) {
                is NotificationDestination.PullRequest -> {
                    dispatchPullRequestNotification(
                        destination = destination,
                        onOpenPrComment = onOpenPrComment,
                        onOpenPrReviewComment = onOpenPrReviewComment,
                    )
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
                is NotificationDestination.WorkflowRun -> {
                    onOpenWorkflowRun(destination.owner, destination.repo, destination.runId)
                }
                is NotificationDestination.Actions -> {
                    onOpenActions(destination.owner, destination.repo)
                }
                is NotificationDestination.Discussion -> {
                    onOpenDiscussion(destination.owner, destination.repo, destination.number)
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
        targetValue =
            when {
                uiState.isSelectionMode -> 96.dp
                uiState.pendingBatch != null ||
                    uiState.snackbarMessage != null ||
                    uiState.snackbarMessageRes != null ||
                    uiState.snackbarError != null -> 84.dp
                else -> 24.dp
            },
        animationSpec = LitHubMotion.specOrSnap(spring(stiffness = Spring.StiffnessMediumLow)),
        label = "inboxListBottomPadding",
    )

    val baseHeaderSubtitle =
        when (uiState.selectedFilter) {
            InboxFilter.SAVED ->
                if (zenMode.isHideSocialMetricsActive) {
                    stringResource(R.string.inbox_subtitle_saved_device)
                } else {
                    pluralStringResource(
                        R.plurals.inbox_subtitle_saved_count_device,
                        uiState.savedCount,
                        uiState.savedCount,
                    )
                }
            InboxFilter.DONE ->
                if (zenMode.isHideSocialMetricsActive) {
                    stringResource(R.string.inbox_subtitle_done)
                } else {
                    pluralStringResource(R.plurals.inbox_subtitle_done_count, uiState.doneCount, uiState.doneCount)
                }
            else ->
                when {
                    uiState.unreadCount > 0 && zenMode.isHideSocialMetricsActive ->
                        stringResource(R.string.inbox_subtitle_new_items)
                    uiState.unreadCount > 0 ->
                        pluralStringResource(
                            R.plurals.inbox_subtitle_unread_count,
                            uiState.unreadCount,
                            uiState.unreadCount,
                        )
                    else -> stringResource(R.string.inbox_subtitle_all_caught_up)
                }
        }
    val headerSubtitle =
        if (isFocusPartitionActive) {
            stringResource(R.string.inbox_subtitle_focus_suffix, baseHeaderSubtitle)
        } else {
            baseHeaderSubtitle
        }

    val focusPartition =
        remember(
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
    val showSecondaryFilterRow =
        !zenMode.isMinimalistUiActive ||
            uiState.hasSecondaryFilters ||
            uiState.hasActiveFilters ||
            showSecondaryFilters

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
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
                                title = stringResource(R.string.inbox_title),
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
                                                imageVector =
                                                    if (showSearchBar) LitHubIcons.Close else LitHubIcons.Search,
                                                contentDescription =
                                                    stringResource(
                                                        if (showSearchBar) {
                                                            R.string.inbox_close_search_cd
                                                        } else {
                                                            R.string.inbox_search_notifications_cd
                                                        },
                                                    ),
                                                tint =
                                                    if (showSearchBar || uiState.hasSearchQuery) {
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
                                                    text = stringResource(R.string.inbox_action_select),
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
                                                        text = stringResource(R.string.inbox_action_mark_all_read),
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

                    AnimatedVisibility(
                        visible = showSearchBar,
                        enter = LitHubMotion.expandEnter(),
                        exit = LitHubMotion.collapseExit(),
                    ) {
                        InboxSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::updateSearchQuery,
                            onClear = viewModel::clearSearchQuery,
                            modifier =
                                Modifier
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 6.dp, bottom = 2.dp),
                        )
                    }

                    InboxFilterSegmentedBar(
                        selectedFilter = uiState.selectedFilter,
                        savedFilters = uiState.savedFilters,
                        activePresetId = uiState.activePresetId,
                        onSelectFilter = { filter ->
                            if ((filter != uiState.selectedFilter || uiState.activePresetId != null) &&
                                hapticFeedbackEnabled
                            ) {
                                haptics.segmentTick()
                            }
                            viewModel.selectFilter(filter)
                            if (uiState.activePresetId != null) {
                                isSearchExpanded = false
                            }
                        },
                        onSelectPreset = { preset ->
                            if (preset.id != uiState.activePresetId && hapticFeedbackEnabled) {
                                haptics.segmentTick()
                            }
                            viewModel.selectSavedFilter(preset)
                        },
                        onLongPressPreset = { preset ->
                            filterEditorDraft =
                                InboxFilterEditorDraft(
                                    editingId = preset.id,
                                    initialName = preset.name,
                                    baseFilter = InboxFilter.fromStorageKey(preset.baseFilterKey),
                                    repoFullName = preset.repoFullName,
                                    reason = preset.reason,
                                    searchQuery = preset.searchQuery,
                                )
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
                            canSaveFilter = uiState.hasActiveFilters && uiState.activePresetId == null,
                            hasSavedFilters = uiState.savedFilters.isNotEmpty(),
                            onSelectRepo = viewModel::selectRepoFilter,
                            onSelectReason = viewModel::selectReasonFilter,
                            onSaveFilter = {
                                filterEditorDraft =
                                    InboxFilterEditorDraft(
                                        editingId = 0L,
                                        initialName = viewModel.suggestPresetName(),
                                        baseFilter = uiState.selectedFilter,
                                        repoFullName = uiState.selectedRepo,
                                        reason = uiState.selectedReason,
                                        searchQuery = uiState.searchQuery,
                                    )
                            },
                            onManageFilters = { showManageFiltersSheet = true },
                            onClearAllFilters = {
                                viewModel.clearAllFilters()
                                isSearchExpanded = false
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }

                    LitHubOfflineSyncBanner(
                        pendingCount = uiState.pendingOfflineCount,
                        failedCount = uiState.failedOfflineCount,
                        onOpenSyncSettings = onOpenSyncSettings,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            LitHubPullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) {
                val directSectionTitle = stringResource(R.string.inbox_section_direct)
                val otherUpdatesSectionTitle = stringResource(R.string.inbox_section_other_updates)
                val newSectionTitle =
                    stringResource(
                        if (uiState.selectedFilter == InboxFilter.SAVED) {
                            R.string.inbox_section_saved_unread
                        } else {
                            R.string.inbox_section_new
                        },
                    )
                val earlierSectionTitle =
                    when (uiState.selectedFilter) {
                        InboxFilter.DONE -> stringResource(R.string.inbox_section_done)
                        InboxFilter.SAVED -> stringResource(R.string.inbox_section_saved_device)
                        else -> stringResource(R.string.inbox_section_earlier)
                    }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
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
                                modifier =
                                    Modifier.animateItem(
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
                                modifier =
                                    Modifier
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 8.dp),
                            )
                        }
                    }

                    val inboxSectionState =
                        when (uiState.loadState) {
                            is LoadState.Loading -> LitHubLoadableSectionState.LOADING
                            is LoadState.Error -> LitHubLoadableSectionState.ERROR_EMPTY
                            LoadState.Empty -> LitHubLoadableSectionState.EMPTY
                            is LoadState.StaleContent -> LitHubLoadableSectionState.CONTENT_WITH_ERROR
                            is LoadState.Content -> LitHubLoadableSectionState.CONTENT
                        }
                    val inboxFullError = uiState.loadState as? LoadState.Error

                    if (uiState.error != null && inboxFullError == null) {
                        item(key = "inbox-error-banner", contentType = "banner") {
                            val localizedError =
                                uiState.loadState.githubErrorOrNull?.asString()
                                    ?: uiState.error?.asString()
                                    ?: uiState.loadState.errorMessageOrNull.orEmpty()
                            LitHubInlineStatusPill(
                                message = stringResource(R.string.inbox_error_refresh, localizedError),
                                onRetry = viewModel::refresh,
                                modifier =
                                    Modifier.animateItem(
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
                                    modifier =
                                        Modifier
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
                                    title = stringResource(R.string.inbox_error_load_title),
                                    message =
                                        inboxFullError?.let {
                                            it.githubErrorOrNull?.asString() ?: it.message
                                        } ?: uiState.error?.asString().orEmpty(),
                                    retryLabel = stringResource(R.string.inbox_action_retry),
                                    onRetry = viewModel::refresh,
                                    modifier =
                                        Modifier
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
                                    modifier =
                                        Modifier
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
                                            modifier =
                                                Modifier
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
                                            modifier =
                                                Modifier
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
                                    uiState = uiState,
                                    loadingLabel = resources.getString(R.string.inbox_loading_more),
                                    endOfListLabel = resources.getString(R.string.inbox_end_of_list),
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
            modifier =
                Modifier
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
            modifier =
                Modifier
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
            LitHubAlertDialog(
                onDismissRequest = { showMarkAllReadConfirmDialog = false },
                title = { Text(stringResource(R.string.inbox_mark_all_read_dialog_title)) },
                text = {
                    Text(
                        pluralStringResource(
                            R.plurals.inbox_mark_all_read_dialog_message,
                            unreadCount,
                            unreadCount,
                        ),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showMarkAllReadConfirmDialog = false
                            viewModel.markAllRead()
                        },
                    ) {
                        Text(stringResource(R.string.inbox_action_mark_all_read))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showMarkAllReadConfirmDialog = false }) {
                        Text(stringResource(R.string.inbox_action_cancel))
                    }
                },
            )
        }

        if (showManageFiltersSheet) {
            ManageInboxFiltersSheet(
                savedFilters = uiState.savedFilters,
                activePresetId = uiState.activePresetId,
                onSelectPreset = { preset ->
                    if (preset.id != uiState.activePresetId && hapticFeedbackEnabled) {
                        haptics.segmentTick()
                    }
                    viewModel.selectSavedFilter(preset)
                },
                onCreateNew = {
                    showManageFiltersSheet = false
                    filterEditorDraft =
                        InboxFilterEditorDraft(
                            editingId = 0L,
                            initialName = viewModel.suggestPresetName(),
                            baseFilter = uiState.selectedFilter,
                            repoFullName = uiState.selectedRepo,
                            reason = uiState.selectedReason,
                            searchQuery = uiState.searchQuery,
                        )
                },
                onEditPreset = { preset ->
                    showManageFiltersSheet = false
                    filterEditorDraft =
                        InboxFilterEditorDraft(
                            editingId = preset.id,
                            initialName = preset.name,
                            baseFilter = InboxFilter.fromStorageKey(preset.baseFilterKey),
                            repoFullName = preset.repoFullName,
                            reason = preset.reason,
                            searchQuery = preset.searchQuery,
                        )
                },
                onMovePreset = viewModel::moveSavedFilter,
                onDeletePreset = viewModel::deleteSavedFilter,
                onDismiss = { showManageFiltersSheet = false },
            )
        }

        filterEditorDraft?.let { draft ->
            SaveInboxFilterDialog(
                draft = draft,
                availableRepos = uiState.availableRepos,
                onDismiss = { filterEditorDraft = null },
                onSave = { name, baseFilter, repoFullName, reason, searchQuery, editingId ->
                    viewModel.savePreset(
                        name = name,
                        baseFilter = baseFilter,
                        repoFullName = repoFullName,
                        reason = reason,
                        searchQuery = searchQuery,
                        id = editingId,
                    )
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

    val (icon, accentColor, message) =
        when (batch.type) {
            PendingInboxActionType.DONE ->
                Triple(
                    LitHubIcons.Check,
                    extended.emerald,
                    pluralStringResource(R.plurals.inbox_undo_marked_done, batch.count, batch.count),
                )
            PendingInboxActionType.MUTE ->
                Triple(
                    LitHubIcons.NotificationsOff,
                    extended.amber,
                    pluralStringResource(R.plurals.inbox_undo_muted, batch.count, batch.count),
                )
            PendingInboxActionType.UNSUBSCRIBE ->
                Triple(
                    LitHubIcons.VisibilityOff,
                    extended.coral,
                    pluralStringResource(R.plurals.inbox_undo_unsubscribed, batch.count, batch.count),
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
                animationSpec =
                    tween(
                        durationMillis = remainingMs.toInt(),
                        easing = LinearEasing,
                    ),
            )
        }
    }

    val dismissState =
        rememberSwipeToDismissBoxState(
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
                modifier =
                    Modifier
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

                LitHubAnimatedContent(
                    targetState = message,
                    transitionSpec = { reducedMotion ->
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(LitHubMotion.FastFloatEffectsSpec) togetherWith
                                fadeOut(LitHubMotion.ExitFloatEffectsSpec)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "undoBatchMessage",
                ) { text ->
                    Text(
                        text = text,
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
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
                        style =
                            MaterialTheme.typography.labelLarge.copy(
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

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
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
            modifier =
                Modifier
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
                    text =
                        if (selectedCount == 0) {
                            stringResource(R.string.inbox_select_notifications)
                        } else {
                            pluralStringResource(R.plurals.inbox_selected_count, selectedCount, selectedCount)
                        },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (visibleCount > 0) {
                TextButton(
                    onClick = if (allSelected) onClearSelection else onSelectAll,
                ) {
                    Text(
                        text =
                            stringResource(
                                if (allSelected) {
                                    R.string.inbox_action_clear
                                } else {
                                    R.string.inbox_action_select_all
                                },
                            ),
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
    savedFilters: ImmutableList<SavedInboxFilter> = persistentListOf(),
    activePresetId: Long? = null,
    onSelectFilter: (InboxFilter) -> Unit,
    onSelectPreset: (SavedInboxFilter) -> Unit = {},
    onLongPressPreset: (SavedInboxFilter) -> Unit = {},
    showFilterToggle: Boolean = false,
    isFilterExpanded: Boolean = false,
    hasActiveSecondaryFilters: Boolean = false,
    onToggleFilter: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InboxFilter.entries.forEach { filter ->
                    val selected = activePresetId == null && filter == selectedFilter
                    InboxFilterBarTab(
                        label = filter.localizedLabel(),
                        selected = selected,
                        primaryColor = primaryColor,
                        onClick = { onSelectFilter(filter) },
                    )
                }
                savedFilters.forEach { preset ->
                    val selected = activePresetId == preset.id
                    InboxFilterBarTab(
                        label = preset.name,
                        selected = selected,
                        primaryColor = primaryColor,
                        onClick = { onSelectPreset(preset) },
                        onLongClick = { onLongPressPreset(preset) },
                    )
                }
            }
            if (showFilterToggle) {
                val active = isFilterExpanded || hasActiveSecondaryFilters
                LitHubTouchTarget(
                    onClick = onToggleFilter,
                    modifier = Modifier.padding(end = 10.dp),
                    shape = RoundedCornerShape(0.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .background(
                                    if (active) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        Color.Transparent
                                    },
                                ).padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.inbox_filter_label),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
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
}

@Composable
private fun InboxFilterBarTab(
    label: String,
    selected: Boolean,
    primaryColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val textColor by animateColorAsState(
        targetValue =
            if (selected) {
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
    val clickModifier =
        if (onLongClick != null) {
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
        } else {
            Modifier.clickable(onClick = onClick)
        }

    Box(
        modifier =
            Modifier
                .fillMaxHeight()
                .width(IntrinsicSize.Max)
                .then(clickModifier)
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style =
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(indicatorColor, RoundedCornerShape(0.dp)),
        )
    }
}

@Composable
private fun InboxSecondaryFilterRow(
    availableRepos: ImmutableList<String>,
    selectedRepo: String?,
    selectedReason: NotificationReason?,
    hasActiveFilters: Boolean,
    canSaveFilter: Boolean,
    hasSavedFilters: Boolean,
    onSelectRepo: (String?) -> Unit,
    onSelectReason: (NotificationReason?) -> Unit,
    onSaveFilter: () -> Unit,
    onManageFilters: () -> Unit,
    onClearAllFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var repoMenuExpanded by remember { mutableStateOf(false) }
    var reasonMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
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
                            text =
                                selectedRepo?.substringAfter('/')
                                    ?: stringResource(R.string.inbox_filter_repository),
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
                        trailingIcon =
                            if (selectedRepo == null) {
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
                            trailingIcon =
                                if (selectedRepo == repo) {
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
                    trailingIcon =
                        if (selectedReason == null) {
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
                        trailingIcon =
                            if (selectedReason == reason) {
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

        if (canSaveFilter) {
            LitHubFilterChip(
                selected = false,
                onClick = onSaveFilter,
                label = { Text(stringResource(R.string.inbox_filter_save)) },
                leadingIcon = {
                    Icon(
                        imageVector = LitHubIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        if (hasSavedFilters || hasActiveFilters) {
            LitHubFilterChip(
                selected = false,
                onClick = onManageFilters,
                label = { Text(stringResource(R.string.inbox_filter_manage)) },
                leadingIcon = {
                    Icon(
                        imageVector = LitHubIcons.Sort,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        if (hasActiveFilters) {
            LitHubFilterChip(
                selected = false,
                onClick = onClearAllFilters,
                label = { Text(stringResource(R.string.inbox_action_clear_all)) },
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
            modifier =
                Modifier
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
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.inbox_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val textFieldState = rememberTextFieldState(initialText = query)
                val currentQuery by rememberUpdatedState(query)
                val currentOnQueryChange by rememberUpdatedState(onQueryChange)
                LaunchedEffect(query) {
                    if (textFieldState.text.toString() != query) {
                        textFieldState.setTextAndPlaceCursorAtEnd(query)
                    }
                }
                LaunchedEffect(textFieldState) {
                    snapshotFlow { textFieldState.text.toString() }.collect { updated ->
                        if (updated != currentQuery) {
                            currentOnQueryChange(updated)
                        }
                    }
                }
                BasicTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = KeyboardActionHandler { keyboardController?.hide() },
                    modifier =
                        Modifier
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
                        contentDescription = stringResource(R.string.inbox_clear_search_cd),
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
    loadMoreError: GitHubError?,
    onLoadMore: () -> Unit,
) {
    LitHubPaginationEffect(
        listState = listState,
        itemCount = visibleCount,
        state =
            LitHubPaginationState(
                hasMore = hasMorePages,
                isLoading = isRefreshing,
                isLoadingMore = isLoadingMore,
                loadMoreError = loadMoreError,
            ),
        onLoadMore = onLoadMore,
    )
}

private fun LazyListScope.inboxPaginationFooter(
    uiState: InboxUiState,
    loadingLabel: String,
    endOfListLabel: String,
    onRetry: () -> Unit,
) {
    litHubPaginationFooter(
        state =
            LitHubPaginationState(
                hasMore = uiState.hasMorePages,
                isLoadingMore = uiState.isLoadingMore,
                loadMoreError = uiState.loadMoreError,
                hasLoadedAdditionalPage = uiState.hasLoadedAdditionalPage && uiState.visibleCount > 0,
            ),
        onRetry = onRetry,
        key = "inbox-pagination-footer",
        contentType = "pagination-footer",
        loadingLabel = loadingLabel,
        endOfListLabel = endOfListLabel,
    )
}

@Composable
private fun LocalSavedNoticeBanner(modifier: Modifier = Modifier) {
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
            modifier =
                Modifier
                    .padding(top = 14.dp, bottom = 2.dp)
                    .animateItem(
                        fadeInSpec = null,
                        placementSpec = LitHubMotion.ListItemPlacementSpec,
                        fadeOutSpec = LitHubMotion.ListItemFadeSpec,
                    ),
            trailing =
                if (sectionUnread > 0 && !hideUnreadCount) {
                    {
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.inbox_subtitle_unread_count,
                                    sectionUnread,
                                    sectionUnread,
                                ),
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
            modifier =
                Modifier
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
    val dismissState =
        rememberSwipeToDismissBoxState(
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
        animationSpec = LitHubMotion.spatialSpec(fast = true),
        label = "swipeActionScale",
    )
    val actionAlpha by animateFloatAsState(
        targetValue = if (isThresholdReached) 1f else 0.65f,
        animationSpec = LitHubMotion.effectsSpec(fast = true),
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
            val swipeColorSpec = LitHubMotion.colorSpec()
            val muteBg by animateColorAsState(
                targetValue = if (isThresholdReached) extended.amberContainer else neutralSwipeBg,
                animationSpec = swipeColorSpec,
                label = "swipeMuteBg",
            )
            val doneBg by animateColorAsState(
                targetValue = if (isThresholdReached) extended.emeraldContainer else neutralSwipeBg,
                animationSpec = swipeColorSpec,
                label = "swipeDoneBg",
            )
            when (dismissState.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    Row(
                        modifier =
                            Modifier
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
                            modifier =
                                Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = actionScale
                                        scaleY = actionScale
                                    }.alpha(actionAlpha),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.inbox_action_mute),
                            style =
                                MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            color = extended.amber,
                            modifier = Modifier.alpha(actionAlpha),
                        )
                    }
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(doneBg)
                                .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.inbox_action_done),
                            style =
                                MaterialTheme.typography.labelLarge.copy(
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
                            modifier =
                                Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = actionScale
                                        scaleY = actionScale
                                    }.alpha(actionAlpha),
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

@Composable
internal fun NotificationRowContent(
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

    val (statusIcon, iconTint) =
        when {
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

    val compactTime =
        rememberFormattedRelativeTime(
            raw = item.updatedAtRelative,
            style = RelativeTimeStyle.COMPACT,
        )

    val reasonLabel = reasonDisplayLabel(item.reason, item.subjectType)
    val subtitle =
        remember(item.repoFullName, item.subjectType, item.subjectNumber, reasonLabel, isMinimalistUi) {
            val numberPart =
                if (!isMinimalistUi && !isRelease && item.subjectNumber != null) "#${item.subjectNumber}" else null
            listOfNotNull(
                item.repoFullName.takeIf { it.isNotBlank() },
                numberPart,
                reasonLabel,
            ).joinToString(" · ")
        }

    val rowBackground =
        if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            extended.cardSurface
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(rowBackground)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (isSelectionMode) {
            Icon(
                imageVector = if (isSelected) LitHubIcons.CheckBox else LitHubIcons.CheckBoxOutlineBlank,
                contentDescription =
                    stringResource(if (isSelected) R.string.inbox_selected_cd else R.string.inbox_not_selected_cd),
                tint =
                    if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier =
                    Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
            )
        } else {
            Icon(
                imageVector = statusIcon,
                contentDescription = item.subjectType,
                tint = if (item.isUnread) iconTint else iconTint.copy(alpha = 0.65f),
                modifier =
                    Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (item.isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color =
                    if (item.isUnread) {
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
                color =
                    if (item.isUnread) {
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
                        color =
                            if (item.isUnread) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                extended.textTertiary
                            },
                        maxLines = 1,
                    )
                }

                AnimatedVisibility(
                    visible = item.isUnread,
                    enter = LitHubMotion.scaleFadeEnter(),
                    exit = LitHubMotion.scaleFadeExit(),
                ) {
                    Box(
                        modifier =
                            Modifier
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
                    LitHubIconActionButton(
                        imageVector = if (item.isSaved) InboxBookmarkFilledIcon else InboxBookmarkOutlineIcon,
                        contentDescription =
                            if (item.isSaved) {
                                stringResource(R.string.inbox_remove_local_save_cd)
                            } else {
                                stringResource(R.string.inbox_save_device_cd)
                            },
                        onClick = onToggleSaved,
                        iconSize = 18.dp,
                        tint =
                            if (item.isSaved) {
                                extended.amber
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            },
                    )

                    Box {
                        LitHubIconActionButton(
                            imageVector = LitHubIcons.MoreVert,
                            contentDescription = stringResource(R.string.inbox_more_actions_cd),
                            onClick = { menuExpanded = true },
                            iconSize = 18.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                            } else {
                                LitHubDropdownMenuItem(
                                    text = stringResource(R.string.inbox_action_move_to_inbox),
                                    leadingIcon = LitHubIcons.Inbox,
                                    onClick = {
                                        menuExpanded = false
                                        onMoveToInbox()
                                    },
                                )
                            }
                            LitHubDropdownMenuItem(
                                text =
                                    stringResource(
                                        if (item.isSaved) {
                                            R.string.inbox_menu_remove_save
                                        } else {
                                            R.string.inbox_menu_save
                                        },
                                    ),
                                leadingIcon =
                                    if (item.isSaved) {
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
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BatchActionItem(
                    icon = if (allSelectedRead) LitHubIcons.NotificationsNone else LitHubIcons.DoneAll,
                    label =
                        stringResource(if (allSelectedRead) R.string.inbox_batch_unread else R.string.inbox_batch_read),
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
    val contentColor =
        if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        }
    Column(
        modifier =
            Modifier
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
    val (headline, subtitle) =
        when {
            hasSearch ->
                stringResource(R.string.inbox_empty_matching_title) to
                    stringResource(R.string.inbox_empty_search_subtitle, trimmedQuery)
            hasSecondaryFilters ->
                stringResource(R.string.inbox_empty_matching_title) to
                    stringResource(R.string.inbox_empty_matching_subtitle)
            selectedFilter == InboxFilter.ALL ->
                stringResource(R.string.inbox_empty_all_clear_title) to
                    stringResource(R.string.inbox_empty_all_subtitle)
            selectedFilter == InboxFilter.UNREAD ->
                stringResource(R.string.inbox_subtitle_all_caught_up) to
                    stringResource(R.string.inbox_empty_unread_subtitle)
            selectedFilter == InboxFilter.REVIEW ->
                stringResource(R.string.inbox_empty_all_clear_title) to
                    stringResource(R.string.inbox_empty_review_subtitle)
            selectedFilter == InboxFilter.MENTIONS ->
                stringResource(R.string.inbox_empty_all_clear_title) to
                    stringResource(R.string.inbox_empty_mentions_subtitle)
            selectedFilter == InboxFilter.ASSIGNED ->
                stringResource(R.string.inbox_empty_all_clear_title) to
                    stringResource(R.string.inbox_empty_assigned_subtitle)
            selectedFilter == InboxFilter.SAVED ->
                stringResource(R.string.inbox_empty_saved_title) to
                    stringResource(R.string.inbox_empty_saved_subtitle)
            else ->
                stringResource(R.string.inbox_empty_done_title) to
                    stringResource(R.string.inbox_empty_done_subtitle)
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector =
                when {
                    hasSearch -> LitHubIcons.Search
                    selectedFilter == InboxFilter.SAVED -> InboxBookmarkOutlineIcon
                    else -> LitHubIcons.DoneAll
                },
            contentDescription = null,
            tint =
                when {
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
                    text =
                        if (hasSearch) {
                            stringResource(R.string.inbox_action_clear_search_and_filters)
                        } else {
                            stringResource(R.string.inbox_action_clear_filters)
                        },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else if (hasActiveFilters && hasOtherNotifications) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onClearAllFilters) {
                Text(
                    text = stringResource(R.string.inbox_action_show_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (hasMorePages &&
            !isLoadingMore &&
            hasOtherNotifications &&
            (hasActiveFilters || selectedFilter != InboxFilter.ALL)
        ) {
            TextButton(onClick = onLoadMore) {
                Text(
                    text = stringResource(R.string.inbox_action_load_older),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun InboxFilter.localizedLabel(): String =
    when (this) {
        InboxFilter.ALL -> stringResource(R.string.inbox_filter_all)
        InboxFilter.UNREAD -> label
        InboxFilter.REVIEW -> stringResource(R.string.inbox_filter_review)
        InboxFilter.MENTIONS -> stringResource(R.string.inbox_filter_mentions)
        InboxFilter.ASSIGNED -> stringResource(R.string.inbox_filter_assigned)
        InboxFilter.SAVED -> stringResource(R.string.inbox_filter_saved)
        InboxFilter.DONE -> stringResource(R.string.inbox_filter_done)
    }

@Composable
private fun reasonDisplayLabel(
    reason: NotificationReason,
    subjectType: String,
): String =
    when {
        subjectType.equals("Release", ignoreCase = true) -> stringResource(R.string.inbox_reason_new_release)
        else -> reason.localizedFilterLabel()
    }

@Composable
internal fun NotificationReason.localizedFilterLabel(): String =
    when (this) {
        NotificationReason.REVIEW_REQUESTED -> stringResource(R.string.inbox_reason_review_requested)
        NotificationReason.MENTION -> stringResource(R.string.inbox_reason_mentioned)
        NotificationReason.TEAM_MENTION -> stringResource(R.string.inbox_reason_team_mentioned)
        NotificationReason.ASSIGN -> stringResource(R.string.inbox_reason_assigned)
        NotificationReason.APPROVAL_REQUESTED -> stringResource(R.string.inbox_reason_approval_requested)
        NotificationReason.SECURITY_ALERT -> stringResource(R.string.inbox_reason_security_alert)
        NotificationReason.COMMENT -> stringResource(R.string.inbox_reason_commented)
        NotificationReason.AUTHOR -> stringResource(R.string.inbox_reason_authored)
        NotificationReason.SUBSCRIBED -> stringResource(R.string.inbox_reason_subscribed)
        NotificationReason.CI_ACTIVITY -> stringResource(R.string.inbox_reason_ci_activity)
        NotificationReason.STATE_CHANGE -> stringResource(R.string.inbox_reason_state_updated)
        NotificationReason.MANUAL -> stringResource(R.string.inbox_reason_manual)
        NotificationReason.INVITATION -> stringResource(R.string.inbox_reason_invitation)
        NotificationReason.OTHER -> stringResource(R.string.inbox_reason_other)
    }

private val InboxBookmarkFilledIcon: ImageVector by lazy {
    ImageVector
        .Builder(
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
    ImageVector
        .Builder(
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
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = LitHubIcons.NotificationsNone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.inbox_notifications_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.inbox_notifications_banner_subtitle),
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
                            text = stringResource(R.string.inbox_action_enable),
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
                            text = stringResource(R.string.inbox_action_not_now),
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
        val granted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    val nm =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
    return nm.areNotificationsEnabled()
}

private fun openInboxNotificationSettings(context: Context): Boolean {
    val appNotificationIntent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    if (launchInboxSettingsIntent(context, appNotificationIntent)) return true
    val detailsIntent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    return launchInboxSettingsIntent(context, detailsIntent)
}

private fun launchInboxSettingsIntent(
    context: Context,
    intent: Intent,
): Boolean =
    try {
        val targetIntent =
            if (context is Activity) {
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
