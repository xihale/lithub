package com.lithub.android.core.network

/**
 * Parses GitHub RFC 5988 `Link` pagination headers.
 *
 * Example header:
 * `<https://api.github.com/search/repositories?q=kotlin&page=2>; rel="next",`
 * `<https://api.github.com/search/repositories?q=kotlin&page=5>; rel="last"`
 */
object GitHubLinkHeaderParser {
    private val pageParamRegex = Regex("""[?&]page=(\d+)""")

    /**
     * Returns whether another page is available.
     *
     * When a non-blank `Link` header is present, `rel="next"` is authoritative.
     * When `Link` is absent or blank, falls back to `perPage > 0 && itemCount >= perPage`.
     */
    fun hasNextPage(linkHeader: String?, itemCount: Int, perPage: Int): Boolean {
        if (!linkHeader.isNullOrBlank()) {
            return parseRelUrl(linkHeader, "next") != null
        }
        return perPage > 0 && itemCount >= perPage
    }

    /**
     * Extracts the `page` query parameter from the `rel="next"` URL if present.
     */
    fun parseNextPageNumber(linkHeader: String?): Int? {
        val nextUrl = parseRelUrl(linkHeader, "next") ?: return null
        return pageParamRegex
            .find(nextUrl)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
    }

    /**
     * Extracts the `page` query parameter from the `rel="last"` URL if present.
     */
    fun parseLastPageNumber(linkHeader: String?): Int? {
        val lastUrl = parseRelUrl(linkHeader, "last") ?: return null
        return pageParamRegex
            .find(lastUrl)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
    }

    /**
     * Extracts the URL for a given link relation (`next`, `prev`, `last`, `first`).
     */
    fun parseRelUrl(linkHeader: String?, rel: String): String? {
        if (linkHeader.isNullOrBlank() || rel.isBlank()) return null
        return linkHeader.split(",").firstNotNullOfOrNull { segment ->
            val parts = segment.split(";").map { it.trim() }
            val urlPart =
                parts
                    .firstOrNull()
                    ?.takeIf { it.length >= 2 && it.startsWith("<") && it.endsWith(">") }
                    ?: return@firstNotNullOfOrNull null
            val matchesRel =
                parts.drop(1).any { param ->
                    val normalized = param.replace(" ", "")
                    normalized.equals("rel=\"$rel\"", ignoreCase = true) ||
                        normalized.equals("rel=$rel", ignoreCase = true)
                }
            if (matchesRel) urlPart.substring(1, urlPart.length - 1) else null
        }
    }
}
