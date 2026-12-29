package com.lithub.android.core.model

import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure JVM builder for GitHub web and raw content URLs with RFC 3986 segment-level percent-encoding.
 *
 * Encodes spaces (`%20`), `#` (`%23`), `?` (`%3F`), `%` (`%25`), non-ASCII UTF-8 bytes, and
 * reserved characters per path segment without double-encoding `/` separators.
 */
object GitHubUrlBuilder {
    private val HEX_DIGITS = "0123456789ABCDEF".toCharArray()
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_MASK = 0x0F
    private const val HIGH_NIBBLE_SHIFT = 4
    private const val DEFAULT_WEB_BASE_NO_SLASH = "https://github.com"
    private const val DEFAULT_GIST_BASE_NO_SLASH = "https://gist.github.com"
    private const val MAX_PORT = 65535
    private const val DEFAULT_HTTPS_PORT = 443
    private const val DEFAULT_HTTP_PORT = 80

    fun normalizeWebBaseUrl(webBaseUrl: String?): String {
        val trimmed = webBaseUrl?.trim()?.trimEnd('/')
        val parsed =
            trimmed
                ?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { URI(it) }.getOrNull() }
        val scheme = parsed?.scheme?.lowercase(Locale.ROOT)
        val host = parsed?.host?.takeIf { it.isNotBlank() }
        val isValid =
            parsed != null &&
                (scheme == "https" || scheme == "http") &&
                host != null &&
                parsed.rawUserInfo == null &&
                parsed.rawQuery == null &&
                parsed.rawFragment == null &&
                (parsed.port == -1 || parsed.port in 1..MAX_PORT)
        return if (isValid) {
            val portSuffix = if (parsed.port != -1) ":${parsed.port}" else ""
            val pathSuffix = parsed.rawPath?.trimEnd('/').orEmpty()
            "$scheme://$host$portSuffix$pathSuffix"
        } else {
            DEFAULT_WEB_BASE_NO_SLASH
        }
    }

    fun isDefaultGitHubHost(webBaseUrl: String?): Boolean {
        val normalized = normalizeWebBaseUrl(webBaseUrl)
        val parsed = runCatching { URI(normalized) }.getOrNull()
        val host = parsed?.host?.lowercase(Locale.ROOT)
        return if (parsed == null || host == null) {
            true
        } else {
            val isGitHubHost = host == "github.com" || host == "www.github.com"
            val isDefaultPort =
                parsed.port == -1 || parsed.port == DEFAULT_HTTPS_PORT || parsed.port == DEFAULT_HTTP_PORT
            val hasNoPath = parsed.rawPath.isNullOrEmpty() || parsed.rawPath == "/"
            isGitHubHost && isDefaultPort && hasNoPath
        }
    }

    fun userUrl(
        username: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String = "${normalizeWebBaseUrl(webBaseUrl)}/${encodeSegment(username)}"

    fun gistBaseUrl(webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL): String =
        if (isDefaultGitHubHost(webBaseUrl)) {
            DEFAULT_GIST_BASE_NO_SLASH
        } else {
            "${normalizeWebBaseUrl(webBaseUrl)}/gist"
        }

    fun gistUrl(
        gistId: String,
        ownerLogin: String? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String? {
        val trimmedId = gistId.trim().takeIf { it.isNotEmpty() } ?: return null
        val trimmedOwner = ownerLogin?.trim()?.takeIf { it.isNotEmpty() }
        val gistBase = gistBaseUrl(webBaseUrl)
        return if (trimmedOwner != null) {
            "$gistBase/${encodeSegment(trimmedOwner)}/${encodeSegment(trimmedId)}"
        } else {
            "$gistBase/${encodeSegment(trimmedId)}"
        }
    }

    fun encodeSegment(segment: String): String {
        if (segment.isEmpty()) return ""
        val bytes = segment.toByteArray(StandardCharsets.UTF_8)
        val out = StringBuilder(bytes.size)
        for (rawByte in bytes) {
            val code = rawByte.toInt() and BYTE_MASK
            if (isUnreserved(code)) {
                out.append(code.toChar())
            } else {
                out.append('%')
                out.append(HEX_DIGITS[code ushr HIGH_NIBBLE_SHIFT])
                out.append(HEX_DIGITS[code and NIBBLE_MASK])
            }
        }
        return out.toString()
    }

    fun encodePathSegments(path: String): String {
        val trimmed = path.trim('/')
        if (trimmed.isEmpty()) return ""
        return trimmed.split('/').joinToString("/") { encodeSegment(it) }
    }

    fun repoUrl(
        owner: String,
        repo: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String = "${normalizeWebBaseUrl(webBaseUrl)}/${encodeSegment(owner)}/${encodeSegment(repo)}"

    @Suppress("LongParameterList")
    fun blobUrl(
        owner: String,
        repo: String,
        ref: String,
        path: String,
        startLine: Int? = null,
        endLine: Int? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedRef = encodePathSegments(ref.ifBlank { "HEAD" })
        val encodedPath = encodePathSegments(path)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/blob/")
            append(encodedRef)
            if (encodedPath.isNotEmpty()) {
                append('/')
                append(encodedPath)
            }
            appendLineAnchor(startLine, endLine)
        }
    }

    @Suppress("LongParameterList")
    fun blameUrl(
        owner: String,
        repo: String,
        ref: String,
        path: String,
        startLine: Int? = null,
        endLine: Int? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedRef = encodePathSegments(ref.ifBlank { "HEAD" })
        val encodedPath = encodePathSegments(path)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/blame/")
            append(encodedRef)
            if (encodedPath.isNotEmpty()) {
                append('/')
                append(encodedPath)
            }
            appendLineAnchor(startLine, endLine)
        }
    }

    @Suppress("LongParameterList")
    fun blobUrlFromTail(
        owner: String,
        repo: String,
        refAndPath: String,
        startLine: Int? = null,
        endLine: Int? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedTail = encodePathSegments(refAndPath)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/blob/")
            append(encodedTail)
            appendLineAnchor(startLine, endLine)
        }
    }

    fun treeUrl(
        owner: String,
        repo: String,
        ref: String,
        path: String = "",
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedPath = encodePathSegments(path)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            if (encodedRef.isNotEmpty()) {
                append("/tree/")
                append(encodedRef)
                if (encodedPath.isNotEmpty()) {
                    append('/')
                    append(encodedPath)
                }
            }
        }
    }

    fun treeUrlFromTail(
        owner: String,
        repo: String,
        refAndPath: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedTail = encodePathSegments(refAndPath)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            if (encodedTail.isNotEmpty()) {
                append("/tree/")
                append(encodedTail)
            }
        }
    }

    fun commitsUrlFromTail(
        owner: String,
        repo: String,
        refAndPath: String = "",
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedTail = encodePathSegments(refAndPath)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/commits")
            if (encodedTail.isNotEmpty()) {
                append('/')
                append(encodedTail)
            }
        }
    }

    fun commitUrl(
        owner: String,
        repo: String,
        sha: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val trimmedSha = sha.trim()
        return if (trimmedSha.isNotEmpty()) {
            "${repoUrl(owner, repo, webBaseUrl)}/commit/${encodeSegment(trimmedSha)}"
        } else {
            "${repoUrl(owner, repo, webBaseUrl)}/commits"
        }
    }

    fun compareUrl(
        owner: String,
        repo: String,
        baseRef: String = "",
        headRef: String = "",
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedBase = encodePathSegments(baseRef.trim())
        val encodedHead = encodePathSegments(headRef.trim())
        val baseCompareUrl = "${repoUrl(owner, repo, webBaseUrl)}/compare"
        return when {
            encodedBase.isNotEmpty() && encodedHead.isNotEmpty() ->
                "$baseCompareUrl/$encodedBase...$encodedHead"
            encodedHead.isNotEmpty() -> "$baseCompareUrl/$encodedHead"
            else -> baseCompareUrl
        }
    }

    fun releaseTagUrl(
        owner: String,
        repo: String,
        tag: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String = "${repoUrl(owner, repo, webBaseUrl)}/releases/tag/${encodePathSegments(tag)}"

    @Suppress("LongParameterList")
    fun pullDiffUrl(
        owner: String,
        repo: String,
        prNumber: Int,
        baseSha: String? = null,
        headSha: String? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val base = baseSha?.trim()?.takeIf { it.isNotEmpty() }
        val head = headSha?.trim()?.takeIf { it.isNotEmpty() }
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/pull/")
            append(prNumber)
            if (base != null && head != null) {
                append("/changes/")
                append(encodeSegment(base))
                append("..")
                append(encodeSegment(head))
            } else {
                append("/files")
            }
        }
    }

    fun pullDiffUrl(
        repoFullName: String,
        prNumber: Int,
        baseSha: String? = null,
        headSha: String? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String? {
        val parts = repoFullName.split('/')
        val owner = parts.getOrNull(0)?.trim().orEmpty()
        val repo = parts.getOrNull(1)?.trim().orEmpty()
        return if (parts.size == 2 && owner.isNotEmpty() && repo.isNotEmpty()) {
            pullDiffUrl(
                owner = owner,
                repo = repo,
                prNumber = prNumber,
                baseSha = baseSha,
                headSha = headSha,
                webBaseUrl = webBaseUrl,
            )
        } else {
            null
        }
    }

    @Suppress("LongParameterList")
    fun discussionsUrl(
        owner: String,
        repo: String,
        categorySlug: String? = null,
        discussionNumber: Int? = null,
        commentId: Long? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val baseDiscussionsUrl = "${repoUrl(owner, repo, webBaseUrl)}/discussions"
        val validNumber = discussionNumber?.takeIf { it > 0 }
        val validCommentId = commentId?.takeIf { it > 0L }
        val trimmedCategorySlug = categorySlug?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            validNumber != null ->
                if (validCommentId != null) {
                    "$baseDiscussionsUrl/$validNumber#discussioncomment-$validCommentId"
                } else {
                    "$baseDiscussionsUrl/$validNumber"
                }
            trimmedCategorySlug != null ->
                "$baseDiscussionsUrl/categories/${encodePathSegments(trimmedCategorySlug)}"
            else -> baseDiscussionsUrl
        }
    }

    fun actionsUrl(
        owner: String,
        repo: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String = "${repoUrl(owner, repo, webBaseUrl)}/actions"

    fun actionsUrlOrNull(
        repoFullName: String,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String? {
        val parts = repoFullName.split('/')
        val owner = parts.getOrNull(0)?.trim().orEmpty()
        val repo = parts.getOrNull(1)?.trim().orEmpty()
        return if (parts.size == 2 && owner.isNotEmpty() && repo.isNotEmpty()) {
            actionsUrl(owner = owner, repo = repo, webBaseUrl = webBaseUrl)
        } else {
            null
        }
    }

    @Suppress("LongParameterList")
    fun workflowRunUrl(
        owner: String,
        repo: String,
        runId: Long,
        attemptNumber: Int? = null,
        jobId: Long? = null,
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String =
        buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/actions/runs/")
            append(runId)
            val validAttempt = attemptNumber?.takeIf { it > 0 }
            if (validAttempt != null) {
                append("/attempts/")
                append(validAttempt)
            }
            val validJobId = jobId?.takeIf { it > 0L }
            if (validJobId != null) {
                append("/job/")
                append(validJobId)
            }
        }

    fun rawBaseUrl(
        owner: String,
        repo: String,
        ref: String,
        directory: String = "",
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedDir = encodePathSegments(directory)
        return buildString {
            if (isDefaultGitHubHost(webBaseUrl)) {
                append("https://raw.githubusercontent.com/")
                append(encodeSegment(owner))
                append('/')
                append(encodeSegment(repo))
                append('/')
            } else {
                append(repoUrl(owner, repo, webBaseUrl))
                append("/raw/")
            }
            append(encodedRef)
            append('/')
            if (encodedDir.isNotEmpty()) {
                append(encodedDir)
                append('/')
            }
        }
    }

    fun blobBaseUrl(
        owner: String,
        repo: String,
        ref: String,
        directory: String = "",
        webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedDir = encodePathSegments(directory)
        return buildString {
            append(repoUrl(owner, repo, webBaseUrl))
            append("/blob/")
            append(encodedRef)
            append('/')
            if (encodedDir.isNotEmpty()) {
                append(encodedDir)
                append('/')
            }
        }
    }

    fun blobBaseUrlOrNull(
        repoFullName: String,
        ref: String = "HEAD",
        directory: String = "",
    ): String? {
        val parts = repoFullName.split('/')
        val owner = parts.getOrNull(0)?.trim().orEmpty()
        val repo = parts.getOrNull(1)?.trim().orEmpty()
        return if (parts.size == 2 && owner.isNotEmpty() && repo.isNotEmpty()) {
            blobBaseUrl(owner, repo, ref.ifBlank { "HEAD" }, directory)
        } else {
            null
        }
    }

    private fun StringBuilder.appendLineAnchor(
        startLine: Int?,
        endLine: Int?,
    ) {
        val start = startLine?.takeIf { it > 0 } ?: return
        append("#L")
        append(start)
        val end = endLine?.takeIf { it > 0 && it != start }
        if (end != null) {
            append("-L")
            append(end)
        }
    }

    private fun isUnreserved(code: Int): Boolean =
        (code in 'A'.code..'Z'.code) ||
            (code in 'a'.code..'z'.code) ||
            (code in '0'.code..'9'.code) ||
            code == '-'.code ||
            code == '.'.code ||
            code == '_'.code ||
            code == '~'.code
}
