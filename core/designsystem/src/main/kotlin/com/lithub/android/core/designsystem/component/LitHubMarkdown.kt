package com.lithub.android.core.designsystem.component

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Parses GitHub Flavored Markdown asynchronously on [Dispatchers.Default]
 * so heavy READMEs never block the main UI thread.
 */
@Composable
fun rememberParsedMarkdown(
    markdown: String,
    baseRawImageUrl: String? = null,
): List<MarkdownBlock> {
    val blocks by produceState(
        initialValue = emptyList<MarkdownBlock>(),
        key1 = markdown,
        key2 = baseRawImageUrl,
    ) {
        value = if (markdown.isBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                parseGitHubMarkdown(markdown, baseRawImageUrl)
            }
        }
    }
    return blocks
}

/**
 * Emits parsed [MarkdownBlock]s lazily into a parent [LazyListScope] so long READMEs
 * compose and measure block-by-block instead of laying out the entire document in one frame.
 */
fun LazyListScope.litHubMarkdownItems(
    blocks: List<MarkdownBlock>,
    keyPrefix: String = "md",
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    baseRawImageUrl: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    itemsIndexed(
        items = blocks,
        key = { index, block -> "${keyPrefix}_${index}_${block::class.simpleName}" },
        contentType = { _, block -> block::class.simpleName },
    ) { index, block ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
                .padding(bottom = if (index < blocks.lastIndex) 10.dp else 0.dp),
        ) {
            MarkdownBlockView(
                block = block,
                baseRawImageUrl = baseRawImageUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

/**
 * Rich GitHub Flavored Markdown + HTML-safe Compose renderer.
 * Parses Markdown off the main thread on [Dispatchers.Default].
 */
@Composable
fun LitHubMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    baseRawImageUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val blocks = rememberParsedMarkdown(
        markdown = markdown,
        baseRawImageUrl = baseRawImageUrl,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            MarkdownBlockView(
                block = block,
                baseRawImageUrl = baseRawImageUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

@Immutable
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class BlockQuote(val text: String) : MarkdownBlock
    data class BulletList(val items: List<String>) : MarkdownBlock
    data class NumberedList(val items: List<Pair<Int, String>>) : MarkdownBlock
    data class TaskList(val items: List<TaskListItem>) : MarkdownBlock
    data class Table(
        val headers: List<String>,
        val rows: List<List<String>>,
        val baseRawImageUrl: String? = null,
    ) : MarkdownBlock
    data class ImageBlock(val alt: String, val url: String) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
}

@Immutable
data class TaskListItem(val checked: Boolean, val text: String)

// ---------------------------------------------------------------------------
// Block Composables
// ---------------------------------------------------------------------------

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    baseRawImageUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    when (block) {
        is MarkdownBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                3 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                else -> MaterialTheme.typography.titleSmall
            }
            Column(modifier = Modifier.fillMaxWidth().padding(top = if (block.level <= 2) 6.dp else 2.dp)) {
                RichInlineText(
                    text = block.text,
                    style = style,
                    color = MaterialTheme.colorScheme.onSurface,
                    baseRawImageUrl = baseRawImageUrl,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                )
                if (block.level <= 2) {
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                }
            }
        }

        is MarkdownBlock.Paragraph -> {
            RichInlineText(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                baseRawImageUrl = baseRawImageUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }

        is MarkdownBlock.CodeBlock -> {
            MarkdownCodeBlockView(language = block.language, code = block.code)
        }

        is MarkdownBlock.BlockQuote -> {
            val shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 3.dp, bottomStart = 3.dp)
            val accentColor = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(extended.surfaceInset)
                    .drawBehind {
                        drawRect(
                            color = accentColor,
                            size = Size(width = 3.dp.toPx(), height = size.height),
                        )
                    }
                    .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            ) {
                RichInlineText(
                    text = block.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    baseRawImageUrl = baseRawImageUrl,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                )
            }
        }

        is MarkdownBlock.BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, end = 10.dp),
                        )
                        RichInlineText(
                            text = item,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            baseRawImageUrl = baseRawImageUrl,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        is MarkdownBlock.NumberedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { (number, item) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "$number.",
                            style = MaterialTheme.typography.bodyLarge.tabularNumbers().copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .widthIn(min = 24.dp)
                                .padding(end = 6.dp),
                        )
                        RichInlineText(
                            text = item,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            baseRawImageUrl = baseRawImageUrl,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        is MarkdownBlock.TaskList -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                block.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = if (item.checked) {
                                LitHubIcons.CheckBox
                            } else {
                                LitHubIcons.CheckBoxOutlineBlank
                            },
                            contentDescription = if (item.checked) "Completed" else "Incomplete",
                            tint = if (item.checked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                            modifier = Modifier
                                .padding(top = 2.dp, end = 8.dp)
                                .size(18.dp),
                        )
                        RichInlineText(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge.let { base ->
                                if (item.checked) {
                                    base.copy(textDecoration = TextDecoration.LineThrough)
                                } else {
                                    base
                                }
                            },
                            color = if (item.checked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            baseRawImageUrl = baseRawImageUrl,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        is MarkdownBlock.Table -> {
            MarkdownTableView(
                headers = block.headers,
                rows = block.rows,
                baseRawImageUrl = block.baseRawImageUrl ?: baseRawImageUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }

        is MarkdownBlock.ImageBlock -> {
            MarkdownImageView(alt = block.alt, url = block.url)
        }

        MarkdownBlock.HorizontalRule -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 0.5.dp,
                color = extended.hairline,
            )
        }
    }
}

@Composable
private fun MarkdownCodeBlockView(
    language: String,
    code: String,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val highlighted = remember(code, language, extended.isDark) {
        highlightCode(code = code, language = language, isDark = extended.isDark)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.codeWell)
            .border(0.5.dp, extended.cardBorder, shape),
    ) {
        // Header bar with language label + copy button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (extended.isDark) Color(0xFF1A2029) else Color(0xFFE1E7F0),
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language.ifBlank { "code" }.lowercase(),
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("code", code))
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (copied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (copied) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = highlighted,
                style = LitHubCodeTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false,
            )
        }
    }
}

private val TableCellImageRegex = Regex(
    """\[!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)\]\(([^)\s]+)\)|!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""",
)

@Composable
private fun MarkdownTableView(
    headers: List<String>,
    rows: List<List<String>>,
    baseRawImageUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(10.dp)
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return

    val cellWidth = if (colCount <= 2) 160.dp else 140.dp
    val totalTableWidth = cellWidth * colCount

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(0.5.dp, extended.cardBorder, shape)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(modifier = Modifier.width(totalTableWidth)) {
            // Header row
            Row(
                modifier = Modifier
                    .width(totalTableWidth)
                    .background(extended.surfaceInset),
            ) {
                for (col in 0 until colCount) {
                    val cellText = headers.getOrElse(col) { "" }
                    Box(
                        modifier = Modifier
                            .width(cellWidth)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        MarkdownTableCellView(
                            cellText = cellText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            baseRawImageUrl = baseRawImageUrl,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                        )
                    }
                }
            }

            rows.forEachIndexed { rowIdx, row ->
                HorizontalDivider(
                    modifier = Modifier.width(totalTableWidth),
                    thickness = 0.5.dp,
                    color = extended.hairline,
                )
                Row(
                    modifier = Modifier
                        .width(totalTableWidth)
                        .background(
                            if (rowIdx % 2 == 1) {
                                extended.surfaceInset.copy(alpha = 0.35f)
                            } else {
                                Color.Transparent
                            },
                        ),
                ) {
                    for (col in 0 until colCount) {
                        val cellText = row.getOrElse(col) { "" }
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            MarkdownTableCellView(
                                cellText = cellText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                baseRawImageUrl = baseRawImageUrl,
                                onLinkClick = onLinkClick,
                                onUserClick = onUserClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCellView(
    cellText: String,
    style: TextStyle,
    color: Color,
    baseRawImageUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val imageMatches = remember(cellText) { TableCellImageRegex.findAll(cellText).toList() }
    if (imageMatches.isEmpty()) {
        RichInlineText(
            text = cellText,
            style = style,
            color = color,
            baseRawImageUrl = baseRawImageUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
        return
    }

    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val imageShape = RoundedCornerShape(8.dp)
    val remainingText = remember(cellText) {
        TableCellImageRegex.replace(cellText, "").trim()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        imageMatches.forEach { match ->
            val g = match.groupValues
            val isLinked = g[2].isNotEmpty()
            val alt = if (isLinked) g[1] else g[4]
            val rawImgUrl = if (isLinked) g[2] else g[5]
            val linkHref = if (isLinked) resolveUrl(g[3], baseRawImageUrl) else null
            val resolvedImgUrl = resolveUrl(rawImgUrl, baseRawImageUrl)
            val request = remember(resolvedImgUrl, context) {
                ImageRequest.Builder(context)
                    .data(resolvedImgUrl)
                    .crossfade(true)
                    .build()
            }
            val clickModifier = if (linkHref != null && onLinkClick != null) {
                Modifier.clickable { onLinkClick(linkHref) }
            } else {
                Modifier
            }
            AsyncImage(
                model = request,
                contentDescription = alt.ifBlank { "Image" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 180.dp)
                    .clip(imageShape)
                    .background(extended.surfaceInset.copy(alpha = 0.4f))
                    .then(clickModifier),
            )
        }
        if (remainingText.isNotEmpty()) {
            RichInlineText(
                text = remainingText,
                style = style,
                color = color,
                baseRawImageUrl = baseRawImageUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

@Composable
private fun MarkdownImageView(
    alt: String,
    url: String,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AsyncImage(
            model = request,
            contentDescription = alt.ifBlank { "Image" },
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp, max = 320.dp)
                .clip(shape)
                .background(extended.surfaceInset.copy(alpha = 0.5f))
                .border(0.5.dp, extended.cardBorder, shape),
        )
        if (alt.isNotBlank() && alt.length <= 80 && !alt.startsWith("http")) {
            Text(
                text = alt,
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Inline Span Renderer
// ---------------------------------------------------------------------------

@Composable
private fun RichInlineText(
    text: String,
    style: TextStyle,
    color: Color,
    baseRawImageUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = extended.surfaceInset.copy(alpha = 0.7f)

    val annotated = remember(text, linkColor, codeBg, baseRawImageUrl, onLinkClick, onUserClick) {
        buildInlineAnnotatedString(
            input = text,
            linkColor = linkColor,
            inlineCodeBg = codeBg,
            baseRawImageUrl = baseRawImageUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        modifier = modifier,
    )
}

private val InlineTokenRegex = Regex(
    pattern = """`([^`\n]+)`|\[([^\]\n]+)\]\(([^)\s]+(?:\s+"[^"]*")?)\)|\*\*([^*\n]+)\*\*|__([^_\n]+)__|~~([^~\n]+)~~|\*([^*\n]+)\*|(?<!\w)_([^_\n]+)_(?!\w)|(?<![\w./])@([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)\b|(https?://[^\s<>()]+)""",
)

private fun buildInlineAnnotatedString(
    input: String,
    linkColor: Color,
    inlineCodeBg: Color,
    baseRawImageUrl: String?,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in InlineTokenRegex.findAll(input)) {
        if (match.range.first > cursor) {
            append(input.substring(cursor, match.range.first))
        }
        val g = match.groupValues
        when {
            // `inline code`
            g[1].isNotEmpty() -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = LitHubMonoFamily,
                        fontSize = 12.5.sp,
                        background = inlineCodeBg,
                    ),
                )
                append("\u2009${g[1]}\u2009")
                pop()
            }
            // [label](url)
            g[2].isNotEmpty() -> {
                val label = g[2]
                val rawUrl = g[3].substringBefore(" ").trim()
                val resolvedUrl = resolveUrl(rawUrl, baseRawImageUrl)
                val linkStyle = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = "link",
                        styles = linkStyle,
                        linkInteractionListener = { onLinkClick?.invoke(resolvedUrl) },
                    ),
                )
                append(label)
                pop()
            }
            // **bold** or __bold__
            g[4].isNotEmpty() || g[5].isNotEmpty() -> {
                val content = g[4].ifEmpty { g[5] }
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                append(content)
                pop()
            }
            // ~~strikethrough~~
            g[6].isNotEmpty() -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(g[6])
                pop()
            }
            // *italic* or _italic_
            g[7].isNotEmpty() || g[8].isNotEmpty() -> {
                val content = g[7].ifEmpty { g[8] }
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(content)
                pop()
            }
            // @username mention
            g[9].isNotEmpty() -> {
                val username = g[9]
                val mentionStyle = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = "user",
                        styles = mentionStyle,
                        linkInteractionListener = { onUserClick?.invoke(username) },
                    ),
                )
                append("@$username")
                pop()
            }
            // Bare https:// URL
            g[10].isNotEmpty() -> {
                val url = g[10].trimEnd('.', ',', ';', ':')
                val trailing = g[10].removePrefix(url)
                val linkStyle = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                    ),
                )
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = "url",
                        styles = linkStyle,
                        linkInteractionListener = { onLinkClick?.invoke(url) },
                    ),
                )
                append(url)
                pop()
                if (trailing.isNotEmpty()) append(trailing)
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < input.length) {
        append(input.substring(cursor))
    }
}

// ---------------------------------------------------------------------------
// HTML-Safe Preprocessor & GFM Parser
// ---------------------------------------------------------------------------

private val FencedCodeSplitRegex = Regex("""(?ms)(^```[^\n]*\n.*?^```[ \t]*$|^~~~[^\n]*\n.*?^~~~[ \t]*$)""")
private val HtmlCommentRegex = Regex("""<!--.*?-->""", setOf(RegexOption.DOT_MATCHES_ALL))
private val HtmlImgRegex = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
private val HtmlSrcAttrRegex = Regex("""\bsrc\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
private val HtmlAltAttrRegex = Regex("""\balt\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]*))""", RegexOption.IGNORE_CASE)
private val HtmlAnchorRegex = Regex("""<a\b[^>]*\bhref\s*=\s*(?:"([^"]+)"|'([^']+)')[^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlHeadingRegex = Regex("""<h([1-6])\b[^>]*>(.*?)</h\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlSummaryRegex = Regex("""<summary\b[^>]*>(.*?)</summary>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlStrongRegex = Regex("""<(?:strong|b)\b[^>]*>(.*?)</(?:strong|b)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlEmRegex = Regex("""<(?:em|i)\b[^>]*>(.*?)</(?:em|i)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlDelRegex = Regex("""<(?:del|s|strike)\b[^>]*>(.*?)</(?:del|s|strike)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlCodeRegex = Regex("""<code\b[^>]*>(.*?)</code>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlLiRegex = Regex("""<li\b[^>]*>(.*?)</li>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlBrRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val HtmlHrRegex = Regex("""<hr\s*/?>""", RegexOption.IGNORE_CASE)
private val HtmlBlockTagRegex = Regex("""</?(?:p|div|section|article|header|footer|details|ul|ol|table|thead|tbody|tr|blockquote|picture|center|figure|figcaption)\b[^>]*>""", RegexOption.IGNORE_CASE)
private val HtmlRemainingTagRegex = Regex("""</?[a-zA-Z][a-zA-Z0-9-]*(?:\s+[^<>]*)?/?>""")

private val HeadingLineRegex = Regex("""^(#{1,6})\s+(.+?)\s*#*$""")
private val HrLineRegex = Regex("""^\s*(?:[-*_]\s*){3,}$""")
private val TaskItemRegex = Regex("""^\s*[-*+]\s+\[([ xX])\]\s+(.*)$""")
private val BulletItemRegex = Regex("""^\s*[-*+]\s+(.*)$""")
private val NumberedItemRegex = Regex("""^\s*(\d+)[.)]\s+(.*)$""")
private val StandaloneImageRegex = Regex("""^!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)$""")
private val LinkedImageRegex = Regex("""^\[!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)\]\(([^)\s]+)\)$""")
private val TableSeparatorRegex = Regex("""^\|?\s*:?-{2,}:?\s*(?:\|\s*:?-{2,}:?\s*)+\|?$""")

private fun sanitizeHtmlOutsideCodeBlocks(markdown: String): String {
    val normalized = markdown.replace("\r\n", "\n").replace("\r", "\n")
    val sb = StringBuilder(normalized.length)
    var lastIndex = 0
    for (match in FencedCodeSplitRegex.findAll(normalized)) {
        if (match.range.first > lastIndex) {
            sb.append(convertHtmlFragment(normalized.substring(lastIndex, match.range.first)))
        }
        sb.append(match.value)
        lastIndex = match.range.last + 1
    }
    if (lastIndex < normalized.length) {
        sb.append(convertHtmlFragment(normalized.substring(lastIndex)))
    }
    return sb.toString()
}

private fun convertHtmlFragment(raw: String): String {
    if (!raw.contains('<') && !raw.contains('&')) return raw
    var text = HtmlCommentRegex.replace(raw, "")

    // Convert <img ...> first (so linked images inside <a> work cleanly).
    // Preserve pipe-table rows by omitting surrounding newlines when inside a `|` row.
    text = HtmlImgRegex.replace(text) { match ->
        val tag = match.value
        val srcMatch = HtmlSrcAttrRegex.find(tag)
        val src = srcMatch?.let { m ->
            m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
        }.orEmpty()
        val altMatch = HtmlAltAttrRegex.find(tag)
        val alt = altMatch?.let { m ->
            m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
        }.orEmpty()
        if (src.isBlank()) {
            ""
        } else {
            val lineStart = text.lastIndexOf('\n', match.range.first).let { if (it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', match.range.last).let { if (it < 0) text.length else it }
            val lineSlice = text.substring(lineStart, lineEnd)
            if (lineSlice.contains('|')) "![$alt]($src)" else "\n![$alt]($src)\n"
        }
    }

    // Convert <a href="...">inner</a>
    text = HtmlAnchorRegex.replace(text) { match ->
        val href = match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
        val inner = match.groupValues[3].trim()
        if (inner.startsWith("![")) {
            "\n$inner\n"
        } else if (inner.isNotBlank() && href.isNotBlank()) {
            "[$inner]($href)"
        } else {
            inner
        }
    }

    // Headings
    text = HtmlHeadingRegex.replace(text) { match ->
        val level = match.groupValues[1].toIntOrNull()?.coerceIn(1, 4) ?: 2
        val inner = HtmlRemainingTagRegex.replace(match.groupValues[2], "").trim()
        "\n${"#".repeat(level)} $inner\n"
    }

    // <summary>...</summary> -> bold label
    text = HtmlSummaryRegex.replace(text) { match ->
        val inner = HtmlRemainingTagRegex.replace(match.groupValues[1], "").trim()
        if (inner.isNotBlank()) "\n**$inner**\n" else ""
    }

    text = HtmlStrongRegex.replace(text) { "**${it.groupValues[1].trim()}**" }
    text = HtmlEmRegex.replace(text) { "*${it.groupValues[1].trim()}*" }
    text = HtmlDelRegex.replace(text) { "~~${it.groupValues[1].trim()}~~" }
    text = HtmlCodeRegex.replace(text) { "`${it.groupValues[1]}`" }
    text = HtmlLiRegex.replace(text) { "\n- ${it.groupValues[1].trim()}" }
    text = HtmlBrRegex.replace(text, "\n")
    text = HtmlHrRegex.replace(text, "\n---\n")
    text = HtmlBlockTagRegex.replace(text, "\n")
    text = HtmlRemainingTagRegex.replace(text, "")

    return decodeHtmlEntities(text)
}

private fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    return input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&copy;", "©")
}

private fun resolveUrl(rawUrl: String, baseRawImageUrl: String?): String {
    val trimmed = rawUrl.trim()
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith("#")
    ) {
        return trimmed
    }
    val base = baseRawImageUrl?.trimEnd('/') ?: return trimmed
    val cleanRel = trimmed.removePrefix("./").removePrefix("/")
    return "$base/$cleanRel"
}

private fun parseGitHubMarkdown(
    rawMarkdown: String,
    baseRawImageUrl: String?,
): List<MarkdownBlock> {
    if (rawMarkdown.isBlank()) return emptyList()
    val cleaned = sanitizeHtmlOutsideCodeBlocks(rawMarkdown)
    val lines = cleaned.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code block
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val fence = if (trimmed.startsWith("```")) "```" else "~~~"
            val lang = trimmed.removePrefix(fence).trim().substringBefore(" ")
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++ // skip closing fence
            blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
            continue
        }

        // Horizontal rule
        if (HrLineRegex.matches(trimmed)) {
            blocks.add(MarkdownBlock.HorizontalRule)
            i++
            continue
        }

        // Heading
        val headingMatch = HeadingLineRegex.matchEntire(trimmed)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length.coerceIn(1, 4)
            blocks.add(MarkdownBlock.Heading(level = level, text = headingMatch.groupValues[2].trim()))
            i++
            continue
        }

        // Standalone or linked image
        val linkedImg = LinkedImageRegex.matchEntire(trimmed)
        if (linkedImg != null) {
            val url = resolveUrl(linkedImg.groupValues[2], baseRawImageUrl)
            blocks.add(MarkdownBlock.ImageBlock(alt = linkedImg.groupValues[1], url = url))
            i++
            continue
        }
        val standaloneImg = StandaloneImageRegex.matchEntire(trimmed)
        if (standaloneImg != null) {
            val url = resolveUrl(standaloneImg.groupValues[2], baseRawImageUrl)
            blocks.add(MarkdownBlock.ImageBlock(alt = standaloneImg.groupValues[1], url = url))
            i++
            continue
        }

        // GFM Table: header row + separator row
        if (trimmed.contains('|') && i + 1 < lines.size && TableSeparatorRegex.matches(lines[i + 1].trim())) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size) {
                val rowLine = lines[i].trim()
                if (rowLine.isEmpty() || !rowLine.contains('|')) break
                rows.add(splitTableRow(rowLine))
                i++
            }
            blocks.add(
                MarkdownBlock.Table(
                    headers = headers,
                    rows = rows,
                    baseRawImageUrl = baseRawImageUrl,
                ),
            )
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                i++
            }
            blocks.add(MarkdownBlock.BlockQuote(quoteLines.joinToString("\n")))
            continue
        }

        // Task list
        if (TaskItemRegex.matches(line)) {
            val items = mutableListOf<TaskListItem>()
            while (i < lines.size) {
                val m = TaskItemRegex.matchEntire(lines[i]) ?: break
                items.add(TaskListItem(checked = m.groupValues[1].equals("x", ignoreCase = true), text = m.groupValues[2].trim()))
                i++
            }
            blocks.add(MarkdownBlock.TaskList(items))
            continue
        }

        // Bullet list
        if (BulletItemRegex.matches(line)) {
            val items = mutableListOf<String>()
            while (i < lines.size) {
                if (TaskItemRegex.matches(lines[i])) break
                val m = BulletItemRegex.matchEntire(lines[i]) ?: break
                items.add(m.groupValues[1].trim())
                i++
            }
            blocks.add(MarkdownBlock.BulletList(items))
            continue
        }

        // Numbered list
        if (NumberedItemRegex.matches(line)) {
            val items = mutableListOf<Pair<Int, String>>()
            while (i < lines.size) {
                val m = NumberedItemRegex.matchEntire(lines[i]) ?: break
                val num = m.groupValues[1].toIntOrNull() ?: (items.size + 1)
                items.add(num to m.groupValues[2].trim())
                i++
            }
            blocks.add(MarkdownBlock.NumberedList(items))
            continue
        }

        // Paragraph (accumulate consecutive plain lines)
        val paraLines = mutableListOf<String>()
        while (i < lines.size) {
            val current = lines[i]
            val currentTrimmed = current.trim()
            if (currentTrimmed.isEmpty() ||
                currentTrimmed.startsWith("```") ||
                currentTrimmed.startsWith("~~~") ||
                currentTrimmed.startsWith(">") ||
                HeadingLineRegex.matches(currentTrimmed) ||
                HrLineRegex.matches(currentTrimmed) ||
                TaskItemRegex.matches(current) ||
                BulletItemRegex.matches(current) ||
                NumberedItemRegex.matches(current) ||
                StandaloneImageRegex.matches(currentTrimmed) ||
                LinkedImageRegex.matches(currentTrimmed) ||
                (currentTrimmed.contains('|') && i + 1 < lines.size && TableSeparatorRegex.matches(lines[i + 1].trim()))
            ) {
                break
            }
            paraLines.add(currentTrimmed)
            i++
        }
        if (paraLines.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(" ")))
        }
    }

    return blocks
}

private fun splitTableRow(row: String): List<String> {
    val trimmed = row.trim().removePrefix("|").removeSuffix("|")
    return trimmed.split("|").map { it.trim() }
}

// ---------------------------------------------------------------------------
// Multi-Language Syntax Highlighter
// ---------------------------------------------------------------------------

private data class SyntaxPalette(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val annotation: Color,
    val type: Color,
)

private val LightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFCF222E),
    string = Color(0xFF0A3069),
    comment = Color(0xFF6E7781),
    number = Color(0xFF0550AE),
    annotation = Color(0xFF8250DF),
    type = Color(0xFF953800),
)

private val DarkSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFFF7B72),
    string = Color(0xFFA5D6FF),
    comment = Color(0xFF8B949E),
    number = Color(0xFF79C0FF),
    annotation = Color(0xFFD2A8FF),
    type = Color(0xFFFFA657),
)

private val CommonKeywords = mapOf(
    "kotlin" to setOf("fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum", "override", "private", "public", "internal", "protected", "return", "if", "else", "when", "for", "while", "try", "catch", "finally", "import", "package", "suspend", "inline", "companion", "null", "true", "false", "this", "super", "is", "in", "as", "by"),
    "java" to setOf("public", "private", "protected", "class", "interface", "enum", "extends", "implements", "static", "final", "void", "return", "if", "else", "switch", "case", "for", "while", "try", "catch", "finally", "new", "import", "package", "null", "true", "false", "this", "super", "throw", "throws"),
    "js" to setOf("function", "const", "let", "var", "class", "extends", "return", "if", "else", "switch", "case", "for", "while", "try", "catch", "finally", "async", "await", "import", "export", "from", "default", "new", "null", "undefined", "true", "false", "this", "typeof", "interface", "type"),
    "python" to setOf("def", "class", "return", "if", "elif", "else", "for", "while", "try", "except", "finally", "with", "as", "import", "from", "pass", "break", "continue", "lambda", "yield", "async", "await", "None", "True", "False", "and", "or", "not", "in", "is"),
    "rust" to setOf("fn", "let", "mut", "pub", "struct", "enum", "impl", "trait", "for", "in", "while", "loop", "if", "else", "match", "return", "use", "mod", "crate", "self", "Self", "const", "static", "async", "await", "true", "false", "where", "type"),
    "go" to setOf("func", "package", "import", "var", "const", "type", "struct", "interface", "map", "chan", "go", "defer", "return", "if", "else", "switch", "case", "for", "range", "select", "nil", "true", "false", "break", "continue"),
    "shell" to setOf("if", "then", "else", "elif", "fi", "for", "do", "done", "while", "case", "esac", "function", "export", "local", "echo", "cd", "sudo", "exit", "return", "true", "false"),
)

private val CodeTokenRegex = Regex(
    pattern = """(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')|(@[A-Za-z_]\w*)|(\b\d+(?:\.\d+)?(?:[fFdDlLuU])?\b)|(\b[A-Za-z_][A-Za-z0-9_]*\b)""",
)

private fun normalizeLanguageKey(language: String): String = when (language.trim().lowercase()) {
    "kt", "kts", "kotlin" -> "kotlin"
    "java" -> "java"
    "js", "jsx", "ts", "tsx", "javascript", "typescript" -> "js"
    "py", "python" -> "python"
    "rs", "rust" -> "rust"
    "go", "golang" -> "go"
    "sh", "bash", "zsh", "shell" -> "shell"
    "json", "jsonc" -> "json"
    "yml", "yaml" -> "yaml"
    else -> ""
}

private fun highlightCode(
    code: String,
    language: String,
    isDark: Boolean,
): AnnotatedString {
    val langKey = normalizeLanguageKey(language)
    val palette = if (isDark) DarkSyntaxPalette else LightSyntaxPalette
    val keywords = CommonKeywords[langKey]
    val usesHashComment = langKey in setOf("python", "shell", "yaml")

    return buildAnnotatedString {
        append(code)
        for (match in CodeTokenRegex.findAll(code)) {
            val g = match.groupValues
            val start = match.range.first
            val end = match.range.last + 1

            when {
                // Comments
                g[1].isNotEmpty() -> {
                    val isHash = g[1].startsWith("#")
                    if (!isHash || usesHashComment) {
                        addStyle(
                            SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic),
                            start,
                            end,
                        )
                    }
                }
                // Strings (and JSON keys)
                g[2].isNotEmpty() -> {
                    val isJsonKey = langKey == "json" &&
                        code.substring(end).trimStart().startsWith(":")
                    addStyle(
                        SpanStyle(color = if (isJsonKey) palette.type else palette.string),
                        start,
                        end,
                    )
                }
                // Annotations (@Composable, @Override, etc.)
                g[3].isNotEmpty() -> {
                    addStyle(SpanStyle(color = palette.annotation), start, end)
                }
                // Numbers
                g[4].isNotEmpty() -> {
                    addStyle(SpanStyle(color = palette.number), start, end)
                }
                // Identifiers / Keywords / Types / YAML keys
                g[5].isNotEmpty() -> {
                    val word = g[5]
                    when {
                        langKey == "yaml" && code.substring(end).startsWith(":") -> {
                            addStyle(SpanStyle(color = palette.type), start, end)
                        }
                        keywords != null && word in keywords -> {
                            addStyle(
                                SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium),
                                start,
                                end,
                            )
                        }
                        langKey == "json" && (word == "true" || word == "false" || word == "null") -> {
                            addStyle(SpanStyle(color = palette.keyword), start, end)
                        }
                        word.first().isUpperCase() && word.any { it.isLowerCase() } -> {
                            addStyle(SpanStyle(color = palette.type), start, end)
                        }
                    }
                }
            }
        }
    }
}
