package com.lithub.android.worker

import com.lithub.android.core.model.NotificationReason
import java.time.Instant
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubSyncWorkerTest {
    @Test
    fun `isHighPriorityReason includes urgent reasons and excludes passive and fallback reasons`() {
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.MENTION))
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.TEAM_MENTION))
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.REVIEW_REQUESTED))
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.ASSIGN))
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.SECURITY_ALERT))
        assertTrue(LitHubSyncWorker.isHighPriorityReason(NotificationReason.APPROVAL_REQUESTED))

        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.SUBSCRIBED))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.AUTHOR))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.COMMENT))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.CI_ACTIVITY))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.STATE_CHANGE))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.MANUAL))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.INVITATION))
        assertFalse(LitHubSyncWorker.isHighPriorityReason(NotificationReason.OTHER))
    }

    @Test
    fun `reasonLabel provides non-blank label for every NotificationReason`() {
        NotificationReason.entries.forEach { reason ->
            assertTrue(
                "Expected non-blank label for $reason",
                LitHubSyncWorker.reasonLabel(reason).isNotBlank(),
            )
        }
    }

    @Test
    fun `estimateNotificationTimestampMs parses ISO-8601 UTC and offset timestamps first`() {
        val nowMs = 1_800_000_000_000L
        val utcIso = "2026-04-10T12:30:00Z"
        val offsetIso = "2026-04-10T20:30:00+08:00"
        val expectedMs = Instant.parse(utcIso).toEpochMilli()

        assertEquals(expectedMs, LitHubSyncWorker.estimateNotificationTimestampMs(utcIso, nowMs))
        assertEquals(expectedMs, LitHubSyncWorker.estimateNotificationTimestampMs(offsetIso, nowMs))
    }

    @Test
    fun `estimateNotificationTimestampMs falls back to legacy English relative timestamps`() {
        val nowMs = 1_800_000_000_000L

        assertEquals(nowMs, LitHubSyncWorker.estimateNotificationTimestampMs("Just now", nowMs))
        assertEquals(
            nowMs - TimeUnit.MINUTES.toMillis(5),
            LitHubSyncWorker.estimateNotificationTimestampMs("5m ago", nowMs),
        )
        assertEquals(
            nowMs - TimeUnit.HOURS.toMillis(2),
            LitHubSyncWorker.estimateNotificationTimestampMs("2h ago", nowMs),
        )
        assertEquals(
            nowMs - TimeUnit.DAYS.toMillis(3),
            LitHubSyncWorker.estimateNotificationTimestampMs("3d ago", nowMs),
        )
        assertEquals(nowMs, LitHubSyncWorker.estimateNotificationTimestampMs("", nowMs))
    }
}
