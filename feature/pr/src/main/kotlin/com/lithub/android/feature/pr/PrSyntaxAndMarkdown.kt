package com.lithub.android.feature.pr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubStatusTone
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

@Composable
internal fun FlatStatusTag(
    label: String,
    tone: LitHubStatusTone,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val (container, content) = when (tone) {
        LitHubStatusTone.OPEN -> extended.emeraldContainer to extended.emerald
        LitHubStatusTone.MERGED -> extended.purpleContainer to extended.purple
        LitHubStatusTone.CLOSED -> extended.coralContainer to extended.coral
        LitHubStatusTone.DRAFT -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
        LitHubStatusTone.WARNING -> extended.amberContainer to extended.amber
        LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        LitHubStatusTone.NEUTRAL -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(container)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FlatInlineTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = LitHubTheme.extendedColors.surfaceInset,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FlatDetailSkeleton(
    sectionCount: Int = 4,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val blockColor = extended.surfaceInset

    Column(modifier = modifier.fillMaxWidth()) {
        repeat(sectionCount) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index == 0) 0.72f else 0.45f)
                        .height(if (index == 0) 20.dp else 14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
            }
            if (index < sectionCount - 1) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = extended.hairline,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
