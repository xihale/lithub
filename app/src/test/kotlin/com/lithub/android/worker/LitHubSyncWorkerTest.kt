package com.lithub.android.worker

import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.navigation.GitHubDeepLinkParser
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubSyncWorkerTest {
    private fun notification(
        subjectType: String,
        repoFullName: String = "xihale/lithub",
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
    fun `deepLinkUriFor routes pr, issue, and release notifications with anchors and ids`() {
        val prReviewUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "PullRequest",
                    subjectNumber = null,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/pulls/12",
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/pulls/comments/555111",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/pull/12#discussion_r555111", prReviewUri)
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 12, targetCommentId = 555111L),
            GitHubDeepLinkParser.parse(prReviewUri),
        )

        val issueCommentUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "issue",
                    subjectNumber = 88,
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/issues/comments/999",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/issues/88#issuecomment-999", issueCommentUri)
        assertEquals(
            IssueDetailRoute(owner = "xihale", repo = "lithub", number = 88, targetCommentId = 999L),
            GitHubDeepLinkParser.parse(issueCommentUri),
        )

        val releaseUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Release",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/releases/9876543210",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/releases?release_id=9876543210", releaseUri)
        assertEquals(
            LitHubRoute.RepoReleases(owner = "xihale", repo = "lithub", releaseId = 9876543210L),
            GitHubDeepLinkParser.parse(releaseUri),
        )
    }

    @Test
    fun `deepLinkUriFor routes commit, workflow run, and check suite notifications`() {
        val commitUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Commit",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/commits/afdb7fd1234567890",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/commit/afdb7fd1234567890", commitUri)
        assertEquals(
            LitHubRoute.CommitDetail(owner = "xihale", repo = "lithub", sha = "afdb7fd1234567890"),
            GitHubDeepLinkParser.parse(commitUri),
        )

        val workflowRunUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "WorkflowRun",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/actions/runs/445566",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/actions/runs/445566", workflowRunUri)
        assertEquals(
            LitHubRoute.WorkflowRunDetail(owner = "xihale", repo = "lithub", runId = 445566L),
            GitHubDeepLinkParser.parse(workflowRunUri),
        )

        val checkSuiteUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "CheckSuite"),
            )
        assertEquals("https://github.com/xihale/lithub/actions", checkSuiteUri)
        assertEquals(
            LitHubRoute.RepoActions(owner = "xihale", repo = "lithub"),
            GitHubDeepLinkParser.parse(checkSuiteUri),
        )
    }

    @Test
    fun `deepLinkUriFor routes web-only targets and fallbacks cleanly`() {
        val discussionUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(
                    subjectType = "Discussion",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/discussions/7",
                ),
            )
        assertEquals("https://github.com/xihale/lithub/discussions/7", discussionUri)
        assertNull(GitHubDeepLinkParser.parse(discussionUri))

        val securityUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryVulnerabilityAlert"),
            )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", securityUri)
        assertNull(GitHubDeepLinkParser.parse(securityUri))

        val dependabotUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryDependabotAlertsThread"),
            )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", dependabotUri)
        assertNull(GitHubDeepLinkParser.parse(dependabotUri))

        val invitationUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "RepositoryInvitation"),
            )
        assertEquals("https://github.com/xihale/lithub/invitations", invitationUri)
        assertNull(GitHubDeepLinkParser.parse(invitationUri))

        val unknownTypeUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "FutureGitHubType"),
            )
        assertEquals("https://github.com/xihale/lithub", unknownTypeUri)
        assertEquals(LitHubRoute.Repo(owner = "xihale", name = "lithub"), GitHubDeepLinkParser.parse(unknownTypeUri))

        val invalidRepoUri =
            LitHubSyncWorker.deepLinkUriFor(
                notification(subjectType = "Issue", repoFullName = "invalid", subjectNumber = 1),
            )
        assertEquals("lithub://tab/inbox", invalidRepoUri)
    }
}
