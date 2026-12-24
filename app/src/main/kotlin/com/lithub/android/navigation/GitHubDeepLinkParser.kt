package com.lithub.android.navigation

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Pure JVM parser mapping `https://github.com/...` and `http://github.com/...` URIs
 * to [LitHubRoute] navigation destinations.
 */
object GitHubDeepLinkParser {
    private val SUPPORTED_SCHEMES = setOf("https", "http")
    private val SUPPORTED_HOSTS = setOf("github.com", "www.github.com")

    /**
     * Top-level GitHub paths that are platform routes rather than user/org profiles or repo owners.
     */
    val RESERVED_TOP_LEVEL_PATHS: Set<String> =
        setOf(
            "notifications",
            "settings",
            "explore",
            "search",
            "login",
            "signup",
            "marketplace",
            "sponsors",
            "orgs",
            "topics",
            "trending",
            "features",
            "pricing",
            "about",
            "account",
            "apps",
            "codespaces",
            "collections",
            "contact",
            "copilot",
            "customer-stories",
            "discussions",
            "enterprise",
            "events",
            "issues",
            "join",
            "logout",
            "new",
            "organizations",
            "pulls",
            "readme",
            "security",
            "sessions",
            "team",
            "users",
        )

    fun parse(rawUrl: String?): LitHubRoute? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val normalized = normalizeRawUrl(trimmed)
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in SUPPORTED_SCHEMES) return null

        val host = uri.host?.lowercase() ?: return null
        if (host !in SUPPORTED_HOSTS) return null

        val rawPath = uri.rawPath.orEmpty()
        val segments =
            rawPath
                .split('/')
                .filter { it.isNotEmpty() }
                .map { decodeSegment(it) }

        if (segments.isEmpty()) return null

        val first = segments[0]
        val firstLower = first.lowercase()

        // /notifications
        if (firstLower == "notifications") {
            return if (segments.size == 1) LitHubRoute.Inbox else null
        }

        // /search?q=...
        if (firstLower == "search") {
            if (segments.size != 1) return null
            val query = extractQueryParam(uri.rawQuery, "q")?.takeIf { it.isNotBlank() }
            return LitHubRoute.Search(query = query)
        }

        // /orgs/{org}
        if (firstLower == "orgs") {
            val org = segments.getOrNull(1)?.takeIf { it.isNotBlank() }
            return if (segments.size == 2 && org != null) {
                UserProfileRoute(username = org)
            } else {
                null
            }
        }

        // Exclude reserved GitHub top-level paths
        if (firstLower in RESERVED_TOP_LEVEL_PATHS) {
            return null
        }

        // /{owner}
        if (segments.size == 1) {
            return UserProfileRoute(username = first)
        }

        val owner = first
        val repo = segments[1]

        // /{owner}/{repo}
        if (segments.size == 2) {
            return LitHubRoute.Repo(owner = owner, name = repo)
        }

        val section = segments[2].lowercase()
        val repoFullName = "$owner/$repo"

        return when (section) {
            "issues" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoIssues(owner = owner, repo = repo)
                } else {
                    val number = segments.getOrNull(3)?.toIntOrNull()
                    if (number != null && number > 0 && segments.size == 4) {
                        IssueDetailRoute(
                            owner = owner,
                            repo = repo,
                            number = number,
                            targetCommentId = parseCommentId(uri.fragment),
                        )
                    } else {
                        null
                    }
                }
            }

            "pull", "pulls" -> {
                if (section == "pulls" && segments.size == 3) {
                    return LitHubRoute.RepoPullRequests(owner = owner, repo = repo)
                }
                val number = segments.getOrNull(3)?.toIntOrNull()
                if (number == null || number <= 0) return null
                when {
                    segments.size == 4 ->
                        LitHubRoute.PrDetail(
                            repoFullName = repoFullName,
                            number = number,
                            targetCommentId = parseCommentId(uri.fragment),
                        )
                    segments.size == 5 &&
                        (
                            segments[4].equals("files", ignoreCase = true) ||
                                segments[4].equals("changes", ignoreCase = true)
                            ) ->
                        LitHubRoute.DiffReview(repoFullName = repoFullName, number = number)
                    segments.size == 6 &&
                        (
                            segments[4].equals("files", ignoreCase = true) ||
                                segments[4].equals("changes", ignoreCase = true)
                            ) -> {
                        val range = parseCommitRange(segments[5])
                        if (range != null) {
                            LitHubRoute.DiffReview(
                                repoFullName = repoFullName,
                                number = number,
                                baseSha = range.first,
                                headSha = range.second,
                            )
                        } else {
                            // Gracefully fall back to the PR diff when the segment isn't a valid base..head range
                            LitHubRoute.DiffReview(repoFullName = repoFullName, number = number)
                        }
                    }
                    else -> null
                }
            }

            "commits" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoCommits(owner = owner, repo = repo)
                } else {
                    null
                }
            }

            "discussions" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoDiscussions(owner = owner, repo = repo)
                } else {
                    null
                }
            }

            "commit" -> {
                val sha = segments.getOrNull(3)?.takeIf { it.isNotBlank() }
                if (sha != null && segments.size == 4) {
                    LitHubRoute.CommitDetail(owner = owner, repo = repo, sha = sha)
                } else {
                    null
                }
            }

            "blob" -> {
                val ref = segments.getOrNull(3)?.takeIf { it.isNotBlank() } ?: return null
                if (segments.size < 5) return null
                val path = segments.drop(4).joinToString("/")
                if (path.isBlank()) return null
                val refAndPath = segments.drop(3).joinToString("/")
                val lineRange = parseLineAnchor(uri.fragment)
                LitHubRoute.CodeViewer(
                    owner = owner,
                    repo = repo,
                    ref = ref,
                    path = path,
                    startLine = lineRange?.first,
                    endLine = lineRange?.second,
                    refAndPath = refAndPath,
                )
            }

            "tree" -> {
                val ref = segments.getOrNull(3)?.takeIf { it.isNotBlank() } ?: return null
                val path = if (segments.size >= 5) segments.drop(4).joinToString("/") else ""
                val refAndPath = segments.drop(3).joinToString("/")
                LitHubRoute.CodeBrowser(
                    owner = owner,
                    repo = repo,
                    ref = ref,
                    path = path,
                    refAndPath = refAndPath,
                )
            }

            "actions" -> {
                when {
                    segments.size == 3 -> LitHubRoute.RepoActions(owner = owner, repo = repo)
                    segments.size >= 5 && segments[3].equals("runs", ignoreCase = true) -> {
                        val runId = segments[4].toLongOrNull()
                        if (runId != null && runId > 0L) {
                            LitHubRoute.WorkflowRunDetail(owner = owner, repo = repo, runId = runId)
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            }

            "releases" -> {
                when {
                    segments.size == 3 -> LitHubRoute.RepoReleases(owner = owner, repo = repo)
                    segments.size >= 5 && segments[3].equals("tag", ignoreCase = true) -> {
                        val tag = segments.drop(4).joinToString("/").takeIf { it.isNotBlank() }
                        if (tag != null) {
                            LitHubRoute.RepoReleases(owner = owner, repo = repo, tag = tag)
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            }

            else -> null
        }
    }

    private fun parseCommentId(rawFragment: String?): Long? {
        val fragment = rawFragment?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val idPart =
            when {
                fragment.startsWith("issuecomment-", ignoreCase = true) ->
                    fragment.substring("issuecomment-".length)
                fragment.startsWith("discussion_r", ignoreCase = true) ->
                    fragment.substring("discussion_r".length)
                else -> return null
            }
        if (idPart.isEmpty() || !idPart.all { it.isDigit() }) return null
        return idPart.toLongOrNull()?.takeIf { it > 0L }
    }

    private val LINE_ANCHOR_REGEX = Regex("^L(\\d+)(?:-L(\\d+))?$", RegexOption.IGNORE_CASE)

    private fun parseLineAnchor(fragment: String?): Pair<Int, Int?>? {
        val cleaned =
            fragment
                ?.trim()
                ?.removePrefix("#")
                ?.trim()
                .orEmpty()
        if (cleaned.isEmpty()) return null
        val match = LINE_ANCHOR_REGEX.matchEntire(cleaned) ?: return null
        val start = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
        val rawEnd = match.groupValues[2]
        if (rawEnd.isEmpty()) return start to null
        val end = rawEnd.toIntOrNull()?.takeIf { it > 0 } ?: return start to null
        return minOf(start, end) to maxOf(start, end)
    }

    private fun parseCommitRange(segment: String): Pair<String, String>? {
        val separator =
            when {
                "..." in segment -> "..."
                ".." in segment -> ".."
                else -> return null
            }
        val parts = segment.split(separator)
        if (parts.size != 2) return null
        val base = parts[0].trim()
        val head = parts[1].trim()
        if (base.isEmpty() || head.isEmpty()) return null
        if (!isValidCommitRef(base) || !isValidCommitRef(head)) return null
        return base to head
    }

    private fun isValidCommitRef(ref: String): Boolean = ref.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    private val HEX_DIGITS = "0123456789ABCDEF".toCharArray()
    private const val SCHEME_SEPARATOR = "://"
    private const val URL_ENCODE_PADDING = 16
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_MASK = 0x0F
    private const val HIGH_NIBBLE_SHIFT = 4

    internal fun normalizeRawUrl(rawUrl: String): String {
        val schemeEnd = rawUrl.indexOf(SCHEME_SEPARATOR)
        val pathStart = if (schemeEnd > 0) {
            rawUrl.indexOfAny(charArrayOf('/', '?', '#'), startIndex = schemeEnd + SCHEME_SEPARATOR.length)
        } else {
            -1
        }
        if (pathStart < 0) return rawUrl

        val prefix = rawUrl.substring(0, pathStart)
        val remainder = rawUrl.substring(pathStart)

        val hashIdx = remainder.indexOf('#')
        val beforeFragment = if (hashIdx >= 0) remainder.substring(0, hashIdx) else remainder
        val rawFragment = if (hashIdx >= 0) remainder.substring(hashIdx + 1) else null

        val queryIdx = beforeFragment.indexOf('?')
        val rawPath = if (queryIdx >= 0) beforeFragment.substring(0, queryIdx) else beforeFragment
        val rawQuery = if (queryIdx >= 0) beforeFragment.substring(queryIdx + 1) else null

        return buildString(rawUrl.length + URL_ENCODE_PADDING) {
            append(prefix)
            append(encodeUriComponentPreservingEscapes(rawPath, allowQueryChars = false))
            if (rawQuery != null) {
                append('?')
                append(encodeUriComponentPreservingEscapes(rawQuery, allowQueryChars = true))
            }
            if (rawFragment != null) {
                append('#')
                append(encodeUriComponentPreservingEscapes(rawFragment, allowQueryChars = true))
            }
        }
    }

    private fun encodeUriComponentPreservingEscapes(component: String, allowQueryChars: Boolean): String {
        val out = StringBuilder(component.length)
        var i = 0
        while (i < component.length) {
            val ch = component[i]
            if (ch == '%' && i + 2 < component.length && isHexDigit(component[i + 1]) && isHexDigit(component[i + 2])) {
                out.append(ch).append(component[i + 1]).append(component[i + 2])
                i += 3
            } else if (isAllowedUriChar(ch, allowQueryChars)) {
                out.append(ch)
                i++
            } else {
                val codePoint = component.codePointAt(i)
                val charCount = Character.charCount(codePoint)
                val bytes = component.substring(i, i + charCount).toByteArray(StandardCharsets.UTF_8)
                for (rawByte in bytes) {
                    val code = rawByte.toInt() and BYTE_MASK
                    out.append('%')
                    out.append(HEX_DIGITS[code ushr HIGH_NIBBLE_SHIFT])
                    out.append(HEX_DIGITS[code and NIBBLE_MASK])
                }
                i += charCount
            }
        }
        return out.toString()
    }

    private fun isHexDigit(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

    private fun isAllowedUriChar(ch: Char, allowQueryChars: Boolean): Boolean {
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9') return true
        return when (ch) {
            '-', '.', '_', '~', '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=', ':', '@', '/' -> true
            '?' -> allowQueryChars
            else -> false
        }
    }

    private fun decodeSegment(segment: String): String = runCatching {
        // Preserve '+' in path segments (URLDecoder treats '+' as space, which is only for form queries)
        URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
    }.getOrDefault(segment)

    private fun extractQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val rawName = if (idx >= 0) pair.substring(0, idx) else pair
            val name =
                runCatching {
                    URLDecoder.decode(rawName, StandardCharsets.UTF_8.name())
                }.getOrDefault(rawName)
            if (name == key) {
                val rawValue = if (idx >= 0) pair.substring(idx + 1) else ""
                return runCatching {
                    URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name())
                }.getOrDefault(rawValue)
            }
        }
        return null
    }
}
