package com.lithub.android.core.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Configuration for local working-hours notification scheduling and deferred catch-up digests.
 *
 * Disabled by default for existing installations so current notification behavior is preserved
 * until the user opts in.
 */
data class WorkingHoursConfig(
    val enabled: Boolean = false,
    val activeDays: Set<DayOfWeek> = DEFAULT_ACTIVE_DAYS,
    val startMinuteOfDay: Int = DEFAULT_START_MINUTE,
    val endMinuteOfDay: Int = DEFAULT_END_MINUTE,
    val deferredDigestEnabled: Boolean = true,
    val securityAlertsBypassWorkingHours: Boolean = false,
) {
    fun normalized(): WorkingHoursConfig =
        copy(
            startMinuteOfDay = startMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY),
            endMinuteOfDay = endMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY),
        )

    /**
     * Evaluates whether [instantMs] in [zoneId] falls inside the configured working-hours window.
     *
     * Returns `true` when working hours are disabled (alerts are always allowed).
     * Returns `false` when enabled with an empty [activeDays] set.
     * Supports standard daytime windows (`start < end`), overnight windows crossing midnight
     * (`start > end`), and full-day active windows (`start == end`).
     */
    fun isWithinWorkingHours(
        instantMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (!enabled) return true
        val dateTime = Instant.ofEpochMilli(instantMs).atZone(zoneId)
        return isWithinWorkingHours(dateTime)
    }

    fun isWithinWorkingHours(dateTime: ZonedDateTime): Boolean {
        if (!enabled) return true
        if (activeDays.isEmpty()) return false

        val start = startMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val end = endMinuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val currentMinute = dateTime.hour * MINUTES_PER_HOUR + dateTime.minute
        val today = dateTime.dayOfWeek

        return when {
            start == end -> today in activeDays
            start < end -> today in activeDays && currentMinute >= start && currentMinute < end
            else -> {
                val inEveningPortion = today in activeDays && currentMinute >= start
                val inMorningPortion = today.minus(1) in activeDays && currentMinute < end
                inEveningPortion || inMorningPortion
            }
        }
    }

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
        const val MAX_MINUTE_OF_DAY = MINUTES_PER_DAY - 1
        const val DEFAULT_START_MINUTE = 9 * MINUTES_PER_HOUR
        const val DEFAULT_END_MINUTE = 18 * MINUTES_PER_HOUR

        val DEFAULT_ACTIVE_DAYS: Set<DayOfWeek> =
            setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
            )

        val ORDERED_DAYS: List<DayOfWeek> =
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY,
            )

        val DEFAULT_ALERT_REASONS: Set<NotificationReason> =
            setOf(
                NotificationReason.MENTION,
                NotificationReason.TEAM_MENTION,
                NotificationReason.REVIEW_REQUESTED,
                NotificationReason.ASSIGN,
                NotificationReason.SECURITY_ALERT,
                NotificationReason.APPROVAL_REQUESTED,
            )

        val CONFIGURABLE_ALERT_REASONS: List<NotificationReason> =
            listOf(
                NotificationReason.REVIEW_REQUESTED,
                NotificationReason.MENTION,
                NotificationReason.TEAM_MENTION,
                NotificationReason.ASSIGN,
                NotificationReason.APPROVAL_REQUESTED,
                NotificationReason.SECURITY_ALERT,
                NotificationReason.COMMENT,
                NotificationReason.AUTHOR,
                NotificationReason.CI_ACTIVITY,
                NotificationReason.STATE_CHANGE,
                NotificationReason.INVITATION,
                NotificationReason.SUBSCRIBED,
            )

        val Default = WorkingHoursConfig()

        fun formatMinuteOfDay(minuteOfDay: Int): String {
            val clamped = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
            val hour = clamped / MINUTES_PER_HOUR
            val minute = clamped % MINUTES_PER_HOUR
            return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
        }
    }
}
