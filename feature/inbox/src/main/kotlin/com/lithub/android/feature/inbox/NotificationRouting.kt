package com.lithub.android.feature.inbox

import com.lithub.android.core.model.NotificationItem

sealed interface NotificationDestination {
    data class PullRequest(val repoFullName: String, val number: Int, val targetCommentId: Long? = null) :
        NotificationDestination

    data class Issue(val owner: String, val repo: String, val number: Int, val targetCommentId: Long? = null) :
        NotificationDestination

    data class Release(val owner: String, val repo: String, val releaseId: Long? = null) : NotificationDestination

    data class Commit(val owner: String, val repo: String, val sha: String) : NotificationDestination

    data class Actions(val owner: String, val repo: String) : NotificationDestination

    data class Discussion(val owner: String, val repo: String, val number: Int) : NotificationDestination

    data class ExternalUrl(val url: String) : NotificationDestination

    data class Repository(val owner: String, val repo: String) : NotificationDestination
}

private val ISSUE_COMMENT_ID_REGEX = Regex("""/issues/comments/(\d+)(?:[/?#]|$)""")
private val RELEASE_ID_REGEX = Regex("""/releases/(\d+)(?:[/?#]|$)""")
private val COMMIT_SHA_REGEX = Regex("""/commits/([0-9a-fA-F]{7,40})(?:[/?#]|$)""")
private val DISCUSSION_NUMBER_REGEX = Regex("""/discussions/(\d+)(?:[/?#]|$)""")
private val PR_NUMBER_REGEX = Regex("""/pulls/(\d+)(?:[/?#]|$)""")
private val ISSUE_NUMBER_REGEX = Regex("""/issues/(\d+)(?:[/?#]|$)""")

internal fun resolveNotificationDestination(item: NotificationItem): NotificationDestination? {
    val parts = item.repoFullName.split("/")
    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
    val owner = parts[0]
    val repo = parts[1]
    val subjectUrl = item.subjectUrl?.trim().orEmpty()
    val commentId = parseIssueCommentId(item.latestCommentUrl)

    return when {
        item.subjectType.equals("PullRequest", ignoreCase = true) -> {
            val number =
                item.subjectNumber ?: PR_NUMBER_REGEX
                    .find(subjectUrl)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
            if (number != null && number > 0) {
                NotificationDestination.PullRequest(
                    repoFullName = item.repoFullName,
                    number = number,
                    targetCommentId = commentId,
                )
            } else {
                NotificationDestination.Repository(owner, repo)
            }
        }

        item.subjectType.equals("Issue", ignoreCase = true) -> {
            val number =
                item.subjectNumber ?: ISSUE_NUMBER_REGEX
                    .find(subjectUrl)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
            if (number != null && number > 0) {
                NotificationDestination.Issue(
                    owner = owner,
                    repo = repo,
                    number = number,
                    targetCommentId = commentId,
                )
            } else {
                NotificationDestination.Repository(owner, repo)
            }
        }

        item.subjectType.equals("Release", ignoreCase = true) -> {
            val releaseId =
                RELEASE_ID_REGEX
                    .find(subjectUrl)
                    ?.groupValues
                    ?.get(1)
                    ?.toLongOrNull()
                    ?: item.subjectNumber?.takeIf { it > 0 }?.toLong()
            NotificationDestination.Release(
                owner = owner,
                repo = repo,
                releaseId = releaseId,
            )
        }

        item.subjectType.equals("Commit", ignoreCase = true) -> {
            val sha = COMMIT_SHA_REGEX.find(subjectUrl)?.groupValues?.get(1)
            if (!sha.isNullOrBlank()) {
                NotificationDestination.Commit(owner = owner, repo = repo, sha = sha)
            } else {
                NotificationDestination.Repository(owner, repo)
            }
        }

        item.subjectType.equals("CheckSuite", ignoreCase = true) -> {
            NotificationDestination.Actions(owner = owner, repo = repo)
        }

        item.subjectType.equals("Discussion", ignoreCase = true) -> {
            val number =
                item.subjectNumber ?: DISCUSSION_NUMBER_REGEX
                    .find(subjectUrl)
                    ?.groupValues
                    ?.get(1)
                    ?.toIntOrNull()
            if (number != null && number > 0) {
                NotificationDestination.Discussion(
                    owner = owner,
                    repo = repo,
                    number = number,
                )
            } else {
                NotificationDestination.Repository(owner, repo)
            }
        }

        else -> NotificationDestination.Repository(owner, repo)
    }
}

internal fun parseIssueCommentId(commentUrl: String?): Long? {
    val clean = commentUrl?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return ISSUE_COMMENT_ID_REGEX
        .find(clean)
        ?.groupValues
        ?.get(1)
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
}
