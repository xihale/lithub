package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.lithub.android.core.model.ComposerTriggerKind

/**
 * Supported Markdown formatting controls in the shared composer toolbar.
 */
enum class MarkdownFormatAction {
    HEADING,
    BOLD,
    ITALIC,
    STRIKETHROUGH,
    INLINE_CODE,
    CODE_BLOCK,
    QUOTE,
    BULLET_LIST,
    TASK_LIST,
    LINK,
}

/**
 * Active `@mention` or `#reference` trigger token detected at the current cursor position.
 */
@Immutable
data class ComposerTriggerToken(
    val kind: ComposerTriggerKind,
    val query: String,
    val startIndex: Int,
    val endIndex: Int,
)

private const val LINK_PLACEHOLDER_URL = "url"

/**
 * Applies [action] to [value].
 *
 * When a non-empty text range is selected, wraps or prefixes the selected text instead of overwriting it.
 * When the selection is collapsed, inserts syntax markers and places the cursor inside them.
 */
fun applyMarkdownFormat(
    value: TextFieldValue,
    action: MarkdownFormatAction,
): TextFieldValue =
    when (action) {
        MarkdownFormatAction.HEADING -> applyLinePrefix(value, "## ")
        MarkdownFormatAction.BOLD -> applyInlineWrap(value, "**", "**")
        MarkdownFormatAction.ITALIC -> applyInlineWrap(value, "*", "*")
        MarkdownFormatAction.STRIKETHROUGH -> applyInlineWrap(value, "~~", "~~")
        MarkdownFormatAction.INLINE_CODE -> applyInlineWrap(value, "`", "`")
        MarkdownFormatAction.CODE_BLOCK -> applyCodeBlock(value)
        MarkdownFormatAction.QUOTE -> applyLinePrefix(value, "> ")
        MarkdownFormatAction.BULLET_LIST -> applyLinePrefix(value, "- ")
        MarkdownFormatAction.TASK_LIST -> applyLinePrefix(value, "- [ ] ")
        MarkdownFormatAction.LINK -> applyLinkFormat(value)
    }

/**
 * Inserts [snippet] at the current selection (replacing any selected range) and advances the cursor
 * to the end of the inserted snippet.
 */
fun insertSnippetAtCursor(
    value: TextFieldValue,
    snippet: String,
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val updated = text.substring(0, start) + snippet + text.substring(end)
    val nextCursor = (start + snippet.length).coerceIn(0, updated.length)
    return TextFieldValue(
        text = updated,
        selection = TextRange(nextCursor),
    )
}

/**
 * Detects an active `@` mention or `#` issue/PR reference trigger token ending at the current
 * collapsed cursor position. Triggers only at index 0 or immediately after whitespace.
 */
fun detectComposerTrigger(value: TextFieldValue): ComposerTriggerToken? {
    if (!value.selection.collapsed) return null
    val text = value.text
    val cursor = value.selection.start.coerceIn(0, text.length)
    if (cursor == 0) return null

    var index = cursor - 1
    while (index >= 0) {
        val ch = text[index]
        if (ch.isWhitespace()) return null
        if (ch == '@' || ch == '#') {
            val precededByBoundary = index == 0 || text[index - 1].isWhitespace()
            if (!precededByBoundary) return null
            val kind = if (ch == '@') ComposerTriggerKind.MENTION else ComposerTriggerKind.REFERENCE
            val query = text.substring(index + 1, cursor)
            if (kind == ComposerTriggerKind.MENTION && !isValidMentionQuery(query)) {
                return null
            }
            return ComposerTriggerToken(
                kind = kind,
                query = query,
                startIndex = index,
                endIndex = cursor,
            )
        }
        index--
    }
    return null
}

/**
 * Replaces [token] in [value] with [insertToken] followed by a single trailing space (avoiding
 * duplicate whitespace if a space already follows the token) and advances the cursor.
 */
fun applyComposerSuggestion(
    value: TextFieldValue,
    token: ComposerTriggerToken,
    insertToken: String,
): TextFieldValue {
    val text = value.text
    val safeStart = token.startIndex.coerceIn(0, text.length)
    val safeEnd = token.endIndex.coerceIn(safeStart, text.length)
    val normalizedToken = insertToken.trimEnd()
    val hasTrailingWhitespace = safeEnd < text.length && text[safeEnd].isWhitespace()
    val replacement = if (hasTrailingWhitespace) normalizedToken else "$normalizedToken "
    val updated = text.substring(0, safeStart) + replacement + text.substring(safeEnd)
    val nextCursor =
        if (hasTrailingWhitespace) {
            (safeStart + normalizedToken.length + 1).coerceIn(0, updated.length)
        } else {
            (safeStart + replacement.length).coerceIn(0, updated.length)
        }
    return TextFieldValue(
        text = updated,
        selection = TextRange(nextCursor),
    )
}

private fun applyInlineWrap(
    value: TextFieldValue,
    prefix: String,
    suffix: String,
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val updated = text.substring(0, start) + prefix + suffix + text.substring(end)
        val cursor = (start + prefix.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    } else {
        val selected = text.substring(start, end)
        val wrapped = prefix + selected + suffix
        val updated = text.substring(0, start) + wrapped + text.substring(end)
        val cursor = (start + wrapped.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    }
}

private fun applyCodeBlock(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val needsLeadingNewline = start > 0 && text[start - 1] != '\n'
    val leading = if (needsLeadingNewline) "\n" else ""
    val openFence = "$leading```\n"
    val closeFence = "\n```"
    return if (start == end) {
        val updated = text.substring(0, start) + openFence + closeFence + text.substring(end)
        val cursor = (start + openFence.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    } else {
        val selected = text.substring(start, end)
        val wrapped = openFence + selected + closeFence
        val updated = text.substring(0, start) + wrapped + text.substring(end)
        val cursor = (start + wrapped.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    }
}

private fun applyLinePrefix(
    value: TextFieldValue,
    prefix: String,
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val needsLeadingNewline = start > 0 && text[start - 1] != '\n'
        val insertion = if (needsLeadingNewline) "\n$prefix" else prefix
        val updated = text.substring(0, start) + insertion + text.substring(end)
        val cursor = (start + insertion.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    } else {
        val selected = text.substring(start, end)
        val prefixed = selected.lines().joinToString("\n") { line -> "$prefix$line" }
        val updated = text.substring(0, start) + prefixed + text.substring(end)
        val cursor = (start + prefixed.length).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    }
}

private fun applyLinkFormat(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val snippet = "[]($LINK_PLACEHOLDER_URL)"
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val cursor = (start + 1).coerceIn(0, updated.length)
        TextFieldValue(text = updated, selection = TextRange(cursor))
    } else {
        val selected = text.substring(start, end)
        val snippet = "[$selected]($LINK_PLACEHOLDER_URL)"
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val urlStart = (start + selected.length + 3).coerceIn(0, updated.length)
        val urlEnd = (urlStart + LINK_PLACEHOLDER_URL.length).coerceIn(urlStart, updated.length)
        TextFieldValue(text = updated, selection = TextRange(urlStart, urlEnd))
    }
}

private fun isValidMentionQuery(query: String): Boolean =
    query.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }
