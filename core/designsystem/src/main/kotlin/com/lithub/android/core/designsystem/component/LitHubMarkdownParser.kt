package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Immutable
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell as CmTableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

@Immutable
enum class BlockAlignment {
    START,
    CENTER,
    END,
}

@Immutable
enum class TableColumnAlignment {
    LEFT,
    CENTER,
    RIGHT,
}

@Immutable
enum class ImageThemeMode {
    ANY,
    DARK_ONLY,
    LIGHT_ONLY,
    ;

    fun shouldRender(isDark: Boolean): Boolean = when (this) {
        ANY -> true
        DARK_ONLY -> isDark
        LIGHT_ONLY -> !isDark
    }
}

@Immutable
enum class GitHubAlertType(val label: String) {
    NOTE("Note"),
    TIP("Tip"),
    IMPORTANT("Important"),
    WARNING("Warning"),
    CAUTION("Caution"),
}

@Immutable
data class BadgeItem(
    val alt: String,
    val imageUrl: String,
    val linkUrl: String? = null,
    val themeMode: ImageThemeMode = ImageThemeMode.ANY,
    val heightDp: Int? = null,
)

@Immutable
data class MarkdownListItem(
    val inlines: List<InlineNode>,
    val nestedBlocks: List<MarkdownBlock> = emptyList(),
    val checked: Boolean? = null,
    val ordinal: Int? = null,
)

@Immutable
data class TableCell(
    val inlines: List<InlineNode>,
    val images: List<BadgeItem> = emptyList(),
)

@Immutable
sealed interface InlineNode {
    data class Text(val text: String) : InlineNode
    data class Strong(val children: List<InlineNode>) : InlineNode
    data class Emphasis(val children: List<InlineNode>) : InlineNode
    data class Strikethrough(val children: List<InlineNode>) : InlineNode
    data class Code(val code: String) : InlineNode
    data class Kbd(val text: String) : InlineNode
    data class Subscript(val children: List<InlineNode>) : InlineNode
    data class Superscript(val children: List<InlineNode>) : InlineNode
    data class Link(val url: String, val children: List<InlineNode>) : InlineNode
    data class Mention(val username: String) : InlineNode
    data class InlineImage(
        val alt: String,
        val url: String,
        val linkUrl: String? = null,
        val themeMode: ImageThemeMode = ImageThemeMode.ANY,
        val darkUrl: String? = null,
        val lightUrl: String? = null,
        val widthDp: Int? = null,
        val heightDp: Int? = null,
    ) : InlineNode
    data object LineBreak : InlineNode
}

@Immutable
sealed interface MarkdownBlock {
    data class Heading(
        val level: Int,
        val inlines: List<InlineNode>,
        val alignment: BlockAlignment = BlockAlignment.START,
    ) : MarkdownBlock

    data class Paragraph(
        val inlines: List<InlineNode>,
        val alignment: BlockAlignment = BlockAlignment.START,
    ) : MarkdownBlock

    data class CodeBlock(
        val language: String,
        val code: String,
    ) : MarkdownBlock

    data class BlockQuote(
        val children: List<MarkdownBlock>,
    ) : MarkdownBlock

    data class Alert(
        val type: GitHubAlertType,
        val children: List<MarkdownBlock>,
    ) : MarkdownBlock

    data class BulletList(
        val items: List<MarkdownListItem>,
    ) : MarkdownBlock

    data class NumberedList(
        val items: List<MarkdownListItem>,
    ) : MarkdownBlock

    data class TaskList(
        val items: List<MarkdownListItem>,
    ) : MarkdownBlock

    data class Table(
        val headers: List<TableCell>,
        val rows: List<List<TableCell>>,
        val alignments: List<TableColumnAlignment> = emptyList(),
    ) : MarkdownBlock

    data class ImageBlock(
        val alt: String,
        val url: String,
        val linkUrl: String? = null,
        val alignment: BlockAlignment = BlockAlignment.START,
        val themeMode: ImageThemeMode = ImageThemeMode.ANY,
        val darkUrl: String? = null,
        val lightUrl: String? = null,
        val widthDp: Int? = null,
        val heightDp: Int? = null,
    ) : MarkdownBlock

    data class BadgeRow(
        val badges: List<BadgeItem>,
        val alignment: BlockAlignment = BlockAlignment.START,
    ) : MarkdownBlock

    data class Details(
        val summary: List<InlineNode>,
        val children: List<MarkdownBlock>,
        val initiallyOpen: Boolean = false,
    ) : MarkdownBlock

    data object HorizontalRule : MarkdownBlock
}

// ---------------------------------------------------------------------------
// Public Parser Entrypoints
// ---------------------------------------------------------------------------

private val RawGitHubUrlRegex = Regex(
    """^https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)(?:/(.*))?$""",
    RegexOption.IGNORE_CASE,
)

/**
 * Derives a GitHub web blob base URL from a `raw.githubusercontent.com` base URL.
 * Example: `https://raw.githubusercontent.com/owner/repo/main/` ->
 * `https://github.com/owner/repo/blob/main/`
 */
internal fun deriveBaseWebUrl(baseRawImageUrl: String?): String? {
    if (baseRawImageUrl.isNullOrBlank()) return null
    val match = RawGitHubUrlRegex.matchEntire(baseRawImageUrl.trim()) ?: return null
    val owner = match.groupValues[1]
    val repo = match.groupValues[2]
    val branch = match.groupValues[3]
    val rest = match.groupValues[4].trim('/')
    return if (rest.isEmpty()) {
        "https://github.com/$owner/$repo/blob/$branch/"
    } else {
        "https://github.com/$owner/$repo/blob/$branch/$rest/"
    }
}

internal fun parseGitHubMarkdown(
    rawMarkdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
): List<MarkdownBlock> {
    if (rawMarkdown.isBlank()) return emptyList()
    val effectiveBaseWebUrl = baseWebUrl ?: deriveBaseWebUrl(baseRawImageUrl)
    val normalized = rawMarkdown.replace("\r\n", "\n").replace("\r", "\n")
    val withoutComments = stripHtmlCommentsOutsideCode(normalized)
    return parseMarkdownWithHtmlBlocks(
        input = withoutComments,
        baseRawImageUrl = baseRawImageUrl,
        baseWebUrl = effectiveBaseWebUrl,
        defaultAlignment = BlockAlignment.START,
    )
}

// ---------------------------------------------------------------------------
// CommonMark Parser Configuration
// ---------------------------------------------------------------------------

private val CommonMarkParser: Parser = Parser.builder()
    .extensions(
        listOf(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            AutolinkExtension.create(),
        ),
    )
    .build()

// ---------------------------------------------------------------------------
// Fence-Aware HTML Block Splitter
// ---------------------------------------------------------------------------

private data class CodeFenceState(
    val markerChar: Char,
    val markerLength: Int,
)

private val FenceOpenLineRegex = Regex("""^[ ]{0,3}(`{3,}|~{3,})""")

private fun updateFenceState(line: String, current: CodeFenceState?): CodeFenceState? {
    val trimmedEnd = line.trimEnd()
    if (current == null) {
        val m = FenceOpenLineRegex.find(trimmedEnd) ?: return null
        val fence = m.groupValues[1]
        val ch = fence[0]
        // Backtick info strings cannot contain backticks
        if (ch == '`' && trimmedEnd.substring(m.range.last + 1).contains('`')) return null
        return CodeFenceState(markerChar = ch, markerLength = fence.length)
    } else {
        val trimmed = trimmedEnd.trimStart()
        val leadingSpaces = trimmedEnd.length - trimmed.length
        if (leadingSpaces <= 3 &&
            trimmed.length >= current.markerLength &&
            trimmed.all { it == current.markerChar }
        ) {
            return null
        }
        return current
    }
}

private fun stripHtmlCommentsOutsideCode(input: String): String {
    if (!input.contains("<!--")) return input
    val lines = input.split("\n")
    val sb = StringBuilder(input.length)
    var fence: CodeFenceState? = null
    var inComment = false
    for (idx in lines.indices) {
        val line = lines[idx]
        val prevFence = fence
        fence = updateFenceState(line, fence)
        if (prevFence != null || fence != null) {
            sb.append(line)
        } else {
            var pos = 0
            while (pos < line.length) {
                if (inComment) {
                    val endIdx = line.indexOf("-->", pos)
                    if (endIdx < 0) {
                        pos = line.length
                    } else {
                        inComment = false
                        pos = endIdx + 3
                    }
                } else {
                    // Respect inline code spans
                    if (line[pos] == '`') {
                        var ticks = 0
                        while (pos + ticks < line.length && line[pos + ticks] == '`') ticks++
                        val closeIdx = findClosingBackticks(line, pos + ticks, ticks)
                        if (closeIdx >= 0) {
                            sb.append(line, pos, closeIdx + ticks)
                            pos = closeIdx + ticks
                            continue
                        }
                    }
                    if (line.startsWith("<!--", pos)) {
                        val endIdx = line.indexOf("-->", pos + 4)
                        if (endIdx < 0) {
                            inComment = true
                            pos = line.length
                        } else {
                            pos = endIdx + 3
                        }
                    } else {
                        sb.append(line[pos])
                        pos++
                    }
                }
            }
        }
        if (idx < lines.lastIndex) sb.append('\n')
    }
    return sb.toString()
}

private fun findClosingBackticks(line: String, start: Int, count: Int): Int {
    var i = start
    while (i < line.length) {
        if (line[i] == '`') {
            var run = 0
            while (i + run < line.length && line[i + run] == '`') run++
            if (run == count) return i
            i += run
        } else {
            i++
        }
    }
    return -1
}

private val SpecialBlockStartRegex = Regex(
    """^[ ]{0,3}<(details|table|pre|picture|center|div|p|h[1-6])\b([^>]*)>""",
    RegexOption.IGNORE_CASE,
)

private fun parseMarkdownWithHtmlBlocks(
    input: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    defaultAlignment: BlockAlignment,
): List<MarkdownBlock> {
    if (input.isBlank()) return emptyList()
    val lines = input.split("\n")
    val result = mutableListOf<MarkdownBlock>()
    val mdBuffer = StringBuilder()
    var fence: CodeFenceState? = null
    var i = 0

    fun flushMdBuffer() {
        val chunk = mdBuffer.toString()
        mdBuffer.clear()
        if (chunk.isNotBlank()) {
            val doc = CommonMarkParser.parse(chunk)
            result.addAll(
                convertDocumentNodes(
                    parent = doc,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    defaultAlignment = defaultAlignment,
                ),
            )
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val prevFence = fence
        fence = updateFenceState(line, fence)
        if (prevFence != null || fence != null) {
            mdBuffer.append(line).append('\n')
            i++
            continue
        }

        val startMatch = SpecialBlockStartRegex.find(line)
        if (startMatch != null) {
            val tagName = startMatch.groupValues[1].lowercase()
            val attrs = startMatch.groupValues[2]
            val shouldIntercept = when (tagName) {
                "details", "table", "pre", "picture", "center" -> true
                "div", "p" -> extractHtmlAlignment(attrs) != null
                "h1", "h2", "h3", "h4", "h5", "h6" -> true
                else -> false
            }

            if (shouldIntercept) {
                val extracted = extractBalancedHtmlElement(lines, i, tagName)
                if (extracted != null) {
                    flushMdBuffer()
                    val (fullHtml, innerHtml, nextIndex) = extracted
                    val htmlBlocks = convertInterceptedHtmlElement(
                        tagName = tagName,
                        attrs = attrs,
                        fullHtml = fullHtml,
                        innerHtml = innerHtml,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                        defaultAlignment = defaultAlignment,
                    )
                    result.addAll(htmlBlocks)
                    i = nextIndex
                    continue
                }
            }
        }

        mdBuffer.append(line).append('\n')
        i++
    }

    flushMdBuffer()
    return result
}

private data class ExtractedHtmlElement(
    val fullHtml: String,
    val innerHtml: String,
    val nextLineIndex: Int,
)

private fun extractBalancedHtmlElement(
    lines: List<String>,
    startLine: Int,
    tagName: String,
): ExtractedHtmlElement? {
    val openRegex = Regex("""<$tagName\b[^>]*>""", RegexOption.IGNORE_CASE)
    val closeRegex = Regex("""</$tagName\s*>""", RegexOption.IGNORE_CASE)
    val sb = StringBuilder()
    var depth = 0
    var firstOpenEnd = -1
    var fence: CodeFenceState? = null

    for (idx in startLine until lines.size) {
        val line = lines[idx]
        val lineStartOffset = sb.length
        sb.append(line)
        if (idx < lines.lastIndex) sb.append('\n')

        val prevFence = fence
        fence = updateFenceState(line, fence)
        if (prevFence != null || fence != null) continue

        // Scan open & close tags on this line in order
        val tokens = mutableListOf<Pair<IntRange, Boolean>>() // range, isOpen
        for (m in openRegex.findAll(line)) {
            if (!m.value.endsWith("/>")) {
                tokens.add(m.range to true)
            }
        }
        for (m in closeRegex.findAll(line)) {
            tokens.add(m.range to false)
        }
        tokens.sortBy { it.first.first }

        for ((range, isOpen) in tokens) {
            if (isOpen) {
                if (depth == 0 && firstOpenEnd < 0) {
                    firstOpenEnd = lineStartOffset + range.last + 1
                }
                depth++
            } else {
                depth--
                if (depth == 0 && firstOpenEnd >= 0) {
                    val closeStart = lineStartOffset + range.first
                    val closeEnd = lineStartOffset + range.last + 1
                    val full = sb.substring(0, closeEnd)
                    val inner = sb.substring(firstOpenEnd, closeStart)
                    return ExtractedHtmlElement(full, inner, idx + 1)
                }
            }
        }
    }
    return null
}

private fun convertInterceptedHtmlElement(
    tagName: String,
    attrs: String,
    fullHtml: String,
    innerHtml: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    defaultAlignment: BlockAlignment,
): List<MarkdownBlock> {
    val alignment = extractHtmlAlignment(attrs) ?: defaultAlignment
    return when (tagName) {
        "details" -> {
            val initiallyOpen = Regex("""\bopen\b""", RegexOption.IGNORE_CASE).containsMatchIn(attrs)
            val summaryRegex = Regex("""<summary\b[^>]*>(.*?)</summary>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            val summaryMatch = summaryRegex.find(innerHtml)
            val summaryInlines = if (summaryMatch != null) {
                parseInlineFragment(summaryMatch.groupValues[1].trim(), baseRawImageUrl, baseWebUrl)
            } else {
                listOf(InlineNode.Text("Details"))
            }
            val bodyRaw = if (summaryMatch != null) {
                innerHtml.removeRange(summaryMatch.range).trim()
            } else {
                innerHtml.trim()
            }
            val children = parseMarkdownWithHtmlBlocks(
                input = bodyRaw,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                defaultAlignment = BlockAlignment.START,
            )
            listOf(
                MarkdownBlock.Details(
                    summary = summaryInlines.ifEmpty { listOf(InlineNode.Text("Details")) },
                    children = children,
                    initiallyOpen = initiallyOpen,
                ),
            )
        }

        "center" -> {
            parseMarkdownWithHtmlBlocks(
                input = innerHtml,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                defaultAlignment = BlockAlignment.CENTER,
            )
        }

        "div", "p" -> {
            parseMarkdownWithHtmlBlocks(
                input = innerHtml,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                defaultAlignment = alignment,
            )
        }

        "h1", "h2", "h3", "h4", "h5", "h6" -> {
            val level = tagName.drop(1).toIntOrNull()?.coerceIn(1, 6) ?: 2
            val inlines = parseInlineFragment(innerHtml.trim(), baseRawImageUrl, baseWebUrl)
            if (inlines.isEmpty()) emptyList()
            else listOf(MarkdownBlock.Heading(level = level, inlines = inlines, alignment = alignment))
        }

        "table" -> {
            val table = parseHtmlTable(innerHtml, baseRawImageUrl, baseWebUrl)
            if (table != null) listOf(table) else emptyList()
        }

        "pre" -> {
            val codeMatch = Regex("""<code\b([^>]*)>(.*?)</code>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(innerHtml)
            val lang = codeMatch?.groupValues?.get(1)?.let { codeAttrs ->
                Regex("""\blanguage-([a-zA-Z0-9_+-]+)""", RegexOption.IGNORE_CASE)
                    .find(codeAttrs)?.groupValues?.get(1).orEmpty()
            }.orEmpty()
            val rawCode = codeMatch?.groupValues?.get(2) ?: innerHtml
            val decoded = decodeHtmlEntities(stripHtmlTags(rawCode)).trimEnd('\n')
            listOf(MarkdownBlock.CodeBlock(language = lang, code = decoded))
        }

        "picture" -> {
            val imgBlock = parseHtmlPictureBlock(fullHtml, baseRawImageUrl, baseWebUrl, alignment)
            if (imgBlock != null) listOf(imgBlock) else emptyList()
        }

        else -> emptyList()
    }
}

// ---------------------------------------------------------------------------
// CommonMark AST -> MarkdownBlock Conversion
// ---------------------------------------------------------------------------

private fun convertDocumentNodes(
    parent: Node,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    defaultAlignment: BlockAlignment,
): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    var child = parent.firstChild
    while (child != null) {
        when (child) {
            is Heading -> {
                val inlines = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                if (inlines.isNotEmpty()) {
                    blocks.add(
                        MarkdownBlock.Heading(
                            level = child.level.coerceIn(1, 6),
                            inlines = inlines,
                            alignment = defaultAlignment,
                        ),
                    )
                }
            }

            is Paragraph -> {
                val inlines = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                blocks.addAll(convertInlinesToBlocks(inlines, defaultAlignment))
            }

            is FencedCodeBlock -> {
                val lang = child.info.orEmpty().trim().substringBefore(" ")
                val code = child.literal.orEmpty().trimEnd('\n')
                blocks.add(MarkdownBlock.CodeBlock(language = lang, code = code))
            }

            is IndentedCodeBlock -> {
                val code = child.literal.orEmpty().trimEnd('\n')
                blocks.add(MarkdownBlock.CodeBlock(language = "", code = code))
            }

            is ThematicBreak -> {
                blocks.add(MarkdownBlock.HorizontalRule)
            }

            is BlockQuote -> {
                blocks.add(convertBlockQuote(child, baseRawImageUrl, baseWebUrl))
            }

            is BulletList -> {
                blocks.add(convertList(child, ordered = false, baseRawImageUrl = baseRawImageUrl, baseWebUrl = baseWebUrl))
            }

            is OrderedList -> {
                blocks.add(convertList(child, ordered = true, baseRawImageUrl = baseRawImageUrl, baseWebUrl = baseWebUrl))
            }

            is TableBlock -> {
                val table = convertCommonMarkTable(child, baseRawImageUrl, baseWebUrl)
                if (table != null) blocks.add(table)
            }

            is HtmlBlock -> {
                blocks.addAll(
                    convertRawHtmlBlock(
                        html = child.literal.orEmpty(),
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                        defaultAlignment = defaultAlignment,
                    ),
                )
            }
        }
        child = child.next
    }
    return blocks
}

private val AlertMarkerRegex = Regex("""^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]\s*(.*)$""", RegexOption.IGNORE_CASE)

private fun convertBlockQuote(
    node: BlockQuote,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): MarkdownBlock {
    val rawChildren = convertDocumentNodes(node, baseRawImageUrl, baseWebUrl, BlockAlignment.START)
    val first = rawChildren.firstOrNull() as? MarkdownBlock.Paragraph
    if (first != null && first.inlines.isNotEmpty()) {
        val firstInline = first.inlines.first()
        if (firstInline is InlineNode.Text) {
            val match = AlertMarkerRegex.matchEntire(firstInline.text.trimStart())
            if (match != null) {
                val alertType = when (match.groupValues[1].uppercase()) {
                    "NOTE" -> GitHubAlertType.NOTE
                    "TIP" -> GitHubAlertType.TIP
                    "IMPORTANT" -> GitHubAlertType.IMPORTANT
                    "WARNING" -> GitHubAlertType.WARNING
                    "CAUTION" -> GitHubAlertType.CAUTION
                    else -> GitHubAlertType.NOTE
                }
                val restOfFirstText = match.groupValues[2]
                val remainingInlines = mutableListOf<InlineNode>()
                if (restOfFirstText.isNotEmpty()) {
                    remainingInlines.add(InlineNode.Text(restOfFirstText))
                }
                val tailInlines = first.inlines.drop(1).dropWhile {
                    it is InlineNode.LineBreak || (it is InlineNode.Text && it.text.isBlank())
                }
                remainingInlines.addAll(tailInlines)

                val alertChildren = mutableListOf<MarkdownBlock>()
                if (remainingInlines.isNotEmpty()) {
                    alertChildren.add(MarkdownBlock.Paragraph(remainingInlines))
                }
                alertChildren.addAll(rawChildren.drop(1))
                return MarkdownBlock.Alert(type = alertType, children = alertChildren)
            }
        }
    }
    return MarkdownBlock.BlockQuote(children = rawChildren)
}

private fun convertList(
    listNode: Node,
    ordered: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): MarkdownBlock {
    val items = mutableListOf<MarkdownListItem>()
    var isTaskList = false
    var ordinal = if (listNode is OrderedList) listNode.markerStartNumber ?: 1 else 1

    var itemNode = listNode.firstChild
    while (itemNode != null) {
        if (itemNode is ListItem) {
            var checked: Boolean? = null
            var primaryInlines: List<InlineNode> = emptyList()
            val nested = mutableListOf<MarkdownBlock>()

            var child = itemNode.firstChild
            var consumedPrimaryParagraph = false
            while (child != null) {
                when (child) {
                    is TaskListItemMarker -> {
                        checked = child.isChecked
                        isTaskList = true
                    }

                    is Paragraph -> {
                        // TaskListItemMarker can also be the first child inside Paragraph
                        val firstParaChild = child.firstChild
                        if (firstParaChild is TaskListItemMarker) {
                            checked = firstParaChild.isChecked
                            isTaskList = true
                        }
                        val inlines = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                        if (!consumedPrimaryParagraph) {
                            primaryInlines = inlines
                            consumedPrimaryParagraph = true
                        } else {
                            nested.addAll(convertInlinesToBlocks(inlines, BlockAlignment.START))
                        }
                    }

                    is BulletList -> {
                        nested.add(convertList(child, ordered = false, baseRawImageUrl = baseRawImageUrl, baseWebUrl = baseWebUrl))
                    }

                    is OrderedList -> {
                        nested.add(convertList(child, ordered = true, baseRawImageUrl = baseRawImageUrl, baseWebUrl = baseWebUrl))
                    }

                    is FencedCodeBlock -> {
                        val lang = child.info.orEmpty().trim().substringBefore(" ")
                        nested.add(MarkdownBlock.CodeBlock(language = lang, code = child.literal.orEmpty().trimEnd('\n')))
                    }

                    is IndentedCodeBlock -> {
                        nested.add(MarkdownBlock.CodeBlock(language = "", code = child.literal.orEmpty().trimEnd('\n')))
                    }

                    is BlockQuote -> {
                        nested.add(convertBlockQuote(child, baseRawImageUrl, baseWebUrl))
                    }

                    is TableBlock -> {
                        convertCommonMarkTable(child, baseRawImageUrl, baseWebUrl)?.let(nested::add)
                    }

                    is HtmlBlock -> {
                        nested.addAll(convertRawHtmlBlock(child.literal.orEmpty(), baseRawImageUrl, baseWebUrl, BlockAlignment.START))
                    }
                }
                child = child.next
            }

            items.add(
                MarkdownListItem(
                    inlines = primaryInlines,
                    nestedBlocks = nested,
                    checked = checked,
                    ordinal = if (ordered) ordinal++ else null,
                ),
            )
        }
        itemNode = itemNode.next
    }

    return when {
        isTaskList -> MarkdownBlock.TaskList(items)
        ordered -> MarkdownBlock.NumberedList(items)
        else -> MarkdownBlock.BulletList(items)
    }
}

private fun convertCommonMarkTable(
    tableBlock: TableBlock,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): MarkdownBlock.Table? {
    val headers = mutableListOf<TableCell>()
    val alignments = mutableListOf<TableColumnAlignment>()
    val rows = mutableListOf<List<TableCell>>()

    var section = tableBlock.firstChild
    while (section != null) {
        when (section) {
            is TableHead -> {
                var row = section.firstChild
                while (row != null) {
                    if (row is TableRow) {
                        var cell = row.firstChild
                        while (cell != null) {
                            if (cell is CmTableCell) {
                                alignments.add(
                                    when (cell.alignment) {
                                        CmTableCell.Alignment.CENTER -> TableColumnAlignment.CENTER
                                        CmTableCell.Alignment.RIGHT -> TableColumnAlignment.RIGHT
                                        else -> TableColumnAlignment.LEFT
                                    },
                                )
                                headers.add(buildTableCell(parseInlineChildren(cell, baseRawImageUrl, baseWebUrl)))
                            }
                            cell = cell.next
                        }
                    }
                    row = row.next
                }
            }

            is TableBody -> {
                var row = section.firstChild
                while (row != null) {
                    if (row is TableRow) {
                        val rowCells = mutableListOf<TableCell>()
                        var cell = row.firstChild
                        while (cell != null) {
                            if (cell is CmTableCell) {
                                rowCells.add(buildTableCell(parseInlineChildren(cell, baseRawImageUrl, baseWebUrl)))
                            }
                            cell = cell.next
                        }
                        if (rowCells.isNotEmpty()) rows.add(rowCells)
                    }
                    row = row.next
                }
            }
        }
        section = section.next
    }

    if (headers.isEmpty() && rows.isEmpty()) return null
    return MarkdownBlock.Table(headers = headers, rows = rows, alignments = alignments)
}

private fun buildTableCell(inlines: List<InlineNode>): TableCell {
    val images = mutableListOf<BadgeItem>()
    val remaining = mutableListOf<InlineNode>()
    for (node in inlines) {
        when (node) {
            is InlineNode.InlineImage -> {
                images.add(
                    BadgeItem(
                        alt = node.alt,
                        imageUrl = node.url,
                        linkUrl = node.linkUrl,
                        themeMode = node.themeMode,
                        heightDp = node.heightDp,
                    ),
                )
            }
            else -> remaining.add(node)
        }
    }
    return TableCell(inlines = trimBlankEdgeInlines(remaining), images = images)
}

// ---------------------------------------------------------------------------
// Smart Image & Badge Row Classification
// ---------------------------------------------------------------------------

private fun convertInlinesToBlocks(
    inlines: List<InlineNode>,
    alignment: BlockAlignment,
): List<MarkdownBlock> {
    val trimmed = trimBlankEdgeInlines(inlines)
    if (trimmed.isEmpty()) return emptyList()

    val images = mutableListOf<InlineNode.InlineImage>()
    var hasNonImageContent = false
    for (node in trimmed) {
        when (node) {
            is InlineNode.InlineImage -> images.add(node)
            is InlineNode.LineBreak -> Unit
            is InlineNode.Text -> if (node.text.isNotBlank()) hasNonImageContent = true
            else -> hasNonImageContent = true
        }
    }

    if (!hasNonImageContent && images.isNotEmpty()) {
        if (images.size >= 2 || isBadgeImage(images[0])) {
            return listOf(
                MarkdownBlock.BadgeRow(
                    badges = images.map { img ->
                        BadgeItem(
                            alt = img.alt,
                            imageUrl = img.url,
                            linkUrl = img.linkUrl,
                            themeMode = img.themeMode,
                            heightDp = img.heightDp,
                        )
                    },
                    alignment = alignment,
                ),
            )
        }
        val img = images[0]
        return listOf(
            MarkdownBlock.ImageBlock(
                alt = img.alt,
                url = img.url,
                linkUrl = img.linkUrl,
                alignment = alignment,
                themeMode = img.themeMode,
                darkUrl = img.darkUrl,
                lightUrl = img.lightUrl,
                widthDp = img.widthDp,
                heightDp = img.heightDp,
            ),
        )
    }

    return listOf(MarkdownBlock.Paragraph(inlines = trimmed, alignment = alignment))
}

internal fun isBadgeUrl(url: String, heightDp: Int? = null): Boolean {
    if (heightDp != null && heightDp in 1..40) return true
    val lower = url.lowercase()
    return lower.contains("shields.io") ||
        lower.contains("badgen.net") ||
        lower.contains("forthebadge.com") ||
        lower.contains("coveralls.io") ||
        lower.contains("codecov.io") ||
        lower.contains("travis-ci.") ||
        lower.contains("circleci.com") ||
        lower.contains("/badge.svg") ||
        lower.contains("badge?") ||
        lower.contains("img.shields") ||
        lower.contains("pepy.tech/badge") ||
        lower.contains("jitpack.io/v/") ||
        lower.contains("maven-badges") ||
        lower.contains("github.com") && lower.contains("/workflows/") && lower.contains("badge")
}

private fun isBadgeImage(img: InlineNode.InlineImage): Boolean =
    isBadgeUrl(img.url, img.heightDp)

private fun trimBlankEdgeInlines(nodes: List<InlineNode>): List<InlineNode> {
    var start = 0
    var end = nodes.size
    while (start < end) {
        val n = nodes[start]
        if (n is InlineNode.LineBreak || (n is InlineNode.Text && n.text.isBlank())) {
            start++
        } else {
            break
        }
    }
    while (end > start) {
        val n = nodes[end - 1]
        if (n is InlineNode.LineBreak || (n is InlineNode.Text && n.text.isBlank())) {
            end--
        } else {
            break
        }
    }
    return if (start == 0 && end == nodes.size) nodes else nodes.subList(start, end)
}

// ---------------------------------------------------------------------------
// Inline AST Walking + Inline HTML Adapter
// ---------------------------------------------------------------------------

private val MentionRegex = Regex("""(?<![\w./])@([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)\b""")

private enum class InlineHtmlTagType {
    STRONG,
    EMPHASIS,
    STRIKETHROUGH,
    CODE,
    KBD,
    SUB,
    SUP,
    LINK,
}

private data class OpenInlineHtmlFrame(
    val type: InlineHtmlTagType,
    val href: String? = null,
    val children: MutableList<InlineNode> = mutableListOf(),
)

private fun parseInlineChildren(
    parent: Node,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): List<InlineNode> {
    val rootList = mutableListOf<InlineNode>()
    val htmlStack = ArrayDeque<OpenInlineHtmlFrame>()

    fun currentTarget(): MutableList<InlineNode> =
        htmlStack.lastOrNull()?.children ?: rootList

    fun closeFrame(expectedType: InlineHtmlTagType) {
        val idx = htmlStack.indexOfLast { it.type == expectedType }
        if (idx < 0) return
        // Unwind any unclosed inner frames too
        while (htmlStack.size > idx) {
            val frame = htmlStack.removeLast()
            val built = finalizeInlineHtmlFrame(frame)
            if (built != null) {
                currentTarget().add(built)
            }
        }
    }

    var child = parent.firstChild
    while (child != null) {
        when (child) {
            is TaskListItemMarker -> Unit

            is Text -> {
                val decoded = decodeHtmlEntities(child.literal.orEmpty())
                val inLink = htmlStack.any { it.type == InlineHtmlTagType.LINK }
                appendTextWithMentions(decoded, currentTarget(), detectMentions = !inLink)
            }

            is StrongEmphasis -> {
                val inner = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                if (inner.isNotEmpty()) currentTarget().add(InlineNode.Strong(inner))
            }

            is Emphasis -> {
                val inner = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                if (inner.isNotEmpty()) currentTarget().add(InlineNode.Emphasis(inner))
            }

            is Strikethrough -> {
                val inner = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                if (inner.isNotEmpty()) currentTarget().add(InlineNode.Strikethrough(inner))
            }

            is Code -> {
                currentTarget().add(InlineNode.Code(child.literal.orEmpty()))
            }

            is Link -> {
                val resolvedHref = resolveLinkUrl(child.destination.orEmpty(), baseWebUrl, baseRawImageUrl)
                val inner = parseInlineChildren(child, baseRawImageUrl, baseWebUrl)
                // Linked image: [![alt](img)](href) -> attach linkUrl directly to InlineImage
                val nonBlankInner = inner.filterNot { it is InlineNode.Text && it.text.isBlank() }
                if (nonBlankInner.size == 1 && nonBlankInner[0] is InlineNode.InlineImage) {
                    val img = nonBlankInner[0] as InlineNode.InlineImage
                    currentTarget().add(img.copy(linkUrl = resolvedHref))
                } else if (inner.isNotEmpty()) {
                    currentTarget().add(InlineNode.Link(url = resolvedHref, children = inner))
                } else if (resolvedHref.isNotBlank()) {
                    currentTarget().add(InlineNode.Link(url = resolvedHref, children = listOf(InlineNode.Text(resolvedHref))))
                }
            }

            is Image -> {
                val alt = extractPlainText(child)
                val (cleanUrl, themeMode) = parseImageUrlAndTheme(child.destination.orEmpty(), baseRawImageUrl)
                if (cleanUrl.isNotBlank()) {
                    currentTarget().add(
                        InlineNode.InlineImage(
                            alt = alt,
                            url = cleanUrl,
                            themeMode = themeMode,
                        ),
                    )
                }
            }

            is SoftLineBreak -> {
                currentTarget().add(InlineNode.Text(" "))
            }

            is HardLineBreak -> {
                currentTarget().add(InlineNode.LineBreak)
            }

            is HtmlInline -> {
                handleInlineHtmlToken(
                    rawTag = child.literal.orEmpty(),
                    htmlStack = htmlStack,
                    currentTarget = { currentTarget() },
                    closeFrame = ::closeFrame,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                )
            }
        }
        child = child.next
    }

    // Flush any unclosed inline HTML frames gracefully
    while (htmlStack.isNotEmpty()) {
        val frame = htmlStack.removeLast()
        val built = finalizeInlineHtmlFrame(frame)
        if (built != null) {
            currentTarget().add(built)
        }
    }

    return rootList
}

private fun finalizeInlineHtmlFrame(frame: OpenInlineHtmlFrame): InlineNode? {
    val children = frame.children
    if (children.isEmpty()) return null
    return when (frame.type) {
        InlineHtmlTagType.STRONG -> InlineNode.Strong(children)
        InlineHtmlTagType.EMPHASIS -> InlineNode.Emphasis(children)
        InlineHtmlTagType.STRIKETHROUGH -> InlineNode.Strikethrough(children)
        InlineHtmlTagType.CODE -> InlineNode.Code(extractPlainTextFromInlines(children))
        InlineHtmlTagType.KBD -> InlineNode.Kbd(extractPlainTextFromInlines(children))
        InlineHtmlTagType.SUB -> InlineNode.Subscript(children)
        InlineHtmlTagType.SUP -> InlineNode.Superscript(children)
        InlineHtmlTagType.LINK -> {
            val href = frame.href.orEmpty()
            val nonBlank = children.filterNot { it is InlineNode.Text && it.text.isBlank() }
            if (nonBlank.size == 1 && nonBlank[0] is InlineNode.InlineImage) {
                (nonBlank[0] as InlineNode.InlineImage).copy(linkUrl = href.ifBlank { null })
            } else if (href.isNotBlank()) {
                InlineNode.Link(url = href, children = children)
            } else {
                InlineNode.Text(extractPlainTextFromInlines(children))
            }
        }
    }
}

private fun handleInlineHtmlToken(
    rawTag: String,
    htmlStack: ArrayDeque<OpenInlineHtmlFrame>,
    currentTarget: () -> MutableList<InlineNode>,
    closeFrame: (InlineHtmlTagType) -> Unit,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
) {
    val trimmed = rawTag.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("<!--")) return

    val isClosing = trimmed.startsWith("</")
    val tagMatch = Regex("""^</?([a-zA-Z][a-zA-Z0-9-]*)""").find(trimmed) ?: return
    val tag = tagMatch.groupValues[1].lowercase()

    if (isClosing) {
        when (tag) {
            "strong", "b" -> closeFrame(InlineHtmlTagType.STRONG)
            "em", "i" -> closeFrame(InlineHtmlTagType.EMPHASIS)
            "del", "s", "strike" -> closeFrame(InlineHtmlTagType.STRIKETHROUGH)
            "code" -> closeFrame(InlineHtmlTagType.CODE)
            "kbd" -> closeFrame(InlineHtmlTagType.KBD)
            "sub" -> closeFrame(InlineHtmlTagType.SUB)
            "sup" -> closeFrame(InlineHtmlTagType.SUP)
            "a" -> closeFrame(InlineHtmlTagType.LINK)
        }
        return
    }

    when (tag) {
        "br" -> currentTarget().add(InlineNode.LineBreak)
        "img" -> {
            val imgNode = parseHtmlImgTag(trimmed, baseRawImageUrl)
            if (imgNode != null) currentTarget().add(imgNode)
        }
        "strong", "b" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.STRONG))
        "em", "i" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.EMPHASIS))
        "del", "s", "strike" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.STRIKETHROUGH))
        "code" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.CODE))
        "kbd" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.KBD))
        "sub" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.SUB))
        "sup" -> htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.SUP))
        "a" -> {
            val href = extractHtmlAttr(trimmed, "href")?.let {
                resolveLinkUrl(decodeHtmlEntities(it), baseWebUrl, baseRawImageUrl)
            }
            htmlStack.addLast(OpenInlineHtmlFrame(InlineHtmlTagType.LINK, href = href))
        }
    }
}

private fun appendTextWithMentions(
    text: String,
    target: MutableList<InlineNode>,
    detectMentions: Boolean,
) {
    if (text.isEmpty()) return
    if (!detectMentions || !text.contains('@')) {
        target.add(InlineNode.Text(text))
        return
    }
    var cursor = 0
    for (match in MentionRegex.findAll(text)) {
        if (match.range.first > cursor) {
            target.add(InlineNode.Text(text.substring(cursor, match.range.first)))
        }
        target.add(InlineNode.Mention(match.groupValues[1]))
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        target.add(InlineNode.Text(text.substring(cursor)))
    }
}

private fun extractPlainText(node: Node): String {
    val sb = StringBuilder()
    fun walk(n: Node) {
        var c = n.firstChild
        while (c != null) {
            when (c) {
                is Text -> sb.append(c.literal.orEmpty())
                is Code -> sb.append(c.literal.orEmpty())
                is SoftLineBreak, is HardLineBreak -> sb.append(' ')
                else -> walk(c)
            }
            c = c.next
        }
    }
    walk(node)
    return decodeHtmlEntities(sb.toString())
}

private fun extractPlainTextFromInlines(nodes: List<InlineNode>): String {
    val sb = StringBuilder()
    for (n in nodes) {
        when (n) {
            is InlineNode.Text -> sb.append(n.text)
            is InlineNode.Code -> sb.append(n.code)
            is InlineNode.Kbd -> sb.append(n.text)
            is InlineNode.Mention -> sb.append("@${n.username}")
            is InlineNode.Strong -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.Emphasis -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.Strikethrough -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.Subscript -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.Superscript -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.Link -> sb.append(extractPlainTextFromInlines(n.children))
            is InlineNode.InlineImage -> sb.append(n.alt)
            InlineNode.LineBreak -> sb.append('\n')
        }
    }
    return sb.toString()
}

// ---------------------------------------------------------------------------
// HTML Block & Fragment Helpers (Tables, Pictures, Images, Anchors, Entities)
// ---------------------------------------------------------------------------

private fun convertRawHtmlBlock(
    html: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    defaultAlignment: BlockAlignment,
): List<MarkdownBlock> {
    val trimmed = html.trim()
    if (trimmed.isEmpty()) return emptyList()

    if (Regex("""^<hr\b[^>]*/?>$""", RegexOption.IGNORE_CASE).matches(trimmed)) {
        return listOf(MarkdownBlock.HorizontalRule)
    }

    // Check for <picture>...</picture>
    if (trimmed.contains("<picture", ignoreCase = true)) {
        val pic = parseHtmlPictureBlock(trimmed, baseRawImageUrl, baseWebUrl, defaultAlignment)
        if (pic != null) return listOf(pic)
    }

    // Check for <table>...</table>
    if (trimmed.contains("<table", ignoreCase = true)) {
        val table = parseHtmlTable(trimmed, baseRawImageUrl, baseWebUrl)
        if (table != null) return listOf(table)
    }

    // Check for alignment wrapper on single-line block
    val wrapperAlign = extractHtmlAlignment(trimmed.substringBefore('>')) ?: defaultAlignment

    // Parse inline HTML / markdown fragment (handles <a><img></a>, <img>, <p>text</p>, etc.)
    val inlines = parseInlineFragment(trimmed, baseRawImageUrl, baseWebUrl)
    return convertInlinesToBlocks(inlines, wrapperAlign)
}

private fun parseInlineFragment(
    fragment: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): List<InlineNode> {
    if (fragment.isBlank()) return emptyList()
    // Handle <picture> inside inline fragments by replacing with best <img>
    val normalized = if (fragment.contains("<picture", ignoreCase = true)) {
        Regex("""<picture\b[^>]*>.*?</picture>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .replace(fragment) { m ->
                val imgMatch = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE).find(m.value)
                imgMatch?.value.orEmpty()
            }
    } else {
        fragment
    }

    // Strip outer non-formatting block tags like <p>, <div>, <span>, <tbody>, etc. so CommonMark parses them as inline!
    val cleaned = Regex(
        """</?(?:p|div|span|section|article|header|footer|figure|figcaption|center)\b[^>]*>""",
        RegexOption.IGNORE_CASE,
    ).replace(normalized, " ").trim()

    if (cleaned.isEmpty()) return emptyList()

    // Parse through CommonMark by placing on a single paragraph context (replace blank lines with <br>)
    val singlePara = cleaned.replace(Regex("""\n{2,}"""), "<br>")
    val doc = CommonMarkParser.parse(singlePara)
    val result = mutableListOf<InlineNode>()
    var node = doc.firstChild
    while (node != null) {
        when (node) {
            is Paragraph -> {
                if (result.isNotEmpty()) result.add(InlineNode.LineBreak)
                result.addAll(parseInlineChildren(node, baseRawImageUrl, baseWebUrl))
            }
            is HtmlBlock -> {
                // CommonMark treated the fragment as HtmlBlock (e.g. starts with <a ...> on its own line);
                // tokenize inline HTML directly!
                result.addAll(parseRawInlineHtmlDirectly(node.literal.orEmpty(), baseRawImageUrl, baseWebUrl))
            }
            else -> {
                val text = extractPlainText(node)
                if (text.isNotBlank()) result.add(InlineNode.Text(text))
            }
        }
        node = node.next
    }
    return trimBlankEdgeInlines(result)
}

private val RawHtmlTagSplitRegex = Regex("""</?[a-zA-Z][a-zA-Z0-9-]*(?:\s+[^<>]*)?/?>""")

private fun parseRawInlineHtmlDirectly(
    html: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): List<InlineNode> {
    val root = mutableListOf<InlineNode>()
    val stack = ArrayDeque<OpenInlineHtmlFrame>()

    fun target(): MutableList<InlineNode> = stack.lastOrNull()?.children ?: root

    fun closeFrame(type: InlineHtmlTagType) {
        val idx = stack.indexOfLast { it.type == type }
        if (idx < 0) return
        while (stack.size > idx) {
            val frame = stack.removeLast()
            finalizeInlineHtmlFrame(frame)?.let { target().add(it) }
        }
    }

    var cursor = 0
    for (match in RawHtmlTagSplitRegex.findAll(html)) {
        if (match.range.first > cursor) {
            val textChunk = decodeHtmlEntities(html.substring(cursor, match.range.first))
            val inLink = stack.any { it.type == InlineHtmlTagType.LINK }
            appendTextWithMentions(textChunk, target(), detectMentions = !inLink)
        }
        handleInlineHtmlToken(
            rawTag = match.value,
            htmlStack = stack,
            currentTarget = ::target,
            closeFrame = ::closeFrame,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
        )
        cursor = match.range.last + 1
    }
    if (cursor < html.length) {
        val tail = decodeHtmlEntities(html.substring(cursor))
        val inLink = stack.any { it.type == InlineHtmlTagType.LINK }
        appendTextWithMentions(tail, target(), detectMentions = !inLink)
    }
    while (stack.isNotEmpty()) {
        val frame = stack.removeLast()
        finalizeInlineHtmlFrame(frame)?.let { target().add(it) }
    }
    return root
}

private val HtmlTrRegex = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
private val HtmlCellRegex = Regex("""<(th|td)\b([^>]*)>(.*?)</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

private fun parseHtmlTable(
    tableHtml: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
): MarkdownBlock.Table? {
    val headers = mutableListOf<TableCell>()
    val alignments = mutableListOf<TableColumnAlignment>()
    val rows = mutableListOf<List<TableCell>>()

    for (trMatch in HtmlTrRegex.findAll(tableHtml)) {
        val trContent = trMatch.groupValues[1]
        val cellMatches = HtmlCellRegex.findAll(trContent).toList()
        if (cellMatches.isEmpty()) continue

        val isHeaderRow = headers.isEmpty() && cellMatches.all { it.groupValues[1].equals("th", ignoreCase = true) }
        val parsedCells = mutableListOf<TableCell>()
        val rowAlignments = mutableListOf<TableColumnAlignment>()

        for (cellMatch in cellMatches) {
            val cellAttrs = cellMatch.groupValues[2]
            val cellBody = cellMatch.groupValues[3].trim()
            val colAlign = when (extractHtmlAlignment(cellAttrs)) {
                BlockAlignment.CENTER -> TableColumnAlignment.CENTER
                BlockAlignment.END -> TableColumnAlignment.RIGHT
                else -> TableColumnAlignment.LEFT
            }
            rowAlignments.add(colAlign)
            val inlines = parseInlineFragment(cellBody, baseRawImageUrl, baseWebUrl)
            parsedCells.add(buildTableCell(inlines))
        }

        if (isHeaderRow) {
            headers.addAll(parsedCells)
            alignments.addAll(rowAlignments)
        } else {
            if (alignments.isEmpty()) alignments.addAll(rowAlignments)
            rows.add(parsedCells)
        }
    }

    if (headers.isEmpty() && rows.isEmpty()) return null
    return MarkdownBlock.Table(headers = headers, rows = rows, alignments = alignments)
}

private fun parseHtmlPictureBlock(
    pictureHtml: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    alignment: BlockAlignment,
): MarkdownBlock.ImageBlock? {
    val sourceRegex = Regex("""<source\b[^>]*>""", RegexOption.IGNORE_CASE)
    var darkUrl: String? = null
    var lightUrl: String? = null

    for (srcMatch in sourceRegex.findAll(pictureHtml)) {
        val tag = srcMatch.value
        val media = extractHtmlAttr(tag, "media").orEmpty().lowercase()
        val srcset = extractHtmlAttr(tag, "srcset")?.trim()?.substringBefore(" ")?.substringBefore(",")
        if (!srcset.isNullOrBlank()) {
            val (resolved, _) = parseImageUrlAndTheme(decodeHtmlEntities(srcset), baseRawImageUrl)
            when {
                media.contains("prefers-color-scheme") && media.contains("dark") -> darkUrl = resolved
                media.contains("prefers-color-scheme") && media.contains("light") -> lightUrl = resolved
            }
        }
    }

    val imgTag = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE).find(pictureHtml)?.value
    val imgNode = imgTag?.let { parseHtmlImgTag(it, baseRawImageUrl) }

    val fallbackUrl = imgNode?.url ?: lightUrl ?: darkUrl ?: return null
    val anchorHref = Regex("""<a\b[^>]*>""", RegexOption.IGNORE_CASE).find(pictureHtml)?.value
        ?.let { extractHtmlAttr(it, "href") }
        ?.let { resolveLinkUrl(decodeHtmlEntities(it), baseWebUrl, baseRawImageUrl) }

    return MarkdownBlock.ImageBlock(
        alt = imgNode?.alt.orEmpty(),
        url = fallbackUrl,
        linkUrl = anchorHref,
        alignment = alignment,
        themeMode = imgNode?.themeMode ?: ImageThemeMode.ANY,
        darkUrl = darkUrl,
        lightUrl = lightUrl,
        widthDp = imgNode?.widthDp,
        heightDp = imgNode?.heightDp,
    )
}

private fun parseHtmlImgTag(
    tag: String,
    baseRawImageUrl: String?,
): InlineNode.InlineImage? {
    val rawSrc = extractHtmlAttr(tag, "src")?.let(::decodeHtmlEntities) ?: return null
    val (cleanUrl, themeMode) = parseImageUrlAndTheme(rawSrc, baseRawImageUrl)
    if (cleanUrl.isBlank()) return null
    val alt = extractHtmlAttr(tag, "alt")?.let(::decodeHtmlEntities).orEmpty()
    val widthDp = extractHtmlAttr(tag, "width")?.removeSuffix("px")?.toIntOrNull()
    val heightDp = extractHtmlAttr(tag, "height")?.removeSuffix("px")?.toIntOrNull()
    return InlineNode.InlineImage(
        alt = alt,
        url = cleanUrl,
        themeMode = themeMode,
        widthDp = widthDp,
        heightDp = heightDp,
    )
}

private fun extractHtmlAttr(tag: String, attrName: String): String? {
    val regex = Regex(
        """\b$attrName\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""",
        RegexOption.IGNORE_CASE,
    )
    val m = regex.find(tag) ?: return null
    return m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
}

private fun extractHtmlAlignment(attrs: String): BlockAlignment? {
    val align = extractHtmlAttr(attrs, "align")?.trim()?.lowercase()
    return when (align) {
        "center" -> BlockAlignment.CENTER
        "right" -> BlockAlignment.END
        "left" -> BlockAlignment.START
        else -> null
    }
}

private fun stripHtmlTags(input: String): String =
    RawHtmlTagSplitRegex.replace(input, "")

// ---------------------------------------------------------------------------
// URL & Theme Fragment Resolution
// ---------------------------------------------------------------------------

internal fun parseImageUrlAndTheme(
    rawUrl: String,
    baseRawImageUrl: String?,
): Pair<String, ImageThemeMode> {
    val trimmed = rawUrl.trim()
    val (withoutFragment, themeMode) = when {
        trimmed.endsWith("#gh-dark-mode-only", ignoreCase = true) ->
            trimmed.dropLast("#gh-dark-mode-only".length) to ImageThemeMode.DARK_ONLY
        trimmed.endsWith("#gh-light-mode-only", ignoreCase = true) ->
            trimmed.dropLast("#gh-light-mode-only".length) to ImageThemeMode.LIGHT_ONLY
        else -> trimmed to ImageThemeMode.ANY
    }
    return resolveRelativeUrl(withoutFragment, baseRawImageUrl) to themeMode
}

internal fun resolveLinkUrl(
    rawUrl: String,
    baseWebUrl: String?,
    baseRawImageUrl: String?,
): String = resolveRelativeUrl(rawUrl, baseWebUrl ?: baseRawImageUrl)

internal fun resolveRelativeUrl(rawUrl: String, baseUrl: String?): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith("#")
    ) {
        return trimmed
    }
    if (trimmed.startsWith("//")) {
        return "https:$trimmed"
    }
    val base = baseUrl?.trimEnd('/') ?: return trimmed
    val cleanRel = trimmed.removePrefix("./").removePrefix("/")
    return "$base/$cleanRel"
}

// ---------------------------------------------------------------------------
// Full HTML Entity Decoder (Named + Decimal + Hex)
// ---------------------------------------------------------------------------

private val HtmlEntityRegex = Regex("""&(?:#x([0-9a-fA-F]+)|#([0-9]+)|([a-zA-Z][a-zA-Z0-9]+));""")

private val NamedHtmlEntities = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
    "ensp" to " ",
    "emsp" to " ",
    "thinsp" to "\u2009",
    "mdash" to "—",
    "ndash" to "–",
    "hellip" to "…",
    "copy" to "©",
    "reg" to "®",
    "trade" to "™",
    "rarr" to "→",
    "larr" to "←",
    "uarr" to "↑",
    "darr" to "↓",
    "harr" to "↔",
    "rArr" to "⇒",
    "lArr" to "⇐",
    "bull" to "•",
    "middot" to "·",
    "times" to "×",
    "divide" to "÷",
    "plusmn" to "±",
    "deg" to "°",
    "laquo" to "«",
    "raquo" to "»",
    "lsquo" to "‘",
    "rsquo" to "’",
    "ldquo" to "“",
    "rdquo" to "”",
    "check" to "✓",
    "cross" to "✗",
    "star" to "☆",
    "hearts" to "♥",
    "sect" to "§",
    "para" to "¶",
)

internal fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    return HtmlEntityRegex.replace(input) { match ->
        val hex = match.groupValues[1]
        val dec = match.groupValues[2]
        val named = match.groupValues[3]
        when {
            hex.isNotEmpty() -> {
                val cp = hex.toIntOrNull(16)
                if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else match.value
            }
            dec.isNotEmpty() -> {
                val cp = dec.toIntOrNull(10)
                if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else match.value
            }
            named.isNotEmpty() -> NamedHtmlEntities[named] ?: match.value
            else -> match.value
        }
    }
}
