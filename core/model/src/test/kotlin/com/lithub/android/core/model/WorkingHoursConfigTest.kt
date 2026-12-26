package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class WorkingHoursConfigTest {
    @Test
    fun `disabled schedule always allows alerts`() {
        val config =
            WorkingHoursConfig(
                enabled = false,
                activeDays = emptySet(),
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 18 * 60,
            )
        val sundayNight = ZonedDateTime.of(2026, 6, 7, 23, 30, 0, 0, ZoneOffset.UTC)
        assertTrue(config.isWithinWorkingHours(sundayNight))
        assertTrue(config.isWithinWorkingHours(sundayNight.toInstant().toEpochMilli(), ZoneOffset.UTC))
    }

    @Test
    fun `standard daytime window evaluates inclusive start and exclusive end`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays = WorkingHoursConfig.DEFAULT_ACTIVE_DAYS,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 18 * 60,
            )
        // 2026-06-08 is Monday
        val beforeStart = ZonedDateTime.of(2026, 6, 8, 8, 59, 0, 0, ZoneOffset.UTC)
        val atStart = ZonedDateTime.of(2026, 6, 8, 9, 0, 0, 0, ZoneOffset.UTC)
        val midday = ZonedDateTime.of(2026, 6, 8, 13, 15, 0, 0, ZoneOffset.UTC)
        val beforeEnd = ZonedDateTime.of(2026, 6, 8, 17, 59, 0, 0, ZoneOffset.UTC)
        val atEnd = ZonedDateTime.of(2026, 6, 8, 18, 0, 0, 0, ZoneOffset.UTC)
        val evening = ZonedDateTime.of(2026, 6, 8, 21, 0, 0, 0, ZoneOffset.UTC)

        assertFalse(config.isWithinWorkingHours(beforeStart))
        assertTrue(config.isWithinWorkingHours(atStart))
        assertTrue(config.isWithinWorkingHours(midday))
        assertTrue(config.isWithinWorkingHours(beforeEnd))
        assertFalse(config.isWithinWorkingHours(atEnd))
        assertFalse(config.isWithinWorkingHours(evening))
    }

    @Test
    fun `inactive days suppress alerts during daytime window`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays = WorkingHoursConfig.DEFAULT_ACTIVE_DAYS,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 18 * 60,
            )
        // 2026-06-06 is Saturday, 2026-06-07 is Sunday
        val saturdayNoon = ZonedDateTime.of(2026, 6, 6, 12, 0, 0, 0, ZoneOffset.UTC)
        val sundayNoon = ZonedDateTime.of(2026, 6, 7, 12, 0, 0, 0, ZoneOffset.UTC)

        assertFalse(config.isWithinWorkingHours(saturdayNoon))
        assertFalse(config.isWithinWorkingHours(sundayNoon))
    }

    @Test
    fun `empty activeDays suppresses alerts at all times when enabled`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays = emptySet(),
                startMinuteOfDay = 0,
                endMinuteOfDay = 23 * 60 + 59,
            )
        val mondayNoon = ZonedDateTime.of(2026, 6, 8, 12, 0, 0, 0, ZoneOffset.UTC)
        assertFalse(config.isWithinWorkingHours(mondayNoon))
    }

    @Test
    fun `overnight window crossing midnight uses current day for evening and previous day for early morning`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays =
                    setOf(
                        DayOfWeek.MONDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY,
                    ),
                startMinuteOfDay = 22 * 60,
                endMinuteOfDay = 6 * 60,
            )
        // Friday 2026-06-05 22:00 -> active (evening portion of Friday)
        assertTrue(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 5, 22, 0, 0, 0, ZoneOffset.UTC)))
        // Saturday 2026-06-06 02:30 -> active (morning tail of Friday's overnight shift)
        assertTrue(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 6, 2, 30, 0, 0, ZoneOffset.UTC)))
        // Saturday 2026-06-06 06:00 -> inactive (end is exclusive)
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 6, 6, 0, 0, 0, ZoneOffset.UTC)))
        // Saturday 2026-06-06 23:00 -> inactive (Saturday not in activeDays)
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 6, 23, 0, 0, 0, ZoneOffset.UTC)))
        // Sunday 2026-06-07 02:00 -> inactive (Saturday not in activeDays)
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 7, 2, 0, 0, 0, ZoneOffset.UTC)))
        // Monday 2026-06-08 02:00 -> inactive (Sunday not in activeDays)
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 2, 0, 0, 0, ZoneOffset.UTC)))
        // Monday 2026-06-08 21:59 -> inactive
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 21, 59, 0, 0, ZoneOffset.UTC)))
        // Monday 2026-06-08 22:00 -> active
        assertTrue(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 22, 0, 0, 0, ZoneOffset.UTC)))
    }

    @Test
    fun `equal start and end represents full day on active days only`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays = setOf(DayOfWeek.MONDAY),
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 9 * 60,
            )
        assertTrue(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 3, 0, 0, 0, ZoneOffset.UTC)))
        assertFalse(config.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 9, 12, 0, 0, 0, ZoneOffset.UTC)))
    }

    @Test
    fun `timezone offset changes local day and hour evaluation`() {
        val config =
            WorkingHoursConfig(
                enabled = true,
                activeDays = setOf(DayOfWeek.MONDAY),
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 18 * 60,
            )
        // Monday 2026-06-08 02:00 UTC:
        // - In UTC: Monday 02:00 -> outside 09:00..18:00
        // - In UTC+8 (Asia/Shanghai): Monday 10:00 -> inside 09:00..18:00
        // - In UTC-7 (America/Los_Angeles): Sunday 19:00 -> inactive day & outside window
        val instantMs = LocalDateTime.of(2026, 6, 8, 2, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        assertFalse(config.isWithinWorkingHours(instantMs, ZoneOffset.UTC))
        assertTrue(config.isWithinWorkingHours(instantMs, ZoneId.of("Asia/Shanghai")))
        assertFalse(config.isWithinWorkingHours(instantMs, ZoneId.of("America/Los_Angeles")))
    }

    @Test
    fun `formatMinuteOfDay formats zero-padded 24-hour times`() {
        assertEquals("00:00", WorkingHoursConfig.formatMinuteOfDay(0))
        assertEquals("09:00", WorkingHoursConfig.formatMinuteOfDay(9 * 60))
        assertEquals("18:30", WorkingHoursConfig.formatMinuteOfDay(18 * 60 + 30))
        assertEquals("23:59", WorkingHoursConfig.formatMinuteOfDay(WorkingHoursConfig.MAX_MINUTE_OF_DAY))
    }
}
