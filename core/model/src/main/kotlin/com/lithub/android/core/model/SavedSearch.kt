package com.lithub.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SearchScope(
    val label: String,
    val placeholder: String,
) {
    REPOSITORIES("Repos", "Search GitHub repositories…"),
    USERS("Users", "Search GitHub users & orgs…"),
    ISSUES("Issues", "Search GitHub issues…"),
    PULL_REQUESTS("PRs", "Search pull requests…"),
    CODE("Code", "Search code across GitHub…"),
    COMMITS("Commits", "Search commits across GitHub…"),
}

@Serializable
enum class IssuePrStateFilter(
    val label: String,
    val qualifier: String?,
) {
    ALL("All", null),
    OPEN("Open", "is:open"),
    CLOSED("Closed", "is:closed"),
}

@Serializable
enum class IssuePrSortOption(
    val label: String,
    val apiValue: String?,
) {
    BEST_MATCH("Best match", null),
    NEWEST("Newest", "created"),
    MOST_COMMENTED("Most commented", "comments"),
    RECENTLY_UPDATED("Recently updated", "updated"),
}

@Serializable
data class SavedSearch(
    val id: Long = 0L,
    val name: String,
    val query: String,
    val scope: SearchScope = SearchScope.REPOSITORIES,
    val issuePrStateFilter: IssuePrStateFilter? = null,
    val issuePrSort: IssuePrSortOption? = null,
    val pinnedToHome: Boolean = false,
    val sortOrder: Int = 0,
    val lastMatchCount: Int? = null,
    val lastCountUpdatedAtMs: Long? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    fun isCountFresh(
        nowMs: Long,
        ttlMs: Long = COUNT_REFRESH_TTL_MS,
    ): Boolean {
        val updatedAt = lastCountUpdatedAtMs
        return updatedAt != null &&
            lastMatchCount != null &&
            ttlMs > 0L &&
            (nowMs - updatedAt) in 0L until ttlMs
    }

    companion object {
        const val MAX_NAME_LENGTH = SavedInboxFilter.MAX_NAME_LENGTH
        const val COUNT_REFRESH_TTL_MS = 5 * 60 * 1000L

        fun normalizeName(raw: String): String = raw.trim()

        fun normalizeQuery(raw: String): String = raw.trim()

        fun defaultNameForQuery(rawQuery: String): String = normalizeQuery(rawQuery).take(MAX_NAME_LENGTH).trim()

        fun supportsIssuePrFilters(scope: SearchScope): Boolean =
            scope == SearchScope.ISSUES || scope == SearchScope.PULL_REQUESTS
    }
}
