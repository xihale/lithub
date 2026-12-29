package com.lithub.android.feature.search

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.SearchScope

@Immutable
data class SearchQualifierSpec(
    val canonicalKey: String,
    val aliases: List<String>,
    @param:StringRes val descriptionRes: Int,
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
    val description: UiText,
    val insertText: String,
    val replaceStart: Int,
    val replaceEnd: Int,
    val appendSpace: Boolean = false,
    val language: String? = null,
    val isQualifierKey: Boolean = false,
)

@Immutable
data class IncompleteQualifierPrompt(
    val token: String,
    val canonicalKey: String,
    @param:StringRes val descriptionRes: Int,
    val example: String,
    val fullExample: String,
)

sealed interface InlineIssuePrStateMatch {
    data object Absent : InlineIssuePrStateMatch

    data class Mapped(
        val filter: IssuePrStateFilter,
    ) : InlineIssuePrStateMatch

    data class Unmappable(
        val rawQualifier: String,
    ) : InlineIssuePrStateMatch
}

sealed interface InlineUserTypeMatch {
    data object Absent : InlineUserTypeMatch

    data class Mapped(
        val organizationsOnly: Boolean,
    ) : InlineUserTypeMatch

    data class Unmappable(
        val rawQualifier: String,
    ) : InlineUserTypeMatch
}

object SearchQueryParser {
    val qualifierSpecs: List<SearchQualifierSpec> =
        listOf(
            SearchQualifierSpec(
                canonicalKey = "repo",
                aliases = listOf("repo", "repository", "r"),
                descriptionRes = R.string.search_qualifier_desc_repo,
                example = "owner/name",
                valueSuggestions = emptyList(),
            ),
            SearchQualifierSpec(
                canonicalKey = "org",
                aliases = listOf("org", "organization", "o"),
                descriptionRes = R.string.search_qualifier_desc_org,
                example = "google",
                valueSuggestions = listOf("google", "JetBrains", "android", "square", "openai", "microsoft"),
            ),
            SearchQualifierSpec(
                canonicalKey = "user",
                aliases = listOf("user", "owner", "u"),
                descriptionRes = R.string.search_qualifier_desc_user,
                example = "torvalds",
            ),
            SearchQualifierSpec(
                canonicalKey = "language",
                aliases = listOf("language", "lang", "l"),
                descriptionRes = R.string.search_qualifier_desc_language,
                example = "kotlin",
                scopes = setOf(SearchScope.REPOSITORIES, SearchScope.CODE, SearchScope.USERS),
                valueSuggestions = listOf("kotlin", "rust", "typescript", "python", "go", "swift", "java", "c++"),
            ),
            SearchQualifierSpec(
                canonicalKey = "topic",
                aliases = listOf("topic", "t"),
                descriptionRes = R.string.search_qualifier_desc_topic,
                example = "android",
                scopes = setOf(SearchScope.REPOSITORIES),
                valueSuggestions = listOf("android", "jetpack-compose", "llm", "cli", "devops", "self-hosted", "react"),
            ),
            SearchQualifierSpec(
                canonicalKey = "is",
                aliases = listOf("is", "state"),
                descriptionRes = R.string.search_qualifier_desc_is,
                example = "open",
                scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS, SearchScope.REPOSITORIES),
                valueSuggestions = listOf("open", "closed", "merged", "draft", "pr", "issue", "public"),
            ),
            SearchQualifierSpec(
                canonicalKey = "stars",
                aliases = listOf("stars", "star", "s"),
                descriptionRes = R.string.search_qualifier_desc_stars,
                example = ">1k",
                scopes = setOf(SearchScope.REPOSITORIES),
                valueSuggestions = listOf(">100", ">1k", ">5k", ">10k"),
            ),
            SearchQualifierSpec(
                canonicalKey = "forks",
                aliases = listOf("forks", "fork", "f"),
                descriptionRes = R.string.search_qualifier_desc_forks,
                example = ">100",
                scopes = setOf(SearchScope.REPOSITORIES),
                valueSuggestions = listOf(">50", ">100", ">500", ">1k"),
            ),
            SearchQualifierSpec(
                canonicalKey = "author",
                aliases = listOf("author", "by"),
                descriptionRes = R.string.search_qualifier_desc_author,
                example = "octocat",
                scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS, SearchScope.COMMITS),
            ),
            SearchQualifierSpec(
                canonicalKey = "assignee",
                aliases = listOf("assignee"),
                descriptionRes = R.string.search_qualifier_desc_assignee,
                example = "octocat",
                scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
            ),
            SearchQualifierSpec(
                canonicalKey = "label",
                aliases = listOf("label", "lbl"),
                descriptionRes = R.string.search_qualifier_desc_label,
                example = "bug",
                scopes = setOf(SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
                valueSuggestions = listOf("bug", "enhancement", "documentation", "good-first-issue"),
            ),
            SearchQualifierSpec(
                canonicalKey = "path",
                aliases = listOf("path", "p"),
                descriptionRes = R.string.search_qualifier_desc_path,
                example = "src/main",
                scopes = setOf(SearchScope.CODE),
            ),
            SearchQualifierSpec(
                canonicalKey = "extension",
                aliases = listOf("extension", "ext", "e"),
                descriptionRes = R.string.search_qualifier_desc_extension,
                example = "kt",
                scopes = setOf(SearchScope.CODE),
                valueSuggestions = listOf("kt", "rs", "ts", "py", "go", "java", "md"),
            ),
            SearchQualifierSpec(
                canonicalKey = "in",
                aliases = listOf("in"),
                descriptionRes = R.string.search_qualifier_desc_in,
                example = "readme",
                scopes = setOf(SearchScope.REPOSITORIES, SearchScope.ISSUES, SearchScope.PULL_REQUESTS),
                valueSuggestions = listOf("name", "description", "readme", "title", "body"),
            ),
            SearchQualifierSpec(
                canonicalKey = "type",
                aliases = listOf("type"),
                descriptionRes = R.string.search_qualifier_desc_type,
                example = "org",
                scopes = setOf(SearchScope.USERS),
                valueSuggestions = listOf("org", "user"),
            ),
        )

    private val aliasToSpec: Map<String, SearchQualifierSpec> =
        buildMap {
            for (spec in qualifierSpecs) {
                for (alias in spec.aliases) {
                    put(alias.lowercase(), spec)
                }
            }
        }

    private val colonFreeAliasToSpec: Map<String, SearchQualifierSpec> = aliasToSpec.filterKeys { it.length >= 2 }

    private val languageAliases: Map<String, String> =
        mapOf(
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

    private val validIsValues =
        setOf(
            "open",
            "closed",
            "merged",
            "unmerged",
            "draft",
            "public",
            "private",
            "pr",
            "issue",
            "archived",
            "locked",
            "unlocked",
        )

    private val validTypeValues = setOf("org", "user", "repo", "issue", "pr")

    private val issuePrStateValues = setOf("open", "closed", "merged", "unmerged")

    private val mappableIssuePrStateValues = setOf("open", "closed")

    private val mappableUserTypeValues = setOf("org", "user")

    private val validInValues =
        setOf(
            "name",
            "description",
            "readme",
            "title",
            "body",
            "comments",
            "file",
            "path",
        )

    private val stopWords =
        setOf(
            "the",
            "and",
            "or",
            "for",
            "with",
            "from",
            "that",
            "this",
            "into",
            "about",
            "how",
            "why",
            "what",
            "list",
            "search",
            "find",
            "new",
            "all",
            "my",
        )

    private val repoSlugRegex = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
    private val handleRegex = Regex("""^@?[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$""")
    private val bareHandleRegex = Regex("""^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$""")
    private val topicShorthandRegex = Regex("""^[A-Za-z][A-Za-z0-9-]{1,49}$""")
    private val extensionShorthandRegex = Regex("""^\*\.([A-Za-z0-9]{1,10})$""")
    private val countTokenRegex = Regex("""^([<>]=?|=)?(\d+(?:\.\d+)?)([kKmM])?$""")
    private val starShorthandRegex = Regex("""^([<>]=?)(\d+(?:\.\d+)?)([kKmM])?$""")
    private val numericRangeRegex = Regex("""^(?:[<>]=?|=)?\d+(?:\.\d+)?[kKmM]?(?:\.\.(?:\d+(?:\.\d+)?[kKmM]?|\*))?$""")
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
        val seenQualifierTokens = mutableSetOf<String>()
        val freeTextParts = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val explicit = tryParseExplicitQualifier(token)
            if (explicit != null) {
                qualifiers.add(explicit)
                if (seenQualifierTokens.add(explicit.canonicalToken.lowercase())) {
                    normalizedParts.add(explicit.canonicalToken)
                }
                i += 1
                continue
            }

            val shorthand = tryParseShorthandQualifier(token)
            if (shorthand != null) {
                qualifiers.add(shorthand)
                if (seenQualifierTokens.add(shorthand.canonicalToken.lowercase())) {
                    normalizedParts.add(shorthand.canonicalToken)
                }
                i += 1
                continue
            }

            if (i + 1 < tokens.size) {
                val colonFree = tryParseColonFreeQualifier(token, tokens[i + 1], rawQuery)
                if (colonFree != null) {
                    qualifiers.add(colonFree)
                    if (seenQualifierTokens.add(colonFree.canonicalToken.lowercase())) {
                        normalizedParts.add(colonFree.canonicalToken)
                    }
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
    fun removeQualifier(
        rawQuery: String,
        qualifier: ParsedSearchQualifier,
    ): String {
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
     * Resolves an incomplete trailing qualifier prefix (e.g. `"user:"`, `"aaa user:"`,
     * `"aaa user："`, `"@"`, `"#"`, `"*."`) into a prompt with its spec description and example.
     */
    fun resolveIncompleteTrailingQualifier(rawQuery: String): IncompleteQualifierPrompt? {
        val trimmed = rawQuery.trim()
        val last = if (trimmed.isEmpty()) null else tokenize(trimmed).lastOrNull()?.text
        if (last == null) return null

        val unsigned = last.removePrefix("-")
        val shorthandKey =
            when (unsigned) {
                "@" -> "user"
                "#" -> "topic"
                "*." -> "extension"
                else -> null
            }
        val spec =
            if (shorthandKey != null) {
                aliasToSpec[shorthandKey]
            } else {
                val colonIdx = findColonIndex(last)
                if (colonIdx > 0 && colonIdx == last.lastIndex) {
                    val cleanKey = last.substring(0, colonIdx).removePrefix("-").lowercase()
                    aliasToSpec[cleanKey]
                } else {
                    null
                }
            }
        return spec?.let { resolved ->
            val examplePrefix = if (shorthandKey != null) last else last.replace('：', ':')
            IncompleteQualifierPrompt(
                token = last,
                canonicalKey = resolved.canonicalKey,
                descriptionRes = resolved.descriptionRes,
                example = resolved.example,
                fullExample = "$examplePrefix${resolved.example}",
            )
        }
    }

    /**
     * Returns true when the last token is an incomplete qualifier prefix (e.g. `"user:"`,
     * `"aaa user:"`, `"aaa user："`, `"@"`, `"#"`, `"*."`).
     */
    fun hasIncompleteTrailingQualifier(rawQuery: String): Boolean = resolveIncompleteTrailingQualifier(rawQuery) != null

    /**
     * Inspects inline `is:` / `state:` qualifiers that control issue/PR state filtering.
     */
    fun resolveInlineIssuePrState(rawQuery: String): InlineIssuePrStateMatch {
        val matching = parse(rawQuery).qualifiers.filter(::isIssuePrStateQualifier)
        val unmappable =
            matching.firstOrNull { qualifier ->
                qualifier.negated || qualifier.value.lowercase() !in mappableIssuePrStateValues
            }
        val distinctValues = matching.map { it.value.lowercase() }.distinct()
        return when {
            matching.isEmpty() -> InlineIssuePrStateMatch.Absent
            unmappable != null -> InlineIssuePrStateMatch.Unmappable(unmappable.rawText)
            distinctValues.size > 1 ->
                InlineIssuePrStateMatch.Unmappable(matching.joinToString(" ") { it.rawText })
            distinctValues.single() == "open" ->
                InlineIssuePrStateMatch.Mapped(IssuePrStateFilter.OPEN)
            else ->
                InlineIssuePrStateMatch.Mapped(IssuePrStateFilter.CLOSED)
        }
    }

    /**
     * Rewrites or removes inline `is:` / `state:` qualifiers when the user selects a state filter chip.
     */
    fun rewriteInlineIssuePrState(
        rawQuery: String,
        targetFilter: IssuePrStateFilter,
    ): String {
        val matching = parse(rawQuery).qualifiers.filter(::isIssuePrStateQualifier)
        if (matching.isEmpty()) return rawQuery
        return rewriteQualifiers(rawQuery = rawQuery, qualifiers = matching, replacement = targetFilter.qualifier)
    }

    /**
     * Inspects inline `type:` qualifiers that control user/organization filtering.
     */
    fun resolveInlineUserType(rawQuery: String): InlineUserTypeMatch {
        val matching = parse(rawQuery).qualifiers.filter { it.key == "type" }
        val unmappable =
            matching.firstOrNull { qualifier ->
                qualifier.negated || qualifier.value.lowercase() !in mappableUserTypeValues
            }
        val distinctValues = matching.map { it.value.lowercase() }.distinct()
        return when {
            matching.isEmpty() -> InlineUserTypeMatch.Absent
            unmappable != null -> InlineUserTypeMatch.Unmappable(unmappable.rawText)
            distinctValues.size > 1 ->
                InlineUserTypeMatch.Unmappable(matching.joinToString(" ") { it.rawText })
            distinctValues.single() == "org" ->
                InlineUserTypeMatch.Mapped(organizationsOnly = true)
            else ->
                InlineUserTypeMatch.Mapped(organizationsOnly = false)
        }
    }

    /**
     * Rewrites or removes inline `type:` qualifiers when the user toggles the Organizations chip.
     */
    fun rewriteInlineUserType(
        rawQuery: String,
        organizationsOnly: Boolean,
    ): String {
        val matching = parse(rawQuery).qualifiers.filter { it.key == "type" }
        if (matching.isEmpty()) return rawQuery
        val replacement = if (organizationsOnly) "type:org" else null
        return rewriteQualifiers(rawQuery = rawQuery, qualifiers = matching, replacement = replacement)
    }

    private fun isIssuePrStateQualifier(qualifier: ParsedSearchQualifier): Boolean =
        qualifier.key == "is" &&
            (
                qualifier.value.lowercase() in issuePrStateValues ||
                    qualifier.rawText
                        .removePrefix("-")
                        .lowercase()
                        .startsWith("state")
            )

    private fun rewriteQualifiers(
        rawQuery: String,
        qualifiers: List<ParsedSearchQualifier>,
        replacement: String?,
    ): String {
        val ordered = qualifiers.sortedBy { it.startIndex }
        var updated = rawQuery
        for (index in ordered.lastIndex downTo 1) {
            updated = removeQualifier(updated, ordered[index])
        }
        val first = ordered.first()
        return if (replacement == null) {
            removeQualifier(updated, first)
        } else {
            val safeStart = first.startIndex.coerceIn(0, updated.length)
            val safeEnd = first.endIndex.coerceIn(safeStart, updated.length)
            val before = updated.substring(0, safeStart).trimEnd()
            val after = updated.substring(safeEnd).trimStart()
            listOf(before, replacement, after)
                .filter { it.isNotEmpty() }
                .joinToString(" ")
        }
    }

    /**
     * Computes live contextual suggestions for the active token being typed at the end
     * of the query — works both with `:`/`：` (`lang:ko`) and without `:` (`lang` or `lang ko`).
     */
    fun suggest(
        rawQuery: String,
        activeScope: SearchScope,
        recentRepoSlugs: List<String> = emptyList(),
        recentOwners: List<String> = emptyList(),
    ): List<SearchSuggestionItem> {
        if (rawQuery.isBlank()) return emptyList()

        val tokens = tokenize(rawQuery)
        if (tokens.isEmpty()) return emptyList()

        val endsWithSpace = rawQuery.last().isWhitespace()
        val lastToken = tokens.last()

        // Case 1: User typed a qualifier keyword followed by a space (no colon needed!), e.g. "lang " or "is " or
        // "repo "
        if (endsWithSpace) {
            val bareKey = lastToken.text.removePrefix("-").lowercase()
            val negated = lastToken.text.startsWith("-")
            val spec = colonFreeAliasToSpec[bareKey]
            if (spec != null && findColonIndex(lastToken.text) < 0) {
                return buildValueSuggestions(
                    spec = spec,
                    valuePrefix = "",
                    negated = negated,
                    replaceStart = lastToken.start,
                    replaceEnd = rawQuery.length,
                    recentRepoSlugs = recentRepoSlugs,
                    recentOwners = recentOwners,
                )
            }
            return emptyList()
        }

        // Case 2: User typed `key:partialValue` (with ASCII or full-width colon)
        val colonIdx = findColonIndex(lastToken.text)
        if (colonIdx > 0) {
            val rawKey = lastToken.text.substring(0, colonIdx)
            val negated = rawKey.startsWith("-")
            val cleanKey = rawKey.removePrefix("-").lowercase()
            val valuePrefix = lastToken.text.substring(colonIdx + 1).removePrefix("@")
            val spec = aliasToSpec[cleanKey] ?: return emptyList()
            return buildValueSuggestions(
                spec = spec,
                valuePrefix = valuePrefix,
                negated = negated,
                replaceStart = lastToken.start,
                replaceEnd = lastToken.end,
                recentRepoSlugs = recentRepoSlugs,
                recentOwners = recentOwners,
            )
        }

        // Case 2b: Symbol shorthands `@owner`, `#topic`, `*.ext`
        val rawLast = lastToken.text
        val lastNegated = rawLast.startsWith("-")
        val unsignedLast = rawLast.removePrefix("-")
        val symPrefix = if (lastNegated) "-" else ""
        if (unsignedLast.startsWith("@")) {
            val needle = unsignedLast.removePrefix("@").lowercase()
            return recentOwners
                .distinctBy { it.lowercase() }
                .filter { needle.isEmpty() || it.lowercase().contains(needle) }
                .take(6)
                .map { owner ->
                    SearchSuggestionItem(
                        id = "shorthand:user:$owner",
                        label = "$symPrefix@$owner",
                        description = UiText.StringResource(R.string.search_qualifier_desc_user_named, owner),
                        insertText = "$symPrefix@$owner",
                        replaceStart = lastToken.start,
                        replaceEnd = lastToken.end,
                        appendSpace = true,
                        isQualifierKey = false,
                    )
                }
        }
        if (unsignedLast.startsWith("#") && (unsignedLast.length == 1 || unsignedLast[1].isLetter())) {
            val needle = unsignedLast.removePrefix("#").lowercase()
            val topicValues = qualifierSpecs.firstOrNull { it.canonicalKey == "topic" }?.valueSuggestions.orEmpty()
            return topicValues
                .filter { needle.isEmpty() || it.lowercase().contains(needle) }
                .take(6)
                .map { topic ->
                    SearchSuggestionItem(
                        id = "shorthand:topic:$topic",
                        label = "$symPrefix#$topic",
                        description = UiText.StringResource(R.string.search_qualifier_desc_topic),
                        insertText = "$symPrefix#$topic",
                        replaceStart = lastToken.start,
                        replaceEnd = lastToken.end,
                        appendSpace = true,
                        isQualifierKey = false,
                    )
                }
        }
        if (unsignedLast.startsWith("*.")) {
            val needle = unsignedLast.removePrefix("*.").lowercase()
            val extValues = qualifierSpecs.firstOrNull { it.canonicalKey == "extension" }?.valueSuggestions.orEmpty()
            return extValues
                .filter { needle.isEmpty() || it.lowercase().startsWith(needle) }
                .take(6)
                .map { ext ->
                    SearchSuggestionItem(
                        id = "shorthand:ext:$ext",
                        label = "$symPrefix*.$ext",
                        description = UiText.StringResource(R.string.search_qualifier_desc_extension),
                        insertText = "$symPrefix*.$ext",
                        replaceStart = lastToken.start,
                        replaceEnd = lastToken.end,
                        appendSpace = true,
                        isQualifierKey = false,
                    )
                }
        }

        // Case 3: Previous token was a colon-free qualifier keyword and user is typing its value, e.g. "lang kot"
        // or "is op"
        if (tokens.size >= 2) {
            val prevToken = tokens[tokens.size - 2]
            if (findColonIndex(prevToken.text) < 0) {
                val negated = prevToken.text.startsWith("-")
                val prevKey = prevToken.text.removePrefix("-").lowercase()
                val prevSpec = colonFreeAliasToSpec[prevKey]
                if (prevSpec != null) {
                    val valueSuggestions =
                        buildValueSuggestions(
                            spec = prevSpec,
                            valuePrefix = lastToken.text.removePrefix("@"),
                            negated = negated,
                            replaceStart = prevToken.start,
                            replaceEnd = lastToken.end,
                            recentRepoSlugs = recentRepoSlugs,
                            recentOwners = recentOwners,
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

        val matchingSpecs =
            qualifierSpecs
                .filter { spec ->
                    spec.aliases.any { alias -> alias.startsWith(needle) }
                }.sortedWith(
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
                    description = UiText.StringResource(spec.descriptionRes),
                    insertText = "$prefix${spec.canonicalKey}:",
                    replaceStart = lastToken.start,
                    replaceEnd = lastToken.end,
                    appendSpace = false,
                    isQualifierKey = true,
                ),
            )
        }

        // If exact match on a qualifier with preset values (e.g. user typed "is" or "lang"), also show top values
        // inline!
        val exactSpec = aliasToSpec[needle]
        if (exactSpec != null) {
            val valueItems =
                buildValueSuggestions(
                    spec = exactSpec,
                    valuePrefix = "",
                    negated = negated,
                    replaceStart = lastToken.start,
                    replaceEnd = lastToken.end,
                    recentRepoSlugs = recentRepoSlugs,
                    recentOwners = recentOwners,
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
        recentOwners: List<String>,
    ): List<SearchSuggestionItem> {
        val prefix = if (negated) "-" else ""
        val needle = valuePrefix.trim().lowercase()

        val candidates: List<String> =
            when (spec.canonicalKey) {
                "repo" -> recentRepoSlugs.distinctBy { it.lowercase() }
                "user", "author", "assignee" -> recentOwners.distinctBy { it.lowercase() }
                "org" -> (recentOwners + spec.valueSuggestions).distinctBy { it.lowercase() }
                else -> spec.valueSuggestions
            }

        val filtered =
            if (needle.isEmpty()) {
                candidates
            } else {
                candidates.filter { it.lowercase().contains(needle) }
            }

        return filtered.take(6).map { value ->
            SearchSuggestionItem(
                id = "val:${spec.canonicalKey}:$value",
                label = "$prefix${spec.canonicalKey}:$value",
                description = UiText.StringResource(spec.descriptionRes),
                insertText = "$prefix${spec.canonicalKey}:$value",
                replaceStart = replaceStart,
                replaceEnd = replaceEnd,
                appendSpace = true,
                language = if (spec.canonicalKey == "language") value else null,
                isQualifierKey = false,
            )
        }
    }

    private fun findColonIndex(text: String): Int {
        for (idx in text.indices) {
            val c = text[idx]
            if (c == ':' || c == '：') return idx
        }
        return -1
    }

    private fun tryParseExplicitQualifier(token: RawToken): ParsedSearchQualifier? {
        val colonIdx = findColonIndex(token.text)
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
        )
    }

    private fun tryParseShorthandQualifier(token: RawToken): ParsedSearchQualifier? {
        val text = token.text
        if (text.length < 2 || text.first() == '"') return null
        val negated = text.startsWith("-")
        val unsigned = text.removePrefix("-")
        if (unsigned.length < 2) return null

        // `@owner` -> `user:owner`
        if (unsigned.startsWith("@")) {
            val handle = unsigned.removePrefix("@")
            if (handle.length >= 2 && bareHandleRegex.matches(handle)) {
                return ParsedSearchQualifier(
                    key = "user",
                    value = handle,
                    negated = negated,
                    rawText = text,
                    startIndex = token.start,
                    endIndex = token.end,
                )
            }
            return null
        }

        // `#topic` -> `topic:topic` (must start with letter so `#123` issue numbers stay untouched)
        if (unsigned.startsWith("#")) {
            val topic = unsigned.removePrefix("#")
            if (topicShorthandRegex.matches(topic)) {
                return ParsedSearchQualifier(
                    key = "topic",
                    value = topic.lowercase(),
                    negated = negated,
                    rawText = text,
                    startIndex = token.start,
                    endIndex = token.end,
                )
            }
            return null
        }

        // `*.kt` -> `extension:kt`
        val extMatch = extensionShorthandRegex.matchEntire(unsigned)
        if (extMatch != null) {
            return ParsedSearchQualifier(
                key = "extension",
                value = extMatch.groupValues[1].lowercase(),
                negated = negated,
                rawText = text,
                startIndex = token.start,
                endIndex = token.end,
            )
        }

        // `>1k`, `>=500`, `<100` -> `stars:>1000`, etc.
        if (starShorthandRegex.matches(unsigned)) {
            val normalizedCount = normalizeCountValue(unsigned) ?: return null
            return ParsedSearchQualifier(
                key = "stars",
                value = normalizedCount,
                negated = negated,
                rawText = text,
                startIndex = token.start,
                endIndex = token.end,
            )
        }

        return null
    }

    private fun tryParseColonFreeQualifier(
        keyToken: RawToken,
        valueToken: RawToken,
        rawQuery: String,
    ): ParsedSearchQualifier? {
        if (findColonIndex(keyToken.text) >= 0 || findColonIndex(valueToken.text) >= 0) return null
        if (valueToken.text.startsWith("-")) return null

        val negated = keyToken.text.startsWith("-")
        val cleanKey = keyToken.text.removePrefix("-").lowercase()
        val spec = colonFreeAliasToSpec[cleanKey] ?: return null
        val rawValue = valueToken.text

        val normalizedValue = normalizeColonFreeValue(spec.canonicalKey, rawValue) ?: return null

        return ParsedSearchQualifier(
            key = spec.canonicalKey,
            value = normalizedValue,
            negated = negated,
            rawText = rawQuery.substring(keyToken.start, valueToken.end),
            startIndex = keyToken.start,
            endIndex = valueToken.end,
        )
    }

    private fun stripOuterQuotes(raw: String): String =
        if (raw.length >= 2 &&
            raw.first() == '"' &&
            raw.last() == '"'
        ) {
            raw.substring(1, raw.length - 1).trim()
        } else {
            raw
        }

    private fun normalizeCountValue(rawValue: String): String? {
        val match = countTokenRegex.matchEntire(rawValue)
        if (match == null) {
            return if (numericRangeRegex.matches(rawValue)) rawValue else null
        }
        val op = match.groupValues[1].ifEmpty { ">=" }
        val num = match.groupValues[2].toDoubleOrNull() ?: return null
        val suffix = match.groupValues[3].lowercase()
        val multiplier =
            when (suffix) {
                "k" -> 1_000.0
                "m" -> 1_000_000.0
                else -> 1.0
            }
        val scaled = (num * multiplier).toLong()
        return "$op$scaled"
    }

    private fun normalizeValue(
        canonicalKey: String,
        rawValue: String,
    ): String? {
        val unquoted = stripOuterQuotes(rawValue)
        if (unquoted.isBlank()) return null
        val lower = unquoted.lowercase()
        return when (canonicalKey) {
            "language" -> languageAliases[lower] ?: unquoted
            "stars", "forks" -> normalizeCountValue(unquoted) ?: unquoted
            "user", "org", "author", "assignee" -> unquoted.removePrefix("@").trimEnd('/').ifBlank { null }
            "repo" ->
                unquoted
                    .removePrefix("https://github.com/")
                    .removePrefix("http://github.com/")
                    .removePrefix("github.com/")
                    .trimEnd('/')
                    .ifBlank { null }
            "topic" -> lower
            else -> rawValue
        }
    }

    private fun normalizeColonFreeValue(
        canonicalKey: String,
        rawValue: String,
    ): String? {
        val lower = rawValue.lowercase()
        if (lower in stopWords) return null
        return when (canonicalKey) {
            "repo" -> if (repoSlugRegex.matches(rawValue)) rawValue else null
            "language" -> languageAliases[lower]
            "is" -> if (lower in validIsValues) lower else null
            "type" -> if (lower in validTypeValues) lower else null
            "in" -> if (lower in validInValues) lower else null
            "stars", "forks" -> normalizeCountValue(rawValue)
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
