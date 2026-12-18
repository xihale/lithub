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
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.lithub.android.R
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.ThemeMode
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.firstOrNull

private data class StreakWidgetSnapshot(
    val isSignedIn: Boolean = false,
    val userLogin: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currentStreak: Int = 0,
    val todayCount: Int = 0,
    val lastSevenDays: List<ContributionDay> = emptyList(),
)

class ContributionStreakWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(130.dp, 110.dp),
            DpSize(250.dp, 110.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            ContributionStreakContent(context = context, snapshot = snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): StreakWidgetSnapshot {
        return runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                LitHubWidgetEntryPoint::class.java,
            )
            val repo = entryPoint.repository()
            val prefs = entryPoint.preferences()
            val themeMode = prefs.themeMode.firstOrNull() ?: ThemeMode.SYSTEM
            val user = prefs.cachedUserFlow.firstOrNull()
            if (user == null || user.login.isBlank()) {
                return@runCatching StreakWidgetSnapshot(
                    isSignedIn = false,
                    themeMode = themeMode,
                )
            }

            var calendar = prefs.observeCachedContributionCalendar(user.login).firstOrNull()
            if (calendar == null || calendar.isEmpty) {
                val fetched = runCatching { repo.getUserContributionCalendar(user.login).getOrNull() }.getOrNull()
                if (fetched != null && !fetched.isEmpty) {
                    calendar = fetched
                    runCatching { prefs.saveCachedContributionCalendar(user.login, fetched) }
                }
            }

            val safeCalendar = calendar ?: ContributionCalendar()
            val stats = LitHubWidgetLogic.computeContributionStats(safeCalendar)
            val lastSevenDays = LitHubWidgetLogic.extractLastSevenDays(safeCalendar)
            StreakWidgetSnapshot(
                isSignedIn = true,
                userLogin = user.login,
                themeMode = themeMode,
                currentStreak = stats.currentStreak,
                todayCount = stats.todayCount,
                lastSevenDays = lastSevenDays,
            )
        }.getOrDefault(StreakWidgetSnapshot())
    }
}

@Composable
private fun ContributionStreakContent(
    context: Context,
    snapshot: StreakWidgetSnapshot,
) {
    val size = LocalSize.current
    val isWide = size.width >= 200.dp
    val palette = LitHubWidgetColors.paletteFor(snapshot.themeMode)
    val isDark = LitHubWidgetColors.isDarkModeActive(context, snapshot.themeMode)
    val openToday = actionStartActivity(tabIntent(context, "today"))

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
    val flameColor = if (snapshot.currentStreak > 0) palette.emerald else palette.mutedInk

    EditorialWidgetCard(
        themeMode = snapshot.themeMode,
        modifier = GlanceModifier.clickable(openProfile),
    ) {
        // Top row: title + flame
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = context.getString(R.string.widget_streak_title),
                maxLines = 1,
                style = TextStyle(
                    color = palette.mutedInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Image(
                provider = ImageProvider(R.drawable.ic_widget_flame),
                contentDescription = context.getString(R.string.widget_streak_title),
                colorFilter = ColorFilter.tint(flameColor),
                modifier = GlanceModifier.size(15.dp),
            )
        }

        // Center hero streak count
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = snapshot.currentStreak.toString(),
                    maxLines = 1,
                    style = TextStyle(
                        color = palette.primaryInk,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = context.getString(R.string.widget_streak_unit),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(bottom = 6.dp),
                    style = TextStyle(
                        color = palette.mutedInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }

        // Bottom: 7-day rhythm bar + today status
        val rhythmBitmap = LitHubWidgetLogic.renderSevenDayRhythmBitmap(
            days = snapshot.lastSevenDays,
            isDark = isDark,
            widthPx = if (isWide) 440 else 240,
            heightPx = 36,
        )
        Image(
            provider = ImageProvider(rhythmBitmap),
            contentDescription = context.getString(R.string.widget_streak_title),
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(18.dp),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        val hasTodayCommits = snapshot.todayCount > 0
        Text(
            text = if (hasTodayCommits) {
                context.getString(R.string.widget_today_commits, snapshot.todayCount)
            } else {
                context.getString(R.string.widget_today_none)
            },
            maxLines = 1,
            style = TextStyle(
                color = if (hasTodayCommits) palette.emerald else palette.mutedInk,
                fontSize = 11.sp,
                fontWeight = if (hasTodayCommits) FontWeight.Medium else FontWeight.Normal,
            ),
        )
    }
}

class ContributionStreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContributionStreakWidget()
}
