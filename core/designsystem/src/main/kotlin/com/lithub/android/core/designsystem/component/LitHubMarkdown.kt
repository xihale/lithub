package com.lithub.android.core.designsystem.component

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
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

private const val SYNC_PARSE_THRESHOLD_CHARS = 1500

/**
 * Parses GitHub Flavored Markdown.
 * Short markdown (< 1500 chars) is parsed synchronously in [remember] to eliminate
 * 1-frame empty-to-expanded layout jumps on comments; large READMEs are parsed
 * asynchronously on [Dispatchers.Default] to keep 120 Hz scrolling smooth.
 */
@Composable
fun rememberParsedMarkdown(
    markdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
): List<MarkdownBlock> {
    if (markdown.isBlank()) return emptyList()

    if (markdown.length < SYNC_PARSE_THRESHOLD_CHARS) {
        return remember(markdown, baseRawImageUrl, baseWebUrl) {
            parseGitHubMarkdown(
                rawMarkdown = markdown,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
            )
        }
    }

    val blocks by produceState(
        initialValue = emptyList<MarkdownBlock>(),
        key1 = markdown,
        key2 = baseRawImageUrl,
        key3 = baseWebUrl,
    ) {
        value = withContext(Dispatchers.Default) {
            parseGitHubMarkdown(
                rawMarkdown = markdown,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
            )
        }
    }
    return blocks
}

/**
 * Emits parsed [MarkdownBlock]s lazily into a parent [LazyListScope] so long READMEs
 * compose and measure block-by-block for 120 Hz scrolling.
 */
fun LazyListScope.litHubMarkdownItems(
    blocks: List<MarkdownBlock>,
    keyPrefix: String = "md",
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    itemsIndexed(
        items = blocks,
        key = { index, block -> "${keyPrefix}_${index}_${block::class.simpleName}" },
        contentType = { _, block -> block::class.simpleName },
    ) { index, block ->
        val isDark = LitHubTheme.extendedColors.isDark
        if (isBlockHiddenForTheme(block, isDark)) return@itemsIndexed
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
                .padding(bottom = if (index < blocks.lastIndex) 10.dp else 0.dp),
        ) {
            MarkdownBlockView(
                block = block,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

/**
 * Rich GitHub Flavored Markdown + GitHub HTML Compose renderer powered by CommonMark AST.
 */
@Composable
fun LitHubMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val blocks = rememberParsedMarkdown(
        markdown = markdown,
        baseRawImageUrl = baseRawImageUrl,
        baseWebUrl = baseWebUrl,
    )
    val isDark = LitHubTheme.extendedColors.isDark

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            if (!isBlockHiddenForTheme(block, isDark)) {
                MarkdownBlockView(
                    block = block,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                )
            }
        }
    }
}

private fun isBlockHiddenForTheme(block: MarkdownBlock, isDark: Boolean): Boolean = when (block) {
    is MarkdownBlock.ImageBlock -> !block.themeMode.shouldRender(isDark)
    is MarkdownBlock.BadgeRow -> block.badges.none { it.themeMode.shouldRender(isDark) }
    else -> false
}

// ---------------------------------------------------------------------------
// Block Composables
// ---------------------------------------------------------------------------

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    bodyColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val extended = LitHubTheme.extendedColors
    when (block) {
        is MarkdownBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                3 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                4 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                5 -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                else -> MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            }
            val headingColor = if (block.level >= 6) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val topPadding = when (block.level) {
                1 -> 20.dp
                2 -> 16.dp
                3 -> 12.dp
                else -> 8.dp
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topPadding),
                horizontalAlignment = block.alignment.toHorizontalAlignment(),
            ) {
                RichInlineNodesText(
                    inlines = block.inlines,
                    style = style,
                    color = headingColor,
                    textAlign = block.alignment.toTextAlign(),
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (block.level == 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                }
            }
        }

        is MarkdownBlock.Paragraph -> {
            RichInlineNodesText(
                inlines = block.inlines,
                style = MaterialTheme.typography.bodyLarge,
                color = bodyColor,
                textAlign = block.alignment.toTextAlign(),
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        is MarkdownBlock.CodeBlock -> {
            MarkdownCodeBlockView(language = block.language, code = block.code)
        }

        is MarkdownBlock.BlockQuote -> {
            val shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 3.dp, bottomStart = 3.dp)
            val quoteBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)
            val barColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            val quoteTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(quoteBg)
                    .drawBehind {
                        drawRect(
                            color = barColor,
                            size = Size(width = 2.5.dp.toPx(), height = size.height),
                        )
                    }
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                block.children.forEach { child ->
                    if (!isBlockHiddenForTheme(child, extended.isDark)) {
                        MarkdownBlockView(
                            block = child,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            bodyColor = quoteTextColor,
                        )
                    }
                }
            }
        }

        is MarkdownBlock.Alert -> {
            MarkdownAlertView(
                type = block.type,
                children = block.children,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }

        is MarkdownBlock.BulletList -> {
            MarkdownListView(
                items = block.items,
                kind = ListKind.BULLET,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                bodyColor = bodyColor,
            )
        }

        is MarkdownBlock.NumberedList -> {
            MarkdownListView(
                items = block.items,
                kind = ListKind.NUMBERED,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                bodyColor = bodyColor,
            )
        }

        is MarkdownBlock.TaskList -> {
            MarkdownListView(
                items = block.items,
                kind = ListKind.TASK,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                bodyColor = bodyColor,
            )
        }

        is MarkdownBlock.Table -> {
            MarkdownTableView(
                headers = block.headers,
                rows = block.rows,
                alignments = block.alignments,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }

        is MarkdownBlock.ImageBlock -> {
            MarkdownImageView(
                block = block,
                onLinkClick = onLinkClick,
            )
        }

        is MarkdownBlock.BadgeRow -> {
            MarkdownBadgeRowView(
                badges = block.badges,
                alignment = block.alignment,
                onLinkClick = onLinkClick,
            )
        }

        is MarkdownBlock.Details -> {
            MarkdownDetailsView(
                block = block,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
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

private enum class ListKind { BULLET, NUMBERED, TASK }

@Composable
private fun MarkdownListView(
    items: List<MarkdownListItem>,
    kind: ListKind,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    bodyColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val extended = LitHubTheme.extendedColors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { idx, item ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    when (kind) {
                        ListKind.BULLET -> {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyLarge,
                                color = extended.textTertiary,
                                modifier = Modifier.padding(start = 4.dp, end = 10.dp),
                            )
                        }

                        ListKind.NUMBERED -> {
                            val num = item.ordinal ?: (idx + 1)
                            Text(
                                text = "$num.",
                                style = MaterialTheme.typography.bodyLarge.tabularNumbers().copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .widthIn(min = 24.dp)
                                    .padding(end = 6.dp),
                            )
                        }

                        ListKind.TASK -> {
                            val checked = item.checked == true
                            Icon(
                                imageVector = if (checked) {
                                    LitHubIcons.CheckBox
                                } else {
                                    LitHubIcons.CheckBoxOutlineBlank
                                },
                                contentDescription = if (checked) "Completed" else "Incomplete",
                                tint = if (checked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.textTertiary
                                },
                                modifier = Modifier
                                    .padding(top = 2.dp, end = 8.dp)
                                    .size(18.dp),
                            )
                        }
                    }

                    val isCheckedTask = kind == ListKind.TASK && item.checked == true
                    if (item.inlines.isNotEmpty()) {
                        RichInlineNodesText(
                            inlines = item.inlines,
                            style = MaterialTheme.typography.bodyLarge.let { base ->
                                if (isCheckedTask) base.copy(textDecoration = TextDecoration.LineThrough) else base
                            },
                            color = if (isCheckedTask) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                bodyColor
                            },
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (item.nestedBlocks.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item.nestedBlocks.forEach { nested ->
                            if (!isBlockHiddenForTheme(nested, extended.isDark)) {
                                MarkdownBlockView(
                                    block = nested,
                                    onLinkClick = onLinkClick,
                                    onUserClick = onUserClick,
                                    bodyColor = bodyColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownAlertView(
    type: GitHubAlertType,
    children: List<MarkdownBlock>,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val accentColor: Color
    val containerColor: Color
    val icon: ImageVector

    when (type) {
        GitHubAlertType.NOTE -> {
            accentColor = MaterialTheme.colorScheme.primary
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            icon = LitHubIcons.Description
        }
        GitHubAlertType.TIP -> {
            accentColor = extended.emerald
            containerColor = extended.emeraldContainer.copy(alpha = 0.55f)
            icon = LitHubIcons.CheckCircleOutline
        }
        GitHubAlertType.IMPORTANT -> {
            accentColor = extended.purple
            containerColor = extended.purpleContainer.copy(alpha = 0.55f)
            icon = LitHubIcons.AddComment
        }
        GitHubAlertType.WARNING -> {
            accentColor = extended.amber
            containerColor = extended.amberContainer.copy(alpha = 0.55f)
            icon = LitHubIcons.ErrorOutline
        }
        GitHubAlertType.CAUTION -> {
            accentColor = extended.coral
            containerColor = extended.coralContainer.copy(alpha = 0.55f)
            icon = LitHubIcons.BugReport
        }
    }

    val shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp, topStart = 3.dp, bottomStart = 3.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .drawBehind {
                drawRect(
                    color = accentColor,
                    size = Size(width = 3.dp.toPx(), height = size.height),
                )
            }
            .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = type.label,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = type.label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accentColor,
            )
        }
        children.forEach { child ->
            if (!isBlockHiddenForTheme(child, extended.isDark)) {
                MarkdownBlockView(
                    block = child,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                )
            }
        }
    }
}

@Composable
private fun MarkdownDetailsView(
    block: MarkdownBlock.Details,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(10.dp)
    var expanded by remember(block) { mutableStateOf(block.initiallyOpen) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "details_chevron",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(extended.surfaceInset.copy(alpha = 0.5f))
            .border(0.5.dp, extended.cardBorder, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(chevronRotation),
            )
            RichInlineNodesText(
                inlines = block.summary,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                modifier = Modifier.weight(1f),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                block.children.forEach { child ->
                    if (!isBlockHiddenForTheme(child, extended.isDark)) {
                        MarkdownBlockView(
                            block = child,
                            onLinkClick = onLinkClick,
                            onUserClick = onUserClick,
                        )
                    }
                }
            }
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (language.isNotBlank()) {
                Text(
                    text = language.trim().lowercase(),
                    style = LitHubMonoMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            Row(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button) {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("code", code))
                        copied = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (copied) LitHubIcons.Check else LitHubIcons.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (copied) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (copied) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)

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

@Composable
private fun MarkdownTableView(
    headers: List<TableCell>,
    rows: List<List<TableCell>>,
    alignments: List<TableColumnAlignment>,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val shape = RoundedCornerShape(10.dp)
    val colCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    if (colCount == 0) return

    val cellWidth = if (colCount <= 2) 168.dp else 144.dp
    val totalTableWidth = cellWidth * colCount

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(0.5.dp, extended.cardBorder, shape)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(modifier = Modifier.width(totalTableWidth)) {
            if (headers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .width(totalTableWidth)
                        .background(extended.surfaceInset),
                ) {
                    for (col in 0 until colCount) {
                        val cell = headers.getOrElse(col) { TableCell(emptyList()) }
                        val colAlign = alignments.getOrElse(col) { TableColumnAlignment.LEFT }
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = colAlign.toBoxAlignment(),
                        ) {
                            MarkdownTableCellView(
                                cell = cell,
                                alignment = colAlign,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                onLinkClick = onLinkClick,
                                onUserClick = onUserClick,
                            )
                        }
                    }
                }
            }

            rows.forEachIndexed { rowIdx, row ->
                if (headers.isNotEmpty() || rowIdx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.width(totalTableWidth),
                        thickness = 0.5.dp,
                        color = extended.hairline,
                    )
                }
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
                        val cell = row.getOrElse(col) { TableCell(emptyList()) }
                        val colAlign = alignments.getOrElse(col) { TableColumnAlignment.LEFT }
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = colAlign.toBoxAlignment(),
                        ) {
                            MarkdownTableCellView(
                                cell = cell,
                                alignment = colAlign,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownTableCellView(
    cell: TableCell,
    alignment: TableColumnAlignment,
    style: TextStyle,
    color: Color,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val visibleImages = remember(cell.images, extended.isDark) {
        cell.images.filter { it.themeMode.shouldRender(extended.isDark) }
    }

    if (visibleImages.isEmpty()) {
        RichInlineNodesText(
            inlines = cell.inlines,
            style = style,
            color = color,
            textAlign = alignment.toTextAlign(),
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }

    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment.toHorizontalAlignment(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val badges = visibleImages.filter { isBadgeUrl(it.imageUrl, it.heightDp) }
        val nonBadges = visibleImages.filterNot { isBadgeUrl(it.imageUrl, it.heightDp) }

        if (badges.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, alignment.toHorizontalAlignment()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                badges.forEach { badge ->
                    BadgeChipImage(badge = badge, onLinkClick = onLinkClick)
                }
            }
        }

        nonBadges.forEach { img ->
            var loadFailed by remember(img.imageUrl) { mutableStateOf(false) }
            if (!loadFailed) {
                val request = remember(img.imageUrl, context) {
                    ImageRequest.Builder(context)
                        .data(img.imageUrl)
                        .crossfade(true)
                        .build()
                }
                val clickModifier = if (img.linkUrl != null && onLinkClick != null) {
                    Modifier.clickable { onLinkClick(img.linkUrl) }
                } else {
                    Modifier
                }
                AsyncImage(
                    model = request,
                    contentDescription = img.alt.ifBlank { "Image" },
                    contentScale = ContentScale.Fit,
                    onError = { loadFailed = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(clickModifier),
                )
            }
        }

        if (cell.inlines.isNotEmpty()) {
            RichInlineNodesText(
                inlines = cell.inlines,
                style = style,
                color = color,
                textAlign = alignment.toTextAlign(),
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownBadgeRowView(
    badges: List<BadgeItem>,
    alignment: BlockAlignment,
    onLinkClick: ((String) -> Unit)?,
) {
    val isDark = LitHubTheme.extendedColors.isDark
    val visible = remember(badges, isDark) {
        badges.filter { it.themeMode.shouldRender(isDark) }
    }
    if (visible.isEmpty()) return

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, alignment.toHorizontalAlignment()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visible.forEach { badge ->
            BadgeChipImage(badge = badge, onLinkClick = onLinkClick)
        }
    }
}

@Composable
private fun BadgeChipImage(
    badge: BadgeItem,
    onLinkClick: ((String) -> Unit)?,
) {
    val context = LocalContext.current
    var loadFailed by remember(badge.imageUrl) { mutableStateOf(false) }
    if (loadFailed) return

    val badgeHeight = (badge.heightDp?.coerceIn(18, 32) ?: 22).dp
    val request = remember(badge.imageUrl, context) {
        ImageRequest.Builder(context)
            .data(badge.imageUrl)
            .crossfade(false)
            .build()
    }
    val clickModifier = if (badge.linkUrl != null && onLinkClick != null) {
        Modifier.clickable { onLinkClick(badge.linkUrl) }
    } else {
        Modifier
    }

    AsyncImage(
        model = request,
        contentDescription = badge.alt.ifBlank { "Badge" },
        contentScale = ContentScale.Fit,
        onError = { loadFailed = true },
        modifier = Modifier
            .height(badgeHeight)
            .clip(RoundedCornerShape(4.dp))
            .then(clickModifier),
    )
}

@Composable
private fun MarkdownImageView(
    block: MarkdownBlock.ImageBlock,
    onLinkClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    if (!block.themeMode.shouldRender(extended.isDark)) return

    val effectiveUrl = remember(block, extended.isDark) {
        when {
            extended.isDark && !block.darkUrl.isNullOrBlank() -> block.darkUrl
            !extended.isDark && !block.lightUrl.isNullOrBlank() -> block.lightUrl
            else -> block.url
        }
    }

    val context = LocalContext.current
    var loadFailed by remember(effectiveUrl) { mutableStateOf(false) }

    if (loadFailed) {
        if (block.alt.isNotBlank() && !block.alt.startsWith("http")) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = block.alignment.toBoxAlignment(),
            ) {
                Text(
                    text = block.alt,
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(extended.surfaceInset.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        return
    }

    val shape = RoundedCornerShape(10.dp)
    val request = remember(effectiveUrl, context) {
        ImageRequest.Builder(context)
            .data(effectiveUrl)
            .crossfade(true)
            .build()
    }
    val clickModifier = if (block.linkUrl != null && onLinkClick != null) {
        Modifier.clickable { onLinkClick(block.linkUrl) }
    } else {
        Modifier
    }
    val sizeModifier = when {
        block.widthDp != null && block.heightDp != null -> Modifier
            .widthIn(max = block.widthDp.coerceIn(24, 360).dp)
            .heightIn(max = block.heightDp.coerceIn(24, 320).dp)
        block.widthDp != null -> Modifier
            .widthIn(max = block.widthDp.coerceIn(24, 360).dp)
            .heightIn(max = 320.dp)
        block.heightDp != null -> Modifier
            .heightIn(max = block.heightDp.coerceIn(24, 320).dp)
        else -> Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = block.alignment.toHorizontalAlignment(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AsyncImage(
            model = request,
            contentDescription = block.alt.ifBlank { "Image" },
            contentScale = ContentScale.Fit,
            onError = { loadFailed = true },
            modifier = sizeModifier
                .clip(shape)
                .background(extended.surfaceInset.copy(alpha = 0.25f))
                .then(clickModifier),
        )
        if (block.alt.isNotBlank() && block.alt.length <= 80 && !block.alt.startsWith("http")) {
            Text(
                text = block.alt,
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
                textAlign = block.alignment.toTextAlign(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Inline AST -> AnnotatedString Renderer
// ---------------------------------------------------------------------------

@Composable
private fun RichInlineNodesText(
    inlines: List<InlineNode>,
    style: TextStyle,
    color: Color,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    val extended = LitHubTheme.extendedColors
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (extended.isDark) 0.075f else 0.06f,
    )
    val codeInk = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
    val kbdBg = extended.subtlePill
    val kbdInk = MaterialTheme.colorScheme.onSurface

    val annotated = remember(inlines, linkColor, codeBg, codeInk, kbdBg, kbdInk, onLinkClick, onUserClick) {
        buildAnnotatedString {
            appendInlineNodes(
                nodes = inlines,
                linkColor = linkColor,
                inlineCodeBg = codeBg,
                inlineCodeInk = codeInk,
                kbdBg = kbdBg,
                kbdInk = kbdInk,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        textAlign = textAlign,
        modifier = modifier,
    )
}

private fun AnnotatedString.Builder.appendInlineNodes(
    nodes: List<InlineNode>,
    linkColor: Color,
    inlineCodeBg: Color,
    inlineCodeInk: Color,
    kbdBg: Color,
    kbdInk: Color,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    for (node in nodes) {
        when (node) {
            is InlineNode.Text -> append(node.text)

            is InlineNode.LineBreak -> append("\n")

            is InlineNode.Strong -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Emphasis -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Strikethrough -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Code -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = LitHubMonoFamily,
                        fontSize = 13.sp,
                        color = inlineCodeInk,
                        background = inlineCodeBg,
                    ),
                )
                append("\u2009${node.code}\u2009")
                pop()
            }

            is InlineNode.Kbd -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = LitHubMonoFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = kbdInk,
                        background = kbdBg,
                    ),
                )
                append("\u2009${node.text}\u2009")
                pop()
            }

            is InlineNode.Subscript -> {
                pushStyle(
                    SpanStyle(
                        fontSize = 11.sp,
                        baselineShift = BaselineShift.Subscript,
                    ),
                )
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Superscript -> {
                pushStyle(
                    SpanStyle(
                        fontSize = 11.sp,
                        baselineShift = BaselineShift.Superscript,
                    ),
                )
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Link -> {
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
                        linkInteractionListener = { onLinkClick?.invoke(node.url) },
                    ),
                )
                appendInlineNodes(node.children, linkColor, inlineCodeBg, inlineCodeInk, kbdBg, kbdInk, onLinkClick, onUserClick)
                pop()
            }

            is InlineNode.Mention -> {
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
                        linkInteractionListener = { onUserClick?.invoke(node.username) },
                    ),
                )
                append("@${node.username}")
                pop()
            }

            is InlineNode.InlineImage -> {
                val label = node.alt.ifBlank { "image" }
                val targetUrl = node.linkUrl ?: node.url
                val linkStyle = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = "inline_image",
                        styles = linkStyle,
                        linkInteractionListener = { onLinkClick?.invoke(targetUrl) },
                    ),
                )
                append("[$label]")
                pop()
            }
        }
    }
}

private fun BlockAlignment.toTextAlign(): TextAlign = when (this) {
    BlockAlignment.START -> TextAlign.Start
    BlockAlignment.CENTER -> TextAlign.Center
    BlockAlignment.END -> TextAlign.End
}

private fun BlockAlignment.toHorizontalAlignment(): Alignment.Horizontal = when (this) {
    BlockAlignment.START -> Alignment.Start
    BlockAlignment.CENTER -> Alignment.CenterHorizontally
    BlockAlignment.END -> Alignment.End
}

private fun BlockAlignment.toBoxAlignment(): Alignment = when (this) {
    BlockAlignment.START -> Alignment.CenterStart
    BlockAlignment.CENTER -> Alignment.Center
    BlockAlignment.END -> Alignment.CenterEnd
}

private fun TableColumnAlignment.toTextAlign(): TextAlign = when (this) {
    TableColumnAlignment.LEFT -> TextAlign.Start
    TableColumnAlignment.CENTER -> TextAlign.Center
    TableColumnAlignment.RIGHT -> TextAlign.End
}

private fun TableColumnAlignment.toHorizontalAlignment(): Alignment.Horizontal = when (this) {
    TableColumnAlignment.LEFT -> Alignment.Start
    TableColumnAlignment.CENTER -> Alignment.CenterHorizontally
    TableColumnAlignment.RIGHT -> Alignment.End
}

private fun TableColumnAlignment.toBoxAlignment(): Alignment = when (this) {
    TableColumnAlignment.LEFT -> Alignment.CenterStart
    TableColumnAlignment.CENTER -> Alignment.Center
    TableColumnAlignment.RIGHT -> Alignment.CenterEnd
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
                g[2].isNotEmpty() -> {
                    val isJsonKey = langKey == "json" &&
                        code.substring(end).trimStart().startsWith(":")
                    addStyle(
                        SpanStyle(color = if (isJsonKey) palette.type else palette.string),
                        start,
                        end,
                    )
                }
                g[3].isNotEmpty() -> {
                    addStyle(SpanStyle(color = palette.annotation), start, end)
                }
                g[4].isNotEmpty() -> {
                    addStyle(SpanStyle(color = palette.number), start, end)
                }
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
