package com.lithub.android.feature.inbox

import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationRoutingTest {
    private fun notification(
        subjectType: String,
        repoFullName: String = "xihale/easytier-android",
        subjectNumber: Int? = null,
        subjectUrl: String? = null,
        latestCommentUrl: String? = null,
    ) = NotificationItem(
        id = "n-1",
        repoFullName = repoFullName,
        title = "Sample notification",
        subjectType = subjectType,
        subjectNumber = subjectNumber,
        reason = NotificationReason.MENTION,
        authorLogin = "xihale",
        updatedAtRelative = "2m",
        subjectUrl = subjectUrl,
        latestCommentUrl = latestCommentUrl,
    )

    @Test
    fun `release notification extracts id from subjectUrl`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Release",
                    subjectNumber = 123456,
                    subjectUrl = "https://api.github.com/repos/xihale/easytier-android/releases/9876543210",
                ),
            )
        assertEquals(
            NotificationDestination.Release(
                owner = "xihale",
                repo = "easytier-android",
                releaseId = 9876543210L,
            ),
            dest,
        )
    }

    @Test
    fun `release notification falls back to subjectNumber when url missing`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Release",
                    subjectNumber = 42,
                    subjectUrl = null,
                ),
            )
        assertEquals(
            NotificationDestination.Release(
                owner = "xihale",
                repo = "easytier-android",
                releaseId = 42L,
            ),
            dest,
        )
    }

    @Test
    fun `issue notification extracts latest issue comment id`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Issue",
                    repoFullName = "D4vidDf/HyperBridge",
                    subjectNumber = 88,
                    subjectUrl = "https://api.github.com/repos/D4vidDf/HyperBridge/issues/88",
                    latestCommentUrl = "https://api.github.com/repos/D4vidDf/HyperBridge/issues/comments/2849123456",
                ),
            )
        assertEquals(
            NotificationDestination.Issue(
                owner = "D4vidDf",
                repo = "HyperBridge",
                number = 88,
                targetCommentId = 2849123456L,
            ),
            dest,
        )
    }

    @Test
    fun `pull request notification ignores pulls review comment id for timeline scroll`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "PullRequest",
                    subjectNumber = 12,
                    subjectUrl = "https://api.github.com/repos/xihale/easytier-android/pulls/12",
                    latestCommentUrl = "https://api.github.com/repos/xihale/easytier-android/pulls/comments/555111",
                ),
            )
        assertEquals(
            NotificationDestination.PullRequest(
                repoFullName = "xihale/easytier-android",
                number = 12,
                targetCommentId = null,
            ),
            dest,
        )
    }

    @Test
    fun `commit notification extracts sha`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Commit",
                    subjectUrl = "https://api.github.com/repos/xihale/easytier-android/commits/afdb7fd1234567890",
                ),
            )
        assertEquals(
            NotificationDestination.Commit(
                owner = "xihale",
                repo = "easytier-android",
                sha = "afdb7fd1234567890",
            ),
            dest,
        )
    }

    @Test
    fun `check suite notification routes to actions`() {
        val dest =
            resolveNotificationDestination(
                notification(subjectType = "CheckSuite"),
            )
        assertEquals(
            NotificationDestination.Actions(
                owner = "xihale",
                repo = "easytier-android",
            ),
            dest,
        )
    }

    @Test
    fun `discussion notification routes to native discussion detail when number present`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Discussion",
                    subjectUrl = "https://api.github.com/repos/xihale/easytier-android/discussions/7",
                ),
            )
        assertEquals(
            NotificationDestination.Discussion(
                owner = "xihale",
                repo = "easytier-android",
                number = 7,
            ),
            dest,
        )
    }

    @Test
    fun `discussion notification uses subjectNumber when subjectUrl missing`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "Discussion",
                    subjectNumber = 19,
                    subjectUrl = null,
                ),
            )
        assertEquals(
            NotificationDestination.Discussion(
                owner = "xihale",
                repo = "easytier-android",
                number = 19,
            ),
            dest,
        )
    }

    @Test
    fun `discussion notification falls back to repository when number missing or invalid`() {
        val missingNumber =
            resolveNotificationDestination(
                notification(
                    subjectType = "Discussion",
                    subjectNumber = null,
                    subjectUrl = null,
                ),
            )
        assertEquals(
            NotificationDestination.Repository(
                owner = "xihale",
                repo = "easytier-android",
            ),
            missingNumber,
        )

        val zeroNumber =
            resolveNotificationDestination(
                notification(
                    subjectType = "Discussion",
                    subjectNumber = 0,
                    subjectUrl = "https://api.github.com/repos/xihale/easytier-android/discussions/0",
                ),
            )
        assertEquals(
            NotificationDestination.Repository(
                owner = "xihale",
                repo = "easytier-android",
            ),
            zeroNumber,
        )
    }

    @Test
    fun `invalid repo full name returns null`() {
        assertNull(
            resolveNotificationDestination(
                notification(subjectType = "Issue", repoFullName = "invalid", subjectNumber = 1),
            ),
        )
    }
}
