package com.lithub.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import com.lithub.android.R
import com.lithub.android.core.model.NotificationDestination
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.resolveNotificationDestination
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull

private enum class FocusDotKind {
    UNREAD,
    OPEN_PR,
    MERGED_PR,
}

private data class SummaryFocusItem(
    val title: String,
    val subtitle: String,
    val targetUrl: String?,
    val targetTab: String,
    val dotKind: FocusDotKind,
)

private data class WidgetSummarySnapshot(
    val isSignedIn: Boolean = false,
    val loadError: Boolean = false,
    val userLogin: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val totalFocusCount: Int = 0,
    val focusItems: List<SummaryFocusItem> = emptyList(),
)

class LitHubSummaryWidget : GlanceAppWidget() {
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
        val snapshot = loadSnapshot(context)
        provideContent {
            LitHubSummaryContent(context = context, snapshot = snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSummarySnapshot {
        var resolvedThemeMode = ThemeMode.SYSTEM
        var resolvedSignedIn = false
        return try {
            val entryPoint =
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    LitHubWidgetEntryPoint::class.java,
                )
            val repo = entryPoint.repository()
            val prefs = entryPoint.preferences()
            prefs.awaitPreload()
            val activeWebBaseUrl = prefs.webBaseUrl
            val normalizedWebBase =
                com.lithub.android.core.model.GitHubUrlBuilder
                    .normalizeWebBaseUrl(activeWebBaseUrl)
            resolvedThemeMode = prefs.themeMode.firstOrNull() ?: ThemeMode.SYSTEM
            val user = prefs.cachedUserFlow.firstOrNull()
            if (user == null || user.login.isBlank()) {
                return WidgetSummarySnapshot(
                    isSignedIn = false,
                    themeMode = resolvedThemeMode,
                )
            }
            resolvedSignedIn = true

            val notifications = repo.observeNotifications().firstOrNull().orEmpty()
            val unread = notifications.filter { it.isUnread && !it.isDone }
            val prs = repo.observeActivePullRequests().firstOrNull().orEmpty()

            val isChinese =
                context.resources.configuration.locales[0]
                    ?.language
                    .equals("zh", ignoreCase = true)
            val items = ArrayList<SummaryFocusItem>(4)
            val seenPrKeys = HashSet<String>()

            for (notif in unread) {
                val destination = resolveNotificationDestination(notif, webBaseUrl = activeWebBaseUrl)
                if (destination is NotificationDestination.PullRequest) {
                    seenPrKeys.add("${destination.repoFullName.lowercase()}#${destination.number}")
                }
                val url = summaryNotificationTargetUrl(notif, destination, webBaseUrl = activeWebBaseUrl)
                if (items.size < 4) {
                    val timeText = LitHubWidgetLogic.formatRelativeTime(notif.updatedAtRelative, isChinese)
                    val subtitle =
                        if (timeText.isNotBlank()) {
                            "${notif.repoFullName} · $timeText"
                        } else {
                            notif.repoFullName
                        }
                    items.add(
                        SummaryFocusItem(
                            title = notif.title,
                            subtitle = subtitle,
                            targetUrl = url,
                            targetTab = "inbox",
                            dotKind = FocusDotKind.UNREAD,
                        ),
                    )
                }
            }

            var extraPrCount = 0
            for (pr in prs) {
                val key = "${pr.repoFullName.lowercase()}#${pr.number}"
                if (key in seenPrKeys) continue
                extraPrCount += 1
                if (items.size < 4) {
                    val timeText = LitHubWidgetLogic.formatRelativeTime(pr.createdAtRelative, isChinese)
                    val subtitle =
                        if (timeText.isNotBlank()) {
                            "${pr.repoFullName} · $timeText"
                        } else {
                            pr.repoFullName
                        }
                    val dotKind =
                        if (pr.state == PrState.MERGED) {
                            FocusDotKind.MERGED_PR
                        } else {
                            FocusDotKind.OPEN_PR
                        }
                    items.add(
                        SummaryFocusItem(
                            title = pr.title,
                            subtitle = subtitle,
                            targetUrl = "$normalizedWebBase/${pr.repoFullName}/pull/${pr.number}",
                            targetTab = "today",
                            dotKind = dotKind,
                        ),
                    )
                }
            }

            WidgetSummarySnapshot(
                isSignedIn = true,
                userLogin = user.login,
                themeMode = resolvedThemeMode,
                totalFocusCount = unread.size + extraPrCount,
                focusItems = items,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            WidgetSummarySnapshot(
                isSignedIn = resolvedSignedIn,
                loadError = true,
                themeMode = resolvedThemeMode,
            )
        }
    }
}

@Composable
private fun LitHubSummaryContent(
    context: Context,
    snapshot: WidgetSummarySnapshot,
) {
    val size = LocalSize.current
    val isCompact = size.width < 200.dp
    val isTall = size.height >= 160.dp
    val palette = LitHubWidgetColors.paletteFor(snapshot.themeMode)
    val openToday = actionStartActivity(tabIntent(context, "today"))

    EditorialWidgetCard(themeMode = snapshot.themeMode) {
        if (snapshot.loadError && snapshot.focusItems.isEmpty()) {
            EditorialErrorState(
                context = context,
                palette = palette,
                onRetry = actionRunCallback<RefreshAllWidgetsAction>(),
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

        // Minimal editorial header
        EditorialListHeader(
            context = context,
            title = context.getString(R.string.widget_today_title),
            count = snapshot.totalFocusCount,
            palette = palette,
            onHeaderClick = openToday,
            onRefresh = actionRunCallback<RefreshAllWidgetsAction>(),
        )

        Spacer(modifier = GlanceModifier.height(12.dp))

        val maxItems =
            when {
                isCompact -> 2
                isTall -> 4
                else -> 3
            }
        val visibleItems = snapshot.focusItems.take(maxItems)

        if (visibleItems.isEmpty()) {
            EditorialEmptyState(
                title = context.getString(R.string.widget_all_clear),
                palette = palette,
                onClick = openToday,
                titleFontSize = 14.sp,
                subtitle = snapshot.userLogin.takeIf { it.isNotBlank() }?.let { "@$it" },
            )
        } else {
            Column(
                modifier =
                    GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                verticalAlignment = Alignment.Top,
            ) {
                visibleItems.forEachIndexed { index, item ->
                    if (index > 0) {
                        Spacer(modifier = GlanceModifier.height(8.dp))
                    }
                    SummaryFocusRow(
                        context = context,
                        item = item,
                        palette = palette,
                        showSubtitle = !isCompact,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryFocusRow(
    context: Context,
    item: SummaryFocusItem,
    palette: LitHubWidgetPalette,
    showSubtitle: Boolean,
) {
    val openAction =
        if (!item.targetUrl.isNullOrBlank()) {
            actionStartActivity(githubUrlIntent(context, item.targetUrl))
        } else {
            actionStartActivity(tabIntent(context, item.targetTab))
        }
    val dotColor =
        when (item.dotKind) {
            FocusDotKind.UNREAD -> palette.accent
            FocusDotKind.OPEN_PR -> palette.emerald
            FocusDotKind.MERGED_PR -> palette.purple
        }

    EditorialStatusDotRow(
        title = item.title,
        subtitle = item.subtitle,
        dotColor = dotColor,
        palette = palette,
        onClick = openAction,
        showSubtitle = showSubtitle,
    )
}

class LitHubSummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LitHubSummaryWidget()
}

internal fun summaryNotificationTargetUrl(
    item: NotificationItem,
    destination: NotificationDestination? = resolveNotificationDestination(item),
    webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? = destination?.toDeepLinkUri(webBaseUrl = webBaseUrl)
