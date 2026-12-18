package com.lithub.android.feature.search

import androidx.compose.runtime.Immutable

@Immutable
data class SearchQualifierSpec(
    val canonicalKey: String,
    val aliases: List<String>,
    val description: String,
    val example: String,
    val scopes: Set<SearchScope> = SearchScope.entries.toSet(),
    val valueSuggestions: List<String> = emptyList(),
)

@Immutable
data class ParsedSearchQualifier(
    val key: String,
    val value: String,
    val negated: Boolean = false,
    val rawText: String,
    val startIndex: Int,
    val endIndex: Int,
    val inferredWithoutColon: Boolean = false,
) {
    val canonicalToken: String
        get() = "${if (negated) "-" else ""}$key:$value"
}

@Immutable
data class ParsedSearchQuery(
    val rawQuery: String,
    val normalizedQuery: String,
    val qualifiers: List<ParsedSearchQualifier>,
    val freeText: String,
    val directRepoTarget: Pair<String, String>?,
    val directUserTarget: String?,
)

@Immutable
data class SearchSuggestionItem(
    val id: String,
    val label: String,
    val description: String,
    val insertText: String,
    val replaceStart: Int,
    val replaceEnd: Int,
    val appendSpace: Boolean = false,
    val language: String? = null,
    val isQualifierKey: Boolean = false,
)

object SearchQueryParser {

    val qualifierSpecs: List<SearchQualifierSpec> = listOf(
        SearchQualifierSpec(
            canonicalKey = "repo",
            aliases = listOf("repo", "repository"),
            description = "Search within a repository",
            example = "owner/name",
            valueSuggestions = emptyList(),
        ),
        SearchQualifierSpec(
            canonicalKey = "org",
            aliases = listOf("org", "organization"),
            description = "Filter by organization",
            example = "google",
            valueSuggestions = listOf("google", "JetBrains", "android", "square", "openai", "microsoft"),
        ),
        SearchQualifierSpec(
            canonicalKey = "user",
            aliases = listOf("user"),
            description = "Filter by owner or user",
            example = "torvalds",
        ),
        SearchQualifierSpec(
            canonicalKey = "language",
            aliases = listOf("language", "lang"),
            description = "Filter by programming language",
            example = "kotlin",
            scopes = setOf(SearchScope.REPOSITORIES, SearchScope.CODE, SearchScope.USERS),
            valueSuggestions = listOf("kotlin", "rust", "typescript", "python", "go", "swift", "java", "c++"),
        ),
        SearchQualifierSpec(
            canonicalKey = "topic",
            aliases = listOf("topic"),
            description = "Filter repositories by topic",
            example = "android",
            scopes = setOf(SearchScope.REPOSITORIES),
            valueSuggestions = listOf("android", "jetpack-compose", "llm", "cli", "devops", "self-hosted", "react"),
        ),
        SearchQualifierSpec(
            canonicalKey = "is",
            aliases = listOf("is", "state"),
            description = "Filter by state or kind",
            example = "open",
            scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS, SearchScope.REPOSITORIES),
            valueSuggestions = listOf("open", "closed", "merged", "draft", "pr", "issue", "public"),
        ),
        SearchQualifierSpec(
            canonicalKey = "stars",
            aliases = listOf("stars", "star"),
            description = "Filter by star count",
            example = ">1000",
            scopes = setOf(SearchScope.REPOSITORIES),
            valueSuggestions = listOf(">100", ">1000", ">5000", ">10000"),
        ),
        SearchQualifierSpec(
            canonicalKey = "forks",
            aliases = listOf("forks", "fork"),
            description = "Filter by fork count",
            example = ">100",
            scopes = setOf(SearchScope.REPOSITORIES),
            valueSuggestions = listOf(">50", ">100", ">500", ">1000"),
        ),
        SearchQualifierSpec(
            canonicalKey = "author",
            aliases = listOf("author"),
            description = "Filter by author",
            example = "octocat",
            scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS, SearchScope.COMMITS),
        ),
        SearchQualifierSpec(
            canonicalKey = "assignee",
            aliases = listOf("assignee"),
            description = "Filter by assignee",
            example = "octocat",
            scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
        ),
        SearchQualifierSpec(
            canonicalKey = "label",
            aliases = listOf("label"),
            description = "Filter by label",
            example = "bug",
            scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
            valueSuggestions = listOf("bug", "enhancement", "documentation", "good-first-issue"),
        ),
        SearchQualifierSpec(
            canonicalKey = "path",
            aliases = listOf("path"),
            description = "Filter code by file path",
            example = "src/main",
            scopes = setOf(SearchScope.CODE),
        ),
        SearchQualifierSpec(
            canonicalKey = "extension",
            aliases = listOf("extension", "ext"),
            description = "Filter code by file extension",
            example = "kt",
            scopes = setOf(SearchScope.CODE),
            valueSuggestions = listOf("kt", "rs", "ts", "py", "go", "java", "md"),
        ),
        SearchQualifierSpec(
            canonicalKey = "in",
            aliases = listOf("in"),
            description = "Restrict where to match",
            example = "readme",
            scopes = setOf(SearchScope.REPOSITORIES, SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
            valueSuggestions = listOf("name", "description", "readme", "title", "body"),
        ),
        SearchQualifierSpec(
            canonicalKey = "type",
            aliases = listOf("type"),
            description = "Filter users or organizations",
            example = "org",
            scopes = setOf(SearchScope.USERS),
            valueSuggestions = listOf("org", "user"),
        ),
    )

    private val aliasToSpec: Map<String, SearchQualifierSpec> = buildMap {
        for (spec in qualifierSpecs) {
            for (alias in spec.aliases) {
                put(alias.lowercase(), spec)
            }
        }
    }

    private val languageAliases: Map<String, String> = mapOf(
        "kt" to "kotlin",
        "kotlin" to "kotlin",
        "java" to "java",
        "js" to "javascript",
        "javascript" to "javascript",
        "ts" to "typescript",
        "typescript" to "typescript",
        "py" to "python",
        "python" to "python",
        "rs" to "rust",
        "rust" to "rust",
        "go" to "go",
        "golang" to "go",
        "c" to "c",
        "cpp" to "c++",
        "c++" to "c++",
        "csharp" to "c#",
        "c#" to "c#",
        "swift" to "swift",
        "dart" to "dart",
        "ruby" to "ruby",
        "rb" to "ruby",
        "php" to "php",
        "shell" to "shell",
        "bash" to "bash",
        "sh" to "shell",
        "html" to "html",
        "css" to "css",
        "scss" to "scss",
        "vue" to "vue",
        "svelte" to "svelte",
        "scala" to "scala",
        "elixir" to "elixir",
        "haskell" to "haskell",
        "lua" to "lua",
        "zig" to "zig",
        "sql" to "sql",
        "dockerfile" to "dockerfile",
        "nix" to "nix",
        "yaml" to "yaml",
        "json" to "json",
        "toml" to "toml",
        "xml" to "xml",
        "markdown" to "markdown",
        "md" to "markdown",
        "solidity" to "solidity",
    )

    private val validIsValues = setOf(
        "open", "closed", "merged", "unmerged", "draft", "public", "private",
        "pr", "issue", "archived", "locked", "unlocked",
    )

    private val validTypeValues = setOf("org", "user", "repo", "issue", "pr")

    private val validInValues = setOf(
        "name", "description", "readme", "title", "body", "comments", "file", "path",
    )

    private val stopWords = setOf(
        "the", "and", "or", "for", "with", "from", "that", "this", "into", "about",
        "how", "why", "what", "list", "search", "find", "new", "all", "my",
    )

    private val repoSlugRegex = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
    private val handleRegex = Regex("""^@?[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$""")
    private val numericRangeRegex = Regex("""^(?:[<>]=?|=)?\d+(?:\.\.\d+|\.\.\*)?$""")
    private val safeValueRegex = Regex("""^[A-Za-z0-9_./+@-]+$""")

    private data class RawToken(
        val text: String,
        val start: Int,
        val end: Int,
    )

    /**
     * Parses a user query, recognizing both standard `key:value` qualifiers and
     * mobile-friendly colon-free qualifiers like `repo owner/name`, `lang kotlin`,
     * `org google`, `is open`, `stars >1000`, `type org`, etc.
     */
    fun parse(rawQuery: String): ParsedSearchQuery {
        val tokens = tokenize(rawQuery)
        if (tokens.isEmpty()) {
            return ParsedSearchQuery(
                rawQuery = rawQuery,
                normalizedQuery = "",
                qualifiers = emptyList(),
                freeText = "",
                directRepoTarget = null,
                directUserTarget = null,
            )
        }

        val qualifiers = mutableListOf<ParsedSearchQualifier>()
        val normalizedParts = mutableListOf<String>()
        val freeTextParts = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val explicit = tryParseExplicitQualifier(token)
            if (explicit != null) {
                qualifiers.add(explicit)
                normalizedParts.add(explicit.canonicalToken)
                i += 1
                continue
            }

            if (i + 1 < tokens.size) {
                val colonFree = tryParseColonFreeQualifier(token, tokens[i + 1], rawQuery)
                if (colonFree != null) {
                    qualifiers.add(colonFree)
                    normalizedParts.add(colonFree.canonicalToken)
                    i += 2
                    continue
                }
            }

            normalizedParts.add(token.text)
            freeTextParts.add(token.text)
            i += 1
        }

        val trimmed = rawQuery.trim()
        val directRepo = extractDirectRepoTarget(trimmed, qualifiers)
        val directUser = extractDirectUserTarget(trimmed, qualifiers)

        return ParsedSearchQuery(
            rawQuery = rawQuery,
            normalizedQuery = normalizedParts.joinToString(" "),
            qualifiers = qualifiers,
            freeText = freeTextParts.joinToString(" "),
            directRepoTarget = directRepo,
            directUserTarget = directUser,
        )
    }

    /**
     * Returns a new query string with the given parsed qualifier removed cleanly.
     */
    fun removeQualifier(rawQuery: String, qualifier: ParsedSearchQualifier): String {
        val safeStart = qualifier.startIndex.coerceIn(0, rawQuery.length)
        val safeEnd = qualifier.endIndex.coerceIn(safeStart, rawQuery.length)
        val before = rawQuery.substring(0, safeStart).trimEnd()
        val after = rawQuery.substring(safeEnd).trimStart()
        return when {
            before.isEmpty() -> after
            after.isEmpty() -> before
            else -> "$before $after"
        }
    }

    /**
     * Computes live contextual suggestions for the active token being typed at the end
     * of the query — works both with `:` (`lang:ko`) and without `:` (`lang` or `lang ko`).
     */
    fun suggest(
        rawQuery: String,
        activeScope: SearchScope,
        recentRepoSlugs: List<String> = emptyList(),
    ): List<SearchSuggestionItem> {
        if (rawQuery.isBlank()) return emptyList()

        val tokens = tokenize(rawQuery)
        if (tokens.isEmpty()) return emptyList()

        val endsWithSpace = rawQuery.last().isWhitespace()
        val lastToken = tokens.last()

        // Case 1: User typed a qualifier keyword followed by a space (no colon needed!), e.g. "lang " or "is " or "repo "
        if (endsWithSpace) {
            val bareKey = lastToken.text.removePrefix("-").lowercase()
            val negated = lastToken.text.startsWith("-")
            val spec = aliasToSpec[bareKey]
            if (spec != null && !lastToken.text.contains(':')) {
                return buildValueSuggestions(
                    spec = spec,
                    valuePrefix = "",
                    negated = negated,
                    replaceStart = lastToken.start,
                    replaceEnd = rawQuery.length,
                    recentRepoSlugs = recentRepoSlugs,
                )
            }
            return emptyList()
        }

        // Case 2: User typed `key:partialValue` (with colon)
        val colonIdx = lastToken.text.indexOf(':')
        if (colonIdx > 0) {
            val rawKey = lastToken.text.substring(0, colonIdx)
            val negated = rawKey.startsWith("-")
            val cleanKey = rawKey.removePrefix("-").lowercase()
            val valuePrefix = lastToken.text.substring(colonIdx + 1)
            val spec = aliasToSpec[cleanKey] ?: return emptyList()
            return buildValueSuggestions(
                spec = spec,
                valuePrefix = valuePrefix,
                negated = negated,
                replaceStart = lastToken.start,
                replaceEnd = lastToken.end,
                recentRepoSlugs = recentRepoSlugs,
            )
        }

        // Case 3: Previous token was a colon-free qualifier keyword and user is typing its value, e.g. "lang kot" or "is op"
        if (tokens.size >= 2) {
            val prevToken = tokens[tokens.size - 2]
            if (!prevToken.text.contains(':')) {
                val negated = prevToken.text.startsWith("-")
                val prevKey = prevToken.text.removePrefix("-").lowercase()
                val prevSpec = aliasToSpec[prevKey]
                if (prevSpec != null) {
                    val valueSuggestions = buildValueSuggestions(
                        spec = prevSpec,
                        valuePrefix = lastToken.text,
                        negated = negated,
                        replaceStart = prevToken.start,
                        replaceEnd = lastToken.end,
                        recentRepoSlugs = recentRepoSlugs,
                    )
                    if (valueSuggestions.isNotEmpty()) {
                        return valueSuggestions
                    }
                }
            }
        }

        // Case 4: User is typing a qualifier keyword prefix without ':', e.g. "rep", "repo", "lan", "org", "st"
        val negated = lastToken.text.startsWith("-")
        val needle = lastToken.text.removePrefix("-").lowercase()
        if (needle.length < 2) return emptyList()

        val matchingSpecs = qualifierSpecs
            .filter { spec ->
                spec.aliases.any { alias -> alias.startsWith(needle) }
            }
            .sortedWith(
                compareByDescending<SearchQualifierSpec> { activeScope in it.scopes }
                    .thenByDescending { it.canonicalKey == needle || needle in it.aliases }
                    .thenBy { it.canonicalKey },
            )

        val results = mutableListOf<SearchSuggestionItem>()
        for (spec in matchingSpecs.take(5)) {
            val prefix = if (negated) "-" else ""
            results.add(
                SearchSuggestionItem(
                    id = "key:${spec.canonicalKey}",
                    label = "$prefix${spec.canonicalKey}:${spec.example}",
                    description = spec.description,
                    insertText = "$prefix${spec.canonicalKey}:",
                    replaceStart = lastToken.start,
                    replaceEnd = lastToken.end,
                    appendSpace = false,
                    isQualifierKey = true,
                ),
            )
        }

        // If exact match on a qualifier with preset values (e.g. user typed "is" or "lang"), also show top values inline!
        val exactSpec = aliasToSpec[needle]
        if (exactSpec != null) {
            val valueItems = buildValueSuggestions(
                spec = exactSpec,
                valuePrefix = "",
                negated = negated,
                replaceStart = lastToken.start,
                replaceEnd = lastToken.end,
                recentRepoSlugs = recentRepoSlugs,
            ).take(4)
            results.addAll(valueItems)
        }

        return results.distinctBy { it.id }
    }

    private fun buildValueSuggestions(
        spec: SearchQualifierSpec,
        valuePrefix: String,
        negated: Boolean,
        replaceStart: Int,
        replaceEnd: Int,
        recentRepoSlugs: List<String>,
    ): List<SearchSuggestionItem> {
        val prefix = if (negated) "-" else ""
        val needle = valuePrefix.trim().lowercase()

        val candidates: List<String> = when (spec.canonicalKey) {
            "repo" -> recentRepoSlugs.distinct()
            else -> spec.valueSuggestions
        }

        val filtered = if (needle.isEmpty()) {
            candidates
        } else {
            candidates.filter { it.lowercase().contains(needle) }
        }

        return filtered.take(6).map { value ->
            SearchSuggestionItem(
                id = "val:${spec.canonicalKey}:$value",
                label = "$prefix${spec.canonicalKey}:$value",
                description = spec.description,
                insertText = "$prefix${spec.canonicalKey}:$value",
                replaceStart = replaceStart,
                replaceEnd = replaceEnd,
                appendSpace = true,
                language = if (spec.canonicalKey == "language") value else null,
                isQualifierKey = false,
            )
        }
    }

    private fun tryParseExplicitQualifier(token: RawToken): ParsedSearchQualifier? {
        val colonIdx = token.text.indexOf(':')
        if (colonIdx <= 0 || colonIdx == token.text.lastIndex) return null
        val rawKey = token.text.substring(0, colonIdx)
        val negated = rawKey.startsWith("-")
        val cleanKey = rawKey.removePrefix("-").lowercase()
        val rawValue = token.text.substring(colonIdx + 1)
        if (rawValue.isBlank()) return null

        val spec = aliasToSpec[cleanKey] ?: return null
        val normalizedValue = normalizeValue(spec.canonicalKey, rawValue) ?: rawValue

        return ParsedSearchQualifier(
            key = spec.canonicalKey,
            value = normalizedValue,
            negated = negated,
            rawText = token.text,
            startIndex = token.start,
            endIndex = token.end,
            inferredWithoutColon = false,
        )
    }

    private fun tryParseColonFreeQualifier(
        keyToken: RawToken,
        valueToken: RawToken,
        rawQuery: String,
    ): ParsedSearchQualifier? {
        if (keyToken.text.contains(':') || valueToken.text.contains(':')) return null
        if (valueToken.text.startsWith("-")) return null

        val negated = keyToken.text.startsWith("-")
        val cleanKey = keyToken.text.removePrefix("-").lowercase()
        val spec = aliasToSpec[cleanKey] ?: return null
        val rawValue = valueToken.text

        val normalizedValue = normalizeColonFreeValue(spec.canonicalKey, rawValue) ?: return null

        return ParsedSearchQualifier(
            key = spec.canonicalKey,
            value = normalizedValue,
            negated = negated,
            rawText = rawQuery.substring(keyToken.start, valueToken.end),
            startIndex = keyToken.start,
            endIndex = valueToken.end,
            inferredWithoutColon = true,
        )
    }

    private fun normalizeValue(canonicalKey: String, rawValue: String): String? {
        val lower = rawValue.lowercase()
        return when (canonicalKey) {
            "language" -> languageAliases[lower] ?: rawValue
            "stars", "forks" -> if (rawValue.all { it.isDigit() }) ">=$rawValue" else rawValue
            else -> rawValue
        }
    }

    private fun normalizeColonFreeValue(canonicalKey: String, rawValue: String): String? {
        val lower = rawValue.lowercase()
        if (lower in stopWords) return null
        return when (canonicalKey) {
            "repo" -> if (repoSlugRegex.matches(rawValue)) rawValue else null
            "language" -> languageAliases[lower]
            "is" -> if (lower in validIsValues) lower else null
            "type" -> if (lower in validTypeValues) lower else null
            "in" -> if (lower in validInValues) lower else null
            "stars", "forks" -> {
                if (!numericRangeRegex.matches(rawValue)) return null
                if (rawValue.all { it.isDigit() }) ">=$rawValue" else rawValue
            }
            "org", "user", "author", "assignee" -> {
                val cleaned = rawValue.removePrefix("@")
                if (handleRegex.matches(cleaned) && cleaned.length >= 2) cleaned else null
            }
            "topic", "label", "extension" -> {
                if (safeValueRegex.matches(rawValue) && rawValue.length >= 2) lower else null
            }
            "path" -> {
                if (safeValueRegex.matches(rawValue) && (rawValue.contains('/') || rawValue.contains('.'))) {
                    rawValue
                } else {
                    null
                }
            }
            else -> null
        }
    }

    private fun extractDirectRepoTarget(
        trimmed: String,
        qualifiers: List<ParsedSearchQualifier>,
    ): Pair<String, String>? {
        val repoQualifier = qualifiers.firstOrNull { it.key == "repo" && !it.negated }
        if (repoQualifier != null && repoSlugRegex.matches(repoQualifier.value)) {
            val parts = repoQualifier.value.split("/")
            return parts[0] to parts[1]
        }
        if (qualifiers.isEmpty() && !trimmed.contains(' ') && repoSlugRegex.matches(trimmed)) {
            val parts = trimmed.split("/")
            return parts[0] to parts[1]
        }
        return null
    }

    private fun extractDirectUserTarget(
        trimmed: String,
        qualifiers: List<ParsedSearchQualifier>,
    ): String? {
        if (trimmed.startsWith("@") && !trimmed.contains(' ')) {
            val handle = trimmed.removePrefix("@")
            if (handleRegex.matches(handle)) return handle
        }
        val userQual = qualifiers.firstOrNull { (it.key == "user" || it.key == "org") && !it.negated }
        if (userQual != null && qualifiers.size == 1 && trimmed.equals(userQual.rawText, ignoreCase = true)) {
            return userQual.value.removePrefix("@")
        }
        return null
    }

    private fun tokenize(input: String): List<RawToken> {
        val tokens = mutableListOf<RawToken>()
        var i = 0
        val len = input.length
        while (i < len) {
            while (i < len && input[i].isWhitespace()) i++
            if (i >= len) break
            val start = i
            var inQuotes = false
            while (i < len) {
                val c = input[i]
                if (c == '"') {
                    inQuotes = !inQuotes
                } else if (c.isWhitespace() && !inQuotes) {
                    break
                }
                i++
            }
            tokens.add(RawToken(text = input.substring(start, i), start = start, end = i))
        }
        return tokens
    }
}
