package com.lithub.android.feature.pr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubTheme

private val KotlinKeywords = setOf(
    "val", "var", "fun", "class", "object", "interface", "data", "enum", "sealed",
    "return", "if", "else", "when", "for", "while", "by", "true", "false", "null",
    "private", "public", "internal", "override", "suspend", "import", "package",
)

internal fun parseInlineMarkdown(
    text: String,
    codeBackground: Color,
    codeInk: Color,
    boldInk: Color,
): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        when {
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldInk))
                    append(text.substring(index + 2, end))
                    pop()
                    index = end + 2
                } else {
                    append(text[index])
                    index++
                }
            }
            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end != -1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = LitHubMonoFamily,
                            fontSize = 12.5.sp,
                            background = codeBackground,
                            color = codeInk,
                        ),
                    )
                    append(" ${text.substring(index + 1, end)} ")
                    pop()
                    index = end + 1
                } else {
                    append(text[index])
                    index++
                }
            }
            else -> {
                append(text[index])
                index++
            }
        }
    }
}

internal fun highlightKotlinCode(
    code: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    defaultColor: Color,
): AnnotatedString = buildAnnotatedString {
    val lines = code.split('\n')
    lines.forEachIndexed { lineIdx, line ->
        appendHighlightedKotlinLine(
            line = line,
            keywordColor = keywordColor,
            stringColor = stringColor,
            commentColor = commentColor,
            numberColor = numberColor,
            defaultColor = defaultColor,
        )
        if (lineIdx < lines.lastIndex) {
            append('\n')
        }
    }
}

internal fun highlightKotlinLine(
    line: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    defaultColor: Color,
): AnnotatedString = buildAnnotatedString {
    appendHighlightedKotlinLine(
        line = line,
        keywordColor = keywordColor,
        stringColor = stringColor,
        commentColor = commentColor,
        numberColor = numberColor,
        defaultColor = defaultColor,
    )
}

private fun AnnotatedString.Builder.appendHighlightedKotlinLine(
    line: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    @Suppress("UNUSED_PARAMETER")
    defaultColor: Color,
) {
    val commentStart = line.indexOf("//")
    val codePart = if (commentStart >= 0) line.substring(0, commentStart) else line
    val commentPart = if (commentStart >= 0) line.substring(commentStart) else null

    var i = 0
    while (i < codePart.length) {
        val ch = codePart[i]
        when {
            ch == '"' -> {
                var end = i + 1
                while (end < codePart.length) {
                    if (codePart[end] == '"' && codePart[end - 1] != '\\') {
                        end++
                        break
                    }
                    end++
                }
                pushStyle(SpanStyle(color = stringColor))
                append(codePart.substring(i, end))
                pop()
                i = end
            }
            ch.isLetter() || ch == '_' -> {
                var end = i + 1
                while (end < codePart.length && (codePart[end].isLetterOrDigit() || codePart[end] == '_')) {
                    end++
                }
                val token = codePart.substring(i, end)
                if (token in KotlinKeywords) {
                    pushStyle(SpanStyle(color = keywordColor))
                    append(token)
                    pop()
                } else {
                    append(token)
                }
                i = end
            }
            ch.isDigit() -> {
                var end = i + 1
                while (end < codePart.length && (codePart[end].isDigit() || codePart[end] == '.' || codePart[end] == 'f' || codePart[end] == 'L')) {
                    end++
                }
                pushStyle(SpanStyle(color = numberColor))
                append(codePart.substring(i, end))
                pop()
                i = end
            }
            else -> {
                append(ch)
                i++
            }
        }
    }

    if (commentPart != null) {
        pushStyle(SpanStyle(color = commentColor))
        append(commentPart)
        pop()
    }
}

@Composable
internal fun AuthorAvatar(
    login: String,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val palette = listOf(
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary,
        extended.emeraldContainer to extended.emerald,
        extended.purpleContainer to extended.purple,
        extended.amberContainer to extended.amber,
    )
    val pair = palette[Math.floorMod(login.hashCode(), palette.size)]
    val initials = login
        .split('-', '_', '.')
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(pair.first),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (size.value * 0.42f).sp,
                letterSpacing = 0.sp,
            ),
            color = pair.second,
            maxLines = 1,
        )
    }
}
