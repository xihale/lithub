package com.lithub.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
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
    val webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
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
            val entryPoint =
                EntryPointAccessors.fromApplication(
                    appContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            val repository = entryPoint.repository()
            val preferences = entryPoint.preferences()
            val appWidgetId =
                runCatching {
                    GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
                }.getOrDefault(-1)
            val configuredFilter = if (appWidgetId >= 0) preferences.getWidgetTrackedFilter(appWidgetId) else null
            val configuredKind = if (appWidgetId >= 0) preferences.getWidgetTrackedKind(appWidgetId) else null
            val configuredRepos = if (appWidgetId >= 0) preferences.getWidgetTrackedRepos(appWidgetId) else null
            val filter =
                configuredFilter
                    ?: preferences.observeTrackedFilter().firstOrNull()
                    ?: TrackedFilter.ASSIGNED
            val effectiveKind =
                if (filter == TrackedFilter.REVIEW_REQUESTED) {
                    TrackedItemKind.PR
                } else {
                    configuredKind
                        ?: preferences.observeTrackedKind().firstOrNull()
                        ?: TrackedItemKind.ALL
                }
            val user = preferences.cachedUserFlow.firstOrNull()
            if (user != null && user.login.isNotBlank()) {
                val accountKey = resolveWidgetAccountKey(preferences, user.login)
                val result =
                    repository.fetchTrackedItems(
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
        }.getOrElse { }
        runCatching { TrackedItemsWidget().update(appContext, glanceId) }.getOrElse { }
    }
}

class TrackedItemsWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode =
        SizeMode.Responsive(
            setOf(
                DpSize(140.dp, 110.dp),
                DpSize(250.dp, 110.dp),
                DpSize(250.dp, 190.dp),
            ),
        )

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val snapshot = loadSnapshot(context, id)
        provideContent {
            TrackedItemsWidgetContent(context = context, snapshot = snapshot)
        }
    }

    override suspend fun onDelete(
        context: Context,
        glanceId: GlanceId,
    ) {
        super.onDelete(context, glanceId)
        runCatching {
            val appContext = context.applicationContext
            val appWidgetId = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
            val entryPoint =
                EntryPointAccessors.fromApplication(
                    appContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            entryPoint.preferences().clearWidgetTrackedConfig(appWidgetId)
        }.getOrElse { }
    }

    private suspend fun loadSnapshot(
        context: Context,
        glanceId: GlanceId,
    ): TrackedWidgetSnapshot {
        var resolvedThemeMode = ThemeMode.SYSTEM
        var resolvedSignedIn = false
        return try {
            val appContext = context.applicationContext
            val entryPoint =
                EntryPointAccessors.fromApplication(
                    appContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            val repository = entryPoint.repository()
            val preferences = entryPoint.preferences()
            preferences.awaitPreload()
            val activeWebBaseUrl = preferences.webBaseUrl
            resolvedThemeMode = preferences.themeMode.firstOrNull() ?: ThemeMode.SYSTEM
            val user = preferences.cachedUserFlow.firstOrNull()
            if (user == null || user.login.isBlank()) {
                return TrackedWidgetSnapshot(
                    isSignedIn = false,
                    themeMode = resolvedThemeMode,
                )
            }
            resolvedSignedIn = true

            val appWidgetId =
                runCatching {
                    GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
                }.getOrDefault(-1)

            val configuredFilter =
                if (appWidgetId >= 0) {
                    preferences.getWidgetTrackedFilter(appWidgetId)
                } else {
                    null
                }
            val configuredKind =
                if (appWidgetId >= 0) {
                    preferences.getWidgetTrackedKind(appWidgetId)
                } else {
                    null
                }
            val configuredRepos =
                if (appWidgetId >= 0) {
                    preferences.getWidgetTrackedRepos(appWidgetId)
                } else {
                    null
                }

            val filter =
                configuredFilter
                    ?: preferences.observeTrackedFilter().firstOrNull()
                    ?: TrackedFilter.ASSIGNED
            val kind =
                if (filter == TrackedFilter.REVIEW_REQUESTED) {
                    TrackedItemKind.PR
                } else {
                    configuredKind
                        ?: preferences.observeTrackedKind().firstOrNull()
                        ?: TrackedItemKind.ALL
                }

            val accountKey = resolveWidgetAccountKey(preferences, user.login)
            val cachedEntry =
                if (appWidgetId >= 0) {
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
                val fetchedResult =
                    repository.fetchTrackedItems(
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
                        .getOrElse { }
                }
                items = liveItems ?: cachedEntry?.items.orEmpty()
            }

            val watchedReposCount =
                if (filter == TrackedFilter.MAINTAINED) {
                    configuredRepos?.size ?: 0
                } else {
                    0
                }

            TrackedWidgetSnapshot(
                isSignedIn = true,
                loadError = liveResult?.isFailure == true && items.isEmpty(),
                userLogin = user.login,
                webBaseUrl = activeWebBaseUrl,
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

        val headerTitle =
            LitHubWidgetLogic.formatTrackedHeaderLabel(
                filterLabel = trackedFilterDisplayLabel(context, snapshot.filter),
                kindLabel =
                    trackedKindDisplayLabel(
                        context = context,
                        kind =
                            if (snapshot.filter == TrackedFilter.REVIEW_REQUESTED) {
                                TrackedItemKind.PR
                            } else {
                                snapshot.kind
                            },
                    ),
                watchedReposCount = snapshot.watchedReposCount,
            )
        EditorialListHeader(
            context = context,
            title = headerTitle,
            count = snapshot.items.size,
            palette = palette,
            onHeaderClick = openToday,
            onRefresh = actionRunCallback<RefreshTrackedWidgetAction>(),
        )

        Spacer(modifier = GlanceModifier.height(10.dp))

        val maxItems =
            when {
                isCompact -> 2
                isTall -> 5
                else -> 3
            }
        val visibleItems = snapshot.items.take(maxItems)

        if (visibleItems.isEmpty()) {
            EditorialEmptyState(
                title = context.getString(R.string.widget_tracked_empty),
                palette = palette,
                onClick = openToday,
                titleFontSize = 13.sp,
            )
        } else {
            val isChinese =
                context.resources.configuration.locales[0]
                    ?.language
                    .equals("zh", ignoreCase = true)
            Column(
                modifier =
                    GlanceModifier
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
                        webBaseUrl = snapshot.webBaseUrl,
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
    webBaseUrl: String,
    palette: LitHubWidgetPalette,
    isChinese: Boolean,
    showSubtitle: Boolean,
) {
    val openAction = actionStartActivity(githubUrlIntent(context, item.githubUrl(webBaseUrl)))
    val dotColor =
        when {
            item.isPullRequest && item.state == "MERGED" -> palette.purple
            item.isPullRequest -> palette.emerald
            item.state == "CLOSED" -> palette.mutedInk
            else -> palette.accent
        }
    val timeText = LitHubWidgetLogic.formatRelativeTime(item.updatedAt, isChinese)
    val subtitle =
        buildString {
            append(item.repoFullName)
            append(" #")
            append(item.number)
            if (timeText.isNotBlank()) {
                append(" · ")
                append(timeText)
            }
        }

    EditorialStatusDotRow(
        title = item.title,
        subtitle = subtitle,
        dotColor = dotColor,
        palette = palette,
        onClick = openAction,
        showSubtitle = showSubtitle,
    )
}

class TrackedItemsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TrackedItemsWidget()
}
