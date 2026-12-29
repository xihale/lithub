package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextRange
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
 * Applies [action] to [state] in place.
 *
 * When a non-empty text range is selected, wraps or prefixes the selected text instead of overwriting it.
 * When the selection is collapsed, inserts syntax markers and places the cursor inside them.
 */
fun applyMarkdownFormat(
    state: TextFieldState,
    action: MarkdownFormatAction,
) {
    when (action) {
        MarkdownFormatAction.HEADING -> applyLinePrefix(state, "## ")
        MarkdownFormatAction.BOLD -> applyInlineWrap(state, "**", "**")
        MarkdownFormatAction.ITALIC -> applyInlineWrap(state, "*", "*")
        MarkdownFormatAction.STRIKETHROUGH -> applyInlineWrap(state, "~~", "~~")
        MarkdownFormatAction.INLINE_CODE -> applyInlineWrap(state, "`", "`")
        MarkdownFormatAction.CODE_BLOCK -> applyCodeBlock(state)
        MarkdownFormatAction.QUOTE -> applyLinePrefix(state, "> ")
        MarkdownFormatAction.BULLET_LIST -> applyLinePrefix(state, "- ")
        MarkdownFormatAction.TASK_LIST -> applyLinePrefix(state, "- [ ] ")
        MarkdownFormatAction.LINK -> applyLinkFormat(state)
    }
}

/**
 * Inserts [snippet] at the current selection (replacing any selected range) and advances the cursor
 * to the end of the inserted snippet.
 */
fun insertSnippetAtCursor(
    state: TextFieldState,
    snippet: String,
) {
    state.edit {
        val start = selection.min.coerceIn(0, length)
        val end = selection.max.coerceIn(start, length)
        replace(start, end, snippet)
        val nextCursor = (start + snippet.length).coerceIn(0, length)
        selection = TextRange(nextCursor)
    }
}

/**
 * Detects an active `@` mention or `#` issue/PR reference trigger token ending at the current
 * collapsed cursor position. Triggers only at index 0 or immediately after whitespace.
 */
fun detectComposerTrigger(state: TextFieldState): ComposerTriggerToken? {
    if (!state.selection.collapsed) return null
    val text = state.text
    val cursor = state.selection.start.coerceIn(0, text.length)
    if (cursor == 0) return null

    var index = cursor - 1
    while (index >= 0) {
        val ch = text[index]
        if (ch.isWhitespace()) return null
        if (ch == '@' || ch == '#') {
            val precededByBoundary = index == 0 || text[index - 1].isWhitespace()
            if (!precededByBoundary) return null
            val kind = if (ch == '@') ComposerTriggerKind.MENTION else ComposerTriggerKind.REFERENCE
            val query = text.subSequence(index + 1, cursor).toString()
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
 * Replaces [token] in [state] with [insertToken] followed by a single trailing space (avoiding
 * duplicate whitespace if a space already follows the token) and advances the cursor.
 */
fun applyComposerSuggestion(
    state: TextFieldState,
    token: ComposerTriggerToken,
    insertToken: String,
) {
    state.edit {
        val safeStart = token.startIndex.coerceIn(0, length)
        val safeEnd = token.endIndex.coerceIn(safeStart, length)
        val normalizedToken = insertToken.trimEnd()
        val hasTrailingWhitespace = safeEnd < length && asCharSequence()[safeEnd].isWhitespace()
        val replacement = if (hasTrailingWhitespace) normalizedToken else "$normalizedToken "
        replace(safeStart, safeEnd, replacement)
        val nextCursor =
            if (hasTrailingWhitespace) {
                (safeStart + normalizedToken.length + 1).coerceIn(0, length)
            } else {
                (safeStart + replacement.length).coerceIn(0, length)
            }
        selection = TextRange(nextCursor)
    }
}

private fun applyInlineWrap(
    state: TextFieldState,
    prefix: String,
    suffix: String,
) {
    state.edit {
        val start = selection.min.coerceIn(0, length)
        val end = selection.max.coerceIn(start, length)
        if (start == end) {
            replace(start, end, prefix + suffix)
            val cursor = (start + prefix.length).coerceIn(0, length)
            selection = TextRange(cursor)
        } else {
            val selected = asCharSequence().subSequence(start, end).toString()
            val wrapped = prefix + selected + suffix
            replace(start, end, wrapped)
            val cursor = (start + wrapped.length).coerceIn(0, length)
            selection = TextRange(cursor)
        }
    }
}

private fun applyCodeBlock(state: TextFieldState) {
    state.edit {
        val start = selection.min.coerceIn(0, length)
        val end = selection.max.coerceIn(start, length)
        val needsLeadingNewline = start > 0 && asCharSequence()[start - 1] != '\n'
        val leading = if (needsLeadingNewline) "\n" else ""
        val openFence = "$leading```\n"
        val closeFence = "\n```"
        if (start == end) {
            replace(start, end, openFence + closeFence)
            val cursor = (start + openFence.length).coerceIn(0, length)
            selection = TextRange(cursor)
        } else {
            val selected = asCharSequence().subSequence(start, end).toString()
            val wrapped = openFence + selected + closeFence
            replace(start, end, wrapped)
            val cursor = (start + wrapped.length).coerceIn(0, length)
            selection = TextRange(cursor)
        }
    }
}

private fun applyLinePrefix(
    state: TextFieldState,
    prefix: String,
) {
    state.edit {
        val start = selection.min.coerceIn(0, length)
        val end = selection.max.coerceIn(start, length)
        if (start == end) {
            val needsLeadingNewline = start > 0 && asCharSequence()[start - 1] != '\n'
            val insertion = if (needsLeadingNewline) "\n$prefix" else prefix
            replace(start, end, insertion)
            val cursor = (start + insertion.length).coerceIn(0, length)
            selection = TextRange(cursor)
        } else {
            val selected = asCharSequence().subSequence(start, end).toString()
            val prefixed = selected.lines().joinToString("\n") { line -> "$prefix$line" }
            replace(start, end, prefixed)
            val cursor = (start + prefixed.length).coerceIn(0, length)
            selection = TextRange(cursor)
        }
    }
}

private fun applyLinkFormat(state: TextFieldState) {
    state.edit {
        val start = selection.min.coerceIn(0, length)
        val end = selection.max.coerceIn(start, length)
        if (start == end) {
            val snippet = "[]($LINK_PLACEHOLDER_URL)"
            replace(start, end, snippet)
            val cursor = (start + 1).coerceIn(0, length)
            selection = TextRange(cursor)
        } else {
            val selected = asCharSequence().subSequence(start, end).toString()
            val snippet = "[$selected]($LINK_PLACEHOLDER_URL)"
            replace(start, end, snippet)
            val urlStart = (start + selected.length + 3).coerceIn(0, length)
            val urlEnd = (urlStart + LINK_PLACEHOLDER_URL.length).coerceIn(urlStart, length)
            selection = TextRange(urlStart, urlEnd)
        }
    }
}

private fun isValidMentionQuery(query: String): Boolean =
    query.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }
