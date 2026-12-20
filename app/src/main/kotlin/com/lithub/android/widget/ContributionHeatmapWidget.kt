package com.lithub.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.lithub.android.R
import com.lithub.android.core.database.ContributionCalendarCacheEntry
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull

private data class HeatmapWidgetSnapshot(
    val isSignedIn: Boolean = false,
    val loadError: Boolean = false,
    val userLogin: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val stats: ContributionStats = ContributionStats(
        totalContributions = 0,
        currentStreak = 0,
        todayCount = 0,
        recentWeeks = emptyList(),
    ),
)

class ContributionHeatmapWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(140.dp, 110.dp),
            DpSize(250.dp, 110.dp),
            DpSize(320.dp, 110.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            ContributionHeatmapContent(context = context, snapshot = snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): HeatmapWidgetSnapshot {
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
                return HeatmapWidgetSnapshot(
                    isSignedIn = false,
                    themeMode = resolvedThemeMode,
                )
            }
            resolvedSignedIn = true

            val accountKey = resolveWidgetAccountKey(prefs, user.login)
            val cachedEntry = prefs.getCachedContributionCalendarEntry(accountKey)
            var calendar = cachedEntry?.calendar
            var networkFailed = false
            val shouldFetch = cachedEntry == null ||
                cachedEntry.calendar.isEmpty ||
                !cachedEntry.isFresh(ContributionCalendarCacheEntry.DEFAULT_TTL_MS)
            if (shouldFetch) {
                val fetchResult = runCatching { repo.getUserContributionCalendar(user.login) }
                val fetched = fetchResult.getOrNull()?.getOrNull()
                if (fetched != null && !fetched.isEmpty) {
                    calendar = fetched
                    runCatching { prefs.saveCachedContributionCalendarEntry(accountKey, fetched) }
                } else if (fetchResult.isFailure || fetchResult.getOrNull()?.isFailure == true) {
                    networkFailed = true
                }
            }

            val stats = LitHubWidgetLogic.computeContributionStats(calendar ?: ContributionCalendar())
            HeatmapWidgetSnapshot(
                isSignedIn = true,
                loadError = networkFailed && (calendar == null || calendar.isEmpty),
                userLogin = user.login,
                themeMode = resolvedThemeMode,
                stats = stats,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            HeatmapWidgetSnapshot(
                isSignedIn = resolvedSignedIn,
                loadError = true,
                themeMode = resolvedThemeMode,
            )
        }
    }
}

@Composable
private fun ContributionHeatmapContent(
    context: Context,
    snapshot: HeatmapWidgetSnapshot,
) {
    val size = LocalSize.current
    val isCompact = size.width < 200.dp
    val isWide = size.width >= 300.dp
    val columns = when {
        isCompact -> 7
        isWide -> 19
        else -> 15
    }

    val palette = LitHubWidgetColors.paletteFor(snapshot.themeMode)
    val isDark = LitHubWidgetColors.isDarkModeActive(context, snapshot.themeMode)
    val openToday = actionStartActivity(tabIntent(context, "today"))

    if (snapshot.loadError && snapshot.stats.recentWeeks.isEmpty()) {
        EditorialWidgetCard(themeMode = snapshot.themeMode) {
            EditorialErrorState(
                context = context,
                palette = palette,
                onRetry = actionRunCallback<RefreshAllWidgetsAction>(),
            )
        }
        return
    }

    if (!snapshot.isSignedIn) {
        EditorialWidgetCard(themeMode = snapshot.themeMode) {
            EditorialSignedOutState(
                context = context,
                palette = palette,
                onOpenApp = openToday,
            )
        }
        return
    }

    val openProfile = actionStartActivity(
        githubUrlIntent(context, "https://github.com/${snapshot.userLogin}"),
    )

    EditorialWidgetCard(
        themeMode = snapshot.themeMode,
        modifier = GlanceModifier.clickable(openProfile),
    ) {
        // Single minimal editorial header line
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = LitHubWidgetLogic.formatNumberWithCommas(snapshot.stats.totalContributions),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryInk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                if (!isCompact) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = context.getString(R.string.widget_contributions_suffix),
                        maxLines = 1,
                        style = TextStyle(
                            color = palette.mutedInk,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }

            if (snapshot.stats.todayCount > 0) {
                Text(
                    text = context.getString(R.string.widget_today_plus, snapshot.stats.todayCount),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.emerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            } else if (snapshot.userLogin.isNotBlank()) {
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

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Crisp square-tile hero grid matching container aspect ratio
        val tileUnitPx = 36
        val gapRatio = 0.24f
        val bitmapWidthPx = ((columns + gapRatio * (columns - 1)) * tileUnitPx).toInt()
        val bitmapHeightPx = ((7 + gapRatio * 6) * tileUnitPx).toInt()
        val bitmap = LitHubWidgetLogic.renderHeatmapBitmap(
            weeks = snapshot.stats.recentWeeks,
            columns = columns,
            isDark = isDark,
            widthPx = bitmapWidthPx,
            heightPx = bitmapHeightPx,
        )

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = context.getString(R.string.widget_contributions_suffix),
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
    }
}

class ContributionHeatmapWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContributionHeatmapWidget()
}
