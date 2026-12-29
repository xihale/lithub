package com.lithub.android.navigation

import com.lithub.android.core.model.NotificationCommentAnchor
import com.lithub.android.core.model.NotificationCommentKind
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure JVM parser mapping `https://github.com/...`, `http://github.com/...`, and
 * `https://gist.github.com/...` URIs to [LitHubRoute] navigation destinations.
 */
object GitHubDeepLinkParser {
    private val SUPPORTED_SCHEMES = setOf("https", "http")
    private const val GIST_HOST = "gist.github.com"
    private val SUPPORTED_HOSTS = setOf("github.com", "www.github.com", GIST_HOST)
    private const val MAX_OWNER_LENGTH = 39
    private const val MAX_REPO_LENGTH = 100
    private val OWNER_SEGMENT_REGEX = Regex("^[A-Za-z0-9](?:[A-Za-z0-9]|-(?=[A-Za-z0-9]))*$")
    private val REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val GIST_ID_REGEX = Regex("^(?:[0-9a-fA-F]{20}|[0-9a-fA-F]{32})$")

    /**
     * Validates an incoming intent fallback URL against allowlisted GitHub hosts (`github.com`,
     * `www.github.com`, or the active account's configured HTTPS `webBaseUrl` host).
     *
     * Rejects URIs with userinfo (`user@host`), unexpected schemes, non-allowlisted hosts, or
     * unexpected ports. Upgrades allowed `http://` URLs to `https://` to avoid cleartext navigation.
     *
     * @return The normalized `https://` URL string if allowed, or `null` if rejected.
     */
    fun resolveAllowedFallbackUrl(
        rawUrl: String?,
        configuredWebBaseUrl: String? = null,
    ): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() }
        val prefix = trimmed?.let(::matchingHttpSchemePrefix)
        val normalized = if (trimmed != null && prefix != null) normalizeRawUrl(trimmed) else null
        val uri = normalized?.let(::parseSupportedUri)
        val allowedPort =
            uri?.let {
                resolveAllowedFallbackPort(
                    host = it.host.lowercase(Locale.ROOT),
                    defaultHosts = SUPPORTED_HOSTS,
                    configuredWebBaseUrl = configuredWebBaseUrl,
                )
            }
        val hasAllowedPort =
            uri != null &&
                allowedPort != null &&
                isAllowedFallbackPort(uri, uri.scheme.lowercase(Locale.ROOT), allowedPort)
        return if (normalized != null && prefix != null && hasAllowedPort) {
            HTTPS_SCHEME_PREFIX + normalized.substring(prefix.length)
        } else {
            null
        }
    }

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
            "advisories",
            "apps",
            "blog",
            "cli",
            "codespaces",
            "collections",
            "contact",
            "copilot",
            "customer-stories",
            "dashboard",
            "desktop",
            "discussions",
            "education",
            "enterprise",
            "events",
            "gist",
            "gists",
            "import",
            "issues",
            "join",
            "logout",
            "mobile",
            "new",
            "open-source",
            "organizations",
            "password_reset",
            "pulls",
            "readme",
            "resources",
            "security",
            "session",
            "sessions",
            "site",
            "solutions",
            "stars",
            "status",
            "team",
            "users",
            "watching",
            "why-github",
        )

    /**
     * Top-level `gist.github.com` paths that are platform routes rather than usernames or gist IDs.
     */
    val RESERVED_GIST_PATHS: Set<String> =
        setOf(
            "discover",
            "forked",
            "starred",
            "search",
            "mine",
            "new",
            "login",
            "join",
        )

    fun parse(
        rawUrl: String?,
        configuredWebBaseUrl: String? = null,
    ): LitHubRoute? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val normalized = normalizeRawUrl(trimmed)
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme !in SUPPORTED_SCHEMES) return null
        if (hasUserInfo(uri)) return null

        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (!isAllowedDeepLinkHostPort(uri, scheme, host, SUPPORTED_HOSTS, configuredWebBaseUrl)) return null

        val rawPath = uri.rawPath.orEmpty()
        val segments =
            rawPath
                .split('/')
                .filter { it.isNotEmpty() }
                .map { decodeSegment(it) }

        if (segments.isEmpty()) return null

        val configuredHost = extractAllowedWebHostPort(configuredWebBaseUrl)
        val configuredGistHost = enterpriseGistHost(configuredHost, SUPPORTED_HOSTS)
        if (host == GIST_HOST || host == configuredGistHost) {
            return parseGistPath(segments)
        }

        val first = segments[0]
        val firstLower = first.lowercase()

        // /notifications
        if (firstLower == "notifications") {
            return if (segments.size == 1) LitHubRoute.Inbox else null
        }

        // /search?q=...&type=...
        if (firstLower == "search") {
            return parseSearchPath(segments, uri.rawQuery)
        }

        // /orgs/{org} and /orgs/{org}/{repositories|people|teams}
        if (firstLower == "orgs") return DeepLinkSubpaths.parseOrgPath(segments, ::isValidOwner)

        // /topics/{topic}
        if (firstLower == "topics") return DeepLinkSubpaths.parseTopicPath(segments)

        // /explore
        if (firstLower == "explore") {
            return if (segments.size == 1) LitHubRoute.Explore else null
        }

        // GHES path-based Gist URLs: https://<ghes-host>/gist/...
        if (firstLower == "gist" && isEnterpriseHost(host, configuredHost, SUPPORTED_HOSTS)) {
            return if (segments.size > 1) parseGistPath(segments.drop(1)) else null
        }

        // Exclude reserved GitHub top-level paths
        if (firstLower in RESERVED_TOP_LEVEL_PATHS) {
            return null
        }

        if (!isValidOwner(first)) {
            return null
        }

        // /{owner}
        if (segments.size == 1) {
            val tab = extractQueryParam(uri.rawQuery, "tab")?.trim()?.lowercase(Locale.ROOT)
            val (initialTab, initialSocialSegment) =
                when (tab) {
                    null, "", "overview" -> UserProfileTab.OVERVIEW.ordinal to UserSocialSegment.FOLLOWERS.ordinal
                    "repositories" -> UserProfileTab.REPOSITORIES.ordinal to UserSocialSegment.FOLLOWERS.ordinal
                    "stars" -> UserProfileTab.STARRED.ordinal to UserSocialSegment.FOLLOWERS.ordinal
                    "followers" -> UserProfileTab.SOCIAL.ordinal to UserSocialSegment.FOLLOWERS.ordinal
                    "following" -> UserProfileTab.SOCIAL.ordinal to UserSocialSegment.FOLLOWING.ordinal
                    else -> return null
                }
            return UserProfileRoute(
                username = first,
                initialTab = initialTab,
                initialSocialSegment = initialSocialSegment,
            )
        }

        val owner = first
        val repo = stripGitSuffix(segments[1])
        if (!isValidRepo(repo)) {
            return null
        }

        // /{owner}/{repo}
        if (segments.size == 2) {
            return LitHubRoute.Repo(owner = owner, name = repo)
        }

        val section = segments[2].lowercase()
        val repoFullName = "$owner/$repo"

        return when (section) {
            "issues" -> parseIssuesPath(owner, repo, segments, uri, DeepLinkAnchors::parseCommentId)

            "pull", "pulls" -> {
                if (section == "pulls" && segments.size == 3) {
                    val initialQuery =
                        extractQueryParams(uri.rawQuery, "q")
                            .firstOrNull()
                            ?.takeIf { it.isNotBlank() }
                    return LitHubRoute.RepoPullRequests(
                        owner = owner,
                        repo = repo,
                        initialQuery = initialQuery,
                    )
                }
                val number = segments.getOrNull(3)?.toIntOrNull()
                if (number == null || number <= 0) return null
                val commentAnchor = DeepLinkAnchors.parseCommentAnchor(uri.fragment)
                val reviewCommentId =
                    commentAnchor
                        ?.takeIf { it.kind == NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT }
                        ?.id
                val targetCommentId = commentAnchor?.id ?: DeepLinkAnchors.parsePullRequestReviewId(uri.fragment)
                when {
                    segments.size == 4 ->
                        if (reviewCommentId != null) {
                            LitHubRoute.DiffReview(
                                repoFullName = repoFullName,
                                number = number,
                                targetReviewCommentId = reviewCommentId,
                            )
                        } else {
                            LitHubRoute.PrDetail(
                                repoFullName = repoFullName,
                                number = number,
                                targetCommentId = targetCommentId,
                            )
                        }
                    segments.size == 5 && segments[4].equals("commits", ignoreCase = true) ->
                        LitHubRoute.PrDetail(
                            repoFullName = repoFullName,
                            number = number,
                            initialSection = PrInitialSection.COMMITS,
                        )
                    segments.size == 6 && segments[4].equals("commits", ignoreCase = true) ->
                        DeepLinkSubpaths.parsePullRequestCommit(
                            owner = owner,
                            repo = repo,
                            rawSha = segments[5],
                            isValidCommitRef = ::isValidCommitRef,
                            targetCommentId = DeepLinkAnchors.parseCommitCommentId(uri.fragment),
                        )
                    segments.size == 5 && segments[4].equals("checks", ignoreCase = true) ->
                        LitHubRoute.PrDetail(
                            repoFullName = repoFullName,
                            number = number,
                            initialSection = PrInitialSection.CHECKS,
                        )
                    segments.size == 5 &&
                        (
                            segments[4].equals("files", ignoreCase = true) ||
                                segments[4].equals("changes", ignoreCase = true)
                        ) -> {
                        val diffAnchor = DeepLinkAnchors.parseDiffAnchor(uri.fragment)
                        LitHubRoute.DiffReview(
                            repoFullName = repoFullName,
                            number = number,
                            targetReviewCommentId = reviewCommentId,
                            targetFileHash = diffAnchor?.fileHash,
                            targetDiffSide = diffAnchor?.side,
                            targetStartLine = diffAnchor?.startLine,
                            targetEndLine = diffAnchor?.endLine,
                        )
                    }
                    segments.size == 6 &&
                        (
                            segments[4].equals("files", ignoreCase = true) ||
                                segments[4].equals("changes", ignoreCase = true)
                        ) -> {
                        val diffAnchor = DeepLinkAnchors.parseDiffAnchor(uri.fragment)
                        val range = parseCommitRange(segments[5])
                        if (range != null) {
                            LitHubRoute.DiffReview(
                                repoFullName = repoFullName,
                                number = number,
                                baseSha = range.first,
                                headSha = range.second,
                                targetReviewCommentId = reviewCommentId,
                                targetFileHash = diffAnchor?.fileHash,
                                targetDiffSide = diffAnchor?.side,
                                targetStartLine = diffAnchor?.startLine,
                                targetEndLine = diffAnchor?.endLine,
                            )
                        } else {
                            // Gracefully fall back to the PR diff when the segment isn't a valid base..head range
                            LitHubRoute.DiffReview(
                                repoFullName = repoFullName,
                                number = number,
                                targetReviewCommentId = reviewCommentId,
                                targetFileHash = diffAnchor?.fileHash,
                                targetDiffSide = diffAnchor?.side,
                                targetStartLine = diffAnchor?.startLine,
                                targetEndLine = diffAnchor?.endLine,
                            )
                        }
                    }
                    else -> null
                }
            }

            "commits" -> {
                when {
                    segments.size == 3 -> LitHubRoute.RepoCommits(owner = owner, repo = repo)
                    segments.size >= 4 -> {
                        val refAndPath = segments.drop(3).joinToString("/").takeIf { it.isNotBlank() }
                        if (refAndPath != null) {
                            LitHubRoute.RepoCommits(
                                owner = owner,
                                repo = repo,
                                branch = refAndPath,
                                refAndPath = refAndPath,
                            )
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            }

            "compare" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoCompare(owner = owner, repo = repo)
                } else {
                    val rawSpec = segments.drop(3).joinToString("/").trim()
                    parseCompareSpec(rawSpec)?.let { (base, head) ->
                        LitHubRoute.RepoCompare(
                            owner = owner,
                            repo = repo,
                            base = base,
                            head = head,
                        )
                    }
                }
            }

            "discussions" ->
                DeepLinkSubpaths.parseDiscussionsPath(
                    owner = owner,
                    repo = repo,
                    segments = segments,
                    uri = uri,
                    parseDiscussionCommentId = DeepLinkAnchors::parseDiscussionCommentId,
                )

            "commit" -> {
                val sha = segments.getOrNull(3)?.trim()
                if (sha != null && segments.size == 4 && sha.isNotEmpty() && isValidCommitRef(sha)) {
                    LitHubRoute.CommitDetail(
                        owner = owner,
                        repo = repo,
                        sha = sha,
                        targetCommentId = DeepLinkAnchors.parseCommitCommentId(uri.fragment),
                    )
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

            "actions" -> parseActionsPath(owner, repo, segments)

            "releases" -> {
                when {
                    segments.size == 3 -> {
                        val releaseId =
                            extractQueryParam(uri.rawQuery, "release_id")
                                ?.toLongOrNull()
                                ?.takeIf { it > 0L }
                        LitHubRoute.RepoReleases(owner = owner, repo = repo, releaseId = releaseId)
                    }
                    segments.size == 4 && segments[3].equals("latest", ignoreCase = true) ->
                        LitHubRoute.RepoReleases(owner = owner, repo = repo, selectLatest = true)
                    segments.size == 4 -> {
                        val releaseId = segments[3].toLongOrNull()?.takeIf { it > 0L }
                        if (releaseId != null) {
                            LitHubRoute.RepoReleases(owner = owner, repo = repo, releaseId = releaseId)
                        } else {
                            null
                        }
                    }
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

            "security" -> parseSecurityPath(owner, repo, segments)

            "settings" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoSettings(owner = owner, repo = repo)
                } else {
                    null
                }
            }

            "forks" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoForks(owner = owner, repo = repo)
                } else {
                    null
                }
            }

            "network" -> parseNetworkPath(owner, repo, segments)

            "stargazers" -> {
                if (segments.size == 3) {
                    LitHubRoute.RepoPeople(owner = owner, repo = repo, initialTab = 1)
                } else {
                    null
                }
            }

            "graphs" -> DeepLinkSubpaths.parseGraphsPath(owner, repo, segments)

            else -> null
        }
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

    private fun parseGistPath(segments: List<String>): LitHubRoute? {
        val first = segments.firstOrNull() ?: return null
        val firstLower = first.lowercase(Locale.ROOT)
        return if (firstLower in RESERVED_GIST_PATHS) {
            null
        } else {
            when (segments.size) {
                1 ->
                    when {
                        isValidGistId(first) -> GistDetailRoute(gistId = first, owner = null)
                        isValidOwner(first) ->
                            UserProfileRoute(
                                username = first,
                                initialTab = UserProfileTab.GISTS.ordinal,
                            )
                        else -> null
                    }
                2 -> {
                    val second = segments[1]
                    if (isValidOwner(first) && isValidGistId(second)) {
                        GistDetailRoute(gistId = second, owner = first)
                    } else {
                        null
                    }
                }
                else -> null
            }
        }
    }

    private fun isValidGistId(segment: String): Boolean = GIST_ID_REGEX.matches(segment)

    private fun isValidOwner(segment: String): Boolean =
        segment.length in 1..MAX_OWNER_LENGTH && OWNER_SEGMENT_REGEX.matches(segment)

    private fun isValidRepo(segment: String): Boolean =
        segment.length in 1..MAX_REPO_LENGTH &&
            segment != "." &&
            segment != ".." &&
            REPO_SEGMENT_REGEX.matches(segment)

    private fun isValidCommitRef(ref: String): Boolean = ref.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    private fun parseCompareSpec(rawSpec: String): Pair<String?, String>? {
        if (rawSpec.isBlank() || ':' in rawSpec) return null
        val separator =
            when {
                "..." in rawSpec -> "..."
                ".." in rawSpec -> ".."
                else -> null
            }
        if (separator == null) {
            return if (isValidCompareRef(rawSpec)) null to rawSpec else null
        }
        val parts = rawSpec.split(separator)
        if (parts.size != 2) return null
        val base = parts[0].trim()
        val head = parts[1].trim()
        if (!isValidCompareRef(base) || !isValidCompareRef(head)) return null
        return base to head
    }

    private fun isValidCompareRef(ref: String): Boolean {
        if (ref.isEmpty()) return false
        if (ref.startsWith('/') || ref.endsWith('/') || ref.startsWith('.') || ref.endsWith('.')) return false
        if (".." in ref || "//" in ref || "@{" in ref) return false
        return ref.all { ch ->
            ch.isLetterOrDigit() || ch in setOf('_', '-', '.', '/', '+', '@', '~', '^')
        }
    }

    private val HEX_DIGITS = "0123456789ABCDEF".toCharArray()
    private const val SCHEME_SEPARATOR = "://"
    private const val URL_ENCODE_PADDING = 16
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_MASK = 0x0F
    private const val HIGH_NIBBLE_SHIFT = 4

    internal fun normalizeRawUrl(rawUrl: String): String {
        val schemeEnd = rawUrl.indexOf(SCHEME_SEPARATOR)
        val pathStart =
            if (schemeEnd > 0) {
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

    private fun encodeUriComponentPreservingEscapes(
        component: String,
        allowQueryChars: Boolean,
    ): String {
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

    private fun isHexDigit(ch: Char): Boolean = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

    private fun isAllowedUriChar(
        ch: Char,
        allowQueryChars: Boolean,
    ): Boolean {
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9') return true
        return when (ch) {
            '-', '.', '_', '~', '!', '$', '&', '\'', '(', ')', '*', '+', ',', ';', '=', ':', '@', '/' -> true
            '?' -> allowQueryChars
            else -> false
        }
    }

    private fun decodeSegment(segment: String): String =
        runCatching {
            // Preserve '+' in path segments (URLDecoder treats '+' as space, which is only for form queries)
            URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(segment)

    private fun extractQueryParam(
        rawQuery: String?,
        key: String,
    ): String? = extractQueryParams(rawQuery, key).firstOrNull()
}

private const val HTTPS_SCHEME_PREFIX = "https://"
private const val HTTP_SCHEME_PREFIX = "http://"
private const val DEFAULT_HTTPS_PORT = 443

private object DeepLinkSubpaths {
    private const val MAX_TOPIC_LENGTH = 50
    private const val ORG_TAB_SEGMENT_COUNT = 3
    private const val GRAPHS_CONTRIBUTORS_SEGMENT_COUNT = 4
    private const val DISCUSSION_ROOT_SEGMENT_COUNT = 3
    private const val DISCUSSION_SUBSEGMENT_INDEX = 3
    private const val DISCUSSION_DETAIL_SEGMENT_COUNT = 4
    private const val DISCUSSION_CATEGORY_SEGMENT_COUNT = 5
    private const val DISCUSSION_CATEGORY_SLUG_INDEX = 4
    private val TOPIC_SEGMENT_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$")

    fun parseDiscussionsPath(
        owner: String,
        repo: String,
        segments: List<String>,
        uri: URI,
        parseDiscussionCommentId: (String?) -> Long?,
    ): LitHubRoute? =
        when {
            segments.size == DISCUSSION_ROOT_SEGMENT_COUNT -> LitHubRoute.RepoDiscussions(owner = owner, repo = repo)
            segments.size == DISCUSSION_DETAIL_SEGMENT_COUNT &&
                segments[DISCUSSION_SUBSEGMENT_INDEX].equals("new", ignoreCase = true) -> {
                val rawQuery = uri.rawQuery
                LitHubRoute.RepoDiscussions(
                    owner = owner,
                    repo = repo,
                    categorySlug =
                        extractQueryParams(
                            rawQuery,
                            "category",
                        ).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
                    openComposer = true,
                    initialTitle = extractQueryParams(rawQuery, "title").firstOrNull()?.takeIf { it.isNotBlank() },
                    initialBody = extractQueryParams(rawQuery, "body").firstOrNull()?.takeIf { it.isNotBlank() },
                )
            }
            segments.size == DISCUSSION_CATEGORY_SEGMENT_COUNT &&
                segments[DISCUSSION_SUBSEGMENT_INDEX].equals("categories", ignoreCase = true) -> {
                val slug = segments[DISCUSSION_CATEGORY_SLUG_INDEX].trim().takeIf { it.isNotEmpty() }
                slug?.let {
                    LitHubRoute.RepoDiscussions(
                        owner = owner,
                        repo = repo,
                        categorySlug = it,
                    )
                }
            }
            segments.size == DISCUSSION_DETAIL_SEGMENT_COUNT -> {
                val number = segments[DISCUSSION_SUBSEGMENT_INDEX].toIntOrNull()?.takeIf { it > 0 }
                number?.let {
                    LitHubRoute.RepoDiscussions(
                        owner = owner,
                        repo = repo,
                        discussionNumber = it,
                        targetCommentId = parseDiscussionCommentId(uri.fragment),
                    )
                }
            }
            else -> null
        }

    fun parsePullRequestCommit(
        owner: String,
        repo: String,
        rawSha: String,
        isValidCommitRef: (String) -> Boolean,
        targetCommentId: Long? = null,
    ): LitHubRoute? {
        val sha = rawSha.trim()
        return if (sha.isNotEmpty() && isValidCommitRef(sha)) {
            LitHubRoute.CommitDetail(
                owner = owner,
                repo = repo,
                sha = sha,
                targetCommentId = targetCommentId,
            )
        } else {
            null
        }
    }

    fun parseGraphsPath(
        owner: String,
        repo: String,
        segments: List<String>,
    ): LitHubRoute? =
        if (segments.size == GRAPHS_CONTRIBUTORS_SEGMENT_COUNT &&
            segments[GRAPHS_CONTRIBUTORS_SEGMENT_COUNT - 1].equals("contributors", ignoreCase = true)
        ) {
            LitHubRoute.RepoPeople(owner = owner, repo = repo, initialTab = 0)
        } else {
            null
        }

    fun parseOrgPath(
        segments: List<String>,
        isValidOwner: (String) -> Boolean,
    ): LitHubRoute? {
        val org = segments.getOrNull(1)?.takeIf(isValidOwner) ?: return null
        return when (segments.size) {
            2 -> UserProfileRoute(username = org)
            ORG_TAB_SEGMENT_COUNT ->
                when (segments[2].lowercase(Locale.ROOT)) {
                    "repositories" ->
                        UserProfileRoute(
                            username = org,
                            initialTab = UserProfileTab.REPOSITORIES.ordinal,
                        )
                    "people" ->
                        UserProfileRoute(
                            username = org,
                            initialTab = UserProfileTab.MEMBERS.ordinal,
                        )
                    "teams" ->
                        UserProfileRoute(
                            username = org,
                            initialTab = UserProfileTab.TEAMS.ordinal,
                        )
                    else -> null
                }
            else -> null
        }
    }

    fun parseTopicPath(segments: List<String>): LitHubRoute? {
        val topic =
            segments
                .getOrNull(1)
                ?.trim()
                ?.lowercase(Locale.ROOT)
                ?.takeIf(::isValidTopic)
        return if (segments.size == 2 && topic != null) {
            LitHubRoute.Search(query = "topic:$topic")
        } else {
            null
        }
    }

    private fun isValidTopic(segment: String): Boolean =
        segment.length in 1..MAX_TOPIC_LENGTH && TOPIC_SEGMENT_REGEX.matches(segment)
}

private const val GIT_SUFFIX = ".git"

private fun stripGitSuffix(segment: String): String =
    if (segment.endsWith(GIT_SUFFIX, ignoreCase = true)) {
        segment.dropLast(GIT_SUFFIX.length)
    } else {
        segment
    }

private data class AllowedHostPort(
    val host: String,
    val port: Int = -1,
)

private fun hasUserInfo(uri: URI): Boolean = uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true

private fun matchingHttpSchemePrefix(url: String): String? =
    when {
        url.startsWith(HTTPS_SCHEME_PREFIX, ignoreCase = true) -> HTTPS_SCHEME_PREFIX
        url.startsWith(HTTP_SCHEME_PREFIX, ignoreCase = true) -> HTTP_SCHEME_PREFIX
        else -> null
    }

private fun parseSupportedUri(url: String): URI? =
    runCatching { URI(url) }
        .getOrNull()
        ?.takeIf { uri ->
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            (scheme == "https" || scheme == "http") &&
                !hasUserInfo(uri) &&
                !uri.host.isNullOrBlank()
        }

private fun extractAllowedWebHostPort(webBaseUrl: String?): AllowedHostPort? =
    webBaseUrl
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { URI(it) }.getOrNull() }
        ?.takeIf { parsed ->
            parsed.scheme.equals("https", ignoreCase = true) &&
                !hasUserInfo(parsed) &&
                !parsed.host.isNullOrBlank()
        }?.let { parsed ->
            val normalizedPort = if (parsed.port == DEFAULT_HTTPS_PORT) -1 else parsed.port
            AllowedHostPort(host = parsed.host.lowercase(Locale.ROOT), port = normalizedPort)
        }

private const val GIST_SUBDOMAIN_PREFIX = "gist."

private fun enterpriseGistHost(
    configured: AllowedHostPort?,
    defaultHosts: Set<String>,
): String? =
    configured
        ?.host
        ?.takeIf { it !in defaultHosts && !it.startsWith(GIST_SUBDOMAIN_PREFIX) }
        ?.let { "$GIST_SUBDOMAIN_PREFIX$it" }

private fun isEnterpriseHost(
    host: String,
    configured: AllowedHostPort?,
    defaultHosts: Set<String>,
): Boolean = configured != null && host == configured.host && host !in defaultHosts

private fun resolveAllowedFallbackPort(
    host: String,
    defaultHosts: Set<String>,
    configuredWebBaseUrl: String?,
): Int? {
    val configured = extractAllowedWebHostPort(configuredWebBaseUrl)
    val configuredGistHost = enterpriseGistHost(configured, defaultHosts)
    return when {
        configured != null && (host == configured.host || host == configuredGistHost) -> configured.port
        host in defaultHosts -> -1
        else -> null
    }
}

private fun isAllowedFallbackPort(
    uri: URI,
    scheme: String,
    allowedPort: Int,
): Boolean =
    if (allowedPort == -1) {
        uri.port == -1 || (scheme == "https" && uri.port == DEFAULT_HTTPS_PORT)
    } else {
        scheme == "https" && uri.port == allowedPort
    }

private fun isAllowedDeepLinkHostPort(
    uri: URI,
    scheme: String,
    host: String,
    defaultHosts: Set<String>,
    configuredWebBaseUrl: String?,
): Boolean {
    val allowedPort = resolveAllowedFallbackPort(host, defaultHosts, configuredWebBaseUrl) ?: return false
    return isAllowedFallbackPort(uri, scheme, allowedPort)
}

private data class ParsedDiffAnchor(
    val fileHash: String,
    val side: String? = null,
    val startLine: Int? = null,
    val endLine: Int? = null,
)

private object DeepLinkAnchors {
    private const val DIFF_HASH_GROUP = 1
    private const val DIFF_START_SIDE_GROUP = 2
    private const val DIFF_START_LINE_GROUP = 3
    private const val DIFF_END_SIDE_GROUP = 4
    private const val DIFF_END_LINE_GROUP = 5
    private val DIFF_ANCHOR_REGEX =
        Regex(
            "^diff-([0-9a-fA-F]{64}|[0-9a-fA-F]{32})(?:([LR])(\\d+)(?:-([LR])(\\d+))?)?$",
            RegexOption.IGNORE_CASE,
        )

    private fun parsePositiveAnchorId(rawId: String?): Long? =
        rawId
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?.toLongOrNull()
            ?.takeIf { it > 0L }

    fun parseDiffAnchor(rawFragment: String?): ParsedDiffAnchor? {
        val cleaned =
            rawFragment
                ?.trim()
                ?.removePrefix("#")
                ?.trim()
                .orEmpty()
        val match = DIFF_ANCHOR_REGEX.matchEntire(cleaned) ?: return null
        val fileHash = match.groupValues[DIFF_HASH_GROUP].lowercase(Locale.ROOT)
        val rawStartSide = match.groupValues[DIFF_START_SIDE_GROUP]
        return if (rawStartSide.isEmpty()) {
            ParsedDiffAnchor(fileHash = fileHash)
        } else {
            parseDiffLineRange(
                fileHash = fileHash,
                rawStartSide = rawStartSide,
                rawStartLine = match.groupValues[DIFF_START_LINE_GROUP],
                rawEndSide = match.groupValues[DIFF_END_SIDE_GROUP],
                rawEndLine = match.groupValues[DIFF_END_LINE_GROUP],
            )
        }
    }

    private fun parseDiffLineRange(
        fileHash: String,
        rawStartSide: String,
        rawStartLine: String,
        rawEndSide: String,
        rawEndLine: String,
    ): ParsedDiffAnchor? {
        val startSide = if (rawStartSide.equals("L", ignoreCase = true)) "LEFT" else "RIGHT"
        val startLine = rawStartLine.toIntOrNull()?.takeIf { it > 0 } ?: return null
        return if (rawEndSide.isEmpty()) {
            ParsedDiffAnchor(
                fileHash = fileHash,
                side = startSide,
                startLine = startLine,
            )
        } else {
            val endSide = if (rawEndSide.equals("L", ignoreCase = true)) "LEFT" else "RIGHT"
            val endLine = rawEndLine.toIntOrNull()?.takeIf { it > 0 }
            if ((startSide == "RIGHT" && endSide == "LEFT") || endLine == null) {
                null
            } else {
                ParsedDiffAnchor(
                    fileHash = fileHash,
                    side = startSide,
                    startLine = minOf(startLine, endLine),
                    endLine = maxOf(startLine, endLine),
                )
            }
        }
    }

    fun parsePullRequestReviewId(rawFragment: String?): Long? =
        rawFragment
            ?.trim()
            ?.takeIf { it.startsWith("pullrequestreview-", ignoreCase = true) }
            ?.substring("pullrequestreview-".length)
            ?.let(::parsePositiveAnchorId)

    fun parseDiscussionCommentId(rawFragment: String?): Long? =
        rawFragment
            ?.trim()
            ?.takeIf { it.startsWith("discussioncomment-", ignoreCase = true) }
            ?.substring("discussioncomment-".length)
            ?.let(::parsePositiveAnchorId)

    fun parseCommitCommentId(rawFragment: String?): Long? =
        rawFragment
            ?.trim()
            ?.takeIf { it.startsWith("commitcomment-", ignoreCase = true) }
            ?.substring("commitcomment-".length)
            ?.let(::parsePositiveAnchorId)

    fun parseCommentAnchor(rawFragment: String?): NotificationCommentAnchor? {
        val fragment = rawFragment?.trim()?.takeIf { it.isNotEmpty() }
        val kindAndIdPart =
            when {
                fragment == null -> null
                fragment.startsWith("issuecomment-", ignoreCase = true) ->
                    NotificationCommentKind.ISSUE_COMMENT to fragment.substring("issuecomment-".length)
                fragment.startsWith("discussion_r", ignoreCase = true) ->
                    NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT to fragment.substring("discussion_r".length)
                else -> null
            }
        val id = parsePositiveAnchorId(kindAndIdPart?.second)
        return if (kindAndIdPart != null && id != null) {
            NotificationCommentAnchor(id = id, kind = kindAndIdPart.first)
        } else {
            null
        }
    }

    fun parseCommentId(rawFragment: String?): Long? = parseCommentAnchor(rawFragment)?.id
}
