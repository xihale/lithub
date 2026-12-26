package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ContributionCalendar
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val CellSize = 11.dp
private val CellGap = 3.dp
private val ColumnStep = CellSize + CellGap

internal data class MonthLabelPlacement(
    val weekIndex: Int,
    val label: String,
)

internal fun computeMonthLabels(
    calendar: ContributionCalendar,
    locale: Locale = Locale.getDefault(),
): List<MonthLabelPlacement> {
    if (calendar.weeks.isEmpty()) return emptyList()
    val placements = mutableListOf<MonthLabelPlacement>()
    var lastMonth = -1
    var lastLabelWeek = -3
    calendar.weeks.forEachIndexed { weekIndex, days ->
        val firstDateStr = days.firstOrNull()?.date ?: return@forEachIndexed
        val date = runCatching { LocalDate.parse(firstDateStr) }.getOrNull() ?: return@forEachIndexed
        val month = date.monthValue
        if (month != lastMonth) {
            // Avoid overlapping adjacent month labels when a partial week sits at the left edge
            if (weekIndex - lastLabelWeek >= 3) {
                placements +=
                    MonthLabelPlacement(
                        weekIndex = weekIndex,
                        label = date.month.getDisplayName(TextStyle.SHORT, locale),
                    )
                lastLabelWeek = weekIndex
            }
            lastMonth = month
        }
    }
    return placements
}

internal fun sundayRowIndex(
    isoDate: String,
    fallbackIndex: Int,
): Int {
    val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return fallbackIndex.coerceIn(0, 6)
    return when (date.dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
        null -> fallbackIndex.coerceIn(0, 6)
    }
}

private data class HeatmapCell(
    val col: Int,
    val row: Int,
    val level: Int,
)

/**
 * Real GitHub 52-week contribution calendar heatmap (Sun-Sat rows, horizontally scrollable,
 * auto-scrolled to the latest week on the right).
 */
@Composable
fun LitHubContributionHeatmap(
    calendar: ContributionCalendar,
    modifier: Modifier = Modifier,
    showFooter: Boolean = true,
) {
    if (calendar.isEmpty) return

    val extended = LitHubTheme.extendedColors
    val emptyColor = extended.surfaceInset
    val accent = extended.emerald
    val levelColors =
        remember(emptyColor, accent, extended.isDark) {
            listOf(
                emptyColor,
                accent.copy(alpha = if (extended.isDark) 0.30f else 0.25f),
                accent.copy(alpha = if (extended.isDark) 0.52f else 0.48f),
                accent.copy(alpha = if (extended.isDark) 0.76f else 0.74f),
                accent,
            )
        }

    val activeLocale = LocalLocale.current.platformLocale
    val weekCount = calendar.weeks.size
    val totalWidth = ColumnStep * weekCount - CellGap
    val totalHeight = ColumnStep * 7 - CellGap
    val monthLabels = remember(calendar, activeLocale) { computeMonthLabels(calendar, activeLocale) }
    val cells =
        remember(calendar) {
            buildList {
                calendar.weeks.forEachIndexed { col, days ->
                    days.forEachIndexed { fallbackRow, day ->
                        add(
                            HeatmapCell(
                                col = col,
                                row = sundayRowIndex(day.date, fallbackRow),
                                level = day.level.coerceIn(0, 4),
                            ),
                        )
                    }
                }
            }
        }
    val scrollState = rememberScrollState()

    LaunchedEffect(weekCount, scrollState.maxValue) {
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
        ) {
            if (monthLabels.isNotEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .width(totalWidth)
                            .height(16.dp),
                ) {
                    monthLabels.forEach { placement ->
                        Text(
                            text = placement.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = extended.textTertiary,
                            maxLines = 1,
                            modifier = Modifier.offset(x = ColumnStep * placement.weekIndex),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            Canvas(
                modifier =
                    Modifier
                        .width(totalWidth)
                        .height(totalHeight),
            ) {
                val cellPx = CellSize.toPx()
                val stepPx = ColumnStep.toPx()
                val corner = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

                cells.forEach { cell ->
                    drawRoundRect(
                        color = levelColors[cell.level],
                        topLeft = Offset(cell.col * stepPx, cell.row * stepPx),
                        size = Size(cellPx, cellPx),
                        cornerRadius = corner,
                    )
                }
            }
        }

        if (showFooter) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.designsystem_heatmap_contributions_last_year,
                            formatCompactCount(calendar.totalContributions),
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    maxLines = 1,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.designsystem_heatmap_less),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                    )
                    levelColors.forEach { swatch ->
                        HeatmapLegendDot(color = swatch)
                    }
                    Text(
                        text = stringResource(R.string.designsystem_heatmap_more),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(color: Color) {
    Canvas(modifier = Modifier.size(8.dp)) {
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
}
