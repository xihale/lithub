package com.lithub.android.worker

import com.lithub.android.core.model.NotificationReason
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
}
