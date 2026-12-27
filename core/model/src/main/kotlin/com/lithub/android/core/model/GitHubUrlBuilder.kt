package com.lithub.android.core.model

import java.nio.charset.StandardCharsets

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
    ): String = "https://github.com/${encodeSegment(owner)}/${encodeSegment(repo)}"

    fun blobUrl(
        owner: String,
        repo: String,
        ref: String,
        path: String,
        startLine: Int? = null,
        endLine: Int? = null,
    ): String {
        val encodedRef = encodePathSegments(ref.ifBlank { "HEAD" })
        val encodedPath = encodePathSegments(path)
        return buildString {
            append(repoUrl(owner, repo))
            append("/blob/")
            append(encodedRef)
            if (encodedPath.isNotEmpty()) {
                append('/')
                append(encodedPath)
            }
            appendLineAnchor(startLine, endLine)
        }
    }

    fun blobUrlFromTail(
        owner: String,
        repo: String,
        refAndPath: String,
        startLine: Int? = null,
        endLine: Int? = null,
    ): String {
        val encodedTail = encodePathSegments(refAndPath)
        return buildString {
            append(repoUrl(owner, repo))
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
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedPath = encodePathSegments(path)
        return buildString {
            append(repoUrl(owner, repo))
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
    ): String {
        val encodedTail = encodePathSegments(refAndPath)
        return buildString {
            append(repoUrl(owner, repo))
            if (encodedTail.isNotEmpty()) {
                append("/tree/")
                append(encodedTail)
            }
        }
    }

    fun releaseTagUrl(
        owner: String,
        repo: String,
        tag: String,
    ): String = "${repoUrl(owner, repo)}/releases/tag/${encodePathSegments(tag)}"

    fun rawBaseUrl(
        owner: String,
        repo: String,
        ref: String,
        directory: String = "",
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedDir = encodePathSegments(directory)
        return buildString {
            append("https://raw.githubusercontent.com/")
            append(encodeSegment(owner))
            append('/')
            append(encodeSegment(repo))
            append('/')
            append(encodedRef)
            append('/')
            if (encodedDir.isNotEmpty()) {
                append(encodedDir)
                append('/')
            }
        }
    }

    fun rawFileUrl(
        owner: String,
        repo: String,
        ref: String,
        path: String,
    ): String {
        val encodedRef = encodePathSegments(ref.ifBlank { "HEAD" })
        val encodedPath = encodePathSegments(path)
        return buildString {
            append("https://raw.githubusercontent.com/")
            append(encodeSegment(owner))
            append('/')
            append(encodeSegment(repo))
            append('/')
            append(encodedRef)
            if (encodedPath.isNotEmpty()) {
                append('/')
                append(encodedPath)
            }
        }
    }

    fun blobBaseUrl(
        owner: String,
        repo: String,
        ref: String,
        directory: String = "",
    ): String {
        val encodedRef = encodePathSegments(ref)
        val encodedDir = encodePathSegments(directory)
        return buildString {
            append(repoUrl(owner, repo))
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
