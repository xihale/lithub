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
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.ThemeMode

private data class StreakWidgetSnapshot(
    val isSignedIn: Boolean = false,
    val loadError: Boolean = false,
    val userLogin: String = "",
    val webBaseUrl: String = com.lithub.android.core.model.GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currentStreak: Int = 0,
    val todayCount: Int = 0,
    val lastSevenDays: List<ContributionDay> = emptyList(),
)

class ContributionStreakWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode =
        SizeMode.Responsive(
            setOf(
                DpSize(130.dp, 110.dp),
                DpSize(250.dp, 110.dp),
            ),
        )

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val snapshot = loadSnapshot(context)
        provideContent {
            ContributionStreakContent(context = context, snapshot = snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): StreakWidgetSnapshot {
        val base = loadContributionCalendarSnapshot(context)
        val hasCalendarData = base.isSignedIn && !(base.loadError && base.calendar.isEmpty)
        val stats =
            if (hasCalendarData) {
                LitHubWidgetLogic.computeContributionStats(base.calendar)
            } else {
                null
            }
        val lastSevenDays =
            if (hasCalendarData) {
                LitHubWidgetLogic.extractLastSevenDays(base.calendar)
            } else {
                emptyList()
            }
        return StreakWidgetSnapshot(
            isSignedIn = base.isSignedIn,
            loadError = base.loadError,
            userLogin = base.userLogin,
            webBaseUrl = base.webBaseUrl,
            themeMode = base.themeMode,
            currentStreak = stats?.currentStreak ?: 0,
            todayCount = stats?.todayCount ?: 0,
            lastSevenDays = lastSevenDays,
        )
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

    val showError = snapshot.loadError && snapshot.lastSevenDays.isEmpty()
    if (showError || !snapshot.isSignedIn) {
        EditorialStatusCard(
            context = context,
            themeMode = snapshot.themeMode,
            palette = palette,
            isError = showError,
        )
        return
    }

    val openProfile =
        actionStartActivity(
            githubUrlIntent(
                context,
                com.lithub.android.core.model.GitHubUrlBuilder
                    .userUrl(snapshot.userLogin, snapshot.webBaseUrl),
            ),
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
                style =
                    TextStyle(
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
            modifier =
                GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = snapshot.currentStreak.toString(),
                    maxLines = 1,
                    style =
                        TextStyle(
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
                    style =
                        TextStyle(
                            color = palette.mutedInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                )
            }
        }

        // Bottom: 7-day rhythm bar + today status
        val rhythmBitmap =
            LitHubWidgetLogic.renderSevenDayRhythmBitmap(
                days = snapshot.lastSevenDays,
                isDark = isDark,
                widthPx = if (isWide) 440 else 240,
                heightPx = 36,
            )
        Image(
            provider = ImageProvider(rhythmBitmap),
            contentDescription = context.getString(R.string.widget_streak_title),
            contentScale = ContentScale.Fit,
            modifier =
                GlanceModifier
                    .fillMaxWidth()
                    .height(18.dp),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        val hasTodayCommits = snapshot.todayCount > 0
        Text(
            text =
                if (hasTodayCommits) {
                    context.getString(R.string.widget_today_commits, snapshot.todayCount)
                } else {
                    context.getString(R.string.widget_today_none)
                },
            maxLines = 1,
            style =
                TextStyle(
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
