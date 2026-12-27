package com.lithub.android.core.model

import kotlinx.serialization.Serializable

/**
 * Filter presets for tracking GitHub pull requests and issues.
 */
@Serializable
enum class TrackedFilter(
    val storageKey: String,
    val label: String,
    val queryQualifier: String?,
) {
    ASSIGNED(
        storageKey = "assigned",
        label = "Assigned",
        queryQualifier = "assignee:@me",
    ),
    REVIEW_REQUESTED(
        storageKey = "review_requested",
        label = "Review",
        queryQualifier = "review-requested:@me",
    ),
    AUTHORED(
        storageKey = "authored",
        label = "Created",
        queryQualifier = "author:@me",
    ),
    MENTIONED(
        storageKey = "mentioned",
        label = "Mentioned",
        queryQualifier = "mentions:@me",
    ),
    PINNED(
        storageKey = "pinned",
        label = "Pinned",
        queryQualifier = null,
    ),
    MAINTAINED(
        storageKey = "maintained",
        label = "Maintained",
        queryQualifier = null,
    ),
    ;

    companion object {
        fun fromStorageKey(key: String?): TrackedFilter =
            entries.firstOrNull { it.storageKey.equals(key?.trim(), ignoreCase = true) }
                ?: ASSIGNED
    }
}

/**
 * Optional item type narrowing for tracked GitHub queries.
 */
@Serializable
enum class TrackedItemKind(
    val storageKey: String,
    val label: String,
    val queryQualifier: String?,
) {
    ALL("all", "All", null),
    PR("pr", "PRs", "is:pr"),
    ISSUE("issue", "Issues", "is:issue"),
    ;

    companion object {
        fun fromStorageKey(key: String?): TrackedItemKind =
            entries.firstOrNull { it.storageKey.equals(key?.trim(), ignoreCase = true) }
                ?: ALL
    }
}

/**
 * Persistent identifier for a manually tracked (pinned) PR or issue.
 */
@Serializable
data class TrackedItemKey(
    val owner: String,
    val repo: String,
    val number: Int,
    val isPullRequest: Boolean,
) {
    val repoFullName: String
        get() = "$owner/$repo"

    val stableKey: String
        get() = "${owner.lowercase()}/${repo.lowercase()}#$number"

    val githubUrl: String
        get() = githubUrl()

    fun githubUrl(webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL): String {
        val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
        return if (isPullRequest) {
            "$base/$owner/$repo/pull/$number"
        } else {
            "$base/$owner/$repo/issues/$number"
        }
    }
}

/**
 * Lightweight summary of a tracked PR or issue used in Today screen and Home Screen Widgets.
 */
@Serializable
data class TrackedItemSummary(
    val owner: String,
    val repo: String,
    val number: Int,
    val title: String,
    val state: String, // "OPEN", "CLOSED", "MERGED"
    val isPullRequest: Boolean,
    val author: String = "",
    val updatedAt: String = "",
    val labels: List<String> = emptyList(),
    val commentsCount: Int = 0,
    val isPinnedManual: Boolean = false,
) {
    val repoFullName: String
        get() = "$owner/$repo"

    val stableKey: String
        get() = "${owner.lowercase()}/${repo.lowercase()}#$number"

    val githubUrl: String
        get() = githubUrl()

    fun githubUrl(webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL): String {
        val base = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
        return if (isPullRequest) {
            "$base/$owner/$repo/pull/$number"
        } else {
            "$base/$owner/$repo/issues/$number"
        }
    }

    fun toKey(): TrackedItemKey =
        TrackedItemKey(
            owner = owner,
            repo = repo,
            number = number,
            isPullRequest = isPullRequest,
        )
}

fun IssueSummary.toTrackedItemSummary(isPinnedManual: Boolean = false): TrackedItemSummary =
    TrackedItemSummary(
        owner = owner,
        repo = repo,
        number = number,
        title = title,
        state = state.uppercase(),
        isPullRequest = isPullRequest,
        author = author,
        updatedAt = updatedAt,
        labels = labels,
        commentsCount = commentsCount,
        isPinnedManual = isPinnedManual,
    )

/**
 * Builds the GitHub `/search/issues` query string for a [TrackedFilter] and [TrackedItemKind].
 * Returns null for [TrackedFilter.PINNED] and [TrackedFilter.MAINTAINED], which are resolved separately.
 */
fun buildTrackedSearchQuery(
    filter: TrackedFilter,
    kind: TrackedItemKind = TrackedItemKind.ALL,
    includeClosed: Boolean = false,
): String? {
    val qualifier = filter.queryQualifier ?: return null
    val parts = mutableListOf<String>()
    if (!includeClosed) {
        parts += "is:open"
    }
    when {
        // GitHub review-requested:@me is only valid for pull requests.
        filter == TrackedFilter.REVIEW_REQUESTED -> parts += "is:pr"
        kind.queryQualifier != null -> parts += kind.queryQualifier
    }
    parts += qualifier
    return parts.joinToString(" ")
}

private const val GITHUB_SEARCH_MAX_QUERY_LENGTH = 256
private val REPO_FULL_NAME_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

/**
 * Builds chunked GitHub `/search/issues` query strings covering the given `owner/repo` entries.
 * Trims, validates, and deduplicates entries case-insensitively. Each returned query starts with
 * `is:open` (plus any [kind] qualifier) and stays within `min(maxQueryLength, 256)` characters.
 * Returns an empty list if no valid repositories fit.
 */
fun buildTrackedRepoSearchQueries(
    repos: List<String>,
    kind: TrackedItemKind = TrackedItemKind.ALL,
    maxQueryLength: Int = 200,
): List<String> {
    val effectiveMaxLength = maxQueryLength.coerceAtMost(GITHUB_SEARCH_MAX_QUERY_LENGTH)
    val validRepos =
        repos
            .asSequence()
            .map { it.trim() }
            .filter { REPO_FULL_NAME_REGEX.matches(it) }
            .distinctBy { it.lowercase() }
            .toList()
    if (validRepos.isEmpty()) return emptyList()

    val prefixParts = mutableListOf("is:open")
    if (kind.queryQualifier != null) {
        prefixParts += kind.queryQualifier
    }
    val prefix = prefixParts.joinToString(" ")

    val queries = mutableListOf<String>()
    var current = StringBuilder(prefix)
    var hasTermInCurrent = false

    for (repo in validRepos) {
        val term = "repo:$repo"
        if (!hasTermInCurrent) {
            if (prefix.length + 1 + term.length <= effectiveMaxLength) {
                current.append(' ').append(term)
                hasTermInCurrent = true
            }
        } else if (current.length + 1 + term.length <= effectiveMaxLength) {
            current.append(' ').append(term)
        } else {
            queries += current.toString()
            current = StringBuilder(prefix)
            hasTermInCurrent = false
            if (prefix.length + 1 + term.length <= effectiveMaxLength) {
                current.append(' ').append(term)
                hasTermInCurrent = true
            }
        }
    }
    if (hasTermInCurrent) {
        queries += current.toString()
    }
    return queries
}
