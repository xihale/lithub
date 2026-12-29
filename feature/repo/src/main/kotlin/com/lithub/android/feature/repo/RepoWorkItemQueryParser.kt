package com.lithub.android.feature.repo

import java.util.Locale

internal object RepoWorkItemQueryParser {
    fun parse(
        rawQuery: String?,
        owner: String? = null,
        repo: String? = null,
    ): ParsedRepoWorkItemQuery {
        val trimmed = rawQuery?.trim().orEmpty()
        if (trimmed.isEmpty()) return ParsedRepoWorkItemQuery()

        val repoQualifier =
            if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
                "${owner.trim()}/${repo.trim()}"
            } else {
                null
            }
        val state = QueryParseAccumulator(repoQualifier = repoQualifier)
        for (token in tokenizeGitHubQuery(trimmed)) {
            state.consume(token)
        }
        return state.build()
    }
}

internal data class ParsedRepoWorkItemQuery(
    val filterState: String = "open",
    val omitStateInSearch: Boolean = false,
    val labelFilter: String? = null,
    val authorFilter: String? = null,
    val sortOption: RepoIssueSort = RepoIssueSort.UPDATED,
    val searchQuery: String = "",
) {
    val hasActiveFilters: Boolean
        get() =
            searchQuery.isNotBlank() ||
                !labelFilter.isNullOrBlank() ||
                !authorFilter.isNullOrBlank() ||
                sortOption != RepoIssueSort.UPDATED
}

private class QueryParseAccumulator(
    private val repoQualifier: String?,
) {
    private var explicitState: String? = null
    private var hasMergedQualifier: Boolean = false
    private var hasUnmergedQualifier: Boolean = false
    private var labelFilter: String? = null
    private var authorFilter: String? = null
    private var sortOption: RepoIssueSort = RepoIssueSort.UPDATED
    private val residualTokens = mutableListOf<String>()

    fun consume(token: String) {
        val colonIndex = if (token.startsWith('"') || token.startsWith('-')) -1 else token.indexOf(':')
        if (colonIndex <= 0 || colonIndex == token.lastIndex) {
            residualTokens.add(token)
            return
        }
        val key = token.substring(0, colonIndex).lowercase(Locale.ROOT)
        val rawValue = token.substring(colonIndex + 1)
        val unquoted = unquoteValue(rawValue).trim()
        val consumed =
            when (key) {
                "is" -> consumeIsQualifier(unquoted, token)
                "state" -> consumeStateQualifier(unquoted)
                "repo" -> repoQualifier != null && unquoted.equals(repoQualifier, ignoreCase = true)
                "label" -> consumeLabelQualifier(unquoted)
                "author" -> consumeAuthorQualifier(unquoted)
                "sort" -> consumeSortQualifier(unquoted)
                else -> false
            }
        if (!consumed) {
            residualTokens.add(token)
        }
    }

    private fun consumeIsQualifier(
        value: String,
        originalToken: String,
    ): Boolean =
        when (value.lowercase(Locale.ROOT)) {
            "open" -> {
                explicitState = "open"
                true
            }
            "closed" -> {
                explicitState = "closed"
                true
            }
            "issue", "pr" -> true
            "merged" -> {
                hasMergedQualifier = true
                residualTokens.add(originalToken)
                true
            }
            "unmerged" -> {
                hasUnmergedQualifier = true
                residualTokens.add(originalToken)
                true
            }
            else -> false
        }

    private fun consumeStateQualifier(value: String): Boolean =
        when (value.lowercase(Locale.ROOT)) {
            "open" -> {
                explicitState = "open"
                true
            }
            "closed" -> {
                explicitState = "closed"
                true
            }
            else -> false
        }

    private fun consumeLabelQualifier(value: String): Boolean {
        if (value.isEmpty()) return true
        val existing = labelFilter
        return when {
            existing == null -> {
                labelFilter = value
                true
            }
            existing.equals(value, ignoreCase = true) -> true
            else -> false
        }
    }

    private fun consumeAuthorQualifier(value: String): Boolean {
        if (value.isEmpty()) return true
        if (value.equals("@me", ignoreCase = true)) return false
        val normalized = value.removePrefix("@").trim()
        if (normalized.isEmpty()) return true
        val existing = authorFilter
        return when {
            existing == null -> {
                authorFilter = normalized
                true
            }
            existing.equals(normalized, ignoreCase = true) -> true
            else -> false
        }
    }

    private fun consumeSortQualifier(value: String): Boolean {
        val mapped =
            when (value.lowercase(Locale.ROOT)) {
                "updated", "updated-desc" -> RepoIssueSort.UPDATED
                "created", "created-desc" -> RepoIssueSort.CREATED
                "comments", "comments-desc" -> RepoIssueSort.COMMENTS
                else -> null
            }
        if (mapped != null) {
            sortOption = mapped
        }
        return mapped != null
    }

    fun build(): ParsedRepoWorkItemQuery {
        val filterState = explicitState ?: if (hasMergedQualifier) "closed" else "open"
        val omitStateInSearch =
            (explicitState == null && (hasMergedQualifier || hasUnmergedQualifier)) ||
                (hasMergedQualifier && explicitState == "closed")
        return ParsedRepoWorkItemQuery(
            filterState = filterState,
            omitStateInSearch = omitStateInSearch,
            labelFilter = labelFilter,
            authorFilter = authorFilter,
            sortOption = sortOption,
            searchQuery = residualTokens.joinToString(" "),
        )
    }
}

private fun tokenizeGitHubQuery(query: String): List<String> {
    val tokens = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    for (ch in query) {
        when {
            ch == '"' -> {
                inQuotes = !inQuotes
                current.append(ch)
            }
            ch.isWhitespace() && !inQuotes -> {
                if (current.isNotEmpty()) {
                    tokens.add(current.toString())
                    current.clear()
                }
            }
            else -> current.append(ch)
        }
    }
    if (current.isNotEmpty()) {
        tokens.add(current.toString())
    }
    return tokens
}

private fun unquoteValue(raw: String): String =
    if (raw.length >= 2 && raw.startsWith('"') && raw.endsWith('"')) {
        raw.substring(1, raw.length - 1)
    } else {
        raw
    }
