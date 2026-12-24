package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class LitHubFormattersTest {
    private val fixedNow = Instant.parse("2026-12-22T12:00:00Z")
    private val utc = ZoneOffset.UTC

    @Test
    fun formatRelativeTime_formatsEnglishDefaultAndCompact() {
        assertEquals("just now", formatRelativeTime("2026-12-22T11:59:40Z", fixedNow, utc, Locale.ENGLISH))
        assertEquals("5m ago", formatRelativeTime("2026-12-22T11:55:00Z", fixedNow, utc, Locale.ENGLISH))
        assertEquals(
            "5m",
            formatRelativeTime("2026-12-22T11:55:00Z", fixedNow, utc, Locale.ENGLISH, RelativeTimeStyle.COMPACT),
        )
        assertEquals("2h ago", formatRelativeTime("2026-12-22T10:00:00Z", fixedNow, utc, Locale.ENGLISH))
        assertEquals(
            "2h",
            formatRelativeTime("2026-12-22T10:00:00Z", fixedNow, utc, Locale.ENGLISH, RelativeTimeStyle.COMPACT),
        )
        assertEquals("3d ago", formatRelativeTime("2026-12-19T12:00:00Z", fixedNow, utc, Locale.ENGLISH))
        assertEquals(
            "3d",
            formatRelativeTime("2026-12-19T12:00:00Z", fixedNow, utc, Locale.ENGLISH, RelativeTimeStyle.COMPACT),
        )
        assertEquals("Oct 10", formatRelativeTime("2026-10-10T12:00:00Z", fixedNow, utc, Locale.ENGLISH))
        assertEquals("Oct 10, 2024", formatRelativeTime("2024-10-10T12:00:00Z", fixedNow, utc, Locale.ENGLISH))
    }

    @Test
    fun formatRelativeTime_formatsChineseDefaultAndCompact() {
        assertEquals("刚刚", formatRelativeTime("2026-12-22T11:59:40Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE))
        assertEquals("5分钟前", formatRelativeTime("2026-12-22T11:55:00Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE))
        assertEquals(
            "5分钟",
            formatRelativeTime(
                "2026-12-22T11:55:00Z",
                fixedNow,
                utc,
                Locale.SIMPLIFIED_CHINESE,
                RelativeTimeStyle.COMPACT,
            ),
        )
        assertEquals("2小时前", formatRelativeTime("2026-12-22T10:00:00Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE))
        assertEquals(
            "2小时",
            formatRelativeTime(
                "2026-12-22T10:00:00Z",
                fixedNow,
                utc,
                Locale.SIMPLIFIED_CHINESE,
                RelativeTimeStyle.COMPACT,
            ),
        )
        assertEquals("3天前", formatRelativeTime("2026-12-19T12:00:00Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE))
        assertEquals(
            "3天",
            formatRelativeTime(
                "2026-12-19T12:00:00Z",
                fixedNow,
                utc,
                Locale.SIMPLIFIED_CHINESE,
                RelativeTimeStyle.COMPACT,
            ),
        )
        assertEquals("10月10日", formatRelativeTime("2026-10-10T12:00:00Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE))
        assertEquals(
            "2024年10月10日",
            formatRelativeTime("2024-10-10T12:00:00Z", fixedNow, utc, Locale.SIMPLIFIED_CHINESE),
        )
    }
}
