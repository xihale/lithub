package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoFamily
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeFence
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import dev.snipme.highlights.Highlights

private const val USER_MENTION_SCHEME = "lithub-user://"

@Immutable
sealed interface MarkdownSection {
    @Immutable
    data class Content(val markdown: String) : MarkdownSection

    @Immutable
    data class Details(
        val summary: String,
        val body: String,
        val initiallyOpen: Boolean = false,
    ) : MarkdownSection
}

/**
 * Preprocesses GitHub Flavored Markdown (relative raw/blob URLs, `#gh-dark/light-mode-only`,
 * `<picture>`, `<details>`, and `@mentions`) and splits top-level sections for lazy composition.
 */
@Composable
fun rememberParsedMarkdown(
    markdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
): List<MarkdownSection> {
    if (markdown.isBlank()) return emptyList()
    val isDark = LitHubTheme.extendedColors.isDark
    return remember(markdown, baseRawImageUrl, baseWebUrl, isDark) {
        preprocessGitHubMarkdownSections(
            rawMarkdown = markdown,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            isDark = isDark,
        )
    }
}

/**
 * Emits preprocessed [MarkdownSection]s lazily into a parent [LazyListScope].
 */
fun LazyListScope.litHubMarkdownItems(
    blocks: List<MarkdownSection>,
    keyPrefix: String = "md",
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    itemsIndexed(
        items = blocks,
        key = { index, section -> "${keyPrefix}_${index}_${section::class.simpleName}" },
        contentType = { _, section -> section::class.simpleName },
    ) { index, section ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
                .padding(bottom = if (index < blocks.lastIndex) 10.dp else 0.dp),
        ) {
            MarkdownSectionView(
                section = section,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

/**
 * GitHub Flavored Markdown renderer backed by `multiplatform-markdown-renderer-m3`,
 * Coil 3 image loading, and `dev.snipme.highlights` syntax highlighting.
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
    val sections = rememberParsedMarkdown(
        markdown = markdown,
        baseRawImageUrl = baseRawImageUrl,
        baseWebUrl = baseWebUrl,
    )
    if (sections.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        sections.forEach { section ->
            MarkdownSectionView(
                section = section,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

@Composable
private fun MarkdownSectionView(
    section: MarkdownSection,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    when (section) {
        is MarkdownSection.Content -> LitHubMarkdownCore(
            content = section.markdown,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )

        is MarkdownSection.Details -> MarkdownDetailsCard(
            section = section,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
    }
}

private val DetailsCardShape = RoundedCornerShape(8.dp)

@Composable
private fun MarkdownDetailsCard(
    section: MarkdownSection.Details,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    var expanded by remember(section) { mutableStateOf(section.initiallyOpen) }
    val chevronRotation = animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "detailsChevron",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DetailsCardShape)
            .background(extended.cardSurface)
            .border(0.5.dp, extended.hairline, DetailsCardShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = chevronRotation.value },
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = section.summary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                LitHubMarkdownCore(
                    content = section.body,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                )
            }
        }
    }
}

@Composable
private fun LitHubMarkdownCore(
    content: String,
    onLinkClick: ((String) -> Unit)?,
    onUserClick: ((String) -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val codeTheme = LocalCodeTheme.current
    val fallbackUriHandler = LocalUriHandler.current

    val uriHandler = remember(onLinkClick, onUserClick, fallbackUriHandler) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (uri.startsWith(USER_MENTION_SCHEME)) {
                    val username = uri.removePrefix(USER_MENTION_SCHEME)
                    if (onUserClick != null) {
                        onUserClick(username)
                    } else {
                        val profileUrl = "https://github.com/$username"
                        onLinkClick?.invoke(profileUrl) ?: fallbackUriHandler.openUri(profileUrl)
                    }
                } else {
                    onLinkClick?.invoke(uri) ?: fallbackUriHandler.openUri(uri)
                }
            }
        }
    }

    val highlightsBuilder = remember(codeTheme, extended.isDark) {
        Highlights.Builder()
            .theme(LitHubSyntaxHighlighter.resolveTheme(codeTheme, extended.isDark))
    }

    val colors = markdownColor(
        text = MaterialTheme.colorScheme.onSurface,
        codeBackground = extended.codeWell,
        inlineCodeBackground = extended.codeWell,
        dividerColor = extended.hairline,
        tableBackground = extended.cardSurface,
    )

    val typography = markdownTypography(
        h1 = MaterialTheme.typography.headlineMedium,
        h2 = MaterialTheme.typography.titleLarge,
        h3 = MaterialTheme.typography.titleMedium,
        h4 = MaterialTheme.typography.titleSmall,
        h5 = MaterialTheme.typography.titleSmall,
        h6 = MaterialTheme.typography.labelLarge,
        text = MaterialTheme.typography.bodyLarge,
        code = LitHubCodeTextStyle,
        inlineCode = MaterialTheme.typography.bodyMedium.copy(fontFamily = LitHubMonoFamily),
        quote = MaterialTheme.typography.bodyLarge.copy(
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        paragraph = MaterialTheme.typography.bodyLarge,
        ordered = MaterialTheme.typography.bodyLarge,
        bullet = MaterialTheme.typography.bodyLarge,
        list = MaterialTheme.typography.bodyLarge,
        textLink = TextLinkStyles(
            style = SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
            ),
        ),
    )

    val components = remember(highlightsBuilder) {
        markdownComponents(
            codeBlock = {
                MarkdownHighlightedCodeBlock(
                    content = it.content,
                    node = it.node,
                    highlightsBuilder = highlightsBuilder,
                    showHeader = true,
                )
            },
            codeFence = {
                MarkdownHighlightedCodeFence(
                    content = it.content,
                    node = it.node,
                    highlightsBuilder = highlightsBuilder,
                    showHeader = true,
                )
            },
        )
    }

    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        Markdown(
            content = content,
            colors = colors,
            typography = typography,
            imageTransformer = Coil3ImageTransformerImpl,
            components = components,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// Thin GitHub Markdown Preprocessor
// ---------------------------------------------------------------------------

private val HTML_COMMENT_REGEX = Regex("<!--[\\s\\S]*?-->")
private val PICTURE_REGEX = Regex("<picture\\b[^>]*>([\\s\\S]*?)</picture>", RegexOption.IGNORE_CASE)
private val SOURCE_TAG_REGEX = Regex("<source\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
private val IMG_TAG_REGEX = Regex("<img\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
private val DETAILS_REGEX = Regex(
    "<details(\\b[^>]*)?>\\s*(?:<summary[^>]*>([\\s\\S]*?)</summary>)?([\\s\\S]*?)</details>",
    RegexOption.IGNORE_CASE,
)
private val MD_IMAGE_REGEX = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
private val MD_LINK_REGEX = Regex("(?<!!)\\[([^\\]]+)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)")
private val MENTION_REGEX = Regex("(?<![\\w/`])@([A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)")
private val FENCE_SPLIT_REGEX = Regex("(?m)^(`{3,}|~{3,})[^\\n]*\\n[\\s\\S]*?^\\1[ \\t]*$", RegexOption.MULTILINE)
private val HTML_TAG_STRIP_REGEX = Regex("<[^>]+>")

internal fun deriveBaseWebUrl(baseRawImageUrl: String?): String? {
    val raw = baseRawImageUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val match = Regex("^https?://raw\\.githubusercontent\\.com/([^/]+)/([^/]+)/([^/]+)(/.*)?$")
        .matchEntire(raw) ?: return null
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

internal fun resolveRelativeUrl(url: String, baseUrl: String?): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty() ||
        trimmed.startsWith("#") ||
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("mailto:", ignoreCase = true) ||
        trimmed.startsWith(USER_MENTION_SCHEME)
    ) {
        return trimmed
    }
    val base = baseUrl?.trimEnd('/') ?: return trimmed
    val cleaned = trimmed.removePrefix("./").removePrefix("/")
    return "$base/$cleaned"
}

internal fun preprocessGitHubMarkdownSections(
    rawMarkdown: String,
    baseRawImageUrl: String? = null,
    baseWebUrl: String? = null,
    isDark: Boolean = false,
): List<MarkdownSection> {
    val normalized = rawMarkdown.replace("\r\n", "\n").trim()
    if (normalized.isEmpty()) return emptyList()

    val effectiveWebUrl = baseWebUrl ?: deriveBaseWebUrl(baseRawImageUrl)
    val preprocessed = transformOutsideFences(normalized) { chunk ->
        preprocessProseChunk(
            chunk = chunk,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = effectiveWebUrl,
            isDark = isDark,
        )
    }

    val fenceRanges = FENCE_SPLIT_REGEX.findAll(preprocessed).map { it.range }.toList()
    val sections = mutableListOf<MarkdownSection>()
    var cursor = 0
    for (match in DETAILS_REGEX.findAll(preprocessed)) {
        if (fenceRanges.any { match.range.first in it }) continue
        if (match.range.first > cursor) {
            appendSplitSections(preprocessed.substring(cursor, match.range.first), sections)
        }
        val attrs = match.groupValues[1]
        val initiallyOpen = Regex("\\bopen\\b", RegexOption.IGNORE_CASE).containsMatchIn(attrs)
        val summary = match.groupValues[2]
            .replace(HTML_TAG_STRIP_REGEX, "")
            .trim()
            .ifEmpty { "Details" }
        val body = match.groupValues[3].trim()
        if (body.isNotEmpty()) {
            sections += MarkdownSection.Details(
                summary = summary,
                body = body,
                initiallyOpen = initiallyOpen,
            )
        }
        cursor = match.range.last + 1
    }
    if (cursor < preprocessed.length) {
        appendSplitSections(preprocessed.substring(cursor), sections)
    }
    return sections
}

private fun appendSplitSections(text: String, out: MutableList<MarkdownSection>) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    // Split long prose on top-level H2 headings (outside fences) so LazyColumn composes lazily.
    val lines = trimmed.lines()
    val current = StringBuilder()
    var inFence = false
    for (line in lines) {
        val stripped = line.trimStart()
        if (stripped.startsWith("```") || stripped.startsWith("~~~")) {
            inFence = !inFence
        }
        if (!inFence && stripped.startsWith("## ") && current.isNotBlank()) {
            out += MarkdownSection.Content(current.toString().trim())
            current.clear()
        }
        current.appendLine(line)
    }
    val tail = current.toString().trim()
    if (tail.isNotEmpty()) {
        out += MarkdownSection.Content(tail)
    }
}

private fun transformOutsideFences(input: String, transform: (String) -> String): String {
    val result = StringBuilder(input.length)
    var lastIndex = 0
    for (match in FENCE_SPLIT_REGEX.findAll(input)) {
        if (match.range.first > lastIndex) {
            result.append(transform(input.substring(lastIndex, match.range.first)))
        }
        result.append(match.value)
        lastIndex = match.range.last + 1
    }
    if (lastIndex < input.length) {
        result.append(transform(input.substring(lastIndex)))
    }
    return result.toString()
}

private fun preprocessProseChunk(
    chunk: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    isDark: Boolean,
): String {
    var out = HTML_COMMENT_REGEX.replace(chunk, "")

    // Resolve <picture> prefers-color-scheme sources into a single markdown image.
    out = PICTURE_REGEX.replace(out) { match ->
        val inner = match.groupValues[1]
        var darkSrc: String? = null
        var lightSrc: String? = null
        for (srcMatch in SOURCE_TAG_REGEX.findAll(inner)) {
            val attrs = srcMatch.groupValues[1]
            val media = extractHtmlAttr(attrs, "media").orEmpty()
            val srcset = extractHtmlAttr(attrs, "srcset")?.substringBefore(',')?.trim()?.substringBefore(' ')
            if (srcset.isNullOrEmpty()) continue
            when {
                media.contains("prefers-color-scheme: dark", ignoreCase = true) -> darkSrc = srcset
                media.contains("prefers-color-scheme: light", ignoreCase = true) -> lightSrc = srcset
            }
        }
        val imgAttrs = IMG_TAG_REGEX.find(inner)?.groupValues?.get(1).orEmpty()
        val fallbackSrc = extractHtmlAttr(imgAttrs, "src")
        val alt = extractHtmlAttr(imgAttrs, "alt").orEmpty()
        val chosen = (if (isDark) darkSrc else lightSrc) ?: fallbackSrc ?: return@replace ""
        "![$alt](${resolveRelativeUrl(chosen, baseRawImageUrl)})"
    }

    // Resolve standalone HTML <img> tags (including #gh-dark/light-mode-only) into markdown images.
    out = IMG_TAG_REGEX.replace(out) { match ->
        val attrs = match.groupValues[1]
        val src = extractHtmlAttr(attrs, "src") ?: return@replace ""
        val alt = extractHtmlAttr(attrs, "alt").orEmpty()
        val resolved = filterThemeUrl(src, isDark) ?: return@replace ""
        "![$alt](${resolveRelativeUrl(resolved, baseRawImageUrl)})"
    }

    // Resolve markdown images + #gh-dark/light-mode-only fragments.
    out = MD_IMAGE_REGEX.replace(out) { match ->
        val alt = match.groupValues[1]
        val url = match.groupValues[2]
        val filtered = filterThemeUrl(url, isDark) ?: return@replace ""
        "![$alt](${resolveRelativeUrl(filtered, baseRawImageUrl)})"
    }

    // Resolve relative markdown links.
    out = MD_LINK_REGEX.replace(out) { match ->
        val text = match.groupValues[1]
        val url = match.groupValues[2]
        "[$text](${resolveRelativeUrl(url, baseWebUrl)})"
    }

    // Convert @mentions into clickable user links (outside inline code).
    out = MENTION_REGEX.replace(out) { match ->
        val username = match.groupValues[1]
        "[@$username]($USER_MENTION_SCHEME$username)"
    }

    return out
}

private fun filterThemeUrl(url: String, isDark: Boolean): String? {
    return when {
        url.endsWith("#gh-dark-mode-only", ignoreCase = true) ->
            if (isDark) url.substringBefore("#gh-dark-mode-only") else null

        url.endsWith("#gh-light-mode-only", ignoreCase = true) ->
            if (!isDark) url.substringBefore("#gh-light-mode-only") else null

        else -> url
    }
}

private fun extractHtmlAttr(attrs: String, name: String): String? {
    val pattern = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
    val match = pattern.find(attrs) ?: return null
    return match.groupValues[1].ifEmpty { match.groupValues[2].ifEmpty { match.groupValues[3] } }
}
