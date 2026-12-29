package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationRoutingTest {
    private fun notification(
        subjectType: String,
        repoFullName: String = "xihale/lithub",
        subjectNumber: Int? = null,
        subjectUrl: String? = null,
        latestCommentUrl: String? = null,
    ) = NotificationItem(
        id = "notif-1",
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
    fun `resolves pull request with issue comment and review comment anchors case-insensitively`() {
        val reviewDest =
            resolveNotificationDestination(
                notification(
                    subjectType = "pullrequest",
                    subjectNumber = null,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/pulls/42",
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/pulls/comments/555111",
                ),
            )
        assertEquals(
            NotificationDestination.PullRequest(
                repoFullName = "xihale/lithub",
                number = 42,
                targetCommentId = 555111L,
                commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
            ),
            reviewDest,
        )
        assertEquals("https://github.com/xihale/lithub/pull/42#discussion_r555111", reviewDest?.toDeepLinkUri())

        val issueCommentDest =
            resolveNotificationDestination(
                notification(
                    subjectType = "PULLREQUEST",
                    subjectNumber = 42,
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/issues/comments/777222",
                ),
            )
        assertEquals(
            NotificationDestination.PullRequest(
                repoFullName = "xihale/lithub",
                number = 42,
                targetCommentId = 777222L,
                commentKind = NotificationCommentKind.ISSUE_COMMENT,
            ),
            issueCommentDest,
        )
        assertEquals("https://github.com/xihale/lithub/pull/42#issuecomment-777222", issueCommentDest?.toDeepLinkUri())
    }

    @Test
    fun `resolves issue with subjectUrl fallback and comment anchor`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "issue",
                    subjectNumber = null,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/issues/88",
                    latestCommentUrl = "https://api.github.com/repos/xihale/lithub/issues/comments/2849123456",
                ),
            )
        assertEquals(
            NotificationDestination.Issue(
                owner = "xihale",
                repo = "lithub",
                number = 88,
                targetCommentId = 2849123456L,
                commentKind = NotificationCommentKind.ISSUE_COMMENT,
            ),
            dest,
        )
        assertEquals("https://github.com/xihale/lithub/issues/88#issuecomment-2849123456", dest?.toDeepLinkUri())
    }

    @Test
    fun `resolves release from subjectUrl, subjectNumber fallback, and without id`() {
        val fromUrl =
            resolveNotificationDestination(
                notification(
                    subjectType = "release",
                    subjectNumber = 123,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/releases/9876543210",
                ),
            )
        assertEquals(
            NotificationDestination.Release(owner = "xihale", repo = "lithub", releaseId = 9876543210L),
            fromUrl,
        )
        assertEquals("https://github.com/xihale/lithub/releases?release_id=9876543210", fromUrl?.toDeepLinkUri())

        val fromNumber =
            resolveNotificationDestination(
                notification(subjectType = "Release", subjectNumber = 42, subjectUrl = null),
            )
        assertEquals(
            NotificationDestination.Release(owner = "xihale", repo = "lithub", releaseId = 42L),
            fromNumber,
        )
        assertEquals("https://github.com/xihale/lithub/releases?release_id=42", fromNumber?.toDeepLinkUri())

        val withoutId =
            resolveNotificationDestination(
                notification(subjectType = "Release", subjectNumber = null, subjectUrl = null),
            )
        assertEquals(
            NotificationDestination.Release(owner = "xihale", repo = "lithub", releaseId = null),
            withoutId,
        )
        assertEquals("https://github.com/xihale/lithub/releases", withoutId?.toDeepLinkUri())
    }

    @Test
    fun `resolves commit from subjectUrl and falls back to repository when sha missing`() {
        val dest =
            resolveNotificationDestination(
                notification(
                    subjectType = "commit",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/commits/afdb7fd1234567890",
                ),
            )
        assertEquals(
            NotificationDestination.Commit(owner = "xihale", repo = "lithub", sha = "afdb7fd1234567890"),
            dest,
        )
        assertEquals("https://github.com/xihale/lithub/commit/afdb7fd1234567890", dest?.toDeepLinkUri())

        val fallback = resolveNotificationDestination(notification(subjectType = "Commit", subjectUrl = null))
        assertEquals(NotificationDestination.Repository(owner = "xihale", repo = "lithub"), fallback)
        assertEquals("https://github.com/xihale/lithub", fallback?.toDeepLinkUri())
    }

    @Test
    fun `resolves workflow run and check suite to workflow run detail or actions`() {
        val workflowWithRunId =
            resolveNotificationDestination(
                notification(
                    subjectType = "workflowrun",
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/actions/runs/9876543210",
                ),
            )
        assertEquals(
            NotificationDestination.WorkflowRun(owner = "xihale", repo = "lithub", runId = 9876543210L),
            workflowWithRunId,
        )
        assertEquals("https://github.com/xihale/lithub/actions/runs/9876543210", workflowWithRunId?.toDeepLinkUri())

        val checkSuiteWithRunId =
            resolveNotificationDestination(
                notification(
                    subjectType = "CheckSuite",
                    subjectUrl = "https://github.com/xihale/lithub/actions/runs/12345/job/67890",
                ),
            )
        assertEquals(
            NotificationDestination.WorkflowRun(owner = "xihale", repo = "lithub", runId = 12345L),
            checkSuiteWithRunId,
        )
        assertEquals("https://github.com/xihale/lithub/actions/runs/12345", checkSuiteWithRunId?.toDeepLinkUri())

        val workflowWithoutRunId =
            resolveNotificationDestination(
                notification(subjectType = "WorkflowRun", subjectUrl = null),
            )
        assertEquals(NotificationDestination.Actions(owner = "xihale", repo = "lithub"), workflowWithoutRunId)
        assertEquals("https://github.com/xihale/lithub/actions", workflowWithoutRunId?.toDeepLinkUri())

        val checkSuiteWithoutRunId =
            resolveNotificationDestination(
                notification(subjectType = "checksuite", subjectUrl = null),
            )
        assertEquals(NotificationDestination.Actions(owner = "xihale", repo = "lithub"), checkSuiteWithoutRunId)
        assertEquals("https://github.com/xihale/lithub/actions", checkSuiteWithoutRunId?.toDeepLinkUri())
    }

    @Test
    fun `resolves discussion, security alerts, and repository invitations to external urls`() {
        val discussion =
            resolveNotificationDestination(
                notification(
                    subjectType = "discussion",
                    subjectNumber = null,
                    subjectUrl = "https://api.github.com/repos/xihale/lithub/discussions/7",
                ),
            )
        assertEquals(
            NotificationDestination.Discussion(owner = "xihale", repo = "lithub", number = 7),
            discussion,
        )
        assertEquals("https://github.com/xihale/lithub/discussions/7", discussion?.toDeepLinkUri())

        val vulnAlert =
            resolveNotificationDestination(
                notification(subjectType = "repositoryvulnerabilityalert"),
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://github.com/xihale/lithub/security/dependabot"),
            vulnAlert,
        )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", vulnAlert?.toDeepLinkUri())

        val dependabotThread =
            resolveNotificationDestination(
                notification(subjectType = "RepositoryDependabotAlertsThread"),
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://github.com/xihale/lithub/security/dependabot"),
            dependabotThread,
        )
        assertEquals("https://github.com/xihale/lithub/security/dependabot", dependabotThread?.toDeepLinkUri())

        val advisory =
            resolveNotificationDestination(
                notification(subjectType = "RepositoryAdvisory"),
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://github.com/xihale/lithub/security/advisories"),
            advisory,
        )
        assertEquals("https://github.com/xihale/lithub/security/advisories", advisory?.toDeepLinkUri())

        val advisoryLowercase =
            resolveNotificationDestination(
                notification(subjectType = "repositoryadvisory"),
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://github.com/xihale/lithub/security/advisories"),
            advisoryLowercase,
        )

        val invitation =
            resolveNotificationDestination(
                notification(subjectType = "repositoryinvitation"),
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://github.com/xihale/lithub/invitations"),
            invitation,
        )
        assertEquals("https://github.com/xihale/lithub/invitations", invitation?.toDeepLinkUri())
    }

    @Test
    fun `resolves discussion without number to discussions list destination`() {
        val discussionWithoutNumber =
            resolveNotificationDestination(
                notification(
                    subjectType = "Discussion",
                    subjectNumber = null,
                    subjectUrl = null,
                ),
            )
        assertEquals(
            NotificationDestination.Discussion(owner = "xihale", repo = "lithub", number = null),
            discussionWithoutNumber,
        )
        assertEquals("https://github.com/xihale/lithub/discussions", discussionWithoutNumber?.toDeepLinkUri())
        assertEquals(
            "https://github.com/xihale/lithub/discussions",
            NotificationDestination.Discussion(owner = "xihale", repo = "lithub", number = 0).toDeepLinkUri(),
        )
    }

    @Test
    fun `falls back to repository for unknown subject types and returns null for invalid repoFullName`() {
        val unknown = resolveNotificationDestination(notification(subjectType = "UnknownFutureType"))
        assertEquals(NotificationDestination.Repository(owner = "xihale", repo = "lithub"), unknown)
        assertEquals("https://github.com/xihale/lithub", unknown?.toDeepLinkUri())

        assertNull(resolveNotificationDestination(notification(subjectType = "Issue", repoFullName = "invalid")))
        assertNull(resolveNotificationDestination(notification(subjectType = "Issue", repoFullName = "owner/")))
        assertNull(resolveNotificationDestination(notification(subjectType = "Issue", repoFullName = "/repo")))
        assertNull(resolveNotificationDestination(notification(subjectType = "Issue", repoFullName = "a/b/c")))
    }

    @Test
    fun `notification deep links and external URLs honor custom GHES webBaseUrl`() {
        val ghes = "https://git.corp.example/"
        val pr =
            resolveNotificationDestination(
                notification(
                    subjectType = "PullRequest",
                    subjectUrl = "https://git.corp.example/api/v3/repos/xihale/lithub/pulls/12",
                ),
                webBaseUrl = ghes,
            )
        assertEquals("https://git.corp.example/xihale/lithub/pull/12", pr?.toDeepLinkUri(ghes))

        val issue =
            resolveNotificationDestination(
                notification(
                    subjectType = "Issue",
                    subjectUrl = "https://git.corp.example/api/v3/repos/xihale/lithub/issues/34",
                ),
                webBaseUrl = ghes,
            )
        assertEquals("https://git.corp.example/xihale/lithub/issues/34", issue?.toDeepLinkUri(ghes))

        val dependabot =
            resolveNotificationDestination(
                notification(subjectType = "RepositoryDependabotAlertsThread"),
                webBaseUrl = ghes,
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://git.corp.example/xihale/lithub/security/dependabot"),
            dependabot,
        )
        assertEquals(
            "https://git.corp.example/xihale/lithub/security/dependabot",
            dependabot?.toDeepLinkUri(ghes),
        )

        val invitation =
            resolveNotificationDestination(
                notification(subjectType = "RepositoryInvitation"),
                webBaseUrl = ghes,
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://git.corp.example/xihale/lithub/invitations"),
            invitation,
        )

        val advisory =
            resolveNotificationDestination(
                notification(subjectType = "RepositoryAdvisory"),
                webBaseUrl = ghes,
            )
        assertEquals(
            NotificationDestination.ExternalUrl("https://git.corp.example/xihale/lithub/security/advisories"),
            advisory,
        )
        assertEquals(
            "https://git.corp.example/xihale/lithub/security/advisories",
            advisory?.toDeepLinkUri(ghes),
        )
    }
}
