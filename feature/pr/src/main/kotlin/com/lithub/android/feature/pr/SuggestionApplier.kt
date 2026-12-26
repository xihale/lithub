package com.lithub.android.feature.pr

internal sealed interface SuggestionApplyResult {
    data class Applied(
        val updatedContent: String,
    ) : SuggestionApplyResult

    data class OutOfBounds(
        val startLine: Int,
        val endLine: Int,
        val totalLines: Int,
    ) : SuggestionApplyResult
}

internal object SuggestionApplier {
    private val LineBreakRegex = Regex("\r\n|\n")

    /**
     * Replaces the 1-based inclusive line range [startLine]..[endLine] (or single line [endLine]
     * when [startLine] is null) in [originalContent] with [suggestedLines], preserving the file's
     * original LF or CRLF line endings and trailing newline.
     *
     * An empty [suggestedLines] list deletes the targeted line(s).
     */
    fun apply(
        originalContent: String,
        startLine: Int?,
        endLine: Int,
        suggestedLines: List<String>,
    ): SuggestionApplyResult {
        val effectiveStart = startLine ?: endLine
        val lineSeparator = if (originalContent.contains("\r\n")) "\r\n" else "\n"
        val hasTrailingNewline = originalContent.endsWith("\r\n") || originalContent.endsWith("\n")

        val lines =
            if (originalContent.isEmpty()) {
                emptyList()
            } else {
                val bodyWithoutTrailingBreak =
                    when {
                        originalContent.endsWith("\r\n") -> originalContent.dropLast(2)
                        originalContent.endsWith("\n") -> originalContent.dropLast(1)
                        else -> originalContent
                    }
                bodyWithoutTrailingBreak.split(LineBreakRegex)
            }

        if (effectiveStart < 1 || endLine < effectiveStart || endLine > lines.size) {
            return SuggestionApplyResult.OutOfBounds(
                startLine = effectiveStart,
                endLine = endLine,
                totalLines = lines.size,
            )
        }

        val updatedLines =
            buildList(lines.size - (endLine - effectiveStart + 1) + suggestedLines.size) {
                addAll(lines.subList(0, effectiveStart - 1))
                addAll(suggestedLines)
                addAll(lines.subList(endLine, lines.size))
            }

        val updatedContent =
            if (updatedLines.isEmpty()) {
                ""
            } else {
                updatedLines.joinToString(lineSeparator) + if (hasTrailingNewline) lineSeparator else ""
            }
        return SuggestionApplyResult.Applied(updatedContent)
    }

    fun defaultCommitTitle(filePath: String): String {
        val fileName =
            filePath
                .trim()
                .trim('/')
                .substringAfterLast('/')
                .ifBlank { "file" }
        return "Update $fileName"
    }

    fun buildCoAuthorTrailer(authorLogin: String): String? {
        val cleanLogin = authorLogin.trim().removePrefix("@")
        if (cleanLogin.isBlank() || cleanLogin.equals("ghost", ignoreCase = true)) {
            return null
        }
        return "Co-authored-by: $cleanLogin <$cleanLogin@users.noreply.github.com>"
    }

    fun formatCommitMessage(
        title: String,
        description: String,
        suggestionAuthorLogin: String,
    ): String {
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val trailer = buildCoAuthorTrailer(suggestionAuthorLogin)
        val hasTrailerAlready =
            trailer != null &&
                cleanDescription.contains(trailer, ignoreCase = true)

        return buildString {
            append(cleanTitle)
            if (cleanDescription.isNotEmpty()) {
                append("\n\n")
                append(cleanDescription)
            }
            if (trailer != null && !hasTrailerAlready) {
                append("\n\n")
                append(trailer)
            }
        }
    }
}
