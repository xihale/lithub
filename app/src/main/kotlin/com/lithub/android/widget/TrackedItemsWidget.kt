package com.lithub.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.lithub.android.R
import com.lithub.android.core.database.WidgetTrackedCacheEntry
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull

private data class TrackedWidgetSnapshot(
    val isSignedIn: Boolean = false,
    val loadError: Boolean = false,
    val userLogin: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val filter: TrackedFilter = TrackedFilter.ASSIGNED,
    val kind: TrackedItemKind = TrackedItemKind.ALL,
    val watchedReposCount: Int = 0,
    val items: List<TrackedItemSummary> = emptyList(),
)

class RefreshTrackedWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appContext = context.applicationContext
        runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                appContext,
                LitHubWidgetEntryPoint::class.java,
            )
            val repository = entryPoint.repository()
            val preferences = entryPoint.preferences()
            val appWidgetId = runCatching {
                GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
            }.getOrDefault(-1)
            val configuredFilter = if (appWidgetId >= 0) preferences.getWidgetTrackedFilter(appWidgetId) else null
            val configuredKind = if (appWidgetId >= 0) preferences.getWidgetTrackedKind(appWidgetId) else null
            val configuredRepos = if (appWidgetId >= 0) preferences.getWidgetTrackedRepos(appWidgetId) else null
            val filter = configuredFilter
                ?: preferences.observeTrackedFilter().firstOrNull()
                ?: TrackedFilter.ASSIGNED
            val effectiveKind = if (filter == TrackedFilter.REVIEW_REQUESTED) {
                TrackedItemKind.PR
            } else {
                configuredKind
                    ?: preferences.observeTrackedKind().firstOrNull()
                    ?: TrackedItemKind.ALL
            }
            val user = preferences.cachedUserFlow.firstOrNull()
            if (user != null && user.login.isNotBlank()) {
                val accountKey = resolveWidgetAccountKey(preferences, user.login)
                val result = repository.fetchTrackedItems(
                    filter = filter,
                    kind = effectiveKind,
                    perPage = 10,
                    persistCache = false,
                    watchedReposOverride = configuredRepos,
                    forceRefresh = true,
                )
                result.getOrNull()?.let { fetched ->
                    if (appWidgetId >= 0) {
                        preferences.saveWidgetTrackedCache(appWidgetId, accountKey, fetched)
                    }
                }
            }
        }
        runCatching { TrackedItemsWidget().update(appContext, glanceId) }
    }
}

class TrackedItemsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 110.dp),
            DpSize(250.dp, 110.dp),
            DpSize(250.dp, 190.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context, id)
        provideContent {
            TrackedItemsWidgetContent(context = context, snapshot = snapshot)
        }
    }

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        runCatching {
            val appContext = context.applicationContext
            val appWidgetId = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
            val entryPoint = EntryPointAccessors.fromApplication(
                appContext,
                LitHubWidgetEntryPoint::class.java,
            )
            entryPoint.preferences().clearWidgetTrackedConfig(appWidgetId)
        }
    }

    private suspend fun loadSnapshot(context: Context, glanceId: GlanceId): TrackedWidgetSnapshot {
        var resolvedThemeMode = ThemeMode.SYSTEM
        var resolvedSignedIn = false
        return try {
            val appContext = context.applicationContext
            val entryPoint = EntryPointAccessors.fromApplication(
                appContext,
                LitHubWidgetEntryPoint::class.java,
            )
            val repository = entryPoint.repository()
            val preferences = entryPoint.preferences()
            resolvedThemeMode = preferences.themeMode.firstOrNull() ?: ThemeMode.SYSTEM
            val user = preferences.cachedUserFlow.firstOrNull()
            if (user == null || user.login.isBlank()) {
                return TrackedWidgetSnapshot(
                    isSignedIn = false,
                    themeMode = resolvedThemeMode,
                )
            }
            resolvedSignedIn = true

            val appWidgetId = runCatching {
                GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
            }.getOrDefault(-1)

            val configuredFilter = if (appWidgetId >= 0) {
                preferences.getWidgetTrackedFilter(appWidgetId)
            } else {
                null
            }
            val configuredKind = if (appWidgetId >= 0) {
                preferences.getWidgetTrackedKind(appWidgetId)
            } else {
                null
            }
            val configuredRepos = if (appWidgetId >= 0) {
                preferences.getWidgetTrackedRepos(appWidgetId)
            } else {
                null
            }

            val filter = configuredFilter
                ?: preferences.observeTrackedFilter().firstOrNull()
                ?: TrackedFilter.ASSIGNED
            val kind = if (filter == TrackedFilter.REVIEW_REQUESTED) {
                TrackedItemKind.PR
            } else {
                configuredKind
                    ?: preferences.observeTrackedKind().firstOrNull()
                    ?: TrackedItemKind.ALL
            }

            val accountKey = resolveWidgetAccountKey(preferences, user.login)
            val cachedEntry = if (appWidgetId >= 0) {
                preferences.getWidgetTrackedCache(appWidgetId, accountKey)
            } else {
                null
            }

            val liveResult: Result<List<TrackedItemSummary>>?
            val items: List<TrackedItemSummary>
            if (cachedEntry != null && cachedEntry.isFresh(WidgetTrackedCacheEntry.DEFAULT_TTL_MS)) {
                liveResult = null
                items = cachedEntry.items
            } else {
                val fetchedResult = repository.fetchTrackedItems(
                    filter = filter,
                    kind = kind,
                    perPage = 10,
                    persistCache = false,
                    watchedReposOverride = configuredRepos,
                )
                liveResult = fetchedResult
                val liveItems = fetchedResult.getOrNull()
                if (liveItems != null && appWidgetId >= 0) {
                    runCatching { preferences.saveWidgetTrackedCache(appWidgetId, accountKey, liveItems) }
                }
                items = liveItems ?: cachedEntry?.items.orEmpty()
            }

            val watchedReposCount = if (filter == TrackedFilter.MAINTAINED) {
                configuredRepos?.size ?: 0
            } else {
                0
            }

            TrackedWidgetSnapshot(
                isSignedIn = true,
                loadError = liveResult?.isFailure == true && items.isEmpty(),
                userLogin = user.login,
                themeMode = resolvedThemeMode,
                filter = filter,
                kind = kind,
                watchedReposCount = watchedReposCount,
                items = items,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            TrackedWidgetSnapshot(
                isSignedIn = resolvedSignedIn,
                loadError = true,
                themeMode = resolvedThemeMode,
            )
        }
    }
}

@Composable
private fun TrackedItemsWidgetContent(
    context: Context,
    snapshot: TrackedWidgetSnapshot,
) {
    val size = LocalSize.current
    val isCompact = size.width < 200.dp
    val isTall = size.height >= 160.dp
    val palette = LitHubWidgetColors.paletteFor(snapshot.themeMode)
    val openToday = actionStartActivity(tabIntent(context, "today"))

    EditorialWidgetCard(themeMode = snapshot.themeMode) {
        if (snapshot.loadError && snapshot.items.isEmpty()) {
            EditorialErrorState(
                context = context,
                palette = palette,
                onRetry = actionRunCallback<RefreshTrackedWidgetAction>(),
            )
            return@EditorialWidgetCard
        }
        if (!snapshot.isSignedIn) {
            EditorialSignedOutState(
                context = context,
                palette = palette,
                onOpenApp = openToday,
            )
            return@EditorialWidgetCard
        }

        val headerTitle = LitHubWidgetLogic.formatTrackedHeaderLabel(
            filterLabel = trackedFilterDisplayLabel(context, snapshot.filter),
            kindLabel = trackedKindDisplayLabel(
                context = context,
                kind = if (snapshot.filter == TrackedFilter.REVIEW_REQUESTED) {
                    TrackedItemKind.PR
                } else {
                    snapshot.kind
                },
            ),
            watchedReposCount = snapshot.watchedReposCount,
        )
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openToday),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerTitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.secondaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                if (snapshot.items.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = snapshot.items.size.toString(),
                        maxLines = 1,
                        style = TextStyle(
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .clickable(actionRunCallback<RefreshTrackedWidgetAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = context.getString(R.string.widget_refresh),
                    colorFilter = ColorFilter.tint(palette.mutedInk),
                    modifier = GlanceModifier.size(16.dp),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        val maxItems = when {
            isCompact -> 2
            isTall -> 5
            else -> 3
        }
        val visibleItems = snapshot.items.take(maxItems)

        if (visibleItems.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openToday),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = context.getString(R.string.widget_tracked_empty),
                    colorFilter = ColorFilter.tint(palette.accent),
                    modifier = GlanceModifier.size(22.dp),
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = context.getString(R.string.widget_tracked_empty),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        } else {
            val isChinese = context.resources.configuration.locales[0]?.language.equals("zh", ignoreCase = true)
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.Top,
            ) {
                visibleItems.forEachIndexed { index, item ->
                    if (index > 0) {
                        Spacer(modifier = GlanceModifier.height(7.dp))
                    }
                    TrackedWidgetRow(
                        context = context,
                        item = item,
                        palette = palette,
                        isChinese = isChinese,
                        showSubtitle = !isCompact,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackedWidgetRow(
    context: Context,
    item: TrackedItemSummary,
    palette: LitHubWidgetPalette,
    isChinese: Boolean,
    showSubtitle: Boolean,
) {
    val openAction = actionStartActivity(githubUrlIntent(context, item.githubUrl))
    val dotColor = when {
        item.isPullRequest && item.state == "MERGED" -> palette.purple
        item.isPullRequest -> palette.emerald
        item.state == "CLOSED" -> palette.mutedInk
        else -> palette.accent
    }
    val timeText = LitHubWidgetLogic.formatRelativeTime(item.updatedAt, isChinese)
    val subtitle = buildString {
        append(item.repoFullName)
        append(" #")
        append(item.number)
        if (timeText.isNotBlank()) {
            append(" · ")
            append(timeText)
        }
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(openAction),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(8.dp)
                .cornerRadius(4.dp)
                .background(dotColor),
        ) {}
        Spacer(modifier = GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = palette.primaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            if (showSubtitle) {
                Spacer(modifier = GlanceModifier.height(1.dp))
                Text(
                    text = subtitle,
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 11.sp,
                    ),
                )
            }
        }
    }
}

class TrackedItemsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrackedItemsWidget()
}
