package com.lithub.android.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.R
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import kotlin.math.min

/**
 * Lightweight list row model used by [SummaryWidgetPreviewCard].
 */
data class WidgetPreviewListItem(
    val title: String,
    val subtitle: String,
    val isPullRequest: Boolean = false,
    val isMerged: Boolean = false,
)

private data class PreviewPalette(
    val surface: Color,
    val border: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val mutedInk: Color,
    val accent: Color,
    val emerald: Color,
    val amber: Color,
    val purple: Color,
    val heatmapColors: List<Color>,
    val rhythmColors: List<Color>,
)

private fun previewPalette(isDark: Boolean): PreviewPalette =
    if (isDark) {
        PreviewPalette(
            surface = LitHubWidgetColors.DarkSurface,
            border = Color(0xFF252B37),
            primaryInk = LitHubWidgetColors.DarkPrimaryInk,
            secondaryInk = LitHubWidgetColors.DarkSecondaryInk,
            mutedInk = LitHubWidgetColors.DarkMutedInk,
            accent = LitHubWidgetColors.DarkAccent,
            emerald = LitHubWidgetColors.DarkEmerald,
            amber = LitHubWidgetColors.DarkAmber,
            purple = LitHubWidgetColors.DarkPurple,
            heatmapColors = LitHubWidgetColors.DarkHeatmapArgb.map { Color(it) },
            rhythmColors = LitHubWidgetColors.DarkRhythmArgb.map { Color(it) },
        )
    } else {
        PreviewPalette(
            surface = LitHubWidgetColors.LightSurface,
            border = Color(0xFFE5E9F0),
            primaryInk = LitHubWidgetColors.LightPrimaryInk,
            secondaryInk = LitHubWidgetColors.LightSecondaryInk,
            mutedInk = LitHubWidgetColors.LightMutedInk,
            accent = LitHubWidgetColors.LightAccent,
            emerald = LitHubWidgetColors.LightEmerald,
            amber = LitHubWidgetColors.LightAmber,
            purple = LitHubWidgetColors.LightPurple,
            heatmapColors = LitHubWidgetColors.LightHeatmapArgb.map { Color(it) },
            rhythmColors = LitHubWidgetColors.LightRhythmArgb.map { Color(it) },
        )
    }

// Android home-screen widget preview mirrors OS launcher 24dp corner radius.
@Suppress("NonZeroStructuralCornerRadius")
private val WidgetPreviewShape = RoundedCornerShape(24.dp)

@Composable
private fun PreviewWidgetFrame(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (PreviewPalette) -> Unit,
) {
    val palette = remember(isDark) { previewPalette(isDark) }
    Surface(
        shape = WidgetPreviewShape,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content(palette)
        }
    }
}

/**
 * Default sample items for [TrackedItemsPreviewCard].
 */
val DefaultTrackedPreviewItems: List<TrackedItemSummary> =
    listOf(
        TrackedItemSummary(
            owner = "lithub",
            repo = "android",
            number = 142,
            title = "Review Glance widget preview cards",
            state = "OPEN",
            isPullRequest = true,
            updatedAt = "12m",
        ),
        TrackedItemSummary(
            owner = "lithub",
            repo = "android",
            number = 98,
            title = "Fix dark card border token",
            state = "OPEN",
            isPullRequest = false,
            updatedAt = "1h",
        ),
        TrackedItemSummary(
            owner = "lithub",
            repo = "core",
            number = 56,
            title = "Add maintained repo tracking",
            state = "MERGED",
            isPullRequest = true,
            updatedAt = "3h",
        ),
    )

@Composable
private fun defaultSummaryPreviewItems(): List<WidgetPreviewListItem> =
    listOf(
        WidgetPreviewListItem(
            title = stringResource(R.string.widget_preview_item1_title),
            subtitle = stringResource(R.string.widget_preview_item1_sub),
            isPullRequest = false,
        ),
        WidgetPreviewListItem(
            title = stringResource(R.string.widget_preview_item2_title),
            subtitle = stringResource(R.string.widget_preview_item2_sub),
            isPullRequest = true,
        ),
        WidgetPreviewListItem(
            title = stringResource(R.string.widget_preview_item3_title),
            subtitle = stringResource(R.string.widget_preview_item3_sub),
            isPullRequest = false,
        ),
    )

private val SampleHeatmapLevels: List<List<Int>> =
    listOf(
        listOf(1, 2, 0, 3, 1, 2, 0),
        listOf(2, 1, 3, 2, 4, 1, 1),
        listOf(0, 3, 2, 1, 0, 2, 3),
        listOf(3, 2, 1, 4, 2, 3, 2),
        listOf(1, 4, 2, 0, 3, 1, 0),
        listOf(4, 1, 3, 2, 1, 4, 2),
        listOf(2, 3, 4, 1, 2, 0, 3),
        listOf(0, 1, 2, 3, 4, 2, 1),
        listOf(3, 2, 1, 2, 0, 3, 4),
        listOf(4, 3, 2, 1, 3, 2, 2),
        listOf(2, 4, 3, 3, 1, 4, 1),
        listOf(3, 1, 4, 2, 4, 3, 3),
        listOf(1, 2, 0, 4, 3, 1, 2),
        listOf(4, 3, 2, 3, 2, 4, 3),
        listOf(2, 4, 3, 1, 4, 2, 4),
    )

private val SampleSevenDayLevels: List<Int> = listOf(2, 4, 0, 3, 4, 2, 3)

/**
 * Live Compose preview card matching `LitHubSummaryWidget`.
 */
@Composable
fun SummaryWidgetPreviewCard(
    isDark: Boolean,
    unreadCount: Int = 3,
    activePrCount: Int = 2,
    items: List<WidgetPreviewListItem>? = null,
    modifier: Modifier = Modifier,
) {
    val resolvedItems = items ?: defaultSummaryPreviewItems()
    val totalCount = (unreadCount + activePrCount).coerceAtLeast(0)

    PreviewWidgetFrame(isDark = isDark, modifier = modifier) { palette ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.widget_today_title),
                    color = palette.secondaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                if (totalCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = totalCount.toString(),
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                painter = painterResource(R.drawable.ic_widget_refresh),
                contentDescription = stringResource(R.string.widget_refresh),
                tint = palette.mutedInk,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (resolvedItems.isEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widget_check),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.widget_all_clear),
                    color = palette.primaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                resolvedItems.take(3).forEach { item ->
                    val dotColor =
                        when {
                            item.isPullRequest && item.isMerged -> palette.purple
                            item.isPullRequest -> palette.emerald
                            else -> palette.accent
                        }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = palette.primaryInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    color = palette.mutedInk,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live Compose preview card matching `ContributionHeatmapWidget` (7-row rounded-square grid).
 */
@Composable
fun HeatmapWidgetPreviewCard(
    isDark: Boolean,
    totalContributions: Int = 342,
    todayCount: Int = 6,
    weeks: List<List<ContributionDay>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val gridColumns =
        remember(weeks) {
            if (weeks.isNotEmpty()) {
                weeks.takeLast(15).map { week ->
                    List(7) { row -> week.getOrNull(row)?.level?.coerceIn(0, 4) ?: 0 }
                }
            } else {
                SampleHeatmapLevels
            }
        }

    PreviewWidgetFrame(isDark = isDark, modifier = modifier) { palette ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = LitHubWidgetLogic.formatNumberWithCommas(totalContributions),
                    color = palette.primaryInk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.widget_contributions_suffix),
                    color = palette.mutedInk,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 1.dp),
                )
            }
            if (todayCount > 0) {
                Text(
                    text = stringResource(R.string.widget_today_plus, todayCount),
                    color = palette.emerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val cols = 15
        val rows = 7
        val leftPad = (cols - gridColumns.size).coerceAtLeast(0)
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(82.dp),
        ) {
            val gapRatio = 0.24f
            val tileW = size.width / (cols + gapRatio * (cols - 1))
            val tileH = size.height / (rows + gapRatio * (rows - 1))
            val tileSize = min(tileW, tileH)
            val gap = tileSize * gapRatio
            val radius = tileSize * 0.28f
            val gridW = tileSize * cols + gap * (cols - 1)
            val gridH = tileSize * rows + gap * (rows - 1)
            val offsetX = (size.width - gridW) / 2f
            val offsetY = (size.height - gridH) / 2f

            for (col in 0 until cols) {
                val weekIdx = col - leftPad
                val week = if (weekIdx in gridColumns.indices) gridColumns[weekIdx] else null
                val x = offsetX + col * (tileSize + gap)
                for (row in 0 until rows) {
                    val level = week?.getOrNull(row)?.coerceIn(0, 4) ?: 0
                    val y = offsetY + row * (tileSize + gap)
                    drawRoundRect(
                        color = palette.heatmapColors[level],
                        topLeft = Offset(x, y),
                        size = Size(tileSize, tileSize),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        }
    }
}

/**
 * Live Compose preview card matching `ContributionStreakWidget` (hero count + 7-day rhythm bar).
 */
@Composable
fun StreakWidgetPreviewCard(
    isDark: Boolean,
    currentStreak: Int = 14,
    todayCount: Int = 4,
    lastSevenDays: List<ContributionDay> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val barLevels =
        remember(lastSevenDays) {
            if (lastSevenDays.isNotEmpty()) {
                val normalized =
                    if (lastSevenDays.size >= 7) {
                        lastSevenDays.takeLast(7)
                    } else {
                        List(7 - lastSevenDays.size) { ContributionDay(date = "", count = 0, level = 0) } +
                            lastSevenDays
                    }
                normalized.map { day ->
                    when {
                        day.count <= 0 && day.level <= 0 -> 0
                        day.level > 0 -> day.level.coerceIn(1, 4)
                        else -> 1
                    }
                }
            } else {
                SampleSevenDayLevels
            }
        }

    PreviewWidgetFrame(isDark = isDark, modifier = modifier) { palette ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.widget_streak_title),
                color = palette.mutedInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_widget_flame),
                contentDescription = stringResource(R.string.widget_streak_title),
                tint = if (currentStreak > 0) palette.emerald else palette.mutedInk,
                modifier = Modifier.size(15.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = currentStreak.toString(),
                color = palette.primaryInk,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.widget_streak_unit),
                color = palette.mutedInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val heightFractions = remember { floatArrayOf(0.28f, 0.48f, 0.66f, 0.84f, 1.0f) }
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(22.dp),
        ) {
            val count = 7
            val gapRatio = 0.36f
            val barW = size.width / (count + gapRatio * (count - 1))
            val gap = barW * gapRatio
            for (i in 0 until count) {
                val level = barLevels[i].coerceIn(0, 4)
                val barH = (size.height * heightFractions[level]).coerceAtLeast(4f)
                val x = i * (barW + gap)
                val y = size.height - barH
                val radius = min(barW, barH) / 2f
                drawRoundRect(
                    color = palette.rhythmColors[level],
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text =
                if (todayCount > 0) {
                    stringResource(R.string.widget_today_commits, todayCount)
                } else {
                    stringResource(R.string.widget_today_none)
                },
            color = if (todayCount > 0) palette.emerald else palette.mutedInk,
            fontSize = 11.sp,
            fontWeight = if (todayCount > 0) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * Live Compose preview card matching `RepoSpotlightWidget`.
 * Pass [stars] = `null` when previewing a custom repo whose metrics are not cached yet.
 */
@Composable
fun RepoSpotlightPreviewCard(
    isDark: Boolean,
    repoFullName: String = "lithub/android",
    stars: Int? = 1280,
    openIssues: Int? = 12,
    forks: Int? = 148,
    primaryLanguage: String = "Kotlin",
    languageColorHex: Long = 0xFFA97BFF,
    modifier: Modifier = Modifier,
) {
    val parts = repoFullName.trim().split('/')
    val owner = parts.getOrNull(0).orEmpty().ifBlank { "lithub" }
    val name = parts.getOrNull(1).orEmpty().ifBlank { repoFullName.ifBlank { "android" } }
    val dotColor = if (languageColorHex != 0L) Color(languageColorHex) else null

    PreviewWidgetFrame(isDark = isDark, modifier = modifier) { palette ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor ?: palette.mutedInk),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = primaryLanguage.ifBlank { owner },
                color = palette.mutedInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_widget_chevron),
                contentDescription = stringResource(R.string.widget_next_repo),
                tint = palette.mutedInk,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stars?.let { LitHubWidgetLogic.formatCompactCount(it) } ?: "—",
                color = palette.primaryInk,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_widget_star),
                contentDescription = null,
                tint = if (stars != null) palette.amber else palette.mutedInk,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = name,
            color = palette.primaryInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        val caption =
            when {
                forks != null ->
                    "$owner · " +
                        "${stringResource(R.string.widget_forks_short, LitHubWidgetLogic.formatCompactCount(forks))}"
                openIssues != null -> "$owner · ${stringResource(
                    R.string.widget_issues_short,
                    LitHubWidgetLogic.formatCompactCount(openIssues),
                )}"
                else -> "$owner · ${stringResource(R.string.widget_repo_unavailable)}"
            }
        Text(
            text = caption,
            color = palette.mutedInk,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Live Compose preview card matching `TrackedItemsWidget`.
 */
@Composable
fun TrackedItemsPreviewCard(
    isDark: Boolean,
    filter: TrackedFilter,
    kind: TrackedItemKind,
    watchedReposCount: Int = 0,
    items: List<TrackedItemSummary> = DefaultTrackedPreviewItems,
    modifier: Modifier = Modifier,
) {
    val effectiveKind = if (filter == TrackedFilter.REVIEW_REQUESTED) TrackedItemKind.PR else kind
    val filterLabel =
        when (filter) {
            TrackedFilter.ASSIGNED -> stringResource(R.string.widget_tracked_filter_assigned)
            TrackedFilter.REVIEW_REQUESTED -> stringResource(R.string.widget_tracked_filter_review)
            TrackedFilter.AUTHORED -> stringResource(R.string.widget_tracked_filter_created)
            TrackedFilter.MENTIONED -> stringResource(R.string.widget_tracked_filter_mentioned)
            TrackedFilter.MAINTAINED -> stringResource(R.string.widget_tracked_filter_maintained)
            TrackedFilter.PINNED -> stringResource(R.string.widget_tracked_filter_pinned)
        }
    val kindLabel =
        when (effectiveKind) {
            TrackedItemKind.ALL -> stringResource(R.string.widget_tracked_kind_all)
            TrackedItemKind.PR -> stringResource(R.string.widget_tracked_kind_pr)
            TrackedItemKind.ISSUE -> stringResource(R.string.widget_tracked_kind_issue)
        }
    val headerLabel =
        LitHubWidgetLogic.formatTrackedHeaderLabel(
            filterLabel = filterLabel,
            kindLabel = kindLabel,
            watchedReposCount = if (filter == TrackedFilter.MAINTAINED) watchedReposCount else 0,
        )

    val filteredItems =
        remember(items, effectiveKind) {
            when (effectiveKind) {
                TrackedItemKind.ALL -> items
                TrackedItemKind.PR -> items.filter { it.isPullRequest }
                TrackedItemKind.ISSUE -> items.filter { !it.isPullRequest }
            }
        }

    PreviewWidgetFrame(isDark = isDark, modifier = modifier) { palette ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerLabel,
                    color = palette.secondaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (filteredItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = filteredItems.size.toString(),
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                painter = painterResource(R.drawable.ic_widget_refresh),
                contentDescription = stringResource(R.string.widget_refresh),
                tint = palette.mutedInk,
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredItems.isEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_widget_check),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.widget_tracked_empty),
                    color = palette.primaryInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                filteredItems.take(3).forEach { item ->
                    val dotColor =
                        when {
                            item.isPullRequest && item.state == "MERGED" -> palette.purple
                            item.isPullRequest -> palette.emerald
                            item.state == "CLOSED" -> palette.mutedInk
                            else -> palette.accent
                        }
                    val subtitle =
                        buildString {
                            append(item.repoFullName)
                            append(" #")
                            append(item.number)
                            if (item.updatedAt.isNotBlank()) {
                                append(" · ")
                                append(item.updatedAt)
                            }
                        }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = palette.primaryInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                color = palette.mutedInk,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
