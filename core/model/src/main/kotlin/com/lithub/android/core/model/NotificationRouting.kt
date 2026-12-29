package com.lithub.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class NotificationCommentKind {
    ISSUE_COMMENT,
    PULL_REQUEST_REVIEW_COMMENT,
}

data class NotificationCommentAnchor(
    val id: Long,
    val kind: NotificationCommentKind,
)

sealed interface NotificationDestination {
    fun toDeepLinkUri(webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL): String

    data class PullRequest(
        val repoFullName: String,
        val number: Int,
        val targetCommentId: Long? = null,
        val commentKind: NotificationCommentKind? =
            if (targetCommentId != null) NotificationCommentKind.ISSUE_COMMENT else null,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String {
            val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
            return "$base/$repoFullName/pull/$number${formatCommentFragment(targetCommentId, commentKind)}"
        }
    }

    data class Discussion(
        val owner: String,
        val repo: String,
        val number: Int? = null,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String {
            val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
            val validNumber = number?.takeIf { it > 0 }
            return if (validNumber != null) {
                "$base/$owner/$repo/discussions/$validNumber"
            } else {
                "$base/$owner/$repo/discussions"
            }
        }
    }

    data class Issue(
        val owner: String,
        val repo: String,
        val number: Int,
        val targetCommentId: Long? = null,
        val commentKind: NotificationCommentKind? =
            if (targetCommentId != null) NotificationCommentKind.ISSUE_COMMENT else null,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String {
            val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
            return "$base/$owner/$repo/issues/$number${formatCommentFragment(targetCommentId, commentKind)}"
        }
    }

    data class Release(
        val owner: String,
        val repo: String,
        val releaseId: Long? = null,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String {
            val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
            val validReleaseId = releaseId?.takeIf { it > 0L }
            return if (validReleaseId != null) {
                "$base/$owner/$repo/releases?release_id=$validReleaseId"
            } else {
                "$base/$owner/$repo/releases"
            }
        }
    }

    data class Commit(
        val owner: String,
        val repo: String,
        val sha: String,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String =
            "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/commit/$sha"
    }

    data class WorkflowRun(
        val owner: String,
        val repo: String,
        val runId: Long,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String =
            "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/actions/runs/$runId"
    }

    data class Actions(
        val owner: String,
        val repo: String,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String =
            "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/actions"
    }

    data class ExternalUrl(
        val url: String,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String = url
    }

    data class Repository(
        val owner: String,
        val repo: String,
    ) : NotificationDestination {
        override fun toDeepLinkUri(webBaseUrl: String): String =
            "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo"
    }
}

private val ISSUE_COMMENT_ID_REGEX = Regex("""/issues/comments/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val PULL_REVIEW_COMMENT_ID_REGEX = Regex("""/pulls/comments/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val RELEASE_ID_REGEX = Regex("""/releases/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val COMMIT_SHA_REGEX = Regex("""/commits?/([0-9a-fA-F]{7,40})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val DISCUSSION_NUMBER_REGEX = Regex("""/discussions/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val PR_NUMBER_REGEX = Regex("""/pulls?/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val ISSUE_NUMBER_REGEX = Regex("""/issues/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
private val WORKFLOW_RUN_ID_REGEX = Regex("""/actions/runs/(\d+)(?:[/?#]|$)""", RegexOption.IGNORE_CASE)

fun resolveNotificationDestination(
    item: NotificationItem,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): NotificationDestination? {
    val parts = item.repoFullName.split("/")
    val owner = parts.getOrNull(0)?.trim().orEmpty()
    val repo = parts.getOrNull(1)?.trim().orEmpty()
    if (parts.size != 2 || owner.isEmpty() || repo.isEmpty()) return null

    val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    val subjectUrl = item.subjectUrl?.trim().orEmpty()
    val commentAnchor = parseNotificationCommentAnchor(item.latestCommentUrl)

    return when (item.subjectType.trim().lowercase()) {
        "pullrequest" -> resolvePullRequestDestination(owner, repo, item.subjectNumber, subjectUrl, commentAnchor)
        "issue" -> resolveIssueDestination(owner, repo, item.subjectNumber, subjectUrl, commentAnchor)
        "release" -> resolveReleaseDestination(owner, repo, item.subjectNumber, subjectUrl)
        "commit" -> resolveCommitDestination(owner, repo, subjectUrl)
        "checksuite", "workflowrun" -> resolveWorkflowDestination(owner, repo, subjectUrl)
        "discussion" -> resolveDiscussionDestination(owner, repo, item.subjectNumber, subjectUrl)
        "repositoryvulnerabilityalert",
        "repositorydependabotalertsthread",
        -> NotificationDestination.ExternalUrl(url = "$base/$owner/$repo/security/dependabot")
        "repositoryadvisory" ->
            NotificationDestination.ExternalUrl(
                url = "$base/$owner/$repo/security/advisories",
            )
        "repositoryinvitation" ->
            NotificationDestination.ExternalUrl(
                url = "$base/$owner/$repo/invitations",
            )
        else -> NotificationDestination.Repository(owner = owner, repo = repo)
    }
}

fun parseNotificationCommentAnchor(commentUrl: String?): NotificationCommentAnchor? {
    val clean = commentUrl?.trim().orEmpty()
    if (clean.isEmpty()) return null

    val issueCommentId =
        ISSUE_COMMENT_ID_REGEX
            .find(clean)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
    val reviewCommentId =
        PULL_REVIEW_COMMENT_ID_REGEX
            .find(clean)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.takeIf { it > 0L }

    return when {
        issueCommentId != null ->
            NotificationCommentAnchor(
                id = issueCommentId,
                kind = NotificationCommentKind.ISSUE_COMMENT,
            )
        reviewCommentId != null ->
            NotificationCommentAnchor(
                id = reviewCommentId,
                kind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
            )
        else -> null
    }
}

private fun resolvePullRequestDestination(
    owner: String,
    repo: String,
    subjectNumber: Int?,
    subjectUrl: String,
    commentAnchor: NotificationCommentAnchor?,
): NotificationDestination {
    val number =
        subjectNumber?.takeIf { it > 0 }
            ?: PR_NUMBER_REGEX
                .find(subjectUrl)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
    return if (number != null) {
        NotificationDestination.PullRequest(
            repoFullName = "$owner/$repo",
            number = number,
            targetCommentId = commentAnchor?.id,
            commentKind = commentAnchor?.kind,
        )
    } else {
        NotificationDestination.Repository(owner = owner, repo = repo)
    }
}

private fun resolveIssueDestination(
    owner: String,
    repo: String,
    subjectNumber: Int?,
    subjectUrl: String,
    commentAnchor: NotificationCommentAnchor?,
): NotificationDestination {
    val number =
        subjectNumber?.takeIf { it > 0 }
            ?: ISSUE_NUMBER_REGEX
                .find(subjectUrl)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
    return if (number != null) {
        NotificationDestination.Issue(
            owner = owner,
            repo = repo,
            number = number,
            targetCommentId = commentAnchor?.id,
            commentKind = commentAnchor?.kind,
        )
    } else {
        NotificationDestination.Repository(owner = owner, repo = repo)
    }
}

private fun resolveReleaseDestination(
    owner: String,
    repo: String,
    subjectNumber: Int?,
    subjectUrl: String,
): NotificationDestination.Release {
    val releaseId =
        RELEASE_ID_REGEX
            .find(subjectUrl)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
            ?: subjectNumber?.takeIf { it > 0 }?.toLong()
    return NotificationDestination.Release(owner = owner, repo = repo, releaseId = releaseId)
}

private fun resolveCommitDestination(
    owner: String,
    repo: String,
    subjectUrl: String,
): NotificationDestination {
    val sha = COMMIT_SHA_REGEX.find(subjectUrl)?.groupValues?.get(1)
    return if (!sha.isNullOrBlank()) {
        NotificationDestination.Commit(owner = owner, repo = repo, sha = sha)
    } else {
        NotificationDestination.Repository(owner = owner, repo = repo)
    }
}

private fun resolveWorkflowDestination(
    owner: String,
    repo: String,
    subjectUrl: String,
): NotificationDestination {
    val runId =
        WORKFLOW_RUN_ID_REGEX
            .find(subjectUrl)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
    return if (runId != null) {
        NotificationDestination.WorkflowRun(owner = owner, repo = repo, runId = runId)
    } else {
        NotificationDestination.Actions(owner = owner, repo = repo)
    }
}

private fun resolveDiscussionDestination(
    owner: String,
    repo: String,
    subjectNumber: Int?,
    subjectUrl: String,
): NotificationDestination.Discussion {
    val number =
        subjectNumber?.takeIf { it > 0 }
            ?: DISCUSSION_NUMBER_REGEX
                .find(subjectUrl)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
    return NotificationDestination.Discussion(owner = owner, repo = repo, number = number)
}

private fun formatCommentFragment(
    targetCommentId: Long?,
    commentKind: NotificationCommentKind?,
): String {
    val validId = targetCommentId?.takeIf { it > 0L } ?: return ""
    return when (commentKind) {
        NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT -> "#discussion_r$validId"
        NotificationCommentKind.ISSUE_COMMENT, null -> "#issuecomment-$validId"
    }
}
