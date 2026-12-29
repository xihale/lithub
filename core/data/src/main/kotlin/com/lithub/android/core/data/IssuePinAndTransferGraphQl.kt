package com.lithub.android.core.data

import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.TransferableRepo
import com.lithub.android.core.model.TransferredIssue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

internal const val GRAPHQL_FETCH_ISSUE_PIN_STATE = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    issue(number: ${'$'}number) {
      isPinned
    }
  }
}
"""

internal const val GRAPHQL_FETCH_ISSUE_NODE_ID = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    issue(number: ${'$'}number) {
      id
    }
  }
}
"""

internal const val GRAPHQL_PIN_ISSUE = """
mutation(${'$'}issueId: ID!) {
  pinIssue(input: { issueId: ${'$'}issueId }) {
    issue {
      id
      isPinned
    }
  }
}
"""

internal const val GRAPHQL_UNPIN_ISSUE = """
mutation(${'$'}issueId: ID!) {
  unpinIssue(input: { issueId: ${'$'}issueId }) {
    issue {
      id
      isPinned
    }
  }
}
"""

internal const val GRAPHQL_FETCH_REPO_PINNED_ISSUES = """
query(${'$'}owner: String!, ${'$'}repo: String!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pinnedIssues(first: 3) {
      nodes {
        issue {
          id
          number
          title
          state
          stateReason
          author {
            login
            avatarUrl
          }
          labels(first: 10) {
            nodes {
              name
            }
          }
          comments {
            totalCount
          }
          updatedAt
        }
      }
    }
  }
}
"""

internal const val GRAPHQL_FETCH_TRANSFERABLE_REPOS = """
query(${'$'}owner: String!) {
  repositoryOwner(login: ${'$'}owner) {
    repositories(
      first: 100
      affiliations: [OWNER, COLLABORATOR, ORGANIZATION_MEMBER]
      orderBy: { field: UPDATED_AT, direction: DESC }
    ) {
      nodes {
        id
        name
        owner {
          login
        }
        description
        isPrivate
        isArchived
        hasIssuesEnabled
        viewerPermission
      }
    }
  }
}
"""

internal const val GRAPHQL_TRANSFER_ISSUE = """
mutation(${'$'}issueId: ID!, ${'$'}repositoryId: ID!, ${'$'}createLabelsIfMissing: Boolean!) {
  transferIssue(
    input: {
      issueId: ${'$'}issueId
      repositoryId: ${'$'}repositoryId
      createLabelsIfMissing: ${'$'}createLabelsIfMissing
    }
  ) {
    issue {
      number
      repository {
        name
        owner {
          login
        }
      }
    }
  }
}
"""

private val TRANSFER_ALLOWED_PERMISSIONS = setOf("ADMIN", "MAINTAIN", "WRITE")
private const val MAX_PINNED_ISSUES = 3

private fun JsonObject.jsonObjectOrNull(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.jsonArrayOrNull(key: String): JsonArray? = this[key] as? JsonArray

private fun JsonObject.stringOrNull(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

internal fun JsonObject.parseIssueIsPinned(): Boolean =
    jsonObjectOrNull("data")
        ?.jsonObjectOrNull("repository")
        ?.jsonObjectOrNull("issue")
        ?.get("isPinned")
        ?.jsonPrimitive
        ?.booleanOrNull == true

internal fun JsonObject.parseIssueNodeId(): String? =
    jsonObjectOrNull("data")
        ?.jsonObjectOrNull("repository")
        ?.jsonObjectOrNull("issue")
        ?.stringOrNull("id")

internal fun JsonObject.parseRepoPinnedIssues(
    owner: String,
    repo: String,
): List<IssueSummary> =
    jsonObjectOrNull("data")
        ?.jsonObjectOrNull("repository")
        ?.jsonObjectOrNull("pinnedIssues")
        ?.jsonArrayOrNull("nodes")
        ?.mapNotNull { nodeEl ->
            (nodeEl as? JsonObject)
                ?.jsonObjectOrNull("issue")
                ?.parsePinnedIssueNode(owner = owner, repo = repo)
        }?.take(MAX_PINNED_ISSUES)
        .orEmpty()

private fun JsonObject.parsePinnedIssueNode(
    owner: String,
    repo: String,
): IssueSummary? {
    val number = this["number"]?.jsonPrimitive?.intOrNull
    val title = stringOrNull("title")
    if (number == null || title == null) return null
    val id = stringOrNull("id") ?: "$owner/$repo#$number"
    val rawState = this["state"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val state = if (rawState.equals("CLOSED", ignoreCase = true)) "CLOSED" else "OPEN"
    val stateReason = stringOrNull("stateReason")?.lowercase()
    val authorObj = jsonObjectOrNull("author")
    val author = authorObj?.stringOrNull("login") ?: "ghost"
    val authorAvatarUrl =
        authorObj
            ?.get("avatarUrl")
            ?.jsonPrimitive
            ?.contentOrNull
            .orEmpty()
    val labels =
        jsonObjectOrNull("labels")
            ?.jsonArrayOrNull("nodes")
            ?.mapNotNull { (it as? JsonObject)?.stringOrNull("name") }
            .orEmpty()
    val commentsCount = jsonObjectOrNull("comments")?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
    val updatedAt = this["updatedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
    return IssueSummary(
        id = id,
        owner = owner,
        repo = repo,
        number = number,
        title = title,
        state = state,
        stateReason = stateReason,
        author = author,
        authorAvatarUrl = authorAvatarUrl,
        labels = labels,
        commentsCount = commentsCount,
        updatedAt = updatedAt,
        isPullRequest = false,
    )
}

internal fun JsonObject.parseTransferableRepos(
    owner: String,
    currentRepo: String,
): List<TransferableRepo> =
    jsonObjectOrNull("data")
        ?.jsonObjectOrNull("repositoryOwner")
        ?.jsonObjectOrNull("repositories")
        ?.jsonArrayOrNull("nodes")
        ?.mapNotNull { nodeEl ->
            (nodeEl as? JsonObject)?.parseTransferableRepoNode(
                fallbackOwner = owner,
                currentRepo = currentRepo,
            )
        }.orEmpty()

private fun JsonObject.parseTransferableRepoNode(
    fallbackOwner: String,
    currentRepo: String,
): TransferableRepo? {
    val id = stringOrNull("id")
    val name = stringOrNull("name")
    val isArchived = this["isArchived"]?.jsonPrimitive?.booleanOrNull == true
    val issuesDisabled = this["hasIssuesEnabled"]?.jsonPrimitive?.booleanOrNull == false
    val permission = stringOrNull("viewerPermission")?.uppercase()
    val permissionAllowed = permission == null || permission in TRANSFER_ALLOWED_PERMISSIONS
    val repoOwner = jsonObjectOrNull("owner")?.stringOrNull("login") ?: fallbackOwner
    val isEligible =
        id != null &&
            name != null &&
            !name.equals(currentRepo, ignoreCase = true) &&
            !isArchived &&
            !issuesDisabled &&
            permissionAllowed &&
            repoOwner.equals(fallbackOwner, ignoreCase = true)
    return if (isEligible) {
        TransferableRepo(
            id = id,
            owner = repoOwner,
            name = name,
            description =
                this["description"]
                    ?.jsonPrimitive
                    ?.contentOrNull
                    .orEmpty()
                    .trim(),
            isPrivate = this["isPrivate"]?.jsonPrimitive?.booleanOrNull == true,
        )
    } else {
        null
    }
}

internal fun JsonObject.parseTransferredIssue(): TransferredIssue? {
    val issueObj =
        jsonObjectOrNull("data")
            ?.jsonObjectOrNull("transferIssue")
            ?.jsonObjectOrNull("issue")
    val number = issueObj?.get("number")?.jsonPrimitive?.intOrNull
    val repoObj = issueObj?.jsonObjectOrNull("repository")
    val repoName = repoObj?.stringOrNull("name")
    val ownerLogin = repoObj?.jsonObjectOrNull("owner")?.stringOrNull("login")
    return if (number != null && repoName != null && ownerLogin != null) {
        TransferredIssue(
            owner = ownerLogin,
            repo = repoName,
            number = number,
        )
    } else {
        null
    }
}
