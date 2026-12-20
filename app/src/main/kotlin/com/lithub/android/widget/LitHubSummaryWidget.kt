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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.ThemeMode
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

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 110.dp),
            DpSize(250.dp, 110.dp),
            DpSize(250.dp, 190.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            LitHubSummaryContent(context = context, snapshot = snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSummarySnapshot {
        var resolvedThemeMode = ThemeMode.SYSTEM
        var resolvedSignedIn = false
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                LitHubWidgetEntryPoint::class.java,
            )
            val repo = entryPoint.repository()
            val prefs = entryPoint.preferences()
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

            val isChinese = context.resources.configuration.locales[0]?.language.equals("zh", ignoreCase = true)
            val items = ArrayList<SummaryFocusItem>(4)
            val seenPrKeys = HashSet<String>()

            for (notif in unread) {
                val isPr = notif.subjectType.equals("PullRequest", ignoreCase = true)
                val isIssue = notif.subjectType.equals("Issue", ignoreCase = true)
                val url = when {
                    notif.subjectNumber != null && isPr -> {
                        seenPrKeys.add("${notif.repoFullName.lowercase()}#${notif.subjectNumber}")
                        "https://github.com/${notif.repoFullName}/pull/${notif.subjectNumber}"
                    }
                    notif.subjectNumber != null && isIssue -> {
                        "https://github.com/${notif.repoFullName}/issues/${notif.subjectNumber}"
                    }
                    else -> null
                }
                if (items.size < 4) {
                    val timeText = LitHubWidgetLogic.formatRelativeTime(notif.updatedAtRelative, isChinese)
                    val subtitle = if (timeText.isNotBlank()) {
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
                    val subtitle = if (timeText.isNotBlank()) {
                        "${pr.repoFullName} · $timeText"
                    } else {
                        pr.repoFullName
                    }
                    val dotKind = if (pr.state == PrState.MERGED) {
                        FocusDotKind.MERGED_PR
                    } else {
                        FocusDotKind.OPEN_PR
                    }
                    items.add(
                        SummaryFocusItem(
                            title = pr.title,
                            subtitle = subtitle,
                            targetUrl = "https://github.com/${pr.repoFullName}/pull/${pr.number}",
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
                    text = context.getString(R.string.widget_today_title),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.secondaryInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                if (snapshot.totalFocusCount > 0) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = snapshot.totalFocusCount.toString(),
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
                    .clickable(actionRunCallback<RefreshAllWidgetsAction>()),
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

        Spacer(modifier = GlanceModifier.height(12.dp))

        val maxItems = when {
            isCompact -> 2
            isTall -> 4
            else -> 3
        }
        val visibleItems = snapshot.focusItems.take(maxItems)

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
                    contentDescription = context.getString(R.string.widget_all_clear),
                    colorFilter = ColorFilter.tint(palette.accent),
                    modifier = GlanceModifier.size(22.dp),
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = context.getString(R.string.widget_all_clear),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                if (snapshot.userLogin.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = "@${snapshot.userLogin}",
                        maxLines = 1,
                        style = TextStyle(
                            color = palette.mutedInk,
                            fontSize = 11.sp,
                        ),
                    )
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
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
    val openAction = if (!item.targetUrl.isNullOrBlank()) {
        actionStartActivity(githubUrlIntent(context, item.targetUrl))
    } else {
        actionStartActivity(tabIntent(context, item.targetTab))
    }
    val dotColor = when (item.dotKind) {
        FocusDotKind.UNREAD -> palette.accent
        FocusDotKind.OPEN_PR -> palette.emerald
        FocusDotKind.MERGED_PR -> palette.purple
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
            if (showSubtitle && item.subtitle.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(1.dp))
                Text(
                    text = item.subtitle,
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

class LitHubSummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LitHubSummaryWidget()
}
