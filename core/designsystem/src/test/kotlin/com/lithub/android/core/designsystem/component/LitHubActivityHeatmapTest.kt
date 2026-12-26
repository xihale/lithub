package com.lithub.android.core.designsystem.component

import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import org.junit.Assert.assertEquals
import org.junit.Test

class LitHubActivityHeatmapTest {
    @Test
    fun sundayRowIndex_mapsDaysOfWeekFromSundayToSaturday() {
        assertEquals(0, sundayRowIndex("2026-12-13", 0)) // Sunday
        assertEquals(1, sundayRowIndex("2026-12-14", 0)) // Monday
        assertEquals(5, sundayRowIndex("2026-12-18", 0)) // Friday
        assertEquals(6, sundayRowIndex("2026-12-19", 0)) // Saturday
    }

    @Test
    fun computeMonthLabels_placesLabelsAtMonthTransitionsWithoutOverlap() {
        val calendar =
            ContributionCalendar(
                totalContributions = 10,
                weeks =
                    listOf(
                        listOf(ContributionDay("2026-10-25", 1, 1)),
                        listOf(ContributionDay("2026-11-01", 2, 2)), // too close to week 0 (< 3 cols)
                        listOf(ContributionDay("2026-11-08", 0, 0)),
                        listOf(ContributionDay("2026-11-15", 1, 1)),
                        listOf(ContributionDay("2026-11-22", 0, 0)),
                        listOf(ContributionDay("2026-11-29", 0, 0)),
                        listOf(ContributionDay("2026-12-06", 3, 3)),
                    ),
            )

        val labels = computeMonthLabels(calendar, locale = java.util.Locale.ENGLISH)
        assertEquals(listOf(MonthLabelPlacement(0, "Oct"), MonthLabelPlacement(6, "Dec")), labels)
    }

    @Test
    fun computeMonthLabels_formatsMonthNamesUsingProvidedLocale() {
        val calendar =
            ContributionCalendar(
                totalContributions = 10,
                weeks =
                    listOf(
                        listOf(ContributionDay("2026-10-25", 1, 1)),
                        listOf(ContributionDay("2026-11-01", 2, 2)),
                        listOf(ContributionDay("2026-11-08", 0, 0)),
                        listOf(ContributionDay("2026-11-15", 1, 1)),
                        listOf(ContributionDay("2026-11-22", 0, 0)),
                        listOf(ContributionDay("2026-11-29", 0, 0)),
                        listOf(ContributionDay("2026-12-06", 3, 3)),
                    ),
            )

        val zhLabels = computeMonthLabels(calendar, locale = java.util.Locale.SIMPLIFIED_CHINESE)
        assertEquals(listOf(MonthLabelPlacement(0, "10月"), MonthLabelPlacement(6, "12月")), zhLabels)
    }
}
