package com.lithub.android.profile.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.widget.ContributionHeatmapWidgetReceiver
import com.lithub.android.widget.ContributionStreakWidgetReceiver
import com.lithub.android.widget.HeatmapWidgetPreviewCard
import com.lithub.android.widget.LitHubSummaryWidgetReceiver
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.widget.RepoSpotlightPreviewCard
import com.lithub.android.widget.RepoSpotlightWidgetReceiver
import com.lithub.android.widget.StreakWidgetPreviewCard
import com.lithub.android.widget.SummaryWidgetPreviewCard
import com.lithub.android.widget.TrackedItemsPreviewCard
import com.lithub.android.widget.TrackedItemsWidgetReceiver
import com.lithub.android.widget.WidgetRefreshResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Rounded 2x2 widget grid icon matching LitHub's icon stroke/corner conventions.
 */
internal val WidgetsGridIcon: ImageVector by lazy {
    ImageVector
        .Builder(
            name = "WidgetsGrid",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Top-left card
                moveTo(5f, 3f)
                lineTo(9f, 3f)
                quadTo(11f, 3f, 11f, 5f)
                lineTo(11f, 9f)
                quadTo(11f, 11f, 9f, 11f)
                lineTo(5f, 11f)
                quadTo(3f, 11f, 3f, 9f)
                lineTo(3f, 5f)
                quadTo(3f, 3f, 5f, 3f)
                close()
                // Top-right card
                moveTo(15f, 3f)
                lineTo(19f, 3f)
                quadTo(21f, 3f, 21f, 5f)
                lineTo(21f, 9f)
                quadTo(21f, 11f, 19f, 11f)
                lineTo(15f, 11f)
                quadTo(13f, 11f, 13f, 9f)
                lineTo(13f, 5f)
                quadTo(13f, 3f, 15f, 3f)
                close()
                // Bottom-left card
                moveTo(5f, 13f)
                lineTo(9f, 13f)
                quadTo(11f, 13f, 11f, 15f)
                lineTo(11f, 19f)
                quadTo(11f, 21f, 9f, 21f)
                lineTo(5f, 21f)
                quadTo(3f, 21f, 3f, 19f)
                lineTo(3f, 15f)
                quadTo(3f, 13f, 5f, 13f)
                close()
                // Bottom-right card (offset diamond feel -> rounded plus/accent tile)
                moveTo(15f, 13f)
                lineTo(19f, 13f)
                quadTo(21f, 13f, 21f, 15f)
                lineTo(21f, 19f)
                quadTo(21f, 21f, 19f, 21f)
                lineTo(15f, 21f)
                quadTo(13f, 21f, 13f, 19f)
                lineTo(13f, 15f)
                quadTo(13f, 13f, 15f, 13f)
                close()
            }
        }.build()
}

private enum class WidgetCatalogItem(
    val titleRes: Int,
    val descriptionRes: Int,
    val sizeRes: Int,
    val receiverClass: Class<*>,
    val isCompactSquare: Boolean,
) {
    TRACKED(
        titleRes = R.string.widget_tracked_label,
        descriptionRes = R.string.widget_tracked_description,
        sizeRes = R.string.settings_widgets_size_4x2,
        receiverClass = TrackedItemsWidgetReceiver::class.java,
        isCompactSquare = false,
    ),
    SUMMARY(
        titleRes = R.string.widget_summary_label,
        descriptionRes = R.string.widget_summary_description,
        sizeRes = R.string.settings_widgets_size_4x2,
        receiverClass = LitHubSummaryWidgetReceiver::class.java,
        isCompactSquare = false,
    ),
    HEATMAP(
        titleRes = R.string.widget_heatmap_label,
        descriptionRes = R.string.widget_heatmap_description,
        sizeRes = R.string.settings_widgets_size_4x2,
        receiverClass = ContributionHeatmapWidgetReceiver::class.java,
        isCompactSquare = false,
    ),
    STREAK(
        titleRes = R.string.widget_streak_label,
        descriptionRes = R.string.widget_streak_description,
        sizeRes = R.string.settings_widgets_size_2x2,
        receiverClass = ContributionStreakWidgetReceiver::class.java,
        isCompactSquare = true,
    ),
    SPOTLIGHT(
        titleRes = R.string.widget_spotlight_label,
        descriptionRes = R.string.widget_spotlight_description,
        sizeRes = R.string.settings_widgets_size_2x2,
        receiverClass = RepoSpotlightWidgetReceiver::class.java,
        isCompactSquare = true,
    ),
}

private val PreviewTrackedFilters =
    listOf(
        TrackedFilter.MAINTAINED to R.string.widget_tracked_filter_maintained,
        TrackedFilter.ASSIGNED to R.string.widget_tracked_filter_assigned,
        TrackedFilter.REVIEW_REQUESTED to R.string.widget_tracked_filter_review,
        TrackedFilter.PINNED to R.string.widget_tracked_filter_pinned,
    )

private val PreviewTrackedKinds =
    listOf(
        TrackedItemKind.ALL to R.string.widget_tracked_kind_all,
        TrackedItemKind.PR to R.string.widget_tracked_kind_pr,
        TrackedItemKind.ISSUE to R.string.widget_tracked_kind_issue,
    )

internal suspend fun queryActiveWidgetCounts(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): Map<String, Int> =
    withContext(dispatcher) {
        val appContext = context.applicationContext
        val manager =
            runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull()
                ?: return@withContext emptyMap()
        WidgetCatalogItem.entries.associate { item ->
            val count =
                runCatching {
                    manager.getAppWidgetIds(ComponentName(appContext, item.receiverClass)).size
                }.getOrDefault(0)
            item.name to count
        }
    }

internal suspend fun queryTotalActiveWidgets(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): Int = queryActiveWidgetCounts(context, dispatcher).values.sum()

internal suspend fun isPinAppWidgetSupported(
    context: Context,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): Boolean =
    withContext(dispatcher) {
        runCatching {
            AppWidgetManager.getInstance(context.applicationContext).isRequestPinAppWidgetSupported
        }.getOrDefault(false)
    }

private fun requestPinLitHubWidget(
    context: Context,
    receiverClass: Class<*>,
): Boolean =
    runCatching {
        val manager = AppWidgetManager.getInstance(context.applicationContext)
        if (!manager.isRequestPinAppWidgetSupported) {
            false
        } else {
            manager.requestPinAppWidget(ComponentName(context.applicationContext, receiverClass), null, null)
        }
    }.getOrDefault(false)

internal fun resolveWidgetRefreshFeedback(
    result: WidgetRefreshResult,
    allRefreshedMessage: String,
    partialFailureFormatter: (succeeded: Int, failed: Int) -> String,
    totalFailureMessage: String,
): String =
    when {
        result.isFullSuccess -> allRefreshedMessage
        result.isPartialFailure -> partialFailureFormatter(result.succeeded, result.failed)
        else -> totalFailureMessage
    }

/**
 * In-app gallery for previewing, refreshing, and pinning all 5 LitHub home screen widgets.
 */
@Composable
fun WidgetsHubScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSavePendingTrackedPreset: suspend (TrackedFilter, TrackedItemKind) -> Unit = { _, _ -> },
    onClearPendingTrackedPreset: suspend () -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberLitHubHaptics()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val systemDark = isSystemInDarkTheme()
    var previewDark by remember(systemDark) { mutableStateOf(systemDark) }
    var widgetCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var isRefreshing by remember { mutableStateOf(false) }

    var previewFilter by remember { mutableStateOf(TrackedFilter.MAINTAINED) }
    var previewKind by remember { mutableStateOf(TrackedItemKind.ALL) }

    var isPinSupported by remember(context) { mutableStateOf(false) }
    val countsRefreshJob = remember { mutableStateOf<Job?>(null) }
    val totalActive = widgetCounts.values.sum()

    val refreshedMessage = stringResource(R.string.settings_widgets_refreshed)
    val refreshFailedMessage = stringResource(R.string.settings_widgets_refresh_failed)
    val pinUnsupportedMessage = stringResource(R.string.settings_widgets_pin_unsupported)
    val lightLabel = stringResource(R.string.widget_config_preview_light)
    val darkLabel = stringResource(R.string.widget_config_preview_dark)

    LaunchedEffect(context) {
        isPinSupported = isPinAppWidgetSupported(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        countsRefreshJob.value?.cancel()
        countsRefreshJob.value =
            scope.launch {
                widgetCounts = queryActiveWidgetCounts(context)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            // Parent shell container already applies topSafeInsets.
            @Suppress("LitHubDesignSystemGuardrail")
            LitHubTopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_widgets_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        enabled = !isRefreshing,
                        onClick = {
                            haptics.segmentTick()
                            isRefreshing = true
                            scope.launch {
                                try {
                                    val result = LitHubWidgetUpdater.updateAll(context)
                                    widgetCounts = queryActiveWidgetCounts(context)
                                    val feedback =
                                        resolveWidgetRefreshFeedback(
                                            result = result,
                                            allRefreshedMessage = refreshedMessage,
                                            partialFailureFormatter = { succeeded, failed ->
                                                resources.getString(
                                                    R.string.settings_widgets_refresh_partial,
                                                    succeeded,
                                                    failed,
                                                )
                                            },
                                            totalFailureMessage = refreshFailedMessage,
                                        )
                                    snackbarHostState.showSnackbar(feedback)
                                } finally {
                                    isRefreshing = false
                                }
                            }
                        },
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = LitHubIcons.Sync,
                                contentDescription = stringResource(R.string.settings_widgets_refresh_all),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "widgets-overview-controls") {
                WidgetsOverviewHeader(
                    totalActive = totalActive,
                    previewDark = previewDark,
                    lightLabel = lightLabel,
                    darkLabel = darkLabel,
                    isPinSupported = isPinSupported,
                    onSelectPreviewDark = { dark ->
                        haptics.segmentTick()
                        previewDark = dark
                    },
                )
            }

            item(key = "widgets-featured-label") {
                SettingsGroupLabel(title = stringResource(R.string.settings_widgets_section_featured))
            }

            item(key = "widget-card-${WidgetCatalogItem.TRACKED.name}") {
                val trackedItem = WidgetCatalogItem.TRACKED
                val trackedTitle = stringResource(trackedItem.titleRes)
                val pinRequestedMessage = stringResource(R.string.settings_widgets_pin_requested, trackedTitle)
                WidgetGalleryCard(
                    title = trackedTitle,
                    description = stringResource(trackedItem.descriptionRes),
                    sizeLabel = stringResource(trackedItem.sizeRes),
                    activeCount = widgetCounts[trackedItem.name] ?: 0,
                    previewDark = previewDark,
                    isCompactSquare = false,
                    onAddToHomeScreen = {
                        haptics.confirm()
                        scope.launch {
                            val effectiveKind =
                                if (previewFilter == TrackedFilter.REVIEW_REQUESTED) {
                                    TrackedItemKind.PR
                                } else {
                                    previewKind
                                }
                            runCatching {
                                onSavePendingTrackedPreset(previewFilter, effectiveKind)
                            }.getOrElse { }
                            val requested = requestPinLitHubWidget(context, trackedItem.receiverClass)
                            if (!requested) {
                                runCatching { onClearPendingTrackedPreset() }.getOrElse { }
                            }
                            snackbarHostState.showSnackbar(
                                if (requested) pinRequestedMessage else pinUnsupportedMessage,
                            )
                        }
                    },
                    previewContent = {
                        TrackedItemsPreviewCard(
                            isDark = previewDark,
                            filter = previewFilter,
                            kind = previewKind,
                            watchedReposCount = if (previewFilter == TrackedFilter.MAINTAINED) 3 else 0,
                        )
                    },
                    extraControls = {
                        TrackedPreviewControls(
                            selectedFilter = previewFilter,
                            selectedKind = previewKind,
                            onSelectFilter = { filter ->
                                haptics.segmentTick()
                                previewFilter = filter
                                if (filter == TrackedFilter.REVIEW_REQUESTED) {
                                    previewKind = TrackedItemKind.PR
                                }
                            },
                            onSelectKind = { kind ->
                                haptics.segmentTick()
                                previewKind = kind
                            },
                        )
                    },
                )
            }

            item(key = "widgets-all-label") {
                SettingsGroupLabel(title = stringResource(R.string.settings_widgets_section_all))
            }

            items(
                items = WidgetCatalogItem.entries.filter { it != WidgetCatalogItem.TRACKED },
                key = { "widget-card-${it.name}" },
            ) { item ->
                val title = stringResource(item.titleRes)
                val pinRequestedMessage = stringResource(R.string.settings_widgets_pin_requested, title)
                WidgetGalleryCard(
                    title = title,
                    description = stringResource(item.descriptionRes),
                    sizeLabel = stringResource(item.sizeRes),
                    activeCount = widgetCounts[item.name] ?: 0,
                    previewDark = previewDark,
                    isCompactSquare = item.isCompactSquare,
                    onAddToHomeScreen = {
                        haptics.confirm()
                        val requested = requestPinLitHubWidget(context, item.receiverClass)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (requested) pinRequestedMessage else pinUnsupportedMessage,
                            )
                        }
                    },
                    previewContent = {
                        when (item) {
                            WidgetCatalogItem.SUMMARY -> SummaryWidgetPreviewCard(isDark = previewDark)
                            WidgetCatalogItem.HEATMAP -> HeatmapWidgetPreviewCard(isDark = previewDark)
                            WidgetCatalogItem.STREAK -> StreakWidgetPreviewCard(isDark = previewDark)
                            WidgetCatalogItem.SPOTLIGHT -> RepoSpotlightPreviewCard(isDark = previewDark)
                            WidgetCatalogItem.TRACKED -> Unit
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WidgetsOverviewHeader(
    totalActive: Int,
    previewDark: Boolean,
    lightLabel: String,
    darkLabel: String,
    isPinSupported: Boolean,
    onSelectPreviewDark: (Boolean) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = LitHubCardShape,
            color = extended.cardSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(0.dp))
                                .background(extended.emeraldContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = WidgetsGridIcon,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text =
                                if (totalActive > 0) {
                                    stringResource(R.string.settings_widgets_overview_active, totalActive)
                                } else {
                                    stringResource(R.string.settings_widgets_title)
                                },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_widgets_overview_none),
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_widgets_preview_theme),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LitHubSegmentedControl(
                        options =
                            listOf(
                                false to lightLabel,
                                true to darkLabel,
                            ),
                        selected = previewDark,
                        onSelect = onSelectPreviewDark,
                    )
                }
            }
        }

        if (!isPinSupported) {
            Surface(
                shape = RoundedCornerShape(0.dp),
                color = extended.amberContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ErrorOutline,
                        contentDescription = null,
                        tint = extended.amber,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_widgets_pin_unsupported_banner),
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetGalleryCard(
    title: String,
    description: String,
    sizeLabel: String,
    activeCount: Int,
    previewDark: Boolean,
    isCompactSquare: Boolean,
    onAddToHomeScreen: () -> Unit,
    previewContent: @Composable () -> Unit,
    extraControls: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val previewBackdrop = if (previewDark) Color(0xFF0E1117) else Color(0xFFEAF0F6)
    val previewBorder = if (previewDark) Color(0xFF1F2633) else Color(0xFFD9E2EC)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(0.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = sizeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (activeCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(0.dp),
                            color = extended.emeraldContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_widgets_active_count, activeCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = extended.emerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                )
            }

            Surface(
                shape = RoundedCornerShape(0.dp),
                color = previewBackdrop,
                border = BorderStroke(0.5.dp, previewBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            if (isCompactSquare) {
                                Modifier.width(188.dp)
                            } else {
                                Modifier.fillMaxWidth()
                            },
                    ) {
                        previewContent()
                    }
                }
            }

            if (extraControls != null) {
                extraControls()
            }

            Button(
                onClick = onAddToHomeScreen,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                shape = RoundedCornerShape(0.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_widgets_add_to_home),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun TrackedPreviewControls(
    selectedFilter: TrackedFilter,
    selectedKind: TrackedItemKind,
    onSelectFilter: (TrackedFilter) -> Unit,
    onSelectKind: (TrackedItemKind) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isReview = selectedFilter == TrackedFilter.REVIEW_REQUESTED
    val effectiveKind = if (isReview) TrackedItemKind.PR else selectedKind

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_widgets_preview_filter_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PreviewTrackedFilters.forEach { (filter, labelRes) ->
                val selected = selectedFilter == filter
                Surface(
                    onClick = { onSelectFilter(filter) },
                    shape = RoundedCornerShape(0.dp),
                    color =
                        if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            extended.segmentedTrack
                        },
                    border =
                        if (selected) {
                            BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        } else {
                            null
                        },
                    shadowElevation = 0.dp,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        color =
                            if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        val kindOptions =
            PreviewTrackedKinds.map { (kind, labelRes) ->
                kind to stringResource(labelRes)
            }
        LitHubSegmentedControl(
            options = kindOptions,
            selected = effectiveKind,
            onSelect = { kind ->
                if (!isReview || kind == TrackedItemKind.PR) {
                    onSelectKind(kind)
                }
            },
        )
        Text(
            text = stringResource(R.string.settings_widgets_preview_review_note),
            style = LitHubMetaTextStyle,
            color = extended.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alpha(if (isReview) 1f else 0f),
        )
    }
}
