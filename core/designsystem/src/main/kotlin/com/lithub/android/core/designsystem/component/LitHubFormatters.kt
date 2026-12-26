package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val ShortDateSameYearEnFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val ShortDateOtherYearEnFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
private val ShortDateSameYearZhFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE)
private val ShortDateOtherYearZhFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.SIMPLIFIED_CHINESE)

private const val INSTANT_CACHE_MAX_SIZE = 512
private val parsedInstantCache =
    object : LinkedHashMap<String, Instant>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Instant>?): Boolean =
            size > INSTANT_CACHE_MAX_SIZE
    }

enum class RelativeTimeStyle {
    DEFAULT,
    COMPACT,
}

/**
 * Formats integer counts compactly for GitHub stats:
 * - `42` -> `"42"`
 * - `1_000` -> `"1k"`
 * - `12_430` -> `"12.4k"`
 * - `1_250_000` -> `"1.3M"`
 */
fun formatCompactCount(count: Int): String = formatCompactCount(count.toLong())

fun formatCompactCount(count: Long): String {
    val absCount = kotlin.math.abs(count)
    val sign = if (count < 0L) "-" else ""
    return when {
        absCount < 1_000L -> "$sign$absCount"
        absCount < 1_000_000L -> {
            val value = absCount / 1_000.0
            "$sign${formatOneDecimal(value)}k"
        }
        absCount < 1_000_000_000L -> {
            val value = absCount / 1_000_000.0
            "$sign${formatOneDecimal(value)}M"
        }
        else -> {
            val value = absCount / 1_000_000_000.0
            "$sign${formatOneDecimal(value)}B"
        }
    }
}

private fun formatOneDecimal(value: Double): String {
    val tenths = kotlin.math.round(value * 10.0).toLong()
    val whole = tenths / 10L
    val frac = tenths % 10L
    return if (frac == 0L) whole.toString() else "$whole.$frac"
}

/**
 * Composable helper that formats [raw] relative time using the active Compose configuration locale,
 * automatically updating when the user switches app language.
 */
@Composable
fun rememberFormattedRelativeTime(
    raw: String,
    style: RelativeTimeStyle = RelativeTimeStyle.DEFAULT,
): String {
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    return remember(raw, style, locale) {
        formatRelativeTime(raw = raw, locale = locale, style = style)
    }
}

/**
 * Formats an ISO-8601 timestamp (e.g. `2026-12-17T03:00:00Z`) into a concise
 * human-readable relative string according to [locale] and [style]:
 * - English DEFAULT: `"just now"`, `"5m ago"`, `"2h ago"`, `"3d ago"`, `"Dec 12"`, `"Dec 12, 2024"`
 * - English COMPACT: `"just now"`, `"5m"`, `"2h"`, `"3d"`, `"Dec 12"`, `"Dec 12, 2024"`
 * - Chinese DEFAULT: `"刚刚"`, `"5分钟前"`, `"2小时前"`, `"3天前"`, `"12月12日"`, `"2024年12月12日"`
 * - Chinese COMPACT: `"刚刚"`, `"5分钟"`, `"2小时"`, `"3天"`, `"12月12日"`, `"2024年12月12日"`
 *
 * Already-relative or non-ISO strings are passed through unchanged.
 */
fun formatRelativeTime(
    raw: String,
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
    style: RelativeTimeStyle = RelativeTimeStyle.DEFAULT,
): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""

    val parsed = parseIsoInstantOrNull(trimmed) ?: return trimmed
    val seconds = Duration.between(parsed, now).seconds
    val isChinese = locale.language.equals("zh", ignoreCase = true)

    if (seconds < 0L) {
        val futureMinutes = (-seconds) / 60L
        return if (isChinese) {
            when {
                futureMinutes < 1L -> "刚刚"
                futureMinutes < 60L -> "${futureMinutes}分钟后"
                futureMinutes < 1_440L -> "${futureMinutes / 60L}小时后"
                else -> formatShortDate(parsed, now, zoneId, locale)
            }
        } else {
            when {
                futureMinutes < 1L -> "just now"
                futureMinutes < 60L -> "in ${futureMinutes}m"
                futureMinutes < 1_440L -> "in ${futureMinutes / 60L}h"
                else -> formatShortDate(parsed, now, zoneId, locale)
            }
        }
    }

    return if (isChinese) {
        val suffix = if (style == RelativeTimeStyle.COMPACT) "" else "前"
        when {
            seconds < 45L -> "刚刚"
            seconds < 3_600L -> "${(seconds / 60L).coerceAtLeast(1L)}分钟$suffix"
            seconds < 86_400L -> "${seconds / 3_600L}小时$suffix"
            seconds < 604_800L -> "${seconds / 86_400L}天$suffix"
            seconds < 2_592_000L -> "${seconds / 604_800L}周$suffix"
            else -> formatShortDate(parsed, now, zoneId, locale)
        }
    } else {
        val suffix = if (style == RelativeTimeStyle.COMPACT) "" else " ago"
        when {
            seconds < 45L -> "just now"
            seconds < 3_600L -> "${(seconds / 60L).coerceAtLeast(1L)}m$suffix"
            seconds < 86_400L -> "${seconds / 3_600L}h$suffix"
            seconds < 604_800L -> "${seconds / 86_400L}d$suffix"
            seconds < 2_592_000L -> "${seconds / 604_800L}w$suffix"
            else -> formatShortDate(parsed, now, zoneId, locale)
        }
    }
}

private fun formatShortDate(
    instant: Instant,
    now: Instant,
    zoneId: ZoneId,
    locale: Locale,
): String {
    val targetDate = instant.atZone(zoneId)
    val nowDate = now.atZone(zoneId)
    val isChinese = locale.language.equals("zh", ignoreCase = true)
    return if (isChinese) {
        if (targetDate.year == nowDate.year) {
            ShortDateSameYearZhFormatter.format(targetDate)
        } else {
            ShortDateOtherYearZhFormatter.format(targetDate)
        }
    } else {
        if (targetDate.year == nowDate.year) {
            ShortDateSameYearEnFormatter.format(targetDate)
        } else {
            ShortDateOtherYearEnFormatter.format(targetDate)
        }
    }
}

private fun parseIsoInstantOrNull(text: String): Instant? {
    // Fast-path reject strings that clearly aren't ISO-8601 timestamps (e.g. "2h ago")
    if (text.length < 10 || !text[0].isDigit() || text[4] != '-') return null
    synchronized(parsedInstantCache) {
        parsedInstantCache[text]?.let { return it }
    }
    val parsed =
        try {
            val last = text[text.length - 1]
            when {
                last == 'Z' || last == 'z' -> Instant.parse(text)
                text.indexOf('[') >= 0 -> ZonedDateTime.parse(text).toInstant()
                else -> OffsetDateTime.parse(text).toInstant()
            }
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(text)
            } catch (_: DateTimeParseException) {
                try {
                    OffsetDateTime.parse(text).toInstant()
                } catch (_: DateTimeParseException) {
                    try {
                        ZonedDateTime.parse(text).toInstant()
                    } catch (_: DateTimeParseException) {
                        null
                    }
                }
            }
        }
    if (parsed != null) {
        synchronized(parsedInstantCache) {
            parsedInstantCache[text] = parsed
        }
    }
    return parsed
}
